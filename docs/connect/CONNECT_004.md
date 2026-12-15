# DALVETER CONNECT 004 — cycles 016–020

Base: DALVETER_UNIFIED_013, plus CONNECT_003. No changes to GitHub/Codex. Incremental patch applies to CONNECT_003; cumulative patch applies to the clean UNIFIED_013. Review conflicts before applying to another revision. No added third-party dependencies, subscriptions or server deployments.

## Implemented
- ConnectSessions: explicit source lifecycle, non-reusable handles, profile binding, rejects callbacks arriving after stop/restart. Uses existing freshness and replay protection.
- Bluetooth: read already bonded device names only, after user action and BLUETOOTH_CONNECT consent on Android 12+. System settings shortcut; no discovery, GATT or pairing in-app. Legacy BLUETOOTH permission limited to API 30. A bonded device is not evidence of telemetry compatibility.
- Traccar: manual GET /api/positions on a user-entered HTTPS origin with bearer authorization. No default endpoint, cleartext, redirects, write commands, or token persistence. 1 MiB maximum response, 8 s connect/read timeouts, additional body read budget. Only the chosen numeric deviceId is decoded. Server may return other accessible devices; their rows are not used. Use a restricted account with access only to intended trackers. API origin at root only; self-signed certs not accepted by default. UI labels GPS freshness (30 seconds), not radio connection. No automatic polling, no live map integration or persistent live tracks yet. Network failure stops session. Closing the panel clears UI state, stops sessions, and cancels its coroutine; a blocking network call may finish later, but results are not accepted into a disposed session.
- Garmin: custom version 1 companion message validator, not a Garmin wire protocol. Message fields: version (integer 1), device (explicit local binding), epochSeconds (integer UTC), latitude and longitude (decimal degrees), optional batteryPercent. Always DEMO; cannot enter a LIVE session. No watch binary, SDK integration, proprietary ANT+ decoder, or physical link. Need physical-device support research and SDK build before implementation.

## References (official)
- https://developer.garmin.com/connect-iq/core-topics/mobile-sdk-for-android/ — companion messages are routed via Garmin Connect Mobile. Does not provide a public Alpha collar position API by itself.
- https://www.traccar.org/traccar-api/ — bearer authentication.
- https://www.traccar.org/api-reference — latest positions endpoint and schema.
- https://developer.android.com/develop/connectivity/bluetooth/bt-permissions — runtime permission for paired devices.

## Validation and known limitations
44 Kotlin/JVM checks, including 10 new checks for sessions, Traccar mapping/limits/endpoint validation and Connect IQ demo isolation. Actual TLS network requests, Android JSON adapter and Compose UI have not been tested or compiled; real hardware and configured Traccar server unavailable. No claim of live Garmin compatibility. GPS data is not a safety guarantee. User-selected server and existing hardware or cellular service may entail separate costs.

## Next: cycles 021–025
Lifecycle-aware refresh, safe retry/backoff, notification and geofence wiring, local export/recovery, live marker integration, Android build and device validation checklist. Do not mark hardware integration complete until confirmed on device.
