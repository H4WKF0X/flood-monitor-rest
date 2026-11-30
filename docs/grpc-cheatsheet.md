# Cheatsheet (gRPC)

This file explains how the gRPC part of the project was built, so the work can be reproduced. It also lists the
problems that came up along the way and how they were solved. The REST part is in [cheatsheet.md](cheatsheet.md).

## The Task

The task extends the GK71 Flood Monitor with a gRPC interface. The simulation, the repositories and the warning
levels stay the same. A `.proto` file defines the service. A Python client uses it for stations, measurements and
alerts. It can also subscribe to a stream of new measurements. The REST API and the web client stay available.

## Reproducing the Work

The work starts from the GK71 submission (tag `gk71-submission`) and continues on the branch `grpc` in the same
repository. The course repository
[DEZSYS_GK_HELLOWORLD_GRPC](https://github.com/ThomasMicheler/DEZSYS_GK_HELLOWORLD_GRPC) shows a minimal gRPC server
and client. It was only used as a reference.

All work steps are in the [GitHub issues](https://github.com/H4WKF0X/flood-monitor-rest/issues) #20 to #39. Each
issue has a goal, a "Done when" checklist and hints. Follow them in order. Most commits reference their issue, so the
history shows the code for each step.

The issues are grouped into [milestones](https://github.com/H4WKF0X/flood-monitor-rest/milestones) that match the
grading levels:

- **6 · gRPC core (überwiegend erfüllt):** multi-module build, code generation, the `.proto`, the server, mapping,
  the unary RPCs, the subscription, the Python client and the first tests (#20–#29)
- **7 · gRPC complete (zur Gänze erfüllt):** filters and presence, central error handling and deadlines, robust
  subscriptions, full test coverage and a backward-compatible contract change (#30–#34)
- **8 · gRPC submission deliverables:** API documentation, project documentation, the REST comparison, the questions
  and this cheatsheet (#35–#39)

Not part of the submission: client and bidirectional streaming, a browser client for gRPC and the optional "one
measurement in three representations". There is no `demo` profile. A shorter interval at startup does the same job
(see the README).

## gRPC and Protobuf Concepts Used

- **`.proto` with `syntax = "proto3"`:** the contract. Messages, enums and the service are defined in it.
- **`package floodmonitor.v1`:** the version is part of the package, so an incompatible `v2` could exist next to it
- **`java_package`, `java_multiple_files = true`:** the Java package of the generated code, one file per message
- **Field numbers:** identify a field on the wire. They never change and are never reused.
- **`reserved`:** blocks the number and name of a removed field
- **`optional`:** explicit presence for scalar fields, with `hasX()` in Java
- **Prefixed enums with `_UNSPECIFIED = 0`:** the value 0 means "not set" and is never a real value
- **`google.protobuf.Timestamp`:** seconds and nanoseconds, mapped to `Instant`
- **Gradle protobuf plugin:** runs `protoc` and the grpc-java plugin during the build
- **`FloodMonitorServiceImplBase`:** the generated base class. The service overrides one method per RPC.
- **`StreamObserver`:** `onNext` sends a message. `onCompleted` or `onError` ends the call, exactly once.
- **`ServerCallStreamObserver`:** `setOnCancelHandler`, `isReady` and `setOnReadyHandler` for streams
- **`ServerBuilder`, `SmartLifecycle`:** build the server and start and stop it with the Spring context
- **`ProtoReflectionServiceV1`:** lets grpcurl list and describe the service without the `.proto`
- **`ServerInterceptor`, `ForwardingServerCallListener`:** wrap every call. Used to map exceptions to statuses.
- **`Status`, `StatusRuntimeException`:** a gRPC status code with a description
- **`Context.current()`:** whether the current call was cancelled and when its deadline ends
- **`InProcessServerBuilder`, `InProcessChannelBuilder`, `directExecutor()`:** a server and channel in memory for
  tests, without threads
- **Blocking and async stubs:** `newBlockingStub` waits for the answer. `newStub` and `grpc.aio` don't.
- **`withDeadlineAfter`, `timeout=`:** the deadline of a call in Java and Python
- **`Context.CancellableContext`:** cancels a call from a Java test
- **`@SpyBean`:** a real Spring bean with single methods slowed down for the deadline test
- **`grpc_tools.protoc`:** generates the Python stubs (`generate.sh`)
- **grpcurl:** calls RPCs from the command line with JSON

## Problems and Solutions

- **Port 9090 in use during tests:** two test classes start their own Spring context, so two gRPC servers tried to
  use the same port. The controller tests set `grpc.server.port=0`, which picks a free port.
- **Error while handling a start error:** the error message used `server.getPort()`, which throws if the server never
  started. It now uses the configured port.
- **Wrong `WarningLevel`:** a wildcard import of the generated package made `WarningLevel` the proto enum instead of
  the domain enum. The domain classes are imported by name. The proto classes are written with their full package.
- **Wrong `total_count`:** after moving the DTOs out of the services, the total count was the number after the limit.
  `MeasurementsWithTotalCount` returns the number before the limit.
- **Subscribers could get the whole prefill:** the gRPC server already runs while the history is simulated at
  startup. Publishing every stored measurement would have sent about 37 days to every subscriber. `step()` now returns
  the new measurements. Only the regular tick publishes them.
- **Subscription without filter received nothing:** the filter compared the warning level with `null`. "No filter"
  is now checked first.
- **Unknown station stayed subscribed:** a subscription for `ST-999` stayed open forever. The station is now looked
  up first, which returns `NOT_FOUND`.
- **Unbounded buffering:** `onNext` never blocks. It buffers without a limit when the client is slow. Every
  subscription now has a queue of 100 measurements and only sends while `isReady()` is true. A full queue ends the
  subscription with `RESOURCE_EXHAUSTED`.
- **Filtered measurements filled the queue:** the filter ran when sending, so measurements the client didn't want
  could still fill the queue. The filter now runs before the queue.
- **Shutdown took 5 seconds:** `server.shutdown()` waits for open calls, but subscriptions never end. They were cut
  off after 5 seconds with `CANCELLED`. `GrpcServerLifecycle` now ends them with `UNAVAILABLE` first.
- **Misleading client message:** the Python client showed "server not reachable" when the server shut down. It now
  only shows it when the connection failed.
- **AssertJ compared `Integer` with `Double`:** `assertThat(150 + i).isEqualTo(waterLevel)` always failed. The actual
  value belongs in `assertThat`, the expected one in `isEqualTo`.
- **Measurement silently not stored:** the repository keeps measurements in a set sorted by timestamp. A second
  measurement with the same timestamp is dropped. The threshold test gives every case a different timestamp.
- **Default limit not testable:** the default limit (20160) is larger than the stored history (10080). The test
  class sets `api.measurements.defaultLimit=4`.
- **Rounded values in gRPC alerts:** `AlertService` rounded the water level, so gRPC alerts were rounded too. Only
  `RestMapper` rounds now.
- **Old client for the contract change:** the generated stubs are not committed. The old client is in `client/v1`
  with stubs generated from the `.proto` of an older commit ([contract-evolution.md](contract-evolution.md)).
- **`describe` shows no comments:** reflection in grpc-java only sends the structure. `protoc-gen-doc` generates
  [grpc-api.md](grpc-api.md) from the comments instead.
- **grpcurl deadline example failed differently:** `-max-time` also covers the connection and the reflection lookup.
  Very small values failed before the call started. 50 ms only worked sometimes. The example now sets a deadline
  on a subscription, which never ends by itself.
