# Client Transcript

A session with the Python client. The server was started with `--simulation.interval=2000`, so it creates a
measurement every two seconds. With this interval, the seven-day history holds 302,400 measurements per station.
The commands run in `client/` with the virtual environment active.

```text
$ python client.py stations
ST-001  Station Vienna  river=Donau  active=yes  warning=NORMAL  (normal 150 / warning 175 / critical 200 cm)  pos=48.2100,16.3700
ST-002  Station Linz  river=Donau  active=yes  warning=NORMAL  (normal 150 / warning 175 / critical 200 cm)  pos=48.3100,14.2900
ST-003  Station Salzburg  river=Salzach  active=yes  warning=NORMAL  (normal 150 / warning 195 / critical 270 cm)  pos=47.8000,13.0400
ST-004  Station Graz  river=Mur  active=yes  warning=NORMAL  (normal 150 / warning 185 / critical 255 cm)  pos=47.0700,15.4400
ST-005  Station Innsbruck  river=Inn  active=yes  warning=NORMAL  (normal 150 / warning 190 / critical 265 cm)  pos=47.2700,11.3900
-- 5 station(s)

$ python client.py stations --river donau --active
ST-001  Station Vienna  river=Donau  active=yes  warning=NORMAL  (normal 150 / warning 175 / critical 200 cm)  pos=48.2100,16.3700
ST-002  Station Linz  river=Donau  active=yes  warning=NORMAL  (normal 150 / warning 175 / critical 200 cm)  pos=48.3100,14.2900
-- 2 station(s)

$ python client.py station ST-003
ST-003  Station Salzburg  river=Salzach  active=yes  warning=NORMAL  (normal 150 / warning 195 / critical 270 cm)  pos=47.8000,13.0400

$ python client.py latest ST-001
ST-001 (Station Vienna)  2026-11-30 20:23:19 UTC  level=173.1 cm  discharge=2260.1 m³/s  rain=0.0 mm/h  battery=98%  status=ONLINE  warning=NORMAL

$ python client.py measurements ST-001 --limit 3
ST-001 (Station Vienna)  2026-11-30 20:23:19 UTC  level=173.1 cm  discharge=2260.1 m³/s  rain=0.0 mm/h  battery=98%  status=ONLINE  warning=NORMAL
ST-001 (Station Vienna)  2026-11-30 20:23:17 UTC  level=173.1 cm  discharge=2260.1 m³/s  rain=0.0 mm/h  battery=98%  status=ONLINE  warning=NORMAL
ST-001 (Station Vienna)  2026-11-30 20:23:15 UTC  level=173.1 cm  discharge=2260.1 m³/s  rain=0.0 mm/h  battery=98%  status=ONLINE  warning=NORMAL
-- showing 3 of 302400 match(es)

$ python client.py measurements ST-002 --limit 3 --warning-level critical
-- showing 0 of 0 match(es)

$ python client.py alerts
-- 0 alert(s)

$ python client.py subscribe ST-001 --deadline 7
Subscribing to ST-001 on localhost:9090 (Ctrl+C to stop)
ST-001 (Station Vienna)  2026-11-30 20:23:23 UTC  level=173.1 cm  discharge=2260.1 m³/s  rain=0.0 mm/h  battery=98%  status=ONLINE  warning=NORMAL
ST-001 (Station Vienna)  2026-11-30 20:23:25 UTC  level=173.1 cm  discharge=2260.1 m³/s  rain=0.0 mm/h  battery=98%  status=ONLINE  warning=NORMAL
ST-001 (Station Vienna)  2026-11-30 20:23:27 UTC  level=173.1 cm  discharge=2260.1 m³/s  rain=0.0 mm/h  battery=98%  status=ONLINE  warning=NORMAL
Deadline reached, subscription ended.

$ python client.py station ST-999
gRPC error: NOT_FOUND: No station with id: ST-999

$ python client.py measurements ST-001 --limit 0
gRPC error: INVALID_ARGUMENT: Parameter 'limit' must be between 1 and 20160

$ python client.py --address localhost:9999 stations
gRPC error: UNAVAILABLE: server not reachable at localhost:9999
```
