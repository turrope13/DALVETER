# AGENT RUNTIME BENCHMARKS (ЭТАП012 §3/§4)

Date: 2026-12-24 · All measurements local, cost 0 RUB

## Stack under test
- **Server**: llama.cpp (fresh master build, `--jinja`, separate from app pin
  c07d437b) → `llama-server -c 16384 -np 1`, port 8081, OpenAI-compatible.
- **Model**: Qwen2.5-0.5B-Instruct Q4_K_M, 491,400,032 B,
  sha256 `74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db`
  (matches stage-009 evidence) — **test model**, not a substitute for a strong
  coding agent (§4).
- **Agent**: OpenCode 1.19.6 (MIT) CLI, provider `llamacpp` → localhost.

## Measurements
| Metric | Value |
|---|---|
| llama-server RSS (-c 16384) | **716 MB** |
| llama-server RSS (-c 4096, earlier run) | ~300 MB (est.) |
| MemAvailable during runs | 966–1296 MB (host total 1982 MB) |
| Tool-call support (fresh build, --jinja) | OK (calc tool invoked correctly) |
| Tool-call support (pin c07d437b) | **absent** → `Unsupported param: tools` |
| Task 1: greet.py | OK, ~193 s wall (first run incl. warmup) |
| Task 2: stats.py | OK, **105 s** wall |
| Task success rate | **2/2 verified** (assertions pass) |
| Context overflow at -c 4096 | agent system prompt ~7.2–7.8K tokens > window |
| Cost | **0 RUB** (no API keys, no auth, local inference) |
| Parallel agents feasible | **1–2 max**: server 716MB + agent ~100–300MB vs 1.98GB host |

## Conclusions
1. A **real second AI agent** runs fully free on local inference — experiment
   criteria (launch/model/context/task/result/verify/resources/cost) all met.
2. Scaling is **RAM-bound**, not license-bound: ~2 concurrent local agents max
   on this host; a stronger model would need more RAM than available.
3. Speed (~100–200 s/task) suits background independent tasks, not the
   critical path — matches §5 single-agent high-throughput design.
4. qwen2.5-0.5b remains a TEST model (§4): adequate for file-creation drills,
   not for Kotlin/Compose engineering. When stronger local models fit RAM,
   swap via model file; agent config unchanged.
