# DALVETER · 016

Изменения 014–016 внесены поверх версии 013. Предыдущие исходники не накладывались. Проверены манифест пакета, регистрация компонентов, необходимые классы DEX, 35 упакованных файлов assets, 82 векторных ресурса и схема Room. Подробное сравнение с 013 и 015 включено в архив передачи. Испытания установки, GPS и восстановления после принудительного завершения остаются открытыми.

---

# DALVETER · 014

Исходный архив 013 проверен по SHA-256, CRC и путям. Все 1643 файла инвентаризированы. Вложенные ASSETS_FINAL, LOGIC_091-094, MAP_007 и JAR проверены без подмены проекта. Для JSON, XML и SVG выполнен синтаксический разбор. Результаты в integration/verification/014/input-inventory.json. Семантическая проверка каждого файла не заявляется.

---

## История до 014

# DALVETER UNIFIED 001 — интеграция

## Источники и границы
- База: LOCAL 094. SHA-256 совпал с отдельным файлом; все 4 ZIP прошли CRC, проверку путей, отсутствия символических ссылок и повторяющихся имён. Более ранний архив Dropbox не использован. Поиск по заголовкам не вернул результатов, поэтому использован список библиотеки по дате. GitHub не использован.
- LOGIC 091–094: 10/10 файлов совпадают с заявленными хешами и основным проектом; поверх базы не накладывать повторно.
- ASSETS FINAL и MAP 007 сохранены в integration/upstream. В APK включены только 17 PNG для пяти иконок нижней навигации. Tint MaterialTheme обеспечивает единое поведение при выборе и смене темы. Исходные архивы лежат вне app/src; их присутствие в рабочем ZIP не увеличивает APK. Визуальный реестр проверен по всем ссылкам; 18 групп идентичных SVG оставлены в исходном архиве, не копировались в APK. Иллюстрации для определения биологических видов не переносились.
- MAP 007: в текущий Android-код перенесён поиск по имени с NFKC, ё/е и совместными фильтрами в диалоге ближайших мест. Существующее хранилище, GPX и Mapsforge не заменены. Kotlin-ядро и 4 стиля сохранены в integration для последующей адаптации и проверены отдельно. Они не подключены к Android-рендереру, реальных тайлов/DEM нет. Не встраивать HTML, не включать массовую загрузку тайлов. Mapsforge .map сохраняется как действующий путь; MBTiles (растр/вектор) и MapLibre требуют отдельного адаптера, источника и проверки на устройстве. Стиль MAP 007 основан на OpenMapTiles и не является геоданными.
- Тема: согласованы базовые поверхности и приглушённый цвет текста; Manrope/Inter и существующие схемы семантических цветов сохранены. Исходный copper не использовать как обычный текст на светлой поверхности; Material tertiary темнее. Полный визуальный аудит всех экранов не проведён.
- Нативный ИИ: разрешено явно отключать native build только для debug/test (`-PdalveterNativeAi=false`); release-вариант отключается в этой конфигурации. По умолчанию сохраняется строгая сборка с JNI; отсутствующий llama.cpp остаётся блокером. Убраны альтернативные попытки загрузки библиотек, не гарантирующих собственные JNI-символы. Загруженная библиотека не означает проверенную генерацию. Gradle DSL и Android-сборка не подтверждены.

## Режим следующей разработки
Открывать корень DALVETER_UNIFIED. При необходимости использовать сохранённые upstream-архивы отдельно от app. Воспроизводимые логи в integration/verification; прежние отчёты в docs/local-lab-* — исторические, а не новые прогоны.

## UNIFIED 002
Исходная SHA-256 UNIFIED 001 совпала. Изменения выполнены поверх этой версии, upstream-архивы сохранены без изменения. 26 векторов взяты побайтно из ASSETS FINAL, зарегистрированы в RESOURCE_MANIFEST.json, используются в WeatherScreen, RouteStudioDialog, NearbySavedPlacesDialog и RouteMapCoveragePanel. Семантический tint LocalContentColor, а для метрик — MaterialTheme.primary; состояния кнопок сохраняются. Рендеринг Android не проверен.
MAP 007: TilePlanner адаптирован в RouteTileEstimate.kt без подключения источника тайлов. Оценка охватывает только прямоугольник остановок, а не все отрезки маршрута. Это предварительное планирование, не менеджер загрузок, не MBTiles и не миграция рендерера. Сферический расчёт площади заменяет прежнюю реализацию через совместимый API, поддерживает прежний лимит 500 вершин; ограничение 100 км применяется к максимальной сферической дистанции. Старое плоское приближение удалено из реализации, UI расчёта не дублируется. Измерение не учитывает рельеф, не устанавливает юридические границы. Изменения вычислительные и интерфейсные, без миграций данных.
Проверки текущего этапа — TEST_REPORT.json и integration/verification/002. 134 host-сценария + 26 ресурсов; каталог без структурных ошибок, но не перепроверен редакционно.

