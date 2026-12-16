# RELIABILITY-BATCH-001 — 2026-12-16

Base bea5fcc0a38339de00f31c6eab7b326950de4533 (PR #17); isolated development/reliability-batch-20261216. At review, parent Android 49749478116 and expanded emulator 49749053976 active; Detekt 49749478102 FAIL. Unified candidate 760e9a9d Android/native/host/Semgrep/preflight PASS; emulator 49747818417 failed at strict radio confirmation after 10 scenarios; ktlint/MobSFscan/Detekt FAIL. No prior check waived.

## Work blocks
1. GGUF header: reject impossible read counts above requested capacity. PrivateModelStore: bound each read against requested bytes, check cancellation after reads, force staged file contents before verify and atomic publish. Preserve hash, format, consent, staging cleanup and model leases. File force does not guarantee directory metadata durability. Three integrated store assertions.
2. App AI: verify digest cooperatively before/after chunk reads and EOF, propagate CancellationException, use NOFOLLOW_LINKS on actual header and digest streams, narrow filesystem catch, check import read counts before adding to total. Thread callbacks from coroutine context through import, download and local inference readiness (stream cancellation included). Two JUnit and three host scenarios; actual inference still NOT_RUN. Blocking I/O itself is not instantaneously interruptible.
3. Storage: final cancellation checkpoints for scans/batches, mark summary incomplete when flags explicitly report limits/overlap/skips. Three JUnit scenarios for shared budgets, overlap, missing optional roots and late cancellation. Read-only; no user file deletion.
4. Emulator: retain exact 1/0/0 radio gate, allow bounded 60-second retry with commands at 15-second intervals, capture observed setting history and connectivity/Wi-Fi state on failure, add negative selector regression. No fabricated offline PASS; radio root cause still unknown.
5. Lab: add dedicated ninth host group for existing integrated AI engine/intelligence and model-header suites, add exact path triggers and branch filters for Android/Detekt/emulator/host. Existing Kotlin/JVM, Python, ADB, NIO and SHA-256 tools reused; no new dependencies. Reviewed cross-chat policy and Android development kit; Context Mode unavailable. No paid resources, Figma, DroidBridge or release publishing.

## Verification
New tests and CI pending, no claim of success. Keep previous refs untouched, no autonomous merge. Next: review exact SHA, compile compatibility, host AI results, emulator evidence and static/security gates. Rollback by retaining previous candidate branches.
