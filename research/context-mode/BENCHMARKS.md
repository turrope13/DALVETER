# Context Mode — Benchmarks (ЭТАП010 §2)

Methodology: byte-size of text transferred, measured directly (`wc -c` / `len(stdout)`).
**No token counter is available in this environment → no token or % savings claims beyond measured byte ratios below.**

## Measured cases (2026-12-23)

| Case | Raw path (without ctx) | With ctx | Measured |
|---|---|---|---|
| Gradle-style log triage (6400-line synthetic log, 400 real `e:` errors) | full file into context: **238,669 B** | `ctx_query.py log --markers` | **2,400 B shown (1% of raw)** |
| Symbol lookup (`HomeStatusRow`) | open `Screens.kt`: **166,110 B** | `ctx_query.py sym` | **60 B** |
| CI receipt history (12 runs) | fetch + print 12 full receipts (~12 x 3 KB) | `ctx_query.py receipts --last 12` | ~1 line/run (tests/failures/lint only) |
| Branch inventory (1045 refs) | for-each-ref full output | stored as table; query on demand | 1045 rows indexed once, 0 B until queried |

## Index cost (one-time, persistent)
- Build: **~30 s**, DB **26 MB** at `~/.cache/dalveter-lab/context/ctx.db` (outside `/var/tmp`, survives restarts)
- Rebuild after restart: same command; no network.

## Honest limits
- Ratios above are for the demonstrated operations only; they are not a global "context savings %".
- Upstream context-mode claims (98-99%) are **their** numbers, not ours — not adopted.
