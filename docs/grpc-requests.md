# gRPC Requests

Start the application before you run the commands (`./gradlew :server:bootRun`).
All commands use [grpcurl](https://github.com/fullstorydev/grpcurl) and the gRPC server on `localhost:9090`.
`-plaintext` is necessary, because the server doesn't use TLS.
grpcurl gets the service definition from the server through reflection, so no `.proto` file is necessary.

Requests are written as JSON with `-d`, and grpcurl shows the responses as JSON. This JSON is only how grpcurl shows
the messages. The server and grpcurl exchange binary protobuf.

[grpc-api.md](grpc-api.md) describes all RPCs, messages and fields. It is generated from the `.proto` comments
with [protoc-gen-doc](https://github.com/pseudomuto/protoc-gen-doc). To generate it again, run this in the root
of the repository:

```bash
docker run --rm --user $(id -u):$(id -g) \
  -v $(pwd)/docs:/out -v $(pwd)/contract/src/main/proto:/protos \
  pseudomuto/protoc-gen-doc --doc_opt=markdown,grpc-api.md
```

## Inspection

### Services

```bash
grpcurl -plaintext localhost:9090 list
```

### RPCs of the service

```bash
grpcurl -plaintext localhost:9090 describe floodmonitor.v1.FloodMonitorService
```

### One message

```bash
grpcurl -plaintext localhost:9090 describe floodmonitor.v1.Measurement
```

`describe` shows the structure, but not the comments. The comments are in [grpc-api.md](grpc-api.md).

## Stations

### All stations

```bash
grpcurl -plaintext localhost:9090 floodmonitor.v1.FloodMonitorService/ListStations
```

### Filters

```bash
grpcurl -plaintext -d '{"river": "Donau"}' localhost:9090 floodmonitor.v1.FloodMonitorService/ListStations
```

```bash
grpcurl -plaintext -d '{"is_active": true}' localhost:9090 floodmonitor.v1.FloodMonitorService/ListStations
```

```bash
grpcurl -plaintext -d '{"warning_level": "WARNING_LEVEL_NORMAL"}' localhost:9090 floodmonitor.v1.FloodMonitorService/ListStations
```

grpcurl doesn't show fields with their default value. With `-emit-defaults` it shows them, for example
`"total_count": 0` when no station is inactive:

```bash
grpcurl -plaintext -emit-defaults -d '{"is_active": false}' localhost:9090 floodmonitor.v1.FloodMonitorService/ListStations
```

### One station

```bash
grpcurl -plaintext -d '{"station_id": "ST-001"}' localhost:9090 floodmonitor.v1.FloodMonitorService/GetStation
```

## Measurements

### Latest measurement

```bash
grpcurl -plaintext -d '{"station_id": "ST-001"}' localhost:9090 floodmonitor.v1.FloodMonitorService/GetLatestMeasurement
```

### History

```bash
grpcurl -plaintext -d '{"station_id": "ST-001", "limit": 5}' localhost:9090 floodmonitor.v1.FloodMonitorService/ListMeasurements
```

Last hour:

```bash
grpcurl -plaintext -d "{\"station_id\": \"ST-001\", \"start_time\": \"$(date -u -d '-1 hour' +%FT%TZ)\", \"end_time\": \"$(date -u +%FT%TZ)\"}" \
  localhost:9090 floodmonitor.v1.FloodMonitorService/ListMeasurements
```

Only measurements with warning level `WARNING`:

```bash
grpcurl -plaintext -d '{"station_id": "ST-001", "warning_level": "WARNING_LEVEL_WARNING", "limit": 5}' localhost:9090 floodmonitor.v1.FloodMonitorService/ListMeasurements
```

## Alerts

```bash
grpcurl -plaintext localhost:9090 floodmonitor.v1.FloodMonitorService/ListAlerts
```

```bash
grpcurl -plaintext -d '{"warning_level": "WARNING_LEVEL_CRITICAL"}' localhost:9090 floodmonitor.v1.FloodMonitorService/ListAlerts
```

```bash
grpcurl -plaintext -d '{"river": "Donau"}' localhost:9090 floodmonitor.v1.FloodMonitorService/ListAlerts
```

## Subscription

The stream stays open and shows every new measurement of the station. Stop it with Ctrl+C.
With the default interval a new measurement comes every minute. For a faster stream, start the server with
`./gradlew :server:bootRun --args='--simulation.interval=2000'`.

```bash
grpcurl -plaintext -d '{"station_id": "ST-001"}' localhost:9090 floodmonitor.v1.FloodMonitorService/SubscribeMeasurements
```

Only measurements with warning level `CRITICAL`:

```bash
grpcurl -plaintext -d '{"station_id": "ST-001", "warning_level": "WARNING_LEVEL_CRITICAL"}' localhost:9090 floodmonitor.v1.FloodMonitorService/SubscribeMeasurements
```

## Errors

grpcurl shows an error as `ERROR:` with the status code and the message.

### Unknown station (`NOT_FOUND`)

```bash
grpcurl -plaintext -d '{"station_id": "ST-999"}' localhost:9090 floodmonitor.v1.FloodMonitorService/GetStation
```

```bash
grpcurl -plaintext -d '{"station_id": "ST-999"}' localhost:9090 floodmonitor.v1.FloodMonitorService/SubscribeMeasurements
```

### Missing station ID (`INVALID_ARGUMENT`)

```bash
grpcurl -plaintext -d '{}' localhost:9090 floodmonitor.v1.FloodMonitorService/GetLatestMeasurement
```

### Invalid warning level (`INVALID_ARGUMENT`)

```bash
grpcurl -plaintext -d '{"warning_level": "WARNING_LEVEL_UNSPECIFIED"}' localhost:9090 floodmonitor.v1.FloodMonitorService/ListStations
```

A number that the server doesn't know:

```bash
grpcurl -plaintext -d '{"warning_level": 99}' localhost:9090 floodmonitor.v1.FloodMonitorService/ListAlerts
```

### `start_time` after `end_time` (`INVALID_ARGUMENT`)

```bash
grpcurl -plaintext -d '{"station_id": "ST-001", "start_time": "2026-10-10T00:00:00Z", "end_time": "2026-10-09T00:00:00Z"}' localhost:9090 floodmonitor.v1.FloodMonitorService/ListMeasurements
```

### Limit outside the allowed range (`INVALID_ARGUMENT`)

```bash
grpcurl -plaintext -d '{"station_id": "ST-001", "limit": 0}' localhost:9090 floodmonitor.v1.FloodMonitorService/ListMeasurements
```

```bash
grpcurl -plaintext -d '{"station_id": "ST-001", "limit": 20161}' localhost:9090 floodmonitor.v1.FloodMonitorService/ListMeasurements
```

### Deadline (`DEADLINE_EXCEEDED`)

`-max-time` sets a deadline in seconds. A subscription never ends by itself, so it always reaches the deadline:

```bash
grpcurl -plaintext -max-time 3 -d '{"station_id": "ST-001"}' localhost:9090 floodmonitor.v1.FloodMonitorService/SubscribeMeasurements
```
