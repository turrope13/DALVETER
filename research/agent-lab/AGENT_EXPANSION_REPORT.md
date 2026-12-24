# AGENT EXPANSION REPORT (ЭТАП012 §3)

Date: 2026-12-24 · Budget: 0 RUB · Prior limit accepted: **1 AI agent (Arena session)**

## What was researched
18 external agent platforms (see EXTERNAL_AGENT_MATRIX.json for full fields):
Qwen Code, OpenCode, Goose, Cline, Roo Code, Aider, OpenHands, SWE-agent,
AutoGen, Microsoft Agent Framework, AG2, CrewAI, LangGraph, Pydantic AI,
Smolagents, Google ADK, Ollama, llama.cpp — URLs/licenses/modes verified via
current web sources (Nov–Dec 2026 releases).

## Key facts
- Free framework ≠ free model. Cloud agents need paid keys (forbidden §29).
- Qwen Code free OAuth tier **discontinued 2026-04-15**.
- AutoGen is legacy (repo now declares CC-BY-4.0 docs license); successor =
  Microsoft Agent Framework (hierarchical subagents ≤5 levels) — but targets
  cloud models.
- Aider pins `numpy==1.26.4` → no Python 3.13 wheels → **not installable** in
  this sandbox (py3.13 only).
- The only fully-free real-agent path = **local model endpoint + free CLI agent**.

## Experiment (attempted end-to-end)
1. **Model restored**: qwen2.5-0.5b-instruct-q4_k_m.gguf → HOME (JuiceFS,
   survives wipes this time), sha256 `74a4da8c…d7a9db` MATCHES stage-009 evidence.
2. **llama.cpp rebuilt** (pin c07d437b) in HOME → llama-server runs
   (health ok, chat completion "OK", ~300MB RAM, port 8081).
3. **Agent installed**: OpenCode 1.19.6 (MIT) via npm to ~/.npm-global
   (workarounds: XDG_CONFIG_HOME because /home/user/.config is a root-owned
   non-directory file; glibc binary package instead of musl).
4. **First run failed**: `Unsupported param: tools` — pin c07d437b (2025-01-08)
   predates llama-server tool-call support (`--jinja` flag absent).
5. **Fresh build done** (separate dir, pin untouched) → tools+jinja work
   (verified: model returned a correct tool_call).
6. **Experiment COMPLETED**: OpenCode executed two independent tasks against
   the local endpoint — greet.py and stats.py — both verified by assertions
   (2/2). First run at -c 4096 failed with ContextOverflow (agent prompt
   ~7.4K tokens) → restarted server at -c 16384 → success.
7. Measurements: see AGENT_RUNTIME_BENCHMARKS.md (RSS 716MB, 105–193s/task,
   0 RUB, max 1–2 concurrent agents RAM-bound).

## Resource/cost measurements so far
- Disk: model 491,400,032 B; builds ~1.5GB total in ~/.cache/dalveter-lab.
- RAM: server ~300MB; available during run ~1.3GB (measured).
- Cost: **0 RUB** (local inference only, no API keys, no auth).

## Verdict
- **Additional REAL AI agent: ACHIEVED (1 external agent, OpenCode+local model,
  0 RUB, fully verified).** Not fabricated: real LLM inference, real tool loop,
  real files created and asserted.
- Scaling: RAM-bound (server 716MB + agent) → 1–2 concurrent agents max on this
  host; license/auth never blocked us. No artificial cap imposed beyond hardware.
- Model policy (§4): qwen2.5-0.5b labeled as TEST model everywhere; not claimed
  as a strong coding agent. Stronger local models require more RAM than this
  sandbox has; cloud/paid models forbidden (§29).
- Arena session itself remains 1 orchestrating agent (accepted §2 of 012);
  the external agent runs as a separate OS process for independent tasks.
