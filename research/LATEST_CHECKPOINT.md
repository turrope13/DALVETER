# DALVETER latest checkpoint

**Дата:** 2026-12-18  
**Ветка:** `arena/f693796a-dalveter`  
**PR:** https://github.com/turrope13/DALVETER/pull/436

## Product this cycle

- llama.cpp JNI: fail-closed EOG, batched decode (`n_batch` ≤ 256), default 2 threads
- 0.5B GGUF RAM gate admits ~2 GB phones; 1.5B gate unchanged
- Host `inference_policy_test` 15 assertions PASS (`g++`)

## Lab

`SUPER_LAB_SESSION_HOST=PASS`. Kotlin/device NOT_RUN. LLM registry still `not_working`.

## CI

Previous Super Lab `50343021461` on `92fc0a4` was still running when this cycle committed. No APK/`main`.
