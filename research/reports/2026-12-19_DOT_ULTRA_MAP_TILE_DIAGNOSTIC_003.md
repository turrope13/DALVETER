# DALVETER: truthful offline tile diagnostics
Date: 2026-12-19 Moscow. Parent: 185d13dea3764f11ae9968446e30f652e1a62b29.

## Android CI handoff
For exact first candidate b606e28749ead76555d5f735b4e3f95c2357a53b, Actions run 50392746981 passed compilation, both Android JVM + Lint partitions, package-absence and aggregate gate. The two checksum-verified artifacts contain 332 distinct test suites with 1751 tests: 1750 passed, 1 skipped, 0 failures or errors. Each Lint report lists 0 errors, 133 warnings and 30 informational findings. The working draft #437 then fast-forwarded to 185d13d; run 50395817293 separately verifies that revision.

## Diagnosis and fix
The Mapsforge reader can return a non-null empty result. The catalog previously upgraded any such result to RENDER_VERIFIED. The catalog now reports header-only for null or empty results, preserves selection eligibility for both successful states, and counts a water-only block, ways or POIs as bounded data evidence. It does not claim rendered pixels, full coverage or whole-file integrity; the antimeridian coverage heuristic, compatibility with persisted enum names and verification gates are unchanged. Expected cancellation is no longer swallowed in the diagnostic read.

## Evidence
- Production predicate extracted unchanged for RED: exactly the empty-result case failed, 4 others passed. After implementation: 5/5 package-free Kotlin/JVM with Mapsforge 0.25.0.
- Real reader oracle: five provider-authored fixtures in the Mapsforge v0.25.0 `mapsforge-map-reader/src/test/resources` tree, 22 zooms per file. 90 non-null empty responses and 20 responses with data; every classifier decision matched. The reference fixtures were used locally, not redistributed.
- Host verification-probe: 7/7. Host layer policy: 23 named + 432 matrix checks.
- No APK/AAB or Android device execution. Targeted Android Gradle verification is separate; no claim about physical rendering, zoom, SAF provider or cold restart.

## Lint triage
First candidate: 84 unused-resource warnings, 18 dependency suggestions, 11 storage-space rules, 7 modifier conventions, 4 vector path, 3 default-locale, 3 AGP suggestions, 1 preference-write, 1 ChromeOS ABI, 1 icon density. No version upgrades or resource removals on counts alone. Check actual production call sites before remediation, especially durability-sensitive preference commits.
