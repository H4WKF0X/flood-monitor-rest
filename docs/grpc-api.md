# Protocol Documentation
<a name="top"></a>

## Table of Contents

- [flood_monitor.proto](#flood_monitor-proto)
    - [Alert](#floodmonitor-v1-Alert)
    - [GetLatestMeasurementRequest](#floodmonitor-v1-GetLatestMeasurementRequest)
    - [GetStationRequest](#floodmonitor-v1-GetStationRequest)
    - [ListAlertsRequest](#floodmonitor-v1-ListAlertsRequest)
    - [ListAlertsResponse](#floodmonitor-v1-ListAlertsResponse)
    - [ListMeasurementsRequest](#floodmonitor-v1-ListMeasurementsRequest)
    - [ListMeasurementsResponse](#floodmonitor-v1-ListMeasurementsResponse)
    - [ListStationsRequest](#floodmonitor-v1-ListStationsRequest)
    - [ListStationsResponse](#floodmonitor-v1-ListStationsResponse)
    - [Location](#floodmonitor-v1-Location)
    - [Measurement](#floodmonitor-v1-Measurement)
    - [Station](#floodmonitor-v1-Station)
    - [SubscribeMeasurementsRequest](#floodmonitor-v1-SubscribeMeasurementsRequest)
  
    - [StationStatus](#floodmonitor-v1-StationStatus)
    - [WarningLevel](#floodmonitor-v1-WarningLevel)
  
    - [FloodMonitorService](#floodmonitor-v1-FloodMonitorService)
  
- [Scalar Value Types](#scalar-value-types)



<a name="flood_monitor-proto"></a>
<p align="right"><a href="#top">Top</a></p>

## flood_monitor.proto



<a name="floodmonitor-v1-Alert"></a>

### Alert
A current warning for a station whose latest measurement is at
`WARNING_LEVEL_WARNING` or `WARNING_LEVEL_CRITICAL` and is not outdated.


| Field | Type | Label | Description |
| ----- | ---- | ----- | ----------- |
| station_id | [string](#string) |  | ID of the station, like `ST-001`. |
| name | [string](#string) |  | Name of the station, like `Station Vienna`. |
| river | [string](#string) |  | River of the station, like `Donau`. |
| location | [Location](#floodmonitor-v1-Location) |  | Geographic position of the station. |
| timestamp | [google.protobuf.Timestamp](#google-protobuf-Timestamp) |  | Timestamp of the latest measurement that produced this alert. |
| normal_water_level | [double](#double) |  | Normal water level of the station in cm. |
| warning_water_level | [double](#double) |  | Warning water level threshold of the station in cm. Water levels at or above this threshold produce a `WARNING_LEVEL_WARNING` warning level. |
| critical_water_level | [double](#double) |  | Critical water level threshold of the station in cm. Water levels at or above this threshold produce a `WARNING_LEVEL_CRITICAL` warning level. |
| water_level | [double](#double) |  | Water level of the latest measurement that produced this alert, in cm. |
| warning_level | [WarningLevel](#floodmonitor-v1-WarningLevel) |  | Current warning level of the station. |






<a name="floodmonitor-v1-GetLatestMeasurementRequest"></a>

### GetLatestMeasurementRequest
Request for GetLatestMeasurement.


| Field | Type | Label | Description |
| ----- | ---- | ----- | ----------- |
| station_id | [string](#string) |  | Required. ID of the station, like `ST-001`. |






<a name="floodmonitor-v1-GetStationRequest"></a>

### GetStationRequest
Request for GetStation.


| Field | Type | Label | Description |
| ----- | ---- | ----- | ----------- |
| station_id | [string](#string) |  | Required. ID of the station, like `ST-001`. |






<a name="floodmonitor-v1-ListAlertsRequest"></a>

### ListAlertsRequest
Request for ListAlerts.


| Field | Type | Label | Description |
| ----- | ---- | ----- | ----------- |
| river | [string](#string) |  | Optional. Only alerts from stations on this river. Case-insensitive. Empty means no filter. |
| warning_level | [WarningLevel](#floodmonitor-v1-WarningLevel) | optional | Optional. Only alerts with this warning level. Not set means no filter. |






<a name="floodmonitor-v1-ListAlertsResponse"></a>

### ListAlertsResponse
Response for ListAlerts.


| Field | Type | Label | Description |
| ----- | ---- | ----- | ----------- |
| alerts | [Alert](#floodmonitor-v1-Alert) | repeated | The matching alerts. |
| total_count | [int32](#int32) |  | Number of matches. |






<a name="floodmonitor-v1-ListMeasurementsRequest"></a>

### ListMeasurementsRequest
Request for ListMeasurements.


| Field | Type | Label | Description |
| ----- | ---- | ----- | ----------- |
| station_id | [string](#string) |  | Required. ID of the station, like `ST-001`. |
| start_time | [google.protobuf.Timestamp](#google-protobuf-Timestamp) |  | Optional. Only measurements at or after this timestamp. Not set means no filter. |
| end_time | [google.protobuf.Timestamp](#google-protobuf-Timestamp) |  | Optional. Only measurements at or before this timestamp. Not set means no filter. |
| limit | [int32](#int32) | optional | Optional. Maximum number of measurements, from 1 to 20160. Defaults to 20160. |
| warning_level | [WarningLevel](#floodmonitor-v1-WarningLevel) | optional | Optional. Only measurements with this warning level. Not set means no filter. |






<a name="floodmonitor-v1-ListMeasurementsResponse"></a>

### ListMeasurementsResponse
Response for ListMeasurements.


| Field | Type | Label | Description |
| ----- | ---- | ----- | ----------- |
| measurements | [Measurement](#floodmonitor-v1-Measurement) | repeated | The matching measurements. |
| total_count | [int32](#int32) |  | Number of matches before `limit` is applied. |






<a name="floodmonitor-v1-ListStationsRequest"></a>

### ListStationsRequest
Request for ListStations.


| Field | Type | Label | Description |
| ----- | ---- | ----- | ----------- |
| river | [string](#string) |  | Optional. Only stations on this river. Case-insensitive. Empty means no filter. |
| is_active | [bool](#bool) | optional | Optional. Only stations with this `is_active` value. Not set means no filter. |
| warning_level | [WarningLevel](#floodmonitor-v1-WarningLevel) | optional | Optional. Only stations with this current warning level. Not set means no filter. |






<a name="floodmonitor-v1-ListStationsResponse"></a>

### ListStationsResponse
Response for ListStations.


| Field | Type | Label | Description |
| ----- | ---- | ----- | ----------- |
| stations | [Station](#floodmonitor-v1-Station) | repeated | The matching stations. |
| total_count | [int32](#int32) |  | Number of matches. |






<a name="floodmonitor-v1-Location"></a>

### Location
Geographic position of a station.


| Field | Type | Label | Description |
| ----- | ---- | ----- | ----------- |
| latitude | [double](#double) |  | Latitude in decimal degrees, from -90 to 90. |
| longitude | [double](#double) |  | Longitude in decimal degrees, from -180 to 180. |






<a name="floodmonitor-v1-Measurement"></a>

### Measurement
A reading of a station at a point in time.


| Field | Type | Label | Description |
| ----- | ---- | ----- | ----------- |
| station_id | [string](#string) |  | ID of the station, like `ST-001`. |
| timestamp | [google.protobuf.Timestamp](#google-protobuf-Timestamp) |  | Timestamp of this measurement. |
| water_level | [double](#double) |  | Water level in cm. |
| flow_rate | [double](#double) |  | Discharge in m³/s. |
| rainfall | [double](#double) |  | Rainfall in mm/h. |
| temperature | [double](#double) |  | Temperature in °C. |
| battery_level | [double](#double) |  | Battery level of the station in %, from 0 to 100. |
| station_status | [StationStatus](#floodmonitor-v1-StationStatus) |  | Technical state of the station. |
| warning_level | [WarningLevel](#floodmonitor-v1-WarningLevel) |  | Warning level of this measurement, calculated from its water level. |
| station_name | [string](#string) |  | Name of the station, like `Station Vienna`. |






<a name="floodmonitor-v1-Station"></a>

### Station
A monitoring station on a river that records water levels and environmental data.


| Field | Type | Label | Description |
| ----- | ---- | ----- | ----------- |
| id | [string](#string) |  | ID of the station, like `ST-001`. |
| name | [string](#string) |  | Name of the station, like `Station Vienna`. |
| river | [string](#string) |  | River of the station, like `Donau`. |
| location | [Location](#floodmonitor-v1-Location) |  | Geographic position of the station. |
| normal_water_level | [double](#double) |  | Normal water level of the station in cm. |
| warning_water_level | [double](#double) |  | Warning water level threshold of the station in cm. Water levels at or above this threshold produce a `WARNING_LEVEL_WARNING` warning level. |
| critical_water_level | [double](#double) |  | Critical water level threshold of the station in cm. Water levels at or above this threshold produce a `WARNING_LEVEL_CRITICAL` warning level. |
| is_active | [bool](#bool) |  | Whether the station is active. |
| current_warning_level | [WarningLevel](#floodmonitor-v1-WarningLevel) |  | Current warning level of the station. |






<a name="floodmonitor-v1-SubscribeMeasurementsRequest"></a>

### SubscribeMeasurementsRequest
Request for SubscribeMeasurements.


| Field | Type | Label | Description |
| ----- | ---- | ----- | ----------- |
| station_id | [string](#string) |  | Required. ID of the station, like `ST-001`. |
| warning_level | [WarningLevel](#floodmonitor-v1-WarningLevel) | optional | Optional. Only measurements with this warning level. Not set means no filter. |





 


<a name="floodmonitor-v1-StationStatus"></a>

### StationStatus
Technical state of a station.

| Name | Number | Description |
| ---- | ------ | ----------- |
| STATION_STATUS_UNSPECIFIED | 0 | No value was set. Never sent by the server. Invalid in requests. |
| STATION_STATUS_ONLINE | 1 | Working normally. Creates measurements. |
| STATION_STATUS_MAINTENANCE | 2 | Battery is charging after running low. Creates measurements. |
| STATION_STATUS_OFFLINE | 3 | Failed. Creates no measurements. |



<a name="floodmonitor-v1-WarningLevel"></a>

### WarningLevel
Flood warning level, calculated by the server from the water level and the station&#39;s thresholds.

| Name | Number | Description |
| ---- | ------ | ----------- |
| WARNING_LEVEL_UNSPECIFIED | 0 | No value was set. Never sent by the server. Invalid in requests. |
| WARNING_LEVEL_NORMAL | 1 | Water level below the warning threshold. |
| WARNING_LEVEL_WARNING | 2 | Water level at or above the warning threshold, but below the critical threshold. |
| WARNING_LEVEL_CRITICAL | 3 | Water level at or above the critical threshold. |
| WARNING_LEVEL_UNKNOWN | 4 | No recent, valid measurement. The station is inactive, has no measurement yet, or its latest one is outdated. |


 

 


<a name="floodmonitor-v1-FloodMonitorService"></a>

### FloodMonitorService
Provides stations, measurements and alerts of the flood monitor. Also streams new measurements.

| Method Name | Request Type | Response Type | Description |
| ----------- | ------------ | ------------- | ------------|
| ListMeasurements | [ListMeasurementsRequest](#floodmonitor-v1-ListMeasurementsRequest) | [ListMeasurementsResponse](#floodmonitor-v1-ListMeasurementsResponse) | Lists the measurements of a station, optionally filtered by `start_time`, `end_time` and `warning_level`. Results are ordered by timestamp, newest first. `limit` keeps the first N results. Filters are applied before `limit`. |
| GetLatestMeasurement | [GetLatestMeasurementRequest](#floodmonitor-v1-GetLatestMeasurementRequest) | [Measurement](#floodmonitor-v1-Measurement) | Gets the latest measurement of a station. |
| ListStations | [ListStationsRequest](#floodmonitor-v1-ListStationsRequest) | [ListStationsResponse](#floodmonitor-v1-ListStationsResponse) | Lists stations, optionally filtered by `river`, `is_active` and `warning_level`. |
| GetStation | [GetStationRequest](#floodmonitor-v1-GetStationRequest) | [Station](#floodmonitor-v1-Station) | Gets a station. |
| ListAlerts | [ListAlertsRequest](#floodmonitor-v1-ListAlertsRequest) | [ListAlertsResponse](#floodmonitor-v1-ListAlertsResponse) | Lists alerts, optionally filtered by `river` and `warning_level`. |
| SubscribeMeasurements | [SubscribeMeasurementsRequest](#floodmonitor-v1-SubscribeMeasurementsRequest) | [Measurement](#floodmonitor-v1-Measurement) stream | Streams new measurements of a station as they are created, optionally filtered by `warning_level`. Only measurements created after the subscription starts are sent. The stream stays open without messages while the station is inactive or offline. |

 



## Scalar Value Types

| .proto Type | Notes | C++ | Java | Python | Go | C# | PHP | Ruby |
| ----------- | ----- | --- | ---- | ------ | -- | -- | --- | ---- |
| <a name="double" /> double |  | double | double | float | float64 | double | float | Float |
| <a name="float" /> float |  | float | float | float | float32 | float | float | Float |
| <a name="int32" /> int32 | Uses variable-length encoding. Inefficient for encoding negative numbers – if your field is likely to have negative values, use sint32 instead. | int32 | int | int | int32 | int | integer | Bignum or Fixnum (as required) |
| <a name="int64" /> int64 | Uses variable-length encoding. Inefficient for encoding negative numbers – if your field is likely to have negative values, use sint64 instead. | int64 | long | int/long | int64 | long | integer/string | Bignum |
| <a name="uint32" /> uint32 | Uses variable-length encoding. | uint32 | int | int/long | uint32 | uint | integer | Bignum or Fixnum (as required) |
| <a name="uint64" /> uint64 | Uses variable-length encoding. | uint64 | long | int/long | uint64 | ulong | integer/string | Bignum or Fixnum (as required) |
| <a name="sint32" /> sint32 | Uses variable-length encoding. Signed int value. These more efficiently encode negative numbers than regular int32s. | int32 | int | int | int32 | int | integer | Bignum or Fixnum (as required) |
| <a name="sint64" /> sint64 | Uses variable-length encoding. Signed int value. These more efficiently encode negative numbers than regular int64s. | int64 | long | int/long | int64 | long | integer/string | Bignum |
| <a name="fixed32" /> fixed32 | Always four bytes. More efficient than uint32 if values are often greater than 2^28. | uint32 | int | int | uint32 | uint | integer | Bignum or Fixnum (as required) |
| <a name="fixed64" /> fixed64 | Always eight bytes. More efficient than uint64 if values are often greater than 2^56. | uint64 | long | int/long | uint64 | ulong | integer/string | Bignum |
| <a name="sfixed32" /> sfixed32 | Always four bytes. | int32 | int | int | int32 | int | integer | Bignum or Fixnum (as required) |
| <a name="sfixed64" /> sfixed64 | Always eight bytes. | int64 | long | int/long | int64 | long | integer/string | Bignum |
| <a name="bool" /> bool |  | bool | boolean | boolean | bool | bool | boolean | TrueClass/FalseClass |
| <a name="string" /> string | A string must always contain UTF-8 encoded or 7-bit ASCII text. | string | String | str/unicode | string | string | string | String (UTF-8) |
| <a name="bytes" /> bytes | May contain any arbitrary sequence of bytes. | string | ByteString | str | []byte | ByteString | string | String (ASCII-8BIT) |

