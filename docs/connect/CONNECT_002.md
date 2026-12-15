# DALVETER CONNECT 002 — cycles 07–11 (partial)
Base: DALVETER_UNIFIED_013 + CONNECT_001. This is a separate integration package, not an APK or a replacement for Codex's branch.

## Changes
- Retain up to 8 original GPX files and 100,000 points per dog. Existing history.gpx is recognized as the first session. Exact duplicates are ignored; each file may be selected, exported byte-for-byte, or explicitly deleted without deleting the profile. Import order is not chronological order. Profile edit is available at the storage API only.
- Read-only Android USB Host/Bluetooth LE capability check, with attached USB VID/PID display. No device pairing, scanning, USB interface claim or new permissions. Import via Android's system file picker remains available when the navigator/storage is exposed there.
- Transport-independent in-memory telemetry ingress with session tokens, dog-to-source binding, duplicate/out-of-order/future/stale packet rejection, bounded history (default 1000 fixes per dog), and connection-state-aware snapshots. Tokens are local session identifiers, NOT external authentication. No real transport registered, no network listener, no Garmin or third-party wire protocol implementation.
- Circular zone transition engine uses two distinct fresh live samples, positional accuracy and hysteresis. Unknown accuracy, demo/import, stale/disconnected fixes are not crossings. Initial baseline and reconnection are silent. No Android notification service or zone configuration UI yet. This is advisory logic, not a safety guarantee.
- No new dependencies, permissions, external charges or changes to the main map renderer.

## Garmin research and next transport test
Official Garmin documentation: https://support.garmin.com/en-US/?faq=fbmyt9vB7R06oPMiQU63xA — Broadcast Mode supports compatible Garmin displays; not evidence of an open Android API.
Alpha 300 instructions: https://www8.garmin.com/manuals/webhelp/GUID-B322F27B-2AC8-4348-B41A-57D0E7142B69/EN-US/GUID-DB0AB9EB-4152-45E4-88F9-8FFE573D7FB7.html
Existing research prototype: https://github.com/mikkosh/DogTracker — Astro to Fenix over ANT, then forwarding; source not copied or integrated. Investigate documented Connect IQ mobile messaging and actual device/firmware, then build an authenticated read-only adapter. Do not equate ANT broadcast, Bluetooth capability or USB enumeration with working tracking.
Android USB: https://developer.android.com/develop/connectivity/usb/host

## Integration
Apply ONLY ONE patch: CONNECT_002_INCREMENTAL.patch if CONNECT_001 is already applied; DALVETER_CONNECT_002.patch if starting from UNIFIED_013 without 001. Run git apply --check before applying. Resolve conflicts with newer Codex sources manually. The cumulative patch includes the original 001 map entry point; no new edits to PlacesScreen in 002.
Run bash scripts/local/check-connect.sh (26 JVM checks). Android SDK absent; Compose/Android compilation and physical-device tests pending. No APK. Test Android SAF on actual Garmin USB, profile persistence, file deletion, hardware capability display, and actual verified transport before release.
