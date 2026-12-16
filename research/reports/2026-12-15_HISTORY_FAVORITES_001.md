# DALVETER — HISTORY-FAVORITES-INTEGRITY-001 / DEVELOPMENT-POLICY-001

Date: 2026-12-15 UTC. Branch development/place-integrity-20261215. Base 1ff508e219969c2abd0b7bbbc5204b044f7b66c8. Source 8ef6334b0edc94fc6bd3fa77a7ca6300360deb4f.

## User directive
DroidBridge must not be used at all, including access, diagnostics, development and testing. Added this explicit instruction to AGENTS.md in the working branch. No DroidBridge call was made in this stage. Authorized GitHub and independent environments remain available, subject to zero paid resources and the existing packaging restrictions.

## Implementation
Search history and preference-backed favorite IDs now pass strict bounded JSON syntax validation before parsing and before committing. Existing keys and schemas retained. Malformed or nonstandard arrays (trailing bytes, single quotes, trailing separators, excessive nesting and unpaired Unicode surrogates) fail without intentionally rewriting the original. Existing locks, readback and restore admission remain. Search-history validation applies the existing eight-query and length limits to the guard as well. Favorite-ID validation uses the existing general guard limits and depth 1; older nonstandard documents may now require explicit recovery rather than implicit repair. Four Android regression test methods added for malformed input and invalid Unicode; NOT_RUN. Expanded host workflow includes the changed adapter paths; existing pure JVM tests are not a substitute for compiling these Android adapters. Six files changed in the source commit including AGENTS.md. No third-party dependency added.

## Evidence at checkpoint
DALVETER expanded host regression: in_progress/pending (49613964249)
DALVETER mobile source security scan: completed/failure (49613964568)
DALVETER Kotlin static analysis: completed/failure (49613964358)
Host jobs confirmed successful: 1/8. Previous source host 49613036580 passed all 38 named groups. Do not treat earlier evidence as current source results. Android compilation/device testing NOT_RUN. Previous Detekt five budget failures and MobSFscan legacy OS finding remain unresolved unless explicitly confirmed by a new run. No APK/AAB, no production restore or auto-merge. Context Mode real runtime NOT_RUN. No paid resources configured.

## Next
Check exact source CI conclusions, then review remaining raw writers and recovery paths, verify Android regression tests when authorized, integrate stacked PRs. Do not use DroidBridge.
