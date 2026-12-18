# Compact GGUF research + GPX SAX (no unverified weights)

**Дата:** 2026-12-18  
**llama.cpp pin:** `c07d437` / b4445 (`llama_new_context_with_model`, `llama_n_vocab`, `llama_batch_get_one(tokens, n)`)

## Models

Verified catalog stays Qwen2.5-Instruct GGUF Q4_K_M Apache-2.0 (0.5B / 1.5B) with pinned SHA-256.  
HuggingFace is not reachable from this lab, so Q4_0 / SmolLM / TinyLlama were **not** added.  
RAM admission overhead remains **1.2 GB** for every catalog model (2 GB phones still blocked) until device measurements exist.

Runtime (not admission): `n_batch = n_ubatch = min(n_ctx, 256)`, 2 threads, fail-closed EOG, chunked decode with poisoned walk after a failed slice.

## Map

`decodeRouteGpx` now uses the KML SAX lock: `DefaultHandler2.startDTD`, external entities off, lexical-handler.
