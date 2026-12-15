# DALVETER · 016

Сохранены пакет ru.dikora.app, схема JournalDatabase 1 и Mapsforge. Временный просмотр MBTiles использует системный выбор документа, приватный кеш, SQLite только для чтения и общий слой OnlineRasterSurface с локальным источником. Срок ограничения MET хранится отдельно от фактического состояния прогноза. scripts/diagnostic вынесен за пределы Android-приложения.

---

# DALVETER · 014

PlacesScreen открывает MbTilesViewer через SAF. Копирование и SQLite выполняются на Dispatchers.IO. Сеанс читает только локальную базу. Растровая поверхность принимает локальный источник без создания OnlineTileClient. Существующий Mapsforge и его каталог сохранены. Срок свежести MET отделён от срока запрета будущих запросов.

---

## История до 014

# DALVETER — source architecture overview (009)

Source inventory, not proof of runtime: Android single `app` module, Kotlin/Compose UI under `ui/screens`, `ui/theme`, `ui/map`; business/data code under `data`. Gradle version catalog controls AGP, Compose, KSP, Room, Mapsforge. `AndroidManifest.xml` keeps backup off and cleartext disabled, MainActivity exported, private receivers. Application ID and persistent data contract retained. Journal Room schema exists at `app/schemas/ru.dikora.app.data.journal.JournalDatabase/1.json`. Backup and restore use independent archive, checkpoint and transaction components; fail-closed remains. Map catalog/geometry/GPX are separate from render pipeline; `integration/map_core` and map styles are outside APK. Weather provider is not configured in product; adapter, response/cache/retry and new transport are separate and transport is not yet wired. AI JNI/CMake requires pinned local llama.cpp, absent. Knowledge uses bundled JSON and local personal records. Design resources under res and assets, upstream ZIPs outside APK. For detailed historical findings see `docs/local-lab-091-094/architecture-and-debt.md`, `docs/CYCLE_007_MAP_ARCHITECTURE.md`, `INTEGRATION_REPORT.md` and `docs/UNIFIED_009_BUILD_TRANSPORT_SAFETY.md`.

No mass refactor or schema migration. Full Android call graph/lifecycle and end-to-end flows still need verification; current static inventory does not establish full module coverage.

## UNIFIED 010 — 2026-12-12
Candidate weather pipeline now includes strict MetJsonDocument accessible from MetHttpsTransport.Response.document(), adapter decodes apparent_air_temperature if provided, no invented fallback. Existing disabled provider and cache/storage interfaces preserved. New snapshot check and Mapsforge prefix bounds remain host-tested. No schema/API identity change. No full Android call-graph verified.


## UNIFIED 011 — 2026-12-12
Candidate MET dispatch chain: MetRequestCoordinator.reserveRequest → MetRetryStore.reserve → MetRequestSession (single in-flight, live consent) → MetHttpsTransport → caller must perform MetCacheTransaction under live consent. The on-disk cooldown uses the existing v1 record; no schema change. Reservation is local to one process and requires a shared private store. No Android wiring yet.


## UNIFIED 012 — 2026-12-12
MetRefreshPipeline combines location/cache snapshot, MetRequestSession, bounded decoding, compare-and-set cache transaction and confirmed storage result. WeatherRepository.refreshMetCandidate is an internal seam, not called by the disabled production provider. Live consent is rechecked, but atomic revocation/commit synchronization is pending.


## UNIFIED 013 — 2026-12-12
RestoreStorageRoots содержит проверки идентичности файлов и каталогов. RestoreSnapshotStore и RestoreSnapshotReferenceStore сравнивают метаданные до и после проверки; RestoreReferenceEvidenceReader повторно проверяет независимость корней. MapUnlinkGuard используется существующим OfflineMapCatalog. Метаданные не заменяют эксклюзивную изоляцию.
