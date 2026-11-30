# Architecture

The application is one Spring Boot process. It simulates the stations, stores the measurements and provides
the REST API, the web client and the gRPC API. All data is kept in memory, so a restart deletes it.
The `.proto` of the gRPC API is in its own Gradle module `contract`. The Python client is not part of the build.

## Overview

```mermaid
flowchart LR
    Client["Web client (static/)"] -->|HTTP, JSON or XML| Controller
    Python["Python client"] -->|gRPC, protobuf| Interceptor[GlobalGrpcExceptionInterceptor]
    Scheduler[SimulationScheduler] --> Simulation[SimulationService]
    Controller --> Service
    Controller -.->|exceptions| Handler[GlobalExceptionHandler]
    Interceptor --> GrpcService[FloodMonitorGrpcService]
    GrpcService --> Service
    GrpcService -->|subscribe| Listener[GrpcMeasurementListener]
    Service --> Repository
    Simulation --> Hydrodynamics[hydrodynamics]
    Simulation --> Repository
    Scheduler --> Publisher[MeasurementPublisher]
    Publisher -->|new measurements| Listener
```

A REST request goes from the controller to a service and from the service to a repository.
A gRPC call goes through the interceptor to `FloodMonitorGrpcService`, which uses the same services.
The simulation does not use either API. It writes the measurements directly into the repository.
After every tick, the scheduler passes the new measurements to `MeasurementPublisher`.
The publisher gives them to the `GrpcMeasurementListener` of every open subscription.
The listener streams them to its client.

## Packages

| Package | Content |
|---|---|
| `model` | `Station`, `Location`, `Measurement`, `Alert`, `StationWithWarningLevel`, `MeasurementsWithTotalCount` and the enums `WarningLevel` and `StationStatus` |
| `repository` | `StationRepository` and `MeasurementRepository`, in-memory storage |
| `service` | Business logic: stations, measurements, statistics, alerts, warning levels, the simulation and `MeasurementPublisher` |
| `hydrodynamics` | Rain and water level models used by the simulation |
| `controller` | `StationController`, `MeasurementController`, `AlertController` and `RestMapper` |
| `grpc` | `FloodMonitorGrpcService`, `GrpcServerLifecycle`, `GlobalGrpcExceptionInterceptor`, `GrpcMeasurementListener` |
| `grpc.mapper` | Static mappers between the model classes and the proto messages |
| `dto` | Response classes the API returns, and `ApiError` |
| `exception` | Custom exceptions and `GlobalExceptionHandler` |
| `config` | Beans (`Clock`, `Random`, XML converter, gRPC server builder, reflection), OpenAPI info and `StationSeeder` |
| `server/src/main/resources/static` | Web client: `index.html`, `css/style.css`, `js/app.js` |

## Data Model

```mermaid
classDiagram
    class Station {
        <<record>>
        -id : String
        -name : String
        -river : String
        -location : Location
        -normalWaterLevel : double
        -warningWaterLevel : double
        -criticalWaterLevel : double
        -isActive : boolean
    }
    class Location {
        <<record>>
        -latitude : double
        -longitude : double
    }
    class Measurement {
        <<record>>
        -stationId : String
        -timestamp : Instant
        -waterLevel : double
        -flowRate : double
        -rainfall : double
        -temperature : double
        -batteryLevel : double
        -status : StationStatus
        -warningLevel : WarningLevel
    }
    class WarningLevel {
        <<enumeration>>
        NORMAL
        WARNING
        CRITICAL
        UNKNOWN
    }
    class StationStatus {
        <<enumeration>>
        ONLINE
        MAINTENANCE
        OFFLINE
    }
    Station "1" *-- "1" Location : location
    Station "1" <-- "0..*" Measurement : stationId
    Measurement "0..*" --> "1" StationStatus : status
    Measurement "0..*" --> "1" WarningLevel : warningLevel
```

All model classes are Java records. Records create a public accessor for every field, so the diagram doesn't show them.
A measurement refers to its station by `stationId`.

Units:

- **Water levels:** cm
- **flowRate:** m³/s
- **rainfall:** mm/h
- **temperature:** °C
- **batteryLevel:** %
- **timestamp:** `Instant`, ISO-8601 in UTC, truncated to seconds

## Storage

- **StationRepository:** a map from id to station, sorted by id.
- **MeasurementRepository:** one set per station, sorted newest first. It keeps only the last
  `simulation.historyWindow` (7 days, which is 10,080 measurements at a 60 s interval). Older measurements are removed.

Both use concurrent collections, because the simulation writes on its own thread while requests read.

## Startup

