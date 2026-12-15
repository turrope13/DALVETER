# DALVETER CONNECT 001 — cycles 01–06 (partial)
Base: DALVETER_UNIFIED_013, SHA-256 verified against its accompanying file.

## Implemented
- JVM domain: device families, dog profiles, track segments, Haversine distance, initial bearing and source-aware freshness status. Source adapter boundary only; no live transport.
- Private local persistence under `noBackupFilesDir/dalveter-connect`: up to 50 profiles, one original GPX document per profile, atomic replacement after parse, explicit deletion and export. Not included in DALVETER backups yet. Export history before uninstall or clearing data.
- GPX 1.0/1.1 track import: max 4 MiB, 50,000 points, 2,000 segments, up to 100 nonempty tracks. UTF-8 only; timestamps optional. No interpolation across gaps. Route and waypoint editing remains with existing Route Studio; this feature imports tracks only. No Garmin extension interpretation.
- Map toolbar entry `Устройства` opens Compose dialog. Profile create/select/delete, GPX import with replacement confirmation, original GPX export through Android SAF, summary, final point in file order, schematic preview of final track and separate offline basemap marker (if active). The main map is not modified to render a dog overlay. Profile name/model are user-entered; not verified devices. No hardware connection is claimed.
- No new permissions or paid dependencies, no cloud upload. Only local offline basemap is used for the imported point.

## Verification
`bash scripts/local/check-connect.sh` — 15 JVM scenarios passed. No Android SDK in current runtime; Compose compilation, Android file provider compatibility, UI and device tests are pending. No APK produced. `scripts/local/android-preflight.py --mode debug` confirms missing SDK.

## Merge instructions
Apply `DALVETER_CONNECT_001.patch` from the root of the current Android source tree (the directory with `app/` and `settings.gradle.kts`): `git apply --check DALVETER_CONNECT_001.patch`, then `git apply DALVETER_CONNECT_001.patch`. If Codex changed PlacesScreen, merge the three additions manually rather than replacing that file. Added source files are under `data/connect` and `ui/screens`, tests under `scripts/local`. Run the JVM command above, then normal Android debug build with `-PdalveterNativeAi=false` and device checks. On Android verify rotation, SAF import/export from Garmin and USB storage, invalid file handling, confirmation, process restart, map coverage and no false live indicators. Add these checks to the main release gate after Android verification.

## Next
Multiple retained files per dog, profile editing, backup/restore integration, main-map overlays, playback, hardware capability catalog, documented USB/Bluetooth/ANT+/Connect IQ transport investigation and authenticated real-device tests. Never present imported or simulated fixes as live. No hardware compatibility claim until verified by model and firmware.
