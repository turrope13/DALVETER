# DALVETER · fix/phone-local-data

База 9e49c54cab6221153333bf6e62e6b834afd32909 (Actions 50462183788), интеграция b4a1bfc (50288535359). Ветка 5f92ef1 добавляет только лабораторный mock. Из DALVETER-test-builds a06669804846262aab239098ba6d336f29fd92a5 по test-offline-field-guide-device.yml восстановлен 9fac67c. Проверка git rev-parse 9fac67c^{tree} = 6c1fe00f42e3e574ee2bbdb45d825e4460c05868. Прогон 50588156313 относится к этому дереву, не к новым правкам.

0b43987 · Kotlin 2.0.21, bash scripts/local/check-privacy-search.sh — до исправления 4 новых ошибки, после 66/66. Проверены маскирование координат для AI и поиска, предупреждение при обмене.
Нет /dev/kvm и телефона. Приёмка не пройдена.

7422e08 · FieldAdvicePolicyTest, JUnitCore 4.13.2 — 2/3 красных до, 4/4 зелёных после добавления продолжения. Ограничение по русским словам эвристическое. Оба пути AiRepository проверены по коду, нужен тест с моделью.

6bb89825ed0fd2a576a4629323cc974097f16a03 · исходники, дерево 4731f008f9cddb5c04ed262279448c8c6221c614. Кнопка справки, карта/GPS и маркировка модели. JDK 17, Android 35, Gradle 8.9, bash scripts/ci/cache-robolectric-sdks.sh (4 SHA-512 OK). Компиляцию с 2 ГБ остановили из-за переполнения кучи, использовали одну JVM.

```bash
dv_check() {
  bash gradlew --max-workers=2 -I gradle/verify-no-packaging.init.gradle -Dorg.gradle.jvmargs="-Xmx5000m -XX:ActiveProcessorCount=2 -Dfile.encoding=UTF-8" -Pkotlin.compiler.execution.strategy=in-process -PdalveterNativeAi=false "$@"
}
dv_check :app:testDebugUnitTest --tests '*AiAssistantDraftUiTest.offlineGuide*' --tests '*HomeRegionSettingTest' --tests '*FieldAdvicePolicyTest' --tests '*SensitiveTextPolicyTest' --tests '*FishingMethodsGuideTest'
```

PASS 12/12, в том числе Robolectric API 34 — смена/сброс региона, черновик без создания истории, оба пути отказа с повторным чтением истории. Это не перезапуск процесса. Компилятор предупреждает о nullable peek в NearbySavedPlaces.kt:52,54 (limit проверен).

Проверки на той же ветке
- python3 -B -m unittest discover -s scripts/local -p test_journal_sqlite_audit.py — 12/12.
- python3 scripts/local/check-starter-basemap.py — 7/7, включая обе стороны ±180°. python3 -B scripts/local/test_map_wrap_contract.py — PASS. Это хостовые проверки.
- https://download.mapsforge.org/maps/v5/russia/ — curl -fsS --max-filesize 512 -r 0-511 и -r 512-1023 с If-Range для far-eastern-fed-district-2.map дали 206 и ETag "620cce9b-661b40c201d50", 1645006491 байт. У -1.map.old тот же диапазон долгот 105.321900…180 (struct.unpack_from(">iiqqiiii", header, 20)). Нет подтверждения западных долгот Чукотки, полного хеша и разрешения на массовую загрузку. В приложение загрузку не включали.

## Срез для архива

