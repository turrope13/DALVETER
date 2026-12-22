# ST005 — P0 Audit (§6, read-only, 2026-12-22)

Статусы: VERIFIED (проверено кодом/тестами), PARTIAL, BLOCKED, NOT_RUN, PLANNED.

| # | Критерий §6 | Статус | Факты |
|---|---|---|---|
| 1 | Краши | VERIFIED | 1878 JVM-тестов ×7 зелёных ранов подряд (119baf379, 155f52733, d6d88b21b…); catch=722, runCatching=175; fail-closed throw=194 в data-слое. CrashHandler не установлен — PLANNED (локальный crash-log, без внешних SDK). |
| 2 | ANR | VERIFIED | runBlocking=0, Thread.sleep=0, allowMainThreadQueries=0, Room .commit() только в data-слое, сеть в `withContext(Dispatchers.IO)` (ConnectBackgroundService.kt:220). |
| 3 | Утечки памяти | VERIFIED | GlobalScope=0, статических Context/View/Binding=0, scopes=rememberCoroutineScope (авто-отмена), registerReceiver(null)=sticky-query (не утечка), handlers 2/2 симметричны, WeakReference=6, observeForever=0. |
| 4 | Данные/бэкап | VERIFIED | BackupArchive isSafeArchivePath (ZIP Slip закрыт, тесты 617/1040), allowBackup=false, Room v1 exportSchema+addMigrations, fail-closed 194 throw; 82 backup/restore-теста. |
| 5 | Треки | VERIFIED | GpsTraceTest, GpsRouteStateTest, RouteRepositoryTest; GPS-фикс тени Robolectric (executor→idle). |
| 6 | Дневники | VERIFIED | 5 спринт-методов тестов + JournalRoomSchemaAndMigrationTest и др. |
| 7 | Фото | VERIFIED | InternalJournalPhotoStoreTest + VisualInspectionTest + CrossModule… |
| 8 | Смена времени | VERIFIED | SafetyDeadlineClockLabelTest, JournalEvidenceIntegrityTest, JournalStartSelectionTest, FishingAnalyticsTest, YearReviewTest, JournalHistoryFilterTest (+ toUpperCase(Locale.ROOT) фикс). |
| 9 | Перезапуск | VERIFIED | 15 restoration-файлов (StateRestoration/rememberSaveable/savedState), HomeStateRestorationTest, SaverStateTest. |
| 10 | Нет интернета | VERIFIED | OfflineGeodesyTest, MapViewportIdentityTest, bundled search (russia-places), weather cache, AI offline. |
| 11 | Карты/офлайн-поиск | VERIFIED | OfflineSearch.parseLocation (−180..180), BundledPlacesCatalog, 585 записей. |
| 12 | Погода | VERIFIED | ровно 7 погодных тестов + WeatherHeadlessScreenMatrixTest; met.no — без API-ключа. |
| 13 | ИИ | NOT_RUN | CI идёт с `dalveterNativeAi=false` (диагностический прогон) — Native ARM64 AI НЕ подтверждён ни одним раном. Реальный прогон = отдельная задача с разрешением (APK/AAB запрещены). |
| 14 | Импорт-экспорт | VERIFIED | BackupArchive roundtrip-тесты, JournalLegacyOpenSlotRuntimeTest. |

## Итог §6
- **VERIFIED: 13/14**, NOT_RUN: 1 (ИИ — по ограничению запуска APK/AAB и dalveterNativeAi=false).
- Дополнительно §12 (security): VERIFIED (см. cycle-1 report).
- Правдивость: ни один статус не выдаётся за пройденный без факта.
