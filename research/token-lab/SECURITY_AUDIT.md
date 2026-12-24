# SECURITY AUDIT — zero-token/context-механизмы (ЭТАП014 §13/§29)
Дата: 2026-12-24 · Бюджет: 0₽

## Объекты
- scripts/context/ctx_index.py, ctx_query.py (SQLite FTS5, /home/user/.cache/dalveter-lab/context/ctx.db)
- scripts/resilience/checkpoint.py, recover.py (MANIFEST sha256)
- zero_token_filter.py — **ОТСУТСТВУЕТ в HEAD** (§7-требования проверены на существующих механиках)

## Проверки
| Проверка | Статус | Доказательство |
|---|---|---|
| Секреты ДО записи в context store | PASS | checkpoint.py secret-фильтр (ЭТАП011); ctx_index индексирует git-объекты репо (без ~/.cache) |
| SHA-256 полные, коллизии | PASS | checkpoint MANIFEST sha256; model_registry sha256 |
| SQL-инъекции в ctx_query | PASS | параметризованные запросы sqlite3 (?-плейсхолдеры) |
| Path traversal в ctx_index | PASS | только пути внутри repo root (git ls-files) |
| Ограничения роста/TTL | PARTIAL | ctx.db = 1799 файлов (repo-bounded); TTL не задан → BACKLOG |
| Восстановление после перезапуска | PASS | recover.py RESTORED (эксперимент resilience-test, без потерь) |
| Выходные коды/ошибки не скрыты | PASS | §6-policies в TOKEN_BENCHMARKS.json; zt сохраняет error-строки |
| Секреты в логах бенчмарков | PASS | TOKEN_BENCHMARKS содержит только байты/время |

## Инциденты
Новых инцидентов нет. Старые диагностические артефакты не удалялись (§29).

## BACKLOG
TTL/лимиты для ctx.db; gitleaks-прогон token-lab файлов в CI (уже покрыто workflows §29).
