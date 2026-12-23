# Context Mode — Compatibility Report (ЭТАП010 §2)

| Check | Result |
|---|---|
| Project activity | Active (v2.2.22 tags, docs updated Dec 2026) |
| License | **Elastic License 2.0** since 2026-03-03 (was MIT). Internal use permitted; not OSI-open-source; forbids offering as hosted service. Noted for §22 license compliance: we do NOT vendor this code. |
| Requirements | Node >= 24.15, npm global install, one of 17 hook-capable agents |
| Arena Node | v20.20.2 → upstream v2 cannot run (`node:sqlite`) |
| Arena agent hooks | No user-controlled PreToolUse/PostToolUse/MCP layer in Arena Agent Mode → upstream core feature (sandboxing tool output via hooks) cannot attach |
| npm availability | npm exists but installing the global CLI would provide no benefit without hooks |
| Security review of upstream design | Hooks observe all prompts/tool results; SQLite session DB on disk. Acceptable for local use, but unusable here without hooks. Zero-telemetry claim is upstream's. |
| Decision | **Do not install.** Implement local compatible mechanism (see CONTEXT_MODE_GUIDE.md). |
| Paid products | Context Mode Platform ($20/seat/mo) — NOT used (§21 budget 0 RUB) |
