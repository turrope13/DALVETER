# DALVETER · 016

Изменений базы JournalDatabase и её экспортированного JSON относительно 013 нет. При компиляции выполнено побайтовое сравнение с экспортом KSP. Сходство схем не доказывает успешное обновление пользовательской установки. Проверка прерывания, отката, дневника, фотографий и связей на устройстве остаётся обязательной.

---

# DALVETER · 014

Схема Room v1 сгенерирована Room 2.6.1 и KSP 2.0.21-1.0.28. SHA-256 совпадает с исходной схемой 3d9907cec4a0bff4d560eb641c8b92d5ff8abbaba0208dcd4744d3234c3e6932. Существующие ключи, настройки и база сохранены. Временный просмотр MBTiles не меняет каталог Mapsforge. Миграция на физическом устройстве не проверена.

---

## История до 014

# DALVETER — data compatibility (009)

No changes to applicationId, Room database version/schema, backup archive format, user data fields or signing configuration. Existing metadata shape for forecasts retained, server expiry semantics corrected. Bundled encyclopedia revision 31 retains article IDs and adds enum SAFETY_GUIDANCE to existing optional evidence list; prior taxonomy evidence still parses. Old app compatibility with a new bundled catalog is not verified; no user records rewritten. Existing restore remains gated. Static JSON/SQLite/resource checks passed; live Room migration/rollback, process interruption, Android restore and downgrade not tested. No claim of full recovery safety.

## UNIFIED 010 — 2026-12-12
No app ID, signing, data-schema, archive format or storage-key change. Catalog bundled revision 32; one existing article updated. Existing restore generation verification is stricter (rejects unexpected siblings/manifest mutation). No destructive migration or live restore attempted; compatibility with real Android data still unverified.


## UNIFIED 011 — 2026-12-12
No DB schema, Android ID, signing, user-file format or backup format change. MET reuses existing v1 retry file; reservation writes a deadline before dispatch. Snapshot read count validation strengthened; no restore apply activated.


## UNIFIED 012 — 2026-12-12
No schema, Android ID, signing or stored format changes. Forecast and validator use existing transaction and storage schema. Device persistence, restore isolation and crash recovery unverified.


## UNIFIED 013 — 2026-12-12
Схема, идентификатор приложения, формат архива, журнал и формат снимков не изменены. Проверка нового поведения Android не выполнена; полный restore не активирован.
