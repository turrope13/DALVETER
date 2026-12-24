# ARCHIVED / INACTIVE (ЭТАП014 §2)

Status as of 2026-12-24: **agent infrastructure is ARCHIVED and INACTIVE
by owner directive (ЭТАП014).** Do not relaunch without explicit owner permission.

What is archived (sources/reports preserved in this directory):
- EXPERIMENTS: OpenCode 1.19.6 runs, llama-server shared-inference (np2),
  Qwen2.5-0.5B benchmarks, scaling matrix, mini_agent.py, orchestrator suite
  (scripts/agent-lab/), EXTERNAL_AGENT_MATRIX, AGENT_EXPANSION_REPORT,
  AGENT_RUNTIME_BENCHMARKS, CODING_BENCHMARK, MODEL_BENCHMARKS, SKILLS_LIBRARY.
- STOPPED PROCESSES (2026-12-24 08:30 UTC): llama-server → DOWN;
  opencode → none running. RAM freed: MemAvailable 627MB → 1321MB (+694MB);
  load avg 1.74 → 0.33.
- NOT relaunched: no external AI agents, no subagents, no shared-inference
  experiments (§2 ЭТАП014).

Still active and explicitly NOT covered by the ban:
- Local AI *inside the DALVETER app* (Native AI / Intelligence, §24) — continue.
- Deterministic scripts, compilers, analyzers, parallel processes, GitHub Actions.

Where things live (for reference only):
- Scripts: scripts/agent-lab/ (orchestrator, task_queue, resource_guard,
  agent_runner, result_validator, recovery, model_registry, mini_agent).
- Binaries/models (not in git): ~/.cache/dalveter-lab/llama-fresh/,
  ~/.cache/dalveter-lab/models/*.gguf (sha256 in model_registry).
