# CONNECT 012 — cycles 056–060

## Scope
- 056: `GpsProtocolDecoder` interface and explicit protocol selection; `ProtocolSample` is deliberately separate from live `DogFix`.
- 057: NMEA 0183 RMC subset: GP/GN/GL/GA/GB/BD/GQ, A status, XOR checksum, WGS84 degrees/minutes, UTC timestamp, optional real-fix mode only. No GGA/ZDA pairing, no fabricated date, no leap-second normalization. Dates 1980–2079 (fixed pivot). Max 256 printable ASCII bytes per line.
- 058: diagnostic text file reader, bounded at 1 MiB, supports LF and CRLF, cancellation and resynchronization after malformed/oversize lines. Android document picker. USB and Bluetooth serial streaming not implemented; no new permissions. GPS receiver coordinates do not identify a dog.
- 059: restricted DALVETER JSON v1 format, one flat object per ASCII line (max 1024 bytes), no escaped strings, nested fields, duplicate/unknown fields or coercion. `version` must be integer 1; `device` is 1–80 ASCII letters/digits/underscore/hyphen; `latitude` and `longitude` finite numeric WGS84; `fixTime` UTC ISO-8601 with Z and optional fractional seconds; optional integer `batteryPercent` 0–100. Not a standard vendor protocol and not authenticated.
- 060: file diagnostics count accepted/rejected/ignored and timestamps within 30 seconds; **never** report a live connection, register a session, write GPS history, trigger alerts or place these points on map. Existing Traccar and Garmin implementations unchanged. No new dependencies.

Example JSON line (synthetic):
```
{"version":1,"device":"gps-1","latitude":-12.5,"longitude":179.5,"fixTime":"2026-12-12T12:35:19Z","batteryPercent":100}
```

References: https://help.fieldsystems.trimble.com/sps/nmea0183-messages-rmc.htm ; https://help.fieldsystems.trimble.com/sps/nmea0183-messages-common-message-elements.htm ; https://developer.android.com/develop/connectivity/usb/host

### Acceptance and limitations
Run `bash scripts/local/check-connect.sh`. 116 JVM checks pass (12 new). Android UI compilation, USB/BT serial adapter, device identity binding, transport authentication, external GPS devices and Garmin hardware not tested. No production compatibility claim. Other NMEA sentences are ignored, not validated. File diagnostics store the last decoded sample in memory only, and display counts, not coordinates. Logs are not uploaded or persisted by this module. A valid checksum/timestamp does not prove authenticity.

### Next work
Explicit transport permission and disconnect semantics, reconnect backoff, verified-device binding, cancel stale callbacks, real device fixtures and Android compilation. Never upgrade diagnostic data to LIVE without a verified source and explicit mapping.
