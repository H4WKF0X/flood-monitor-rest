# Contract Evolution

The contract `floodmonitor.v1` got one additive change. Clients generated from the old `.proto` still work
against the new server.

## The Change

`Measurement` has a new field:

```proto
// Name of the station, like `Station Vienna`.
string station_name = 10;
```

Lists and streams of measurements now show the name of the station, without an extra `GetStation` call.
The number 10 was not used before.

## Two Clients

- `client/client.py` uses the stubs of the current contract and shows the name.
- `client/v1/client.py` is the client from before the change. It uses the old stubs in `client/v1/generated`.

The generated files are not in the repository. To create the old stubs again, use the `.proto` from commit `49f04f0`,
the last commit before the change. Run the commands in the virtual environment of the client:

```bash
mkdir -p client/v1/generated
git show 49f04f0:contract/src/main/proto/flood_monitor.proto > client/v1/generated/flood_monitor.proto
python -m grpc_tools.protoc -I client/v1/generated \
  --python_out=client/v1/generated --grpc_python_out=client/v1/generated --pyi_out=client/v1/generated \
  flood_monitor.proto
```

## Transcript

Both clients against the new server:

```text
$ python client/v1/client.py latest ST-001
ST-001  2026-11-30 15:11:15 UTC  level=151.1 cm  discharge=1524.6 m³/s  rain=0.0 mm/h  battery=40%  status=ONLINE  warning=NORMAL

$ python client/client.py latest ST-001
ST-001 (Station Vienna)  2026-11-30 15:11:15 UTC  level=151.1 cm  discharge=1524.6 m³/s  rain=0.0 mm/h  battery=40%  status=ONLINE  warning=NORMAL
```

The old client ignores the new field. The new client shows it.

## Compatible and Breaking Changes

Compatible:

- **New field with a new number:** old clients skip it. New clients get the default value (`""`, `0`) from an old server.
- **New RPC:** old clients don't call it.
- **New enum value:** old clients get an unknown value (`UNRECOGNIZED` in Java) and must handle it.

Breaking:

- **Changed field number:** old clients read the value into the wrong field or skip it.
- **Changed field type:** old clients can't read the value or read a wrong one.
- **Reused field number:** old clients read the new field as the removed one.
- **Renamed package, service or RPC:** the method path changes, and old clients get `UNIMPLEMENTED`.
- **Renamed field:** the binary format stays the same, but JSON and the generated code change.

To remove a field, reserve its number and name, so they can't be used again:

```proto
message Measurement {
  reserved 10;
  reserved "station_name";
}
```
