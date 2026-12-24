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

## Mini-agent client (§10) — first results
`scripts/agent-lab/mini_agent.py`: stdlib OpenAI tool-loop, system prompt ~90
tokens (vs OpenCode ~7.4K), workdir-scoped write/read/done tools, no shell/
network/credentials. Debugged against real server: fixed double-assistant
message rejection (llama.cpp: "Cannot have 2 or more assistant messages at the
end"), path-escape and directory guards.
| Run | Outcome |
|---|---|
| hello.py task | file written, content invalid (`}` stray) — model quality |
| calc.py run A | HTTP400 (message format) — fixed |
| calc.py run B (8 steps,195s) | 0 tool calls issued — model never chose write_file |
Honest rate so far: **1/3 runs produced a file; 0/3 valid content** for0.5B
under varied prompts (vs2/2 in stage-012 direct mode with content spelled out).
Conclusion: tool-choice reliability of0.5B is the bottleneck, not the harness;
mini-agent is ready for stronger models (RAM-bound swap, MODEL_BENCHMARKS).

## Model comparison status
- Qwen2.5-0.5B: 0/1 valid via orchestrator, 2/2 direct (n small, variance high).
- Stronger local candidates (Qwen3-1.7B/2B, Qwen2.5-Coder-1.5B/3B, SmolLM2-1.7B,
  Phi-3.5-mini, Gemma-2-2B): assessed in MODEL_BENCHMARKS.json for RAM fit;
  download+run next when RAM budget allows (host peak 1.98GB total).