1. `StationSeeder` creates five stations on four rivers.
2. `SimulationScheduler` runs the prefill. It simulates for `simulation.prefillWarmUp` and
   for `simulation.prefillHistory` up to the current time. The warm-up lets the rivers settle,
   and the repository removes it again because it is older than the history window.
3. After the prefill a new measurement is created every `simulation.interval`.

The scheduler is not created during tests (`simulation.enabled=false`)

## Service Results and DTOs

The services return model classes. Three of them only exist to carry results:

- **StationWithWarningLevel:** a station together with its current warning level.
- **MeasurementsWithTotalCount:** the measurements after the limit, and the number of matches before the limit.
- **Alert:** station data together with the latest water level and warning level.

`RestMapper` turns them into the DTOs of the REST API. The mappers in `grpc.mapper` turn them into proto messages.
The REST API rounds the measured values to two decimals. The gRPC API sends the exact values.

Except for `POST /stations`, which takes and returns a `Station`, the REST API doesn't return the model classes directly.
The DTOs add or change some values:

- **StationResponse:** the station plus `currentWarningLevel`, calculated from the latest measurement.
- **MeasurementResponse:** the measurement with all values rounded to two decimals.
- **AlertResponse:** station data together with the latest water level and warning level.
- **StatisticsResponse:** the statistics of a station for a time range.
- **List responses:** a list of a Response together with `totalCount`. The wrapper is necessary for XML, which needs one root element.
- **ApiError:** the error format for all failed requests.

## gRPC Mapping

The mappers in `grpc.mapper` convert between the model classes and the proto messages. They are static classes without
state.

- **Enums:** every proto enum value has the enum name as prefix, like `WARNING_LEVEL_CRITICAL`. The value 0 is
  `_UNSPECIFIED` and means "not set". The server rejects `UNSPECIFIED` and unknown values (`UNRECOGNIZED` in Java)
  with `INVALID_ARGUMENT`.
- **Timestamps:** a `google.protobuf.Timestamp` becomes an `Instant` and back, with seconds and nanoseconds.
- **Optional filters:** the server only uses `limit`, `is_active` and `warning_level` if they are set (`hasX()`).
  `start_time` and `end_time` are messages, so they can be "not set" without `optional`. An empty `river` means no
  filter.
- **Station name:** a `Measurement` in the model has no station name. The gRPC service looks up the station and gives
  the name to the mapper.
- **Class names:** the model and the generated classes both have classes like `Measurement` and `Station`. The model
  classes are imported, and the proto classes are written with their full package name.

## Error Handling

The services throw custom exceptions, for example `StationNotFoundException` or `InvalidRequestException`.
`GlobalExceptionHandler` converts them and the Spring errors (wrong parameter type, unsupported format,
malformed body) into an `ApiError` with the matching status code. Unexpected errors return 500 without a stack trace.

In the gRPC API, `GlobalGrpcExceptionInterceptor` does the same job. `InvalidRequestException` becomes
`INVALID_ARGUMENT`. `StationNotFoundException` and `NoMeasurementForStationException` become `NOT_FOUND`.
All other errors become `INTERNAL` with a general message. The server logs them with the stack trace.

## Deadlines and Cancellation

The client sets a deadline for every call. When the deadline passes or the client cancels the call, gRPC ends the call
with `DEADLINE_EXCEEDED` or `CANCELLED`. The server code doesn't create these statuses. `ListMeasurements` checks
`Context.current().isCancelled()` at the start and before it converts the result, so it doesn't continue work that
nobody receives. The other RPCs are short and don't check.

## Subscriptions

Every subscription has its own `GrpcMeasurementListener`. It registers at `MeasurementPublisher` for one station.

- **Sending:** the listener puts every new measurement that matches its filter into a queue. It sends from the queue
  while the client can take more (`isReady()`). When the client is ready again, gRPC calls the ready handler, which
  sends the rest of the queue.
- **Slow clients:** the queue holds 100 measurements. When it is full, the server ends the subscription with
  `RESOURCE_EXHAUSTED`. A slow client can't fill the memory of the server, and the simulation never waits for a client.
  The client can subscribe again.
- **End:** a subscription ends exactly once (`AtomicBoolean`). When the client cancels or its deadline passes, the
  cancel handler removes the listener from the publisher. At shutdown, `GrpcServerLifecycle` ends all subscriptions
  with `UNAVAILABLE` before it stops the server.
- **Threads:** the simulation thread and the gRPC threads use the same listener. Sending and closing are
  `synchronized`, because a `StreamObserver` is not thread-safe.
- **Inactive stations:** an inactive or offline station creates no measurements. Its subscription stays open without
  messages.
