# DALVETER · ЭТАП018 — Отчёт сессии «PRODUCT ACCELERATION, COMPILATION QUALITY & PREMIUM FIELD EXPERIENCE»

**Дата:** 2026-12-24 (Europe/Moscow) · **Ветка:** `arena/ci-prod-003` · **Worktree:** `/home/user/dalveter-wt/base-f8dc`
**Бюджет:** 0₽ · **ИИ:** только Arena Agent Mode (доп. ИИ/сабагенты не использовались)

---

## 1. Итог одним абзацем

Сессия закрыла P0/P1-очередь интеграции (§28): **P0 pending = 0 (47/47), P1 pending = 0 (52/52)** — 46 P0 и 45 P1 верифицированы как ALREADY_INTEGRATED по содержимому, 1 P0 + 8 P1 портированы, 3 P1 отложены по §42, 3 P1 — UNVERIFIED_HELD по дизайну. Пройден обязательный серия CI #133–#157 с зелёными кандидатами `c4d4211eb` (#139) и `8ebdaef93`/`f3a0384e4` (2216/0). §8 (BundledLayers ≥5 повторов) ВЫПОЛНЕН. Внедрены: WCAG-контраст-тест (§12) с честной находкой и фиксом токенов, копирование результата измерения + «1-я от GPS» (§11), import-прогресс карт (§20), FieldMode-брифинг (§22), скриншоты §26 (15 PNG опубликованы), measure-fallback-честность. Опубликовано ~25 коммитов, все запушены.

---

## 2. Серия CI (k2-test-lint, receipt → ветка `arena/ci-receipts`)

| Run | SHA | Результат | Примечание |
|---|---|---|---|
| #133 | `23c00515e` | 🟢 2208/0 | предыдущая база |
| #134–#138 | — | 🔴 | 5 последовательных compile/test-классов (см. FAILURE_REGISTRY) |
| #139 | `c4d4211eb` | 🟢 **2210/0** | зелёный кандидат; shots #32 SUCCESS (12 PNG) |
| #140 | `a841f4233` | 🔴 8 compile-ошибок | CoordinateValidator-пакет, java.time, @Composable-in-Canvas, height-импорт |
| #141 | `b73005210` | 🔴 compile | DateTimeFormatter = `java.time.format`, дубль импорта |
| #142 | `5026419a6` | 🔴 2 tests | measure-тесты (starter-overview fallback); compile ПРОШЁЛ |
| #143 | `25744e77f` | 🟢 **2214/0** | measure-fallback фикс |
| #144 | `54987ef3c` | 🔴 1 test | flaky `WeatherHeadless#missingLight100` (1/5, registry) |
| #145 | `5e65056e6` | 🟢 **2214/0** | → §8 серия 5/5 ВЫПОЛНЕНА |
| #146 | `828a52a9d` | 🟢 **2216/0** | +2 контраст-теста (упали: Compose-idle) |
| #147 | `9b1004d33` | 🟢 2216/0 | docs |
| #148 | `0f41ed775` | 🔴 2 tests | DikoraContrastTest: DikoraTheme-motion не даёт idle в Robolectric |
| #149 | `3dcfabe11` | 🔴 2 tests | **честная находка §12**: outlineVariant 1.86/2.40 < 3.0 |
| #150 | `3c0577791` | 🟢 **2216/0** | токены исправлены (3.03/3.15), пороги не тронуты |
| #151 | `8db1e9f92` | 🟢 2216/0 | docs (image-hardening triage) |
| #152 | `2e9e40494` | 🟢 2216/0 | docs |
| #153 | `8ebdaef93` | 🟢 **2216/0** | track-deletion guard port |
| #154 | `bc75c511c` | 🔴 1 test | flaky `performMeasureAndLayout` race (docs-only push; registry) |
| #155 | `f3a0384e4` | 🟢 **2216/0** | P1 pass 2-4 |
| #156 | `f5369276f` | 🔴 2 tests | warning-тест: начальное чтение не доходит до provider (см. ниже) |
| #157 | `d37e39837` | 🔴 2 tests | ошибка сменилась: tap меню вне окна 320×480dp/200% |
| #158 | `59f5195d4` | 🟢 **2219/0** | фикс warning-теста: реальный recheck-путь (fetchForecast → provider) |

**Shots-workflow:** #32, #37, #38, #39 = SUCCESS → ветка `arena/ui-screenshots`, `runs/828a52a9d` = **15 PNG** (home/places/weather/night/gear/… + `weather-hourly`, `places-night`, `places-measure-unavailable`). Measure-панель/точки = BLOCKED на Robolectric (нет `MapBasemapAvailability.Available` → честный fallback-кадр опубликован; устройство/новые APK — §42).

