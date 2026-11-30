# Flood Monitor

A REST and gRPC API for a simulated flood early warning system. Five stations on the Donau, Salzach, Mur and Inn
create a measurement every minute. The REST API provides stations, measurements, statistics and alerts in JSON or XML.
A web client shows them in the browser. The gRPC API provides stations, measurements and alerts and streams new
measurements to a Python command-line client. Built with Java 17, Spring Boot 3.2, gRPC and Gradle.

## Modules

- `contract`: the `.proto` file of the gRPC API. Gradle generates the Java classes from it.
- `server`: the Spring Boot application with the simulation, the REST API, the web client and the gRPC server.
- `client`: the Python command-line client for the gRPC API (not part of the Gradle build).

## Getting Started

You need Java 17 or newer. The Gradle wrapper is included.

```bash
./gradlew :server:bootRun
```

```bash
./gradlew test
```

The web client runs on [localhost:8080](http://localhost:8080) and Swagger UI on
[localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html). At startup the application first simulates
the last seven days, so for a few seconds all stations show `UNKNOWN`. The tests switch the simulation off and use a
fixed clock, so they don't depend on random values or the current time.

The gRPC server runs on port 9090. For a faster demo, a shorter interval creates a measurement every two seconds:

```bash
./gradlew :server:bootRun --args='--simulation.interval=2000'
```

## Configuration

All settings are in `server/src/main/resources/application.properties`. The file contains no secrets.
Values can be overridden at startup, for example `./gradlew :server:bootRun --args='--server.port=8081'`.

```properties
server.port=8080
grpc.server.port=9090

# time between two measurements in ms, preferably keep it at 60000 or lower
simulation.enabled=true
simulation.interval=60000

# measurements kept in memory, and the history simulated at startup after a warm-up
simulation.historyWindow=7d
simulation.prefillHistory=7d
simulation.prefillWarmUp=30d

# hours for a full battery drain and a full charge
simulation.hoursToDrain=144
simulation.hoursToCharge=4

# rain cells: average dry time and lifetime in ms, intensity in mm/h, size, speed and map borders
simulation.meanDryMs=43200000
simulation.meanLifetimeMs=86400000
simulation.meanIntensity=2.5
simulation.radiusKm=100
simulation.speedKmH=30
simulation.minLat=45.5
simulation.maxLat=49.9
simulation.minLon=8.2
simulation.maxLon=18.5

# default and maximum limit for the measurement history
api.measurements.defaultLimit=20160
api.measurements.maxLimit=20160
```

## Warning Levels and Alerts

The server calculates the warning level from the water level and the thresholds of the station:

- **NORMAL:** below `warningWaterLevel`
- **WARNING:** from `warningWaterLevel`
- **CRITICAL:** from `criticalWaterLevel`
- **UNKNOWN:** the station is inactive or has no measurement from the last three intervals (three minutes with the
  default interval)

An alert is an active station whose latest measurement has the warning level WARNING or CRITICAL. Stations with
UNKNOWN produce no alert, because their current water level is not known. Alerts are sorted by warning level,
CRITICAL first, and then by station ID.

## REST API

All endpoints are under `/api/v1`. The API returns JSON by default and XML with `Accept: application/xml`.
Other formats return `406`.

- `GET /stations`: filters `river`, `isActive`, `warningLevel`
- `GET /stations/{id}`
- `POST /stations`: JSON or XML body
- `GET /stations/{id}/measurements/latest`
- `GET /stations/{id}/measurements`: filters `from`, `to`, `limit`, `warningLevel`
- `GET /stations/{id}/statistics`: filters `from`, `to`
- `GET /alerts`: filters `river`, `warningLevel`

Errors come in the requested format with `timestamp`, `status`, `error`, `message` and `path`.
The full documentation is in Swagger UI and [docs/openapi.yaml](docs/openapi.yaml).
[docs/api-requests.md](docs/api-requests.md) has a curl command for every endpoint and error case.

## Web Client

The client is in `server/src/main/resources/static`. It lists the stations with their warning level, shows the latest
measurement, statistics, a chart and the history table of the selected station, and can filter by time range and
warning level. It switches between JSON and XML and updates every 30 seconds.

![Web client](docs/screenshots/webclient-overview.png)

## gRPC API

The service `floodmonitor.v1.FloodMonitorService` has five unary RPCs (`ListStations`, `GetStation`,
`GetLatestMeasurement`, `ListMeasurements`, `ListAlerts`) and the server stream `SubscribeMeasurements`.
Errors return `INVALID_ARGUMENT`, `NOT_FOUND` or `INTERNAL` with a readable message.
[docs/grpc-api.md](docs/grpc-api.md) describes all RPCs and messages.
[docs/grpc-requests.md](docs/grpc-requests.md) has a grpcurl command for every RPC and error case.

## Python Client

You need Python 3.9 or newer. Create a virtual environment, install the dependencies and generate the stubs from the
`.proto`. Run `generate.sh` again after every change to the `.proto`.

```bash
cd client
python -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
./generate.sh
```

```bash
python client.py stations --river Donau
python client.py latest ST-001
python client.py measurements ST-001 --limit 5 --warning-level warning
python client.py subscribe ST-001
```

Options before the command:

- `--address`: host and port of the server, default `localhost:9090`
- `--timeout`: deadline of a request in seconds, default 5

`python client.py --help` shows all commands.
[docs/client-transcript.md](docs/client-transcript.md) shows a full session.

## Documentation

- [Architecture and data model](docs/architecture.md)
- [Simulation](docs/simulation.md)
- [Fragestellungen](docs/fragestellungen.md)
- [Questions (gRPC)](docs/grpc-questions.md)
- [Cheatsheet and reflection](docs/cheatsheet.md)
- [Cheatsheet and reflection (gRPC)](docs/grpc-cheatsheet.md)
- [API requests](docs/api-requests.md)
- [OpenAPI specification](docs/openapi.yaml)
- [gRPC requests](docs/grpc-requests.md)
- [Client transcript](docs/client-transcript.md)
- [gRPC API reference](docs/grpc-api.md)
- [Contract evolution](docs/contract-evolution.md)
- [REST and gRPC comparison](docs/rest-vs-grpc.md)
