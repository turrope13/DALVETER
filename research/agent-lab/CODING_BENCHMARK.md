# CODING BENCHMARK (ЭТАП013 §7)

Date: 2026-12-24 · Harness: scripts/agent-lab/orchestrator.py (SQLite queue,
isolated workdirs, RAM guard, objective validators) · Model: Qwen2.5-0.5B Q4_K_M
via shared llama-server (np2, -c16384, loopback) · Agent: OpenCode 1.19.6.

## Objective criteria (no model self-report)
- Python: `compile()` syntax + `exec` + assertion cases on the produced function.
- JSON: `json.loads`. Files: existence in the task workdir only.
- Statuses assigned by orchestrator: VERIFIED / REVIEW / FAILED — never by the model.

## Results — Qwen2.5-0.5B through orchestrator
| Task | Attempts | Outcome | Evidence |
|---|---|---|---|
| T1 create hello.py with hello()->"hi" | 3 | **FAILED** | 1st: model wrote outside workdir (auto-rejected by opencode); 2nd: tried Edit on missing file; 3rd: file created but content = literal "hello.py" → exec NameError |

Direct-mode baseline (stage-012, same model, no orchestrator): greet.py **OK**,
stats.py **OK** (2/2 with full-content prompts).

## Findings
1. **0.5B is prompt-sensitive**: succeeds when the expected content is almost
   spelled out; fails on short abstract prompts (wrong tool choice, wrong content).
2. Orchestrator behaved correctly: guard → claim → scoped prompt → timeout →
   objective validation → FAILED with reason; recovery restored a crashed
   RUNNING task to QUEUED (tested).
3. Not a proof of DALVETER-engineering ability (§28) — file-creation drills only.

## Planned categories (queue-ready, run as RAM allows)
Python · Bash · JSON · YAML · Git · Kotlin · Compose · Gradle · Actions ·
CI-log triage · source search · test drafting · small diff review · doc check ·
bug finding · dependency analysis · registry structuring · test-data handling ·
license check · DALVETER known-mistakes — each with assert/syntax criteria in
`acceptance` field; stronger models substituted when they fit RAM (§5).

## Model comparison status
- Qwen2.5-0.5B: 0/1 valid via orchestrator, 2/2 direct (n small, variance high).
- Stronger local candidates (Qwen3-1.7B/2B, Qwen2.5-Coder-1.5B/3B, SmolLM2-1.7B,
  Phi-3.5-mini, Gemma-2-2B): assessed in MODEL_BENCHMARKS.json for RAM fit;
  download+run next when RAM budget allows (host peak 1.98GB total).