---

## 3. Выполненные разделы §43

- **§8 BundledLayers: ВЫПОЛНЕНО** — ≥5 целевых повторов (#139/#142/#143/#144/#145 PASSED; диагностика toolbarCount/attached/visibleMapViews не сработала — тест стабилен). Таймауты/проверки НЕ ослаблялись.
- **§9 measure:** панель (вкл/точки/сегменты/сумма/undo/сброс/замкнуть), `places-measure-unavailable` fallback, точки ≠ POI.
- **§10 площадь:** `OfflineGeodesy.polygonAreaMeters2` с **Δλ-wrap** (антимеридиан без wrap = 179× ошибка — python-эталон подтвердил), `closedPerimeterMeters`, `OfflineGeodesyTest`.
- **§11 UI:** единицы м/км/м²/км² (форматчики), азимут (`cardinalDirection` в карточке места), координат-копирование, **НОВОЕ:** копирование результата измерения + кнопка «1-я от GPS» (привязка первой точки к `mapUserPosition`).
- **§12 визуал/контраст:** `DikoraContrastTest` (13 пар × light/dark, чистый JVM) → честная находка `outlineVariant` 1.86/2.40 → фикс токенов `#87968A`/`#647A6B` = 3.03/3.15 (WCAG non-text ≥3:1). Пороги НЕ ослаблялись.
- **§13 TemperatureChart:** разрывы не соединяются, `contentDescription` ≠ Canvas-only.
- **§15 Wind:** `WindIndicatorCard` («откуда дует»), `windFromLabel8`.
- **§20 Offline:** аудит — каталог карт полон (import/verify/activate/deactivate/**remove**/recovery), OfflineCenterScreen (997 строк), тесты `OfflineMapCatalog/Coverage/IndexIntegrity`; **НОВОЕ:** видимый прогресс импорта .map (indicator + «Импортируем…»).
- **§22 FieldMode:** **НОВОЕ:** карточка «Сводка выезда» — facts/calculations/statuses из существующих plan-place-weather-gear данных + дисклеймер «не официальный источник», без дублей подсистем.
- **§23 Native AI:** интеграция полна — JNI/CMake/NDK (arm64-v8a), SHA-256 (`AiModelFileIntegrity`), `ModelVerificationCache`, GGUF import progress, cancellation-тесты.
- **§26 скриншоты:** тесты places-measure-mode/points, weather-hourly, places-night; каталог `VISUAL_CATALOG.md` обновлён по runs/c4d4211eb и runs/828a52a9d; BEFORE/CURRENT + статус-таблица measure-кадров.
- **§28 интеграция: ВЫПОЛНЕНО** (см. §4 ниже).
- **§32 FAILURE_REGISTRY:** +3 записи (#140 compile-класс, flaky WeatherHeadless 1/5, performMeasureAndLayout race).

---

## 4. §28 — Триаж очереди P0/P1 (главный результат сессии)

**Метод:** верификация ПО СОДЕРЖИМОМУ (byte-идентичность файлов, presence-guard'ы, сигнатуры функций, наличие тестов) — НЕ `git cherry`.

**Ключевой методический вывод:** `git cherry HEAD 4c416de91` дал 35/35 «+» («не интегрировано») при фактической полной интеграции — код переезжал между файлами. **patch-id ≠ содержимое; выборка ≠ полнота (§27/§28).**

| Итог | P0 (47) | P1 (52) |
|---|---|---|
| ALREADY_INTEGRATED (с proof) | 46 | 45 |
| PORTED (пробел найден и закрыт) | 1 (track-deletion guard `d18902659`) | 8 (warning-тест, probe-тест+diagnostics-ветка, diagnostic-скрипты, emulator Back 19/20, 5 evidence-отчётов) |
| DEFERRED_BY_POLICY_42 | 0 | 5 (Super Lab coordination: orchestrator/providers — координация агентов/provider-API противоречит §42) |
| UNVERIFIED_HELD (по дизайну, §35) | 0 | 3 (GPS v3, Weather freshness, touch observer — source-ветка сама хранила их как unverified) |

**Закрытые кластеры:** image hardening (JpegExportHeader 147=147, Bounded/Bmp/Png/ExportHeader идентичны, 72/72 branch-тестов), offline knowledge smoke (15 heads, `MAPSFORGE_PREFIX_BYTES`), dot-restore/GEAR (`8fa600511` + `BackupGearWriteReceiptTest`), backup preview/journal/SAF (`unrecognisedCoverage`, `Conflicting restore journal records`, `BackupDocumentInput` 105>63), diary finish draft / fish inputs / planner resource drafts / community editor recovery / AI model I/O cancellation, WebP bitstream (`verifyLossyWebp`×6), Encyclopedia scroll, map import budget, GPS durable point, dateline `rendererCoordinates`, weather clock/last-good/future-dated, Unicode coordinates `[\s\p{Zs}]`, RouteReferenceSession, journal duration precision, offline pager a11y, KML preview, planner route owner, Route Studio a11y, reading queue.

---

## 5. Портированные пробелы (единственные реальные gaps)

1. **track-deletion guard** (`d18902659`): `else if (message != "Локальный трек удалён.")` в TrackRecordingPanel + `waitUntil` перед подтверждением удаления в тесте.
2. **WeatherForecastWarningCompactUiTest** (`7ad73a7ce`): warning unclipped при 320dp/200% шрифт; секционные теги уже существуют (`dvTestTag` line440). **Корневая причина #156/#157 (доказана сравнением с веткой-источником):** source-branch `rememberForecast` всегда зовёт `fetchForecast` (provider → Unavailable(warning)), а наш main при refresh=0 зовёт `readStoredForecast` → «Сохранённого прогноза…», provider не вызывается — warning недостижим без recheck; авто-выбор места (WeatherScreen:240) работает, тапы меню были лишними и падали вне окна. Фикс `20c1d2677`: секция → waitUntil кнопки «Проверить обновление прогноза» → click → fetchForecast → provider → warning. Guard `storage.update(error)` сохранён.
3. **StarterMapTargetPointerProbeTest + MapToolbarTouchDiagnostics** (null-safe ветка, default null → без наблюдателя прод-поведение не меняется) + `map_search_single_tap.py`.
4. **emulator_smoke.py:** `returned_to_map` + checks 19/20 (Android Back: Знания → Карта); `test_emulator_smoke.py` exit 0.
5. **5 evidence-отчётов** research/reports (map host proof, offline map readiness, optional-provider opt-in, home weather truthful, agent_queue_example.json).

---

## 6. Регрессии precheck (§5 «Compose compilation quality engine»)

- Детект `@Composable`/`MaterialTheme` ВНУТРИ `Canvas`/`drawWithCache`-лямбд = FAILURE (регрессия CanvasLeak ✓).
- Детект дублей импортов = FAILURE (поймал класс #141).
- tree-sitter: catch-нормализация `_ts_parse`; trailing-lambda callee во вложенном `call_expression`; `open` = modifier-keyword.
- precheck ≠ компиляция (ловит syntax/scope, не типы) — подтверждено на #137/#138/#140.

---

## 7. Известные flaky (не ослаблялись)

| Тест | Падения | Класс |
|---|---|---|
| `WeatherHeadlessScreenMatrixTest#missingLight100` | 1/5 (#144) | Robolectric NATIVE-graphics timing под нагрузкой; fresh-вариант того же show() проходил |
| `OfflineCenterMapSelectionUiTest#noSelectionKeepsTheNoSelectionStatus` | 1 (#154) | `performMeasureAndLayout during measure` — test-infra race; docs-only push не влиял |

Правило: без увеличения timeout, без отключения; при ≥2/5 — отдельная диагностика.

---

## 8. Статус на конец сессии

- **GitHub:** remote `arena/ci-prod-003` = `59f5195d4` — **#158 GREEN: 2219/0, lint 0/33** (warning-тест починен). Зелёный кандидат = `59f5195d4` (перед `f3a0384e4`/`8ebdaef93`).
- **Зелёные кандидаты:** `59f5195d4` (#158, latest), ранее `f3a0384e4`/`8ebdaef93` (2216/0, lint 0/33) — #155/#153; #156/#157 красные = warning-тест (root cause найден, фикс зелёный в #158).
- **Очередь:** P0 = 0 pending, P1 = 0 pending (P2/P3 — не триажились в этой сессии).
- **§26:** measure-панель/точки ждут Android-среду (§42: без APK-разрешения — BLOCKED); остальные 15 кадров опубликованы.
- **Дальше:** §41-I Offline / §37-функция / P2-очередь.

---

## 9. Где лежат артефакты

| Артефакт | Путь |
|---|---|
| Матрица готовности (§36) | `research/DALVETER_RELEASE_READINESS_MATRIX.md` |
| Очередь интеграции (§28, все proof) | `research/integration-lab/INTEGRATION_QUEUE.json` |
| Визуальный каталог (§26) | `research/design-lab/VISUAL_CATALOG.md` |
| Реестр отказов (§32) | `/home/user/dalveter-infra/FAILURE_REGISTRY.md` (вне git) |
| Скриншоты | ветка `arena/ui-screenshots`, `runs/<sha>/` |
| Receipts CI | ветка `arena/ci-receipts`, `receipts/receipt.md` |
