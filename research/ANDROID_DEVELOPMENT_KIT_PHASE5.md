# Development Kit phase 5 — corrective experiment and first application regression

Baseline 0d83e47114ac96b42c02ca621819fceeb7dfc294. CLI documentation run 49621009716 failed after successful package signature, SHA-256, version and help checks: the 2 MiB per-file limit prevented Knowledge Base zip retrieval. Raised the temporary per-file limit to 512 MiB and retained separate 2 MiB limits before reading search and article output. Existing timeouts remain. No guarantee of network sandbox or total disk quota; runner is disposable. New results pending.

Research integrity run 49621009713 passed. Compared open PRs #3 and #4; neither lists IntegritySummary.kt among changed files at time of inspection. Reformatted only that production file, preserving classification order and aggregation logic. Added isolated JVM probe with 70 cases (32 flag combinations, default parameter, 36 pairs, empty list) and targeted ktlint step. No Android APK or Gradle packaging. Full Kotlin style baseline remains failing until independently verified; no suppression. No automatic merge or paid service or DroidBridge.

## Actual outcome
CLI docs PASS (49621409336), 70 JVM cases PASS (49621409365), targeted Kotlin lint PASS; full Kotlin lint FAIL. Detekt threshold PASS, Semgrep FAIL. See phase 6.
