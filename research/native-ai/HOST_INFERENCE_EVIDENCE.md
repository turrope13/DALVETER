# §11 Native AI — REAL host inference evidence (ЭТАП009, 2026-12-23)

Status: **REAL HOST INFERENCE VERIFIED**. Android runtime: **BLOCKED** (no arm64 device/emulator in sandbox).

## Model (test model, never committed to git)
- Repo: `Qwen/Qwen2.5-0.5B-Instruct-GGUF` (official Qwen org) — **Apache-2.0**
- File: `qwen2.5-0.5b-instruct-q4_k_m.gguf`
- Size: **491,400,032 bytes** (matches `RealQwenInferenceTest.EXPECTED_SIZE_BYTES` exactly)
- SHA-256: **`74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db`** (matches `EXPECTED_SHA256` exactly; computed locally with `sha256sum`)
- Storage: `/var/tmp/dalveter/lab/models/` — **outside git** (constraint honored)
- Retrieval: `https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q4_k_m.gguf`

## Runtime (host)
- llama.cpp source: commit `c07d437bbd417f42b122e767ad42b3298767dca0` (pinned by `scripts/ci/provision-llama-source.sh`, MIT, license file compared against repo asset)
- Host build: x86-64 Release, `-DGGML_NATIVE=OFF -DLLAMA_CURL=OFF` → **no network code compiled in** (data cannot leave the machine by construction)
- Binary: `/var/tmp/dalveter/lab/llama-build/bin/llama-cli`

## Real inference run (test prompt from RealQwenInferenceTest)
Command: `llama-cli -m <model> -p "Объясни по-русски, чем отличается спиннинг от поплавочной удочки. Назови три отличия." -n 96 --seed 42 -t 4 --no-display-prompt`

| Metric | Value |
|---|---|
| Exit code | 0 |
| Wall time | 6.8 s |
| Model load | 1158.60 ms |
| Prompt eval | 30 tokens @ 78.99 tok/s |
| Generation | 95 tokens @ 18.46 tok/s |
| Sampling | 9545.45 tok/s |
| Output | Russian text generated (verbatim sample preserved in run log) |

Generated sample (real model output, quality reflects 0.5B parameters):
> «Спиннинг и поплавочная удочка являются типы спинных шортов, но они отличаются в размерах, функциях и аспектах использования. 1. Размеры: …»

## Checklist results (§11 items)
| # | Check | Result |
|---|---|---|
| 1–4 | Model/license/source/SHA-256 | **VERIFIED** (above) |
| 5 | GGUF loading | **VERIFIED** (load time 1158.60 ms, valid handle) |
| 6 | Real inference | **VERIFIED (host)** / Android runtime BLOCKED |
| 7 | Token generation | **VERIFIED** (95 tokens) |
| 8 | Cancellation (SIGINT mid-generation) | **VERIFIED** — exit 130, partial output flushed |
| 9 | Repeat run | **VERIFIED** — second run exit 0, generated text |
| 10 | Memory release | PARTIAL — process exits cleanly; no RSS instrumentation (no /usr/bin/time) |
| 11 | Corrupt model | PARTIAL — structurally broken (zero-filled) file → exit 1 with error; single corrupted weight byte → exit 0 (llama.cpp does not checksum weights — observation) |
| 12 | Offline | **VERIFIED by build** (LLAMA_CURL=OFF; no network code) |
| 13 | Limits | PARTIAL — tiny context (ctx=256, n=4096) handled without crash (exit 0) |
| 14 | Data security | **VERIFIED by construction** — prompt processed locally, no network code in binary |

## Not claimed
- No Android on-device inference (no arm64 runtime available here).
- No paid APIs used; 0 ₽ budget.
- Model file is NOT in git history (downloaded to lab dir only).
