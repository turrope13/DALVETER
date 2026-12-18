# Functional repair — weak-device llama.cpp + fail-closed EOG

**Дата:** 2026-12-18  
**Ветка:** `arena/f693796a-dalveter`

## Product

- `nativeIsEog` no longer reports end-of-generation when the model handle is missing, closing, or the token is invalid. Kotlin then fails closed via `nativeTokenPiece == null`.
- Decode uses `n_batch = min(n_ctx, 256)` and chunks `llama_decode` so 0.5B Q4_K_M can eval a 1024-token prompt without a 1024-token batch.
- Default inference threads capped at 2 (JNI default 2 when caller passes 0).
- 0.5B RAM gate: system overhead 900 MB (2 GB phones can admit the light model). 1.5B overhead stays 1.2 GB.

Catalog remains Apache-2.0 Qwen2.5 Instruct GGUF Q4_K_M (0.5B / 1.5B) with pinned SHA-256. No new unverified GGUF. llama.cpp sources stay gitignored (`scripts/ci/provision-llama-source.sh`, commit `c07d437`).

## Not claimed

On-device JNI still NOT_RUN here. LLM registry row stays `not_working`. No APK, no `main`.
