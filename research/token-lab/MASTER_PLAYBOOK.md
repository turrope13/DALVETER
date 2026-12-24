# ZERO-TOKEN ULTRA ENGINE — MASTER PLAYBOOK (ЭТАП014 §4/§40-D)
Дата: 2026-12-24 · Бюджет: 0₽ · Источник: требования задания (Google Drive «Экономия токенов» недоступен → требования §4–§13).

## Принципы
1. Развивать СУЩЕСТВУЮЩИЙ Context Engine (SQLite FTS5), не дублировать.
2. net gain or no-op: если сжатие не экономит — пропускать исходный вывод (§6).
3. Никогда не скрывать errors/warnings/failed tests; exit code сохраняется (§6).
4. Обратимость — только для очищенного контекста; полные SHA-256 (§7).
5. Семантическое чтение перед большим файлом: символ→сигнатура→зависимости→диапазон (§8).
6. Не жертвовать качеством ради процентов (§12); оценки помечать как estimates.

## Рабочие уровни (L1–L9)
- L1 Project Bounds: ctx_index.py индексирует files/symbols/docs/commits/branches (1799/9563/1739/500/1045).
- L2 Instruction Compression: AGENTS.md + карточки навыков (SKILLS_LIBRARY), индекс требований.
- L3 Zero-Token Pipeline: dedup + схлопывание шаблонов + ANSI-фильтр (§6) — benchmark: git-log 0.852.
- L4 Reversible Context Store: checkpoints (scripts/resilience/checkpoint.py, MANIFEST sha256).
- L5 Semantic Navigation: ctx_query.py {search,sym,file,log,receipts,stats} — FTS5.
- L6 Structured Compression: компактные таблицы, JSON-сжатие, AST-скелеты.
- L7 Deterministic Offloading: тяжёлые проверки → CI (K2 локально не гонять, RAM guard).
- L8 Prompt Cache: стабильная часть инструкций разделена; ОБЛАЧНЫЙ кэш не утверждается (§11).
- L9 Tokenomics: TOKEN_BENCHMARKS.json — байты/время, estimates marked (§12).

## Практический цикл (§35)
restore checkpoint → зелёный кандидат → минимальный контекст через ctx_query → изменение → precheck → целевой CI (во время ожидания — независимые задачи) → отчёт.
