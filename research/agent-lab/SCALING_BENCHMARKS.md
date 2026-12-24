# SCALING BENCHMARKS (ЭТАП013 §2–3)

Date: 2026-12-24 · Host: 1982MB RAM,2 CPU cores (Arena sandbox) · Cost 0 RUB

## Shared inference server (factual flags, llama.cpp 1.2.0-dev d5805a3)
Verified via `--help` + live endpoints (not assumed by name):
- `-np/--parallel N` = server slots (2 tested) · `--metrics` = Prometheus
  (default off; enabled in test) · `--cache-reuse N` = KV context reuse ·
  `--kv-unified-per-slot N` · continuous batching on by default ·
  `/slots`, `/health`, `/metrics` endpoints live.
- Tool calling: OK (prior stage) · OpenAI-compatible: OK · loopback bind 127.0.0.1 ✓.
- App pin c07d437b untouched (separate fresh build dir).

## Config matrix (measured)
| Config | Registered | Active sessions | Concurrent requests | Models | Completed | Peak RSS | Min Avail | Notes |
|---|---|---|---|---|---|---|---|---|
| np1 + 1 OpenCode (stage-012) | 1 | 1 | 1 | 1 | 2/2 | ~760MB | ~966MB | 105–193 s/task |
| np2 idle | — | 0 | 0 | 1 | — | 563MB | ~1017MB | slots=2, metrics live |
| np2 + 2 parallel OpenCode | 2 | 2 | 2 | 1 | **0/2 (timeout 280s)** | **opencode 653MB + llama 416MB** | **236MB** | no OOM; both tasks RC=124 |
| np2 recovery (1 req after) | 1 | 0 | 1 | 1 | 1/1 | 546MB | 899MB | 10s latency, stable |

## Facts (per §3 wording)
- Registered agents: 2 (Arena session, OpenCode process).
- Concurrent inference requests: 2 max tested (np2 slots).
- Loaded models: 1 (Qwen2.5-0.5B Q4_K_M, shared by all requests — NOT20 nets).
- Genuinely completed tasks under2-way parallelism: **0** (timeout).
- Context overflow: 0 at -c16384 (was11 errors at -c4096, stage-012).
- Tool-call success: n/a in this matrix (file tasks used write tool; 2/2 prior stage).

## Conclusions
1. **CPU is the bottleneck**, not RAM: 2 concurrent agent sessions drop per-task
   throughput below the single-agent rate → tasks/hour DECREASES with parallelism.
2. **Maximum useful configuration = 1 OpenCode agent + np2 server** (np2 leaves
   headroom for burst requests without extra RAM: idle RSS actually fell to563MB).
3. 3+ agents NOT tested beyond this point would risk OOM (min avail236MB at2)
   — refused per §3 «не доводи среду до OOM».
4. Recommended production setup (used by orchestrator): `parallelism=1`,
   server slots=2, timeout≥300s, single model, queue serially.
