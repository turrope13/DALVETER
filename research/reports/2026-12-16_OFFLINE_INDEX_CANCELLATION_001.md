# Offline Center index build cancellation — 001

- Date: 2026-12-16 (UTC)
- Base commit: `8ebff2bdd9d4c63fc9f07615ef762fc7c4ce871c`
- Working branch: `arena/d9cd02eb-dalveter`
- Implementation commit: `0dcbc8d`
- Scope: cooperative cancellation while the offline-center search indexes are built from a local snapshot.
- Parallel tasks: 0 (no separate agents were available in this session).
- APK/AAB: not built, as required.

## Change

`OfflineIndex` now accepts a build-cancellation callback, checks it immediately (including for an empty snapshot), and checks again in bounded batches while copying source rows, parsing optional coordinate positions, and normalizing searchable fields. The Offline Center passes the active coroutine context into the indexes it constructs. Cancellation therefore propagates instead of completing CPU work for a screen refresh that has already been superseded. The index still uses one copied row snapshot and preserves its existing query behavior.

Added focused unit coverage for normalized text search, exact decimal coordinate matching, paging, cancellation during row-copy and coordinate-derivation phases, and already-cancelled empty snapshots. Extended the existing Super Lab `Cycle093Checks.kt` host regression with cancellation tests against a 1,024-row index and an empty snapshot.

## Validation

- `git diff --check`: PASS.
- `./gradlew --version`: BLOCKED — no Java executable is installed and `JAVA_HOME` is unset.
- `bash scripts/local/check-cycle-093.sh` (including the updated cancellation regression): BLOCKED — `kotlinc` is not installed.
- Focused Android/JVM unit test: NOT_RUN — blocked by the missing JDK; no Gradle test task could start.
- Android lint, device/emulator validation: NOT_RUN.
- APK/AAB build: NOT_RUN by instruction.

No test, build, or runtime result is claimed beyond the checks above. No external dependency or license was introduced.

## Files

- `app/src/main/java/ru/dikora/app/data/core/OfflineSearch.kt`
- `app/src/main/java/ru/dikora/app/ui/screens/OfflineCenterScreen.kt`
- `app/src/test/java/ru/dikora/app/data/core/OfflineSearchTest.kt`
- `scripts/local/Cycle093Checks.kt`
- `research/reports/2026-12-16_OFFLINE_INDEX_CANCELLATION_001.md`

## Remaining work / continuation

Run `./gradlew :app:testDebugUnitTest --tests ru.dikora.app.data.core.OfflineSearchTest` and the app's normal no-APK validation once JDK 17 and the Android SDK are available. Then review cancellation latency across the complete offline-center load path; this patch specifically bounds cancellation during index construction, not synchronous repository reads that happen before index creation.

`research/LATEST_CHECKPOINT.md` was not present on this checkout. It was not created here to avoid overwriting the concurrent checkpoint edits observed in open PRs #5 and #36; this uniquely named report is additive.
