# DALVETER CONNECT 010 — cycles 046–050

Base: DALVETER_UNIFIED_013 + CONNECT 009. This is a candidate integration package, not a release or a claim of Garmin compatibility.

## Changes
- Global 50-dog telemetry cap now counts all active reservations and recorded histories, including sessions that have not yet received fixes.
- Equally recent conflicting Traccar rows are ignored rather than choosing an arbitrary position; exact duplicates are accepted as one. Existing positions retain their normal freshness timeout.
- Cooperative cancellation is checked before network I/O, after response headers and each read, and before committing a GPX sample. Blocking socket reads can still wait for the configured timeout; already committed samples remain valid.
- Bounded 512-entry LRU of parsed GPX point counts, keyed by path and file metadata. Explicit mutation invalidation across local store instances. Full GPX remains atomically written and synced on each sample. Cache assumes app-private storage is not maliciously modified; it is not a cryptographic integrity mechanism. Backup and restore still validate full file content.
- Notification channels created once at session start rather than on every one-second check. Existing notification availability checks remain in place. Actual battery and latency measurements are pending.
- Garmin stays diagnostic only. No new proprietary dependencies in the Android build. No claim that ANT observations have a known fix timestamp.

## Integration steps
1. Verify archive checksum and compare base revision. Apply only one patch: cumulative against UNIFIED_013, incremental against CONNECT 009. On newer Codex work use manual three-way merge; do not overwrite PlacesScreen or map providers wholesale.
2. Run `bash scripts/local/check-connect.sh` (JDK 17 + Kotlin CLI). Then with the project Android SDK installed run `./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` (or `bash gradlew` if not executable); inspect build results and resolve conflicts. No build was performed in this workspace.
3. Install on test Android 26, 31, 33 and 35 (or project-supported versions), verify permission denial, notification revocation, screen lock, background time limits, manual stop, network failure, process death, backup restore, map rendering and battery use. Test a real HTTPS Traccar account with explicit permitted device IDs, 1 and multiple collars; never log tokens or coordinates in public CI.
4. Garmin lab: follow `integrations/garmin/README.md`. Build the watch project with official Connect IQ SDK and a developer key. Build the optional Android adapter against the official Mobile SDK separately. Verify device/app pairing, timestamps, packet identity, GPS loss flags, timeout and no routing of diagnostic values into live map/alerts/recording. Do not mark model support before field tests.
5. Keep real-time Garmin features experimental until a trusted collar fix time and reliable transport are confirmed. If that cannot be established, only show diagnostic observations with explicit unknown age.

## Release blockers
- Android and Monkey C compilation, Android UI instrumentation and real device validation not performed.
- Real Traccar HTTPS endpoint not exercised in this workspace; no real Garmin or collar available.
- Actual battery, storage latency, network traffic and 50-device stress performance not measured.
- GPX backups contain sensitive coordinates in plaintext; checksum checks accidental corruption, not authenticity. Use private destinations. Consider authenticated encryption as a separate feature.
- 2-hour user-started session limit, 10–60 second poll interval, 50 dogs, 8 GPX files/profile, 100000 points/profile, 1000 points/live recording and 120 preview points remain unchanged.
- Codex branch has not been changed; patch is verified against the named base only.
