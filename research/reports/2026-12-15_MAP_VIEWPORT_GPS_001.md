# DALVETER — MAP-VIEWPORT-001 / GPS-ADMISSION-001 / HOST-REGRESSION-002

Date: 2026-12-15 UTC. R02, R04 and R10 advanced; none closed.
Repository: https://github.com/turrope13/DALVETER
Branch: development/place-integrity-20261215
Starting checkpoint: f78a38098784d1d33b79551258c016085e47c337
Source candidate: 7b33f5014792088e2e0ca1ba912d13a1a60ba199
Integration: draft PR #4 https://github.com/turrope13/DALVETER/pull/4, based on data-safety (24e78a8611d783b2c6be71bbd19f3ae237154673).
Prior source CI run 49603640712 verified completed/success, 8/8 jobs. Repository job logs include confirmed-preference-write PASS.

## MAP-VIEWPORT-001
Located actual caller in PlacesScreen.kt using recursive Git tree and bounded reads. Original save used asynchronous apply() after 600 ms debounce. Added MapViewportRecord pure codec with finite coordinate/rotation checks, supported zoom range, blank-ID rejection and legacy missing rotation fallback. Existing per-map keys and online/offline identity preserved, no migration. Store uses shared ConfirmedPreferenceWrite; commit plus exact comparison of four stored preference values. Readback mismatch or runtime exception is UNCERTAIN. Existing map state is not rolled back; a failed commit may leave memory changed. Compose serializes its debounced saves with a Mutex and checks cancellation before entering the blocking store call, surfaces explicit non-confirmation warning. Leaving before debounce expiry may discard the latest optional position; no forced write on disposal or guaranteed process-death persistence. Serialization is composition-local; independent owners, renderer late callbacks and lifecycle need device verification.

## GPS-ADMISSION-001
Foreground TrackRecordingPanel holds an ordinary restore writer lease before requesting first GPS fix through final non-cancellable checkpoint handling. Admission denial stops the new recording attempt; existing permission and lifecycle checks preserved. Releases lease in finally even if final persistence fails. The lease spans waits, gaps and nested store operations. New host session scenario exercises exclusive denial while recording lease is held, final checkpoint and release, and denial of a new lease under exclusive admission. This is coverage for the foreground panel owner, not enforcement on all possible track-session callers or background CONNECT services. Production restore not enabled.

## HOST-REGRESSION-002
Added seven pure Kotlin viewport scenarios and one host session scenario. Added viewport runner to check-all and maps shard, expanded existing workflow path triggers. Standard public runner, no new dependencies or paid service configured. No new external algorithm; reused existing CoordinateValidator, preference confirmation helper, writer admission and test infrastructure. No source packaging. Direct Git remote unavailable due DNS; used GitHub connector, atomic tree commit and expected-head nonforced update. Context Mode real runtime NOT_RUN; targeted reads instead, no claimed savings.

## Actual verification
PASS local kotlinc JVM target 17 + java: 7/7 viewport scenarios, including polar/antimeridian bounds, nonfinite values, malformed keys, per-map isolation, legacy fallback and online zoom limits. Five manually reconstructed files matched exact Git blob hashes: PlaceCoordinates.kt 814d13df6b4a7ffc3c7b7ba96b0adcfe50288e29; MapViewport.kt f6cf631097eabcb1e047775f134f5e0913af0d78; MapViewportIdentity.kt bc7b919612ed44398e4d5cd0aa03c54719c70642; MapViewportRecord.kt 9b4b0dcf7ab2ec610881a9bc9b157d6d6c9f53ec; MapViewportRecordChecks.kt 72122f37976ac7ff390d0f6af8997efa722a1400.
PASS GitHub Actions https://github.com/turrope13/DALVETER/actions/runs/49607297571 on source 7b33f5014792088e2e0ca1ba912d13a1a60ba199: 8/8 jobs, 36/36 named host groups verified in all eight job logs (maps 6, tracks 4, field 6, data 4, backup 2, connect 1, repository 9, weather-storage 4). Includes map-viewport-record and personal-track-session. No duplicate count of local and CI tests.
NOT_RUN Android/Compose compilation, Robolectric, device tests, real cancellation/rotation, process-death persistence and full restore isolation, full security/preflight for this SHA. Prior Detekt/MobSFscan/ktlint findings remain open. No APK/AAB or automatic merge. Source-only test success does not establish RuStore readiness.

## Source files (11)
app/src/main/java/ru/dikora/app/data/map/MapViewportRecord.kt
app/src/main/java/ru/dikora/app/data/map/MapViewportStore.kt
app/src/main/java/ru/dikora/app/data/map/PersonalTrackSession.kt
app/src/main/java/ru/dikora/app/ui/screens/PlacesScreen.kt
app/src/main/java/ru/dikora/app/ui/screens/TrackRecordingPanel.kt
scripts/local/MapViewportRecordChecks.kt
scripts/local/check-map-viewport-record.sh
scripts/local/PersonalTrackSessionChecks.kt
scripts/local/check-all.sh
research/run_expanded_host.py
.github/workflows/dalveter-expanded-host.yml
Docs-only children: docs/RESTORE_WRITER_BARRIER.md, this report and research/LATEST_CHECKPOINT.md.

## Next
Review remaining preference and raw DAO/background mutation paths; CONNECT active-session and alarm/recovery quiescence; targeted Detekt and MobSFscan triage; complete integration review of #4, #3, #2. Keep public restore blocked. Prepare Android tests without premature packaging. No release gate closed; no readiness percentage.
Checkpoint: development/place-integrity-20261215 / 7b33f5014792088e2e0ca1ba912d13a1a60ba199 / next remaining writer and foreground/background lifecycle audit.
