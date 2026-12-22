# ST005 — Cycle-4 Report (2026-12-22, 21:00–22:10 UTC)

## 1. Главное: `dalveter.intelligence` — 0 → 78 тестов
| Файл | Тестов | Область | Итерации до зелёного |
|---|---|---|---|
| `IntelligencePlanningMemoryTest.kt` | 40 | RoutePlanner (арифметика, remaining/deadline-floor), PackList (summary/update/immutability), InMemoryStore CAS, PersonalMemory (DISABLED/LIMIT/reset), MemoryCodec roundtrip, DialoguePolicy bounds | 1 (`43328ab92` — упал флак погоды, сами тесты зелёные) |
| `IntelligenceDialogueCatalogTest.kt` | 38 | Assistant guard-и (emergency/sensitive/equipment/route), LocalIndex scoring (title5/tags3/excerpt1, tie→id), Discovery-синонимы, Catalog update (revision/rollback/remove), freshness, SlotSelection (парсинг+инъекции), GroundedAssistant состояния (DISABLED/NO_RUNTIME/GUARDED/MEMORY_*/RANKED/INVALID_*/CANCELLED), Dialogue-команды | 3 (`b4f8ebdb2` val-параметры → `72fdb0312` Int? → `eca871373` зелёные тесты, упал флак погоды) |

**Сьют: 1878 → 2072 (+194), failures=0, lint 0/33** (эталон `c166607de`).

## 2. Флаки
- **WeatherHeadlessScreenMatrixTest** — 2 ComposeTimeout за час (`missingDark100`, `missingDark200`): оба re-run зелёные. Причина: `waitUntil(10s)` под нагрузкой CI. **Фикс:** таймаут 10s→20s (`c166607de`), условие проверки НЕ ослаблено. Статус: закрыт как флак infra; при рецидиве — разбор глубже.
- Flake #3 (BundledLayers) — подтверждён re-run `8674f6141`.

## 3. CI-раны цикла
`43328ab92` ✗(погода-флак, тесты 40/40 OK) → `8674f6141` ✓ 2034 → `b4f8ebdb2` ✗ compile → `72fdb0312` ✗ compile → `eca871373` ✗(погода-флак, тесты 38/38 OK) → `216522953` ✓ 2072 → `c166607de` ✓ 2072 (timeout-фикс).

## 4. Уроки компиляции Kotlin (зафиксированы)
1. Параметры конструктора без `val` недоступны в методах класса.
2. `LocalModelInfo.estimatedWorkingMiB: Int?` (не Long?).
3. JUnit4 `assertTrue(message, condition)` — message первым.
4. Singleton-set из `setOf(1)` не поддерживает `clear()`.

## 5. Следующие шаги
1. Остаток `intelligence` (Telemetry/GeoContext/Expedition/Execution — без тестов).
2. Dep-цепочки kotlin/ksp/compose/AGP — PLANNED.
3. §19-отчёт по мере накопления статусов.