## UNIFIED 003
SHA-256 UNIFIED 002 совпала. Интегрировано 27 оригинальных векторов (реестр unified_003_vector_resources). 15 категорий энциклопедии, 14 снаряжения и карточки главной получили ресурсы, отдельные общие символы переиспользованы; проверено 53 вектора, 26 из предыдущей версии. Категорийные изображения декоративные, не заменяют подтверждённые фото или определители видов. Рендеринг/контраст на устройстве не проверены. Утилита MBTiles в scripts/local; Mapsforge без миграции, полная интеграция MBTiles не выполнена. Офлайн астрономия подключена к WeatherScreen, не выдаётся за прогноз. Форматы данных и разрешения не менялись. Подробности и источники: docs/UNIFIED_003_WEATHER_MAP_DECISIONS.md. Тестовые журналы в integration/verification/003.

## UNIFIED 004
SHA-256 UNIFIED 003 и CRC подтверждены. 12 новых векторов из ASSETS FINAL (реестр unified_004_vector_resources), всего 65 векторов и 17 PNG; проверка исходных байтов, XML и ссылок в коде. Иконки подключены к Compose, реальное отображение и доступность не проверялись. Обновлены планировщик, дневник, безопасность, центр резервного копирования и личный кабинет. Календарный график — локальная чистая логика и новый блок JournalScreen, без миграций. Источники upstream сохранены. MBTiles-инспектор остаётся host-утилитой: выборочно декодирует первые строки SQLite (не репрезентативная выборка), не активирует новый Android-рендерер. Никаких скачиваний тайлов или сетевых запросов. Проверки в integration/verification/004; текущий отчёт TEST_REPORT.json. Полный каталог очереди редакционного аудита в catalog.json.

## UNIFIED 005
- GPX round-trip fix in Android source (pure Kotlin path tested). See docs/UNIFIED_005_MET_AND_GPX.md.
- Weather request/response contract and cache integrity, plus explicit refresh and updating status in WeatherScreen. Default NotConfiguredWeatherProvider retained; no network calls.
- Catalog rev 30: six taxonomic checks, URLs and evidence; no new illustrations or resources, no DB migration. Full high-risk review not complete.
- 150 completed host tests and 65 existing vector checks. General JVM suite terminated at tool timeout; no final result, excluded. No APK.


## UNIFIED 006 — 2026-12-11
База UNIFIED 005 проверена SHA-256 и CRC. Изменены Weather/ Home UI и каталог Mapsforge; формат хранения, manifest и зависимости не изменены. 65 векторов остались побайтно идентичными; два ранее импортированных ресурса подключены к домашним карточкам. MBTiles и MapLibre не активированы. WeatherRepository сохраняет NotConfiguredWeatherProvider; MetResponsePolicy пока не подключён к репозиторию. Требуется отдельный атомарный переход для 304 (прежний fetchedAt должен сохраняться, существующая политика конфликтов не разрешает такую замену).


## UNIFIED 007 — 2026-12-11
UNIFIED 006 base SHA-256 and CRC checked. Optional `metCache` metadata in `weather_v1` forecast row is persisted using existing single SharedPreferences commit; schemaVersion remains 1. Pure transition checks expected cache and exact location, accepts only validated HTTP 200/304; on 304 changes only expiry. Generic repository save rejects injected transport metadata. No actual provider activated. Map removal ordering improved without changing format. Three new original vectors wired to offline center and system permissions. Android integration is static only; MBTiles remains host-only. Logs in integration/verification/007.


## UNIFIED 008 — 2026-12-11
UNIFIED 007 checksum/CRC confirmed. Map recovery is wired into PlacesScreen and OfflineMapCatalog; ordinary reads do not scan. User-selected file re-indexed as CANDIDATE, with generated name and unknown source; actual Mapsforge validation is separate. 11 original vectors from ASSETS FINAL used in OfflineAstronomyPanel and PlacesScreen. MET retry store/coordinator is a tested standalone preparation seam, not an active provider. Existing schema, Mapsforge, permissions and upstream resources unchanged. Logs in integration/verification/008.


## UNIFIED 009
Verified 008 from library. Added isolated transport (not activated), small map and ZIP hardening, 1 vector and 2 scoped editorial records. Existing MAP 007 and ASSETS FINAL retained; no older overlay. Details: docs/UNIFIED_009_BUILD_TRANSPORT_SAFETY.md.

## UNIFIED 010 — 2026-12-12
UNIFIED 009 restored with matching SHA-256 and CRC; source and resource changes directly in app. New MET strict parser reachable via Response.document() in candidate transport; actual provider not wired. Retained Mapsforge and original app ID, no changes to persistence schema. Existing upstream archives kept unchanged outside APK. Two new resource imports verified byte-identical. Test evidence under integration/verification/010/.


## UNIFIED 011 — 2026-12-12
011 integrated new candidate Kotlin request session, updated existing MET store/coordinator, map orphan reader and snapshot verifiers. 288 completed host/static executions and 82 vector checks. No new visual resources; live MET/Android map rendering/restore remain unverified.


## UNIFIED 012 — 2026-12-12
New internal MET refresh integration via WeatherRepository storage callbacks; no production provider registered. Map orphan root checks revalidated. No UI, catalog or assets imported; previous versions retained.


## UNIFIED 013 — 2026-12-12
MapUnlinkGuard подключён в OfflineMapCatalog.remove. RestoreSnapshotStore/ReferenceStore усилены; подготовка копирует списки источников, reader проверяет независимость корней. Новые тесты запускаются scripts/local/check-unified-013.sh и check-all.sh. Android caller не компилировался.
