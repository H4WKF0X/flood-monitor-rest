# REST and gRPC

Both interfaces run in the same process and use the same services and repositories. They return the same data, so the
comparison only shows the differences between the two interfaces.

## Contract and Typing

- **REST:** the controllers are the source. springdoc generates the OpenAPI description from them
  ([openapi.yaml](openapi.yaml)). Clients can use it, but nothing forces them to. The web client builds its URLs by
  hand and reads the JSON fields by name.
- **gRPC:** the `.proto` is the source. The build generates the Java classes. `generate.sh` generates the Python
  stubs. A field or RPC that doesn't exist is a compile error in Java and an error in Python, not a missing value.

Fields in protobuf are identified by their number, not by their name. A new field doesn't break old clients
([contract-evolution.md](contract-evolution.md)). In JSON, a renamed field silently breaks every client that reads it.

## Payload Format and Size

REST sends text. Every object repeats its field names. XML even repeats them twice (start and end tag). gRPC sends
binary protobuf with field numbers instead of names.

Size of the response body in bytes:

| Data | JSON | XML | Protobuf |
|---|---|---|---|
| 1 measurement (`latest`) | 192 | 342 | 72 |
| 5 stations | 1,172 | 1,882 | 421 |
| 1000 measurements | 194,645 | 305,694 | 74,003 |
| 1000 measurements, gzip | 11,555 | 12,257 | 31,657 |

Conditions:

- Measured on 2026-11-30 against the same running server, one request right after the other, two runs with the same
  result.
- REST sizes are from `curl -w '%{size_download}'`. Neither server compresses its responses. The gzip row compresses
  the bodies afterwards with `gzip -9`.
- Protobuf sizes are from `len(response.SerializeToString())` in Python.
- Only the body is counted, not the HTTP headers.
- The 1000 measurements are the newest ones of `ST-001`.

Without compression, protobuf is about 2.6 times smaller than JSON and 4 times smaller than XML. With gzip it is the
other way around. The REST API rounds all measured values to two decimals, so many values repeat and compress well.
gRPC sends exact doubles with 8 bytes each. They hardly compress. The gRPC measurements also contain
`station_name`, which REST doesn't have. Without it, the 1000 measurements are 58,003 bytes.

## Streaming and Polling

The web client polls the REST API every 30 seconds. Every poll sends a full request, even when nothing changed.
A new measurement can be up to 30 seconds old when the client shows it.

`SubscribeMeasurements` keeps one HTTP/2 stream open. The server sends every new measurement right after the simulation
creates it. In exchange, the server has to keep state for every subscriber and clean it up
([architecture.md](architecture.md#subscriptions)). REST could also push with Server-Sent Events or WebSockets, but
that is not part of the GK71 implementation.

## Error Model

- **REST:** an HTTP status code and an `ApiError` body with `timestamp`, `status`, `error`, `message` and `path`, in
  JSON or XML.
- **gRPC:** one of 17 status codes and a text description. The HTTP status of a gRPC response is 200 even for errors.
  The gRPC status is sent separately at the end of the response.

Both APIs map the exceptions of the services in one place (`GlobalExceptionHandler` and
`GlobalGrpcExceptionInterceptor`). 400 becomes `INVALID_ARGUMENT`, 404 `NOT_FOUND` and 500 `INTERNAL`. 406 and 415 have
no counterpart, because gRPC only has one format. `DEADLINE_EXCEEDED` and `CANCELLED` have no counterpart in the REST
API, because it has no deadlines.

## Tooling and Browser Support

- **REST:** curl, any browser and Swagger UI work without extra setup.
- **gRPC:** grpcurl uses the reflection service. Other clients need the `.proto` and generated code.

A browser can't call the gRPC server directly. JavaScript in the browser has no access to HTTP/2 frames and trailers,
and gRPC sends its status in the trailers. A browser needs gRPC-Web and a proxy that translates it, for example Envoy.
That's why the web client still uses the REST API.

## Debugging

REST requests and responses are readable in the browser developer tools, in logs and in curl. Protobuf is binary. To
read it, a tool needs the schema, from reflection or the `.proto`. grpcurl does this and shows the messages as JSON.

## Conclusion

gRPC fits when typed clients in several languages, streaming or many small messages between services matter. REST fits
when browsers, simple tools and readable messages matter. In this project, the size of the messages was not the
deciding difference. After compression, the rounded JSON was even smaller than protobuf. The real advantages of gRPC
here are the generated contract and the subscription.
