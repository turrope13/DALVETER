# Context Mode — Guide (ЭТАП010 §2)

## What was evaluated
Upstream project: `mksglu/context-mode` (https://github.com/mksglu/context-mode).

## Compatibility verdict: direct integration NOT possible in Arena sandbox
| Requirement (upstream) | Arena reality | Result |
|---|---|---|
| Node >= 24.15 (v2 uses `node:sqlite`) | Node v20.20.2 | NO |
| Hook-capable agent (Claude Code, Codex, Gemini CLI, ... 17 platforms) | Arena Agent Mode — no user-controlled hook/MCP layer | NO |
| License | **Elastic License 2.0** (not OSI; internal use allowed, no hosted service) | usable internally, but moot without platform hooks |
| Telemetry | "Zero telemetry" claim (upstream README) | — |

Conclusion (per §2 fallback clause): a **compatible local mechanism** was implemented instead — same goals (index → selective retrieval → keep big outputs out of context), zero new dependencies, zero cost.

## Local mechanism (shipped in this repo)
- `scripts/context/ctx_index.py` — builds persistent SQLite **FTS5** index at
  `~/.cache/dalveter-lab/context/ctx.db` (**outside `/var/tmp`** → survives Arena restarts):
  - source symbols (Kotlin fun/class/interface/object, Python def/class)
  - full text of tracked text files <= 256 KB (files FTS)
  - markdown docs (headings)
  - git history (last 500 commits, batch, no checkout)
  - branches (1045 refs, for-each-ref, batch)
  - CI receipts (receipt branch history)
- `scripts/context/ctx_query.py` — selective retrieval:
  - `search <q>` — FTS5 BM25 across files/symbols/docs/commits with snippets
  - `sym <name>` — exact symbol → path:line
  - `file <path> [--range A:B|--head N]` — selective read, never whole files
  - `log <path> [--markers]` — extracts only significant lines (e:, FAILED, exceptions...)
  - `receipts --last N` — compact CI history
  - `stats` — index inventory

## Index (2026-12-23, head `8c79c6d1a`)
- symbols 9563 · docs 1739 · files 1799 · commits 500 · branches 1045 · DB 26 MB

## Usage in this workflow
1. After restart: index persists; rebuild with `ctx_index.py` (~30 s).
2. Never cat multi-MB logs — `ctx_query.py log --markers`.
3. Never read whole screens/files — `file --range`.
4. CI history — `receipts`, not fetch+display of full receipt texts.
