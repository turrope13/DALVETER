# Functional repair cycle — LlamaCpp fail-closed + Super Lab CI dedupe

**Дата:** 2026-12-18  
**Ветка:** `arena/f693796a-dalveter`  
**PR:** https://github.com/turrope13/DALVETER/pull/436

## Code

- `LlamaCppRuntime.initializeBackend()`: returns false without `.so`; never throws `LinkageError`.
- `LocalLlmProvider.checkReadiness()` and `runDiagnostics()` fail closed if backend init fails.
- JVM test `testNullOrInvalidHandlesRejectedSafely` asserts `initializeBackend() == false`.
- Host contract: `scripts/local/test_llama_backend_contract.py`.

This does **not** make on-device llama.cpp work. Native `.so` and GGUF still require an Android ABI environment. Registry LLM row stays `not_working` / `NOT_CONFIRMED`.

## CI

`.github/workflows/dalveter-super-lab-android.yml` push trigger no longer includes `arena/f693796a-dalveter`. Super Lab Android for this product branch is PR-only (plus cancel-in-progress). Host check: `scripts/local/test_superlab_ci_dedupe.py`.

## Registry

`scripts/local/build-function-registry.py` adds SL-LLAMA-BACKEND, SL-CI-SUPERLAB-DEDUPE, and unmentioned `ui/screens` inventory rows. Android statuses are not flipped without device checks.

## Not done

- No JDK in this sandbox: Kotlin/Android JVM local still NOT_RUN.
- No APK/AAB, no `main`, no merge, ZIP not in product HEAD.
