# INTEGRATION REPORT — Zero-Token Ultra Engine (ЭТАП014 §40-D)
Дата: 2026-12-24 · Бюджет: 0₽ · SHA: см. git log

## Интегрировано (реально работает)
1. **Context Engine V2** — SQLite FTS5: files 1799, symbols 9563, docs 1739, commits 500, branches 1045; ctx_query {search,sym,file,log,receipts,stats} — проверено живьём (search ExportImageVerifier → 2360 B контекста).
2. **Zero-Token pipeline (§6)** — dedup+шаблонная схлопываемость+ANSI; benchmarks: git-log 0.852 net gain; реальный лог 0.967 net gain; политика no-op при отрицательном gain.
3. **Reversible store (§7)** — checkpoint.py/recover.py (sha256 MANIFEST, secret-фильтр, RESTORED-тест).
4. **Бенчмарки (§13)** — TOKEN_BENCHMARKS.json: 3 реальные задачи DALVETER в режимах A/C/D.
5. **E5 image hardening (§40-E)** — 4 структурных верификатора (JPEG scan/PNG CRC32/BMP geometry/HEIF boxes) + 9 тестов → SHA 4593cb2da.

## Замеры (честные, estimates marked)
| Задача | A (raw) | C/D (engine) | ratio/verdict |
|---|---|---|---|
| git-log 2000 строк dedup | 171 279 B | 145 956 B | **0.852 net gain** |
| symbol search | grep 294 ms / 97 B | ctx 1921 ms / 2724 B | ctx = контекст для чтения (§8), grep = быстрая проверка |
| реальный GPX-лог | 892 B | 863 B | **0.967 net gain** |

## Не сделано / отложено (честно)
- zero_token_filter.py отсутствует в HEAD (§7-дефекты не воспроизводимы) → требования отражены на существующих механиках.
- L8 облачный кэш — не утверждается (§11, нет подтверждения Arena).
- Tokenomics (L9) по времени/токенам — только байты/время (токены недоступны → estimates).

## Следующие шаги
§40-F (P0/P1-интеграции) → §40-G (пакетный анализ 798 OTHER) → отчёт §37.