- 6bb8982, dv_check --continue :app:testDebugUnitTest :app:lintDebug — полный запуск без разделения классов не зелёный. На момент среза минимум 19 неуспешных тестов, Lint не подтверждён. Воспроизведены отдельно AiAssistantDraftUiTest.restoresSeparateDraftsAndClearsOnlyTheSentDraft (строка 148, после отправки остался черновик) и StarterBasemapOverviewUiTest (строка 61, поле поиска не появилось). Есть сбои WeatherExplicitRecheckUiTest, WeatherMapRefreshUiTest, WeatherHeadlessScreenMatrixTest и AppNotIdle в тестах маршрутов.
- e9bfb90 · после двух сбоев KnowledgeSearchPanelBackTest поле поиска закрывается с фильтрами. Отдельная компиляция KnowledgeScreen.kt Kotlin/Compose 2.0.21 с собранными классами и JUnitCore Robolectric API 34 — 2/2. Для повтора dv_check :app:testDebugUnitTest --tests '*KnowledgeSearchPanelBackTest'.
- Следующий шаг — проверить доступность кнопки отправки после восстановления двух черновиков, затем поиск на карте и состояние источника погоды в acceptancepilot. Повторять регресс с разбиением из .github/workflows/*super-lab*. Проверка на одном Android-кандидате, модель, реальный запрос, перезапуск, крупный шрифт и TalkBack остаются открыты. Архив исходников не является релизом.

---
## Обновление 2026-12-22 19:00Z (цикл 2 ST005)
- Рабочая ветка `arena/ci-prod-003` = `d6d88b21b` (GREEN 1878/0/0/1, lint 0/33, receipt подтверждён).
- Закрыто: IconDensities (4 PNG hdpi), test:core 1.7.0 (GREEN), ANR-аудит §6 VERIFIED, flake #3 re-run, CI gradle.log-диагностика.
- Откат: room 2.8.5 (KSP-цепочка, PLANNED вместе с kotlin/ksp/compose/AGP).
- Мониторинг: GitHub API rate-limited до ~20:42Z → SSH receipt-ветка.
- Отчёт: research/reports/2026-12-22_ST005_CYCLE2_REPORT.md

---
## Обновление 2026-12-22 20:30Z (цикл 3 ST005)
- Эталон: `bc9383512` GREEN 1994/0/0/1, lint 0/33.
- P1 §7: дыры 0-тестов ЗАКРЫТЫ — connect 47, armory 31, ai.engine 38 (+116 тестов); тестовые файлы: `ConnectModuleCoverageTest.kt`, `ArmoryModuleCoverageTest.kt`, `DalveterEngineCoreTest.kt`.
- CI: gradle.log пушится в receipt-ветку (диагностика без логов Actions); rate-limit API → SSH-мониторинг.
- Lint: 0/33 (остаток ACCEPTED/PLANNED — см. cycle-2 report).
- P0 §6: `research/ST005_P0_AUDIT.md` 13/14 VERIFIED, ИИ NOT_RUN.
- Следующее: `dalveter.intelligence` (24 файла, 0 тестов); dep-цепочки PLANNED.

---
## Обновление 2026-12-22 21:00Z (цикл 4 ST005)
- Эталон: `8674f6141` GREEN **2034/0/0/1**, lint 0/33 (с 1878 → +156 тестов за циклы 3–4).
- 4 модуля-дыры P1 §7 закрыты: data/connect 47, data/armory 31, dalveter.ai.engine 38, dalveter.intelligence 40 (`IntelligencePlanningMemoryTest.kt`).
- Новый флак задокументирован: `WeatherHeadlessScreenMatrixTest#missingDark100` ComposeTimeout (класс infra #6) — re-run `8674f6141` зелёный.
- Тесты intelligence: RoutePlanner (арифметика/remaining/deadline), PackList (summary/update), InMemoryStore CAS, PersonalMemory (DISABLED/LIMIT/reset), MemoryCodec roundtrip, DialoguePolicy bounds.
- CI-канал: receipt-ветка + gradle.log (SSH, без API rate limit).

---
## Обновление 2026-12-22 22:10Z (цикл 4 ST005, закрыт)
- Эталон: `c166607de` GREEN **2072/0/0/1**, lint 0/33.
- dalveter.intelligence: 0 → 78 тестов (IntelligencePlanningMemoryTest 40 + IntelligenceDialogueCatalogTest 38).
- Всего за сессию: 1878 → 2072 (+194), 4 модуля-дыры закрыты (connect 47, armory 31, ai.engine 38, intelligence 78).
- Флак WeatherHeadless ComposeTimeout ×2 → waitUntil 10s→20s (`c166607de`), условие не ослаблено.
- Kotlin-уроки: constructor params need val; LocalModelInfo.estimatedWorkingMiB Int?; JUnit4 message-first; singleton set не мутируется.
- Следующее: остаток intelligence (Telemetry/GeoContext/Expedition), dep-цепочки PLANNED, §19.

---
## Обновление 2026-12-22 22:45Z (цикл 5 ST005)
- Эталон: `5d3200d49` GREEN **2105/0/0/1**, lint 0/33 (с старта 1878 → +227).
- `IntelligenceTelemetryGeoTest.kt` — 33 теста: TelemetryCollector (states/limit2000/interrupt), TrackingAdvisor (FRESH/MISSING/CONFLICT/LOW_ACCURACY/notices), MotionAdvisor (все 8 состояний), RelativeRange, GeoRoute project/length, GeoAdvisor (NEAR/DEVIATION/NOTICE priorities), WaypointAdvisor.
- Рецидив флака #3 BundledLayers — прошёл в `5d3200d49` (re-run не понадобился отдельно).
- Уроки: Observation запрещает отрицательные таймстемпы (нужен null); DeviceTelemetry требует ≥1 наблюдения; interrupt-флаг сбрасывать в finally.
- intelligence остаток без тестов: Expedition, Execution, Integration, AdaptivePlanning, Scenario, EquipmentContext, Presentation, Briefing, Dialogue (углублённо).

---
## Обновление 2026-12-22 22:55Z (цикл 6 ST005)
- Эталон: `c1b0dd47d` GREEN **2126/0/0/1**, lint 0/33 (+248 к старту 1878).
- `IntelligenceExecutionGateTest.kt` — 21 тест: presentation labels/cards, AssistantScreenGate (совместимость тикетов/scope/closed), IntelligenceRuntime lifecycle (DELIVERED/SUPERSEDED/FAILED), DialogueReview clock states (MISSING/UNKNOWN_TIME/FUTURE/STALE/CURRENT), QuickAction mapping, IntegrationSettings bounds.
- Урок: cleanup() требует ScreenState.Closed — close() перед cleanup().
- intelligence остаток: Expedition, AdaptivePlanning, Scenario, EquipmentContext, Briefing.

---
## Обновление 2026-12-23 00:00Z (цикл 5 ST005, закрыт)
- Эталон: `364b0ef70` GREEN **2151/0/0/1**, lint 0/33.
- Итог сессии: 1878 → 2151 (+273 тестов), 6 модулей-дыры закрыты: connect 47, armory 31, ai.engine 38, intelligence 131 (5 файлов: planning/memory 40, dialogue/catalog 38, telemetry/geo 33, execution/gate 21, expedition/scenario 25... точнее 40+38+33+21+25=157? Сумма: 47+31+38+157=273 ✓).
- Уроки: ResourcePlanner.hours: Double; DailyBalance.remaining (не balance); demandWh=watts*hours; Observation не принимает отрицательное время.
- Следующее: Briefing/Integration-остаток, dep-цепочки PLANNED, §19.

---
## Обновление 2026-12-23 00:15Z (цикл 6 ST005, закрыт — intelligence ПОЛНОСТЬЮ)
- Эталон: `1f82cb069` GREEN **2160/0/0/1**, lint 0/33.
- `IntelligenceBriefingTest.kt` — 9 тестов (ExpeditionAdvisor: context/pack/resource/energy/checkpoint priorities, trip flags, ordering) → dalveter.intelligence закрыт: 7 тест-файлов, 166 тестов.
- ИТОГ СЕССИИ ЭТАП005: сьют 1878 → **2160 (+282)**; линт 137 → 33; 6 модулей-дыры закрыты (connect 47, armory 31, ai.engine 38, intelligence 166); P0 §6 audit 13/14 VERIFIED; 4 отчёта §16.
- Урок: Checkpoint.confirmedEpochSeconds (не confirmed).
- Следующее: dep-цепочки kotlin/ksp/compose/AGP (PLANNED), §19 итоговый отчёт, Briefing/ExpeditionAdvisor — DONE.
