# DALVETER RELEASE READINESS MATRIX (ЭТАП010 §5)

Сформировано: 2026-12-23 · обновлено 2026-12-24 (ЭТАП018) · candidate `a841f4233` (зелёный `c4d4211eb` = 2210/0, lint 0/33; скриншоты для новых функций NOT_RUN).
Статусы: VERIFIED / IMPLEMENTED / PARTIAL / BLOCKED / NOT_RUN / NOT_IMPLEMENTED. Проценты готовности не выдумываются.
Android-проверки без устройства помечены NOT_RUN; host ≠ Android (§6 ЭТАП010).

| # | Модуль | Реализовано | Недостающие/дефекты | Тесты (CI 2188/0) | Визуал | Статус | Блокеры |
|---|---|---|---|---|---|---|---|
| 1. Главный экран | Hero, статусы GPS/данных, quick actions (7), погодный preview, drawer, timeline, offline shortcuts | Персонализация виджетов ограничена (toolsExpanded) | HomeMeasuredGeometry, HomeMyPlans, HomeOffline, PremiumHomeStatus, LayoutMatrix 320dp×100/150/200% | home/home-night ✓ shots | VERIFIED | — |
| 2. Карты | PlacesScreen: карта+список, поиск, детали, swipe-delete; Map Measure (линейка: точки/сегменты/сумма/undo/сброс, замкнутый контур — площадь+периметр OfflineGeodesy, antimeridian-wrap) | Рельеф/3D-профиль, выбор слоёв UI; скриншоты measure NOT_RUN | MapSettlementSearch, OfflineMapSourceRetry, OfflineGeodesyTest (area/wrap), MeasureChain | places ✓ (новые shots NOT_RUN) | PARTIAL | §26 скриншоты measure; UI слоёв (§9) |
| 3. Офлайн-карты | Offline-центр, bundled layers, загрузка областей, размеры данных | Управление загруженными областями (удаление пообластно) | BundledLayers, OfflineOverviewPager | — | PARTIAL | — |
| 4. GPS | Permission flow, статус home, FieldDevice; fix-readout (точность/высота/скорость/курс с presence-проверками, без нулей-заглушек) | Восстановление после потери фикса — сценарийный тест не выполнен | PlacesScreen permission tests | home-status ✓ | PARTIAL | Android-сценарий потери GPS NOT_RUN |
| 5. Треки | Запись трека (TrackRecordingViewModel), пауза/стоп, GPX-экспорт | Восстановление записи после перезапуска — тест? | часть в GPX/Gear suites | — | PARTIAL | Recovery-сценарий NOT_RUN |
| 6. Маршруты | Route engine, расчёт, GPX export cancellation (в очереди интеграции) | Интеграция route-navigation-worker ветки (P0/P1 очередь) | GPX cancel tests | — | PARTIAL | Интеграция из очереди §3 |
| 7. Планировщик | Планы, календарь, чек-листы, восстановление черновиков | — | PlannerChecklistCreationRestore, PlannerDraftRestoration, PlannerCreationRetry | planner-compact ✓ | VERIFIED | — |
| 8. Снаряжение | Каталог, комплекты, вес, quantity/cost, condition | Прогресс комплектования к поездке — partial | GearItemQuantity, GearKitInventoryCandidate, GearComparisonIssues | gear ✓ | VERIFIED | — |
| 9. Дневник | Хронология, режимы, события, финиш-draft, state views | Экспорт/фото — есть, но Android-сценарий NOT_RUN | JournalFinishDraft, JournalEventDraftState, JournalModeTabsAccessibility | journal ✓ | VERIFIED | — |
| 10. Аналитика | Journal analytics (state views), статистика поездок | Интерактивные графики, weather-взаимосвязи | частично через Journal suites | — | PARTIAL | §9 графики |
| 11. Охота | HuntOutcome, полевой дневник, HuntingFieldTools/SourceDirectory | Региональные ограничения с источниками | HuntOutcome flow tests | — | PARTIAL | — |
| 12. Рыбалка | Fish measurements, FishingSourcesSettings | Статистика уловов, планирование поездок | JournalFishMeasurementEditor, FishingSourcesSettingsUiTest | — | PARTIAL | — |
| 13. Туризм | Маршруты, походы, экспедиционные сценарии (частично) | Расчёт ресурсов полный | часть Planner/Gear | — | PARTIAL | — |
| 14. Грибы | Энциклопедия определителя, предупреждения о двойниках | Геометки/избранное наблюдений | Knowledge suites | encyclopedia ✓ | PARTIAL | — |
| 15. Энциклопедия | Категории, поиск, фильтры, offline knowledge (smoke расширен §3) | История просмотров, связанные материалы | KnowledgeQueueRecovery + §3 offline smoke | encyclopedia ✓ | VERIFIED | — |
| 16. Погода | Прогноз, gap-логика, home preview; TemperatureChart (разрывы при пропусках, TalkBack), WindIndicatorCard (from-direction, порывы, missing-data) | Почасовой интерактив; скриншоты графиков NOT_RUN | WeatherHeadless (flaky #1), OfflineAstronomyDateMode | weather ✓ (chart/wind shots NOT_RUN) | PARTIAL | FLAKY: WeatherHeadless missingLight100; §26 shots |
| 17. Астрономия | Восход/закат, сумерки, фазы Луны (offline); SolarCycleScale (день/сумерки/ночь+маркер now), остаток до заката; FieldMode «Световой день» | Полярные условия — проверка NOT_RUN; скриншоты NOT_RUN | OfflineAstronomyPanel, OfflineAstronomyDateMode | — | IMPLEMENTED | Android/visual NOT_RUN |
| 18. Компас | FieldMode compass | Точность/калибровка на устройстве NOT_RUN | нет отдельных | — | NOT_RUN | Android-устройство |
| 19. Полевые инструменты | FieldBarometer/Calculators/Device/FuelRange панели | — | Field* policy tests | — | VERIFIED | — |
| 20. Локальный ИИ | Host inference VERIFIED (Qwen2.5-0.5B, SHA, cancel/repeat/offline); app-цепочка (download/integrity/JNI) реализована; прогресс импорта GGUF (onProgress %/МБ) | Android runtime инференс NOT_RUN (нет устройства); потоковая выдача в приложении NOT_RUN | RealQwenInferenceTest (BLOCKED→skip), AiModelFileIntegrity, AiModelDownloadAdmission | — | PARTIAL | Android-устройство/эмулятор arm64 |
| 21. Intelligence | Приоритеты §8 изолированными классами; context policy | Сценарии брифинга/помощника в UI NOT_DONE | AiProviderArchitecture suites | — | PARTIAL | §8 интеграция |
| 22. Безопасность | P0 token incident закрыт; security workflow, canary, job split; input hardening в очереди | — | SecurityIncidentReview + CI gates | — | VERIFIED | — |
| 23. Резервное копирование | BackupExportDestination/Interrupted/Preview/Validation тесты; dot-restore INTEGRATED (fix 8fa600511 + test in tree @3dcfabe11; workflow yml not ported) | Автобэкап по расписанию | 4+ Backup suites | — | VERIFIED | — |
| 24. Восстановление | Restore modes, validation, readback (ветка в очереди) | Android end-to-end NOT_RUN | BackupValidationPreview | — | PARTIAL | — |
| 25. Импорт | GPX/map import (budget/cancel в очереди интеграции) | — | часть Map suites | — | PARTIAL | — |
| 26. Экспорт | GPX export cancellation hardened (очередь §3) | — | GPX cancel tests | — | PARTIAL | — |
| 27. Настройки | Профиль, темы, форматы координат | — | StartupProfile suite | profile/profile-night ✓ | VERIFIED | — |
| 28. Уведомления | Overview/Notifications панель | Scheduling точных окон NOT_RUN | нет отдельных | — | NOT_RUN | — |

## Сводка статусов (без процентов)

- PARTIAL: 16
- VERIFIED: 9
- NOT_RUN: 2
- IMPLEMENTED: 1

## Обязательные действия перед промышленной эксплуатацией/RuStore

1. Android-устройство/эмулятор arm64: инференс цепочки приложения (§6), компас, GPS-loss, ANR/краш реальные.
2. Устранить FLAKY WeatherHeadless#missingLight100 (первая причина, не таймаут).
3. Интеграция P0/P1 пакетов из INTEGRATION_QUEUE.json (image hardening, GPX cancel, route worker, dot-restore).
4. §8 Intelligence-сценарии в UI (брифинг/помощник) с согласием на данные.
5. Финальный регрессионный CI + визуальная матрица BEFORE/AFTER по изменённым экранам.
6. Не публиковать релиз до закрытия пунктов 1–5 (§22).

## Источники
- CI receipts (ветка arena/ci-receipts), shots (arena/ui-screenshots), test-регистры research/.
- Очередь интеграции: research/integration-lab/INTEGRATION_QUEUE.json.
