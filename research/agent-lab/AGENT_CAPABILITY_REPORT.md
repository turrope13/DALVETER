# AGENT CAPABILITY REPORT (ЭТАП011 §6)

Date: 2026-12-23 · Session: Arena Agent Mode on `arena/ci-prod-003`

## What was checked
1. **This session's actual toolset** (authoritative): file/workspace tools, bash/process tools,
   web search/fetch, image generation, speech (`add_voice`/`generate_speech`), `ask_user`,
   connector tools (dropbox, figma, gmail, google_drive), GitHub via SSH/REST from bash.
2. **Arena documentation** (help.arena.ai "How to use Agent Mode"): Agent Mode = one orchestrator
   model per session, single-threaded, built-in tools (bash, web, fetch, files); model identity
   not revealed; platform may switch models on failures.
3. **Third-party docs** (qwenlm.github.io/qwen-code-docs "Agent Arena"): subagents / Agent Team /
   Agent Arena are **Qwen Code CLI** features — a different product, not available in this session.

## Available mechanisms (verified in this session)
- 1 orchestrating AI agent (this session) — the only AI agent.
- Background OS processes (`start_process`) — NOT AI agents.
- GitHub Actions jobs — NOT AI agents (CI parallelism; note: `cancel-in-progress: true` on
  validation workflows — successive pushes cancel in-flight runs).
- Parallel shell/python scripts — NOT AI agents.
- Connected apps (Dropbox/Figma/Gmail/Google Drive) — data connectors, NOT agents.

## Missing mechanisms
| Mechanism | Status |
|---|---|
| Subagent spawn tools | NOT exposed in this session's toolset |
| Parallel Agents / Agent Teams | NOT exposed |
| Task delegation API | NOT exposed |
| Model selection per task | NOT exposed (platform assigns; identity not disclosed) |
| Reasoning-level controls | NOT exposed as tools |
| MCP server registration by agent | NOT exposed (platform-level only) |

## Requiring owner action / other products / payment
- Several parallel Arena sessions = owner's browser sessions (manual; not attempted).
- Qwen Code subagents/Agent Arena = separate CLI product (owner install decision; not attempted).
- Paid agent fleets / Work / Codex = forbidden by §29.

## Conclusion
**Actual maximum concurrent AI agents in this environment: 1 (this session).** Subagents: 0.
Reported separately from processes/jobs/scripts per §2.
