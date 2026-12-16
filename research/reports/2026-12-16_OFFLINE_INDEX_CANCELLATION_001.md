# Offline Center index build cancellation — 001

- Date: 2026-12-16 (UTC)
- Base commit: `8ebff2bdd9d4c63fc9f07615ef762fc7c4ce871c`
- Working branch: `arena/d9cd02eb-dalveter`
- Implementation commits: `0dcbc8d`, `d588747`, `c66232d`
- Scope: cooperative cancellation while the offline-center search indexes are built from a local snapshot.
- Parallel tasks: 0 (no separate agents were available in this session).
- APK/AAB: not built, as required.

## Change

`OfflineIndex` now accepts a build-cancellation callback, checks it immediately (including for an empty snapshot), and checks again in bounded batches while copying source rows, parsing optional coordinate positions, and normalizing searchable fields. The Offline Center passes the active coroutine context into the indexes it constructs. Cancellation therefore propagates instead of completing CPU work for a screen refresh that has already been superseded. The index still uses one copied row snapshot and preserves its existing query behavior.

Added focused unit coverage for normalized text search, exact decimal coordinate matching, paging, cancellation during row-copy and coordinate-derivation phases, and already-cancelled empty snapshots. Extended the existing Super Lab `Cycle093Checks.kt` host regression with cancellation tests against a 1,024-row index and an empty snapshot.

## Environment and tools

Installed syntax-analysis tooling outside the repository in `/home/user/.local/dalveter-kotlin-syntax` (not committed):

- `tree-sitter==0.27.0`, MIT; PyPI Linux x86_64 wheel SHA-256 `5fd60905d44b4aeb4c8e60ebdc60afba0eb5023cfc826b8c0a60ddc40e75225f`.
- `tree-sitter-kotlin==1.1.0`, MIT; PyPI Linux x86_64 wheel SHA-256 `9a92afe24b634cf914c5812af0f5c53184b1c18bdf6ee5505c83afac81f6bf6c`.
- Source projects: `tree-sitter/py-tree-sitter` and `tree-sitter-grammars/tree-sitter-kotlin`.

The pinned grammar parsed all four changed Kotlin files without ERROR or missing syntax nodes (PASS; syntax-only, not type-checking). A wider parse of 712 Kotlin files reported parser errors in 82 files; this grammar scan is not treated as a repository-wide compiler result, and those findings were not adjudicated as source defects.

Installed PyYAML 6.0.2 (MIT) outside the repository to validate the new GitHub Actions workflow locally; wheel SHA-256: `3ad2a3decf9aaba3d29c8f537ac4b243e36bef957511b4766cb0057d32b0be85`.

A full local JDK/Gradle setup could not be completed safely in this environment. Java, `javac`, `kotlinc`, and Android SDK are absent. The wrapper targets Gradle 8.9 at `services.gradle.org`, which is outside the sandbox's permitted outbound hosts. A PyPI `jdk4py` candidate was reviewed but not installed: its published build script constructs a restricted `jlink` runtime that omits the `jdk.compiler` module, so it is not a substitute for the required compiler JDK. No unapproved mirror or project dependency was introduced.

## GitHub Actions

Added `.github/workflows/dalveter-offline-search-host.yml` as a scoped, push-triggered workflow for `arena/**` branches. It has read-only repository permissions, concurrency cancellation, a 45-minute timeout, and SHA-pinned official GitHub actions. On GitHub-hosted Ubuntu it installs JDK 17 and Android SDK 35, downloads the project's pinned Kotlin 2.0.21 compiler release from JetBrains/Kotlin and verifies the release SHA-256 asset, then runs only `:app:testDebugUnitTest --tests ru.dikora.app.data.core.OfflineSearchTest` and `scripts/local/check-cycle-093.sh`. It does not invoke APK/AAB assemble tasks; test XML is retained as a short-lived artifact. This targeted CI is scoped to the Arena branches and relevant paths to avoid duplicating the other developers' release workflows.

Local workflow checks: PyYAML parsing/structure validation PASS; all four external action references are full 40-character commit SHAs; `bash -n` passed for all three workflow shell blocks; no APK assemble task or write permission found. GitHub-hosted execution result is pending until the branch push triggers the workflow.

## Validation

- `git diff --check`: PASS.
- Kotlin syntax parse of the four changed Kotlin files: PASS (Tree-Sitter only).
- GitHub workflow YAML/structure and shell-block parsing: PASS; hosted-runner execution pending.
- `./gradlew --version`: BLOCKED — no Java executable is installed and `JAVA_HOME` is unset.
- `bash scripts/local/check-cycle-093.sh` (including the updated cancellation regression): BLOCKED — `kotlinc` is not installed locally.
- Focused Android/JVM unit test: NOT_RUN locally — blocked by the missing JDK; no Gradle test task could start.
- Android lint, device/emulator validation: NOT_RUN.
- APK/AAB build: NOT_RUN by instruction.

No test, build, or runtime result is claimed beyond the checks above. No external dependency or license was introduced into DALVETER.

## Files

- `.github/workflows/dalveter-offline-search-host.yml`
- `app/src/main/java/ru/dikora/app/data/core/OfflineSearch.kt`
- `app/src/main/java/ru/dikora/app/ui/screens/OfflineCenterScreen.kt`
- `app/src/test/java/ru/dikora/app/data/core/OfflineSearchTest.kt`
- `scripts/local/Cycle093Checks.kt`
- `research/reports/2026-12-16_OFFLINE_INDEX_CANCELLATION_001.md`

## Remaining work / continuation

The new hosted workflow now attempts `./gradlew --no-daemon -PdalveterNativeAi=false -ProbolectricRepoUrl=https://maven-central.storage-download.googleapis.com/maven2 :app:testDebugUnitTest --tests ru.dikora.app.data.core.OfflineSearchTest` and the Super Lab host regression. Review its actual run outcome before calling tests PASS. Then review cancellation latency across the complete offline-center load path; this patch specifically bounds cancellation during index construction, not synchronous repository reads that happen before index creation.

`research/LATEST_CHECKPOINT.md` was not present on this checkout. It was not created here to avoid overwriting concurrent checkpoint changes observed in open PRs; this uniquely named report is additive.
