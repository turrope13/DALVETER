# DALVETER CONNECT 008 — cycles 036–040

Base: DALVETER_UNIFIED_013 + CONNECT 007. Local cumulative patch; no remote repository changes.

## Implementation
- Explicit, off-by-default recording checkbox in the single and group background Traccar launch panels. Foreground-only manual/auto polling is not recorded by this version.
- ConnectLiveRecorder records fresh accepted live points only, by dog and session. Duplicate, older, future, demo, imported, stale and disconnected fixes do not become recorded points. Session filenames use random UUIDs and the per-dog history store.
- Atomic GPX replacement with file-descriptor sync on each committed sample, on an IO dispatcher. No finalization is necessary after process death. A new process/session creates a separate file. A write interrupted before commit may lose that sample; this does not guarantee durability after power loss. Temporary files left by process death are ignored. No automatic reconnect.
- Gaps from invalid/disconnected snapshots, time differences greater than 30 seconds, and antimeridian crossings begin a new segment; recorded points preserve their GPS timestamps. Server polling still samples the latest available fix, not all intermediate positions.
- GPX history, statistics, export, backup/restore and delete now also recognize `live-<uuid>.gpx`. Old backups remain readable; backups with live names require CONNECT 008 or newer. The existing per-profile limits (8 files, 100000 points) remain. A recording has a 1000-point ceiling. Storage failures stop recording that dog but do not stop monitoring the others. Existing GPX files are not overwritten. The UI disables import and delete during background sessions; the store refuses to recreate a deleted active file. Recording settings are not persisted.
- Main offline map supports fresh/stale markers and the most recent 120 committed points per dog (segment-aware). Historical marker for the same dog is suppressed while a current session marker is displayed. Session numbers are used for identification, with a repeating eight-color palette. Group preview includes trails. No live payload is sent to the online map provider. After stopping, the map reloads historical GPX positions. These are not live positions.
- Native Mapsforge 0.25.0 Polyline/Paint APIs checked against upstream source; Android build and rendering not executed.

## Verification
`bash scripts/local/check-connect.sh` — 80 Kotlin/JVM checks, including nine new recording tests. Verify patch application and hashes in package. No Android SDK, real Traccar endpoint, Garmin, physical background/power-loss tests or stress test of 50 large simultaneous recordings. The recorder rewrites a small GPX per committed point and checks existing history counts; IO performance/battery impact with many large histories still requires profiling. Local GPX and backups are not encrypted; user must choose recording and private export destination.

## Manual Android acceptance
1. Install a debug APK; configure a test Traccar server and two explicitly bound profiles. Record only with consent. Confirm no recording when unchecked.
2. Start the background session, open main map, enable the local dog layer; verify markers, recent paths, labels, no duplicate historical marker. Switch online: no dog overlays. Check the same positions on group map.
3. Force network failure, wait >30 seconds, recover; inspect new GPX segment and loss/restore notification. Simulate process death; restart manually and inspect last committed GPX; no old session should be restarted.
4. Check export/reimport, backup/restore, filled history, profile deletion, recording failure indication, and 2-hour timeout. Run battery/storage profiling for many dogs.

## Next: 041–045
Garmin-specific work: verify Connect IQ SDK availability and licensing, build companion app for documented Garmin dog tracking data when API supports it, prototype Android message transport, validate device capability matrix, define hardware acceptance tests. No claim of working direct Garmin connection.
