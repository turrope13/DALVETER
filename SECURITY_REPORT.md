# DALVETER · 016

При повторной проверке четырёх APK подтверждены отладочная подпись v2/v3 и одинаковый отпечаток открытого сертификата. Закрытые ключи исключены из передачи. Для Debug отключены cleartext и allowBackup. Экспортированы MainActivity, PreviewActivity, ComponentActivity и защищённый DUMP ProfileInstallReceiver. Приёмники напоминаний, сервис Room и провайдер Startup закрыты. Следует отдельно проверить манифест release и исключение средств предварительного просмотра. Установку тестового APK поверх пользовательских данных не выполнять. Проверка структуры архивов и поиск распространённых сигнатур ключей ограничены и не заменяют полного аудита зависимостей.

---

# DALVETER · 015

Упакованный debug-манифест содержит тестовую ComponentActivity от ui-test-manifest и защищённый android.permission.DUMP приёмник ProfileInstaller. Повторить анализ отдельно для release. Проверена очистка временных копий MBTiles с сохранением активных сеансов и чужих файлов.

# DALVETER · 014

Входной архив не содержит обнаруженных выходов за каталог и символьных ссылок. Проверены распространённые признаки закрытых ключей и типы файлов ключей. Это ограниченная проверка. В MBTiles используются приватная временная копия до 1 ГиБ, резерв места 128 МиБ, SQLite только для чтения, параметризованные координаты, предел 1 МиБ на тайл и проверка размера изображения перед полным декодированием. Нужны испытания сложных SQLite и прерывания чтения. Автоматическое восстановление не включалось.

---

## История до 014

# Безопасность — UNIFIED 001

Подтверждено: безопасные пути и CRC входных архивов; SHA-256 LOCAL 094 совпал; тесты политики манифеста и SQLite прошли; 19 хостовых сценариев резервного копирования прошли. Новый поиск только читает сохранённые места; не передаёт координаты, не меняет записи, не запрашивает GPS. Конфликтующие идентификаторы по-прежнему исключаются. Нативный runtime больше не объявляет доступным постороннюю библиотеку только по факту её загрузки. Дополнительные разрешения, серверы, API, изменения схемы данных не внесены.

Не подтверждено: безопасность реального Android-импорта и восстановления, сетевые запросы, файловые разрешения на устройстве, все каналы приватности, JNI, ELF 16 КБ, проверка всех сторонних библиотек и секретов. Не считать отчёт полным аудитом безопасности. Каталог: 163 материала приоритетной проверки, фактическое содержание не перепроверено. Не применять непроверенные статьи для решений о съедобности, первой помощи или правовых ограничениях.

## UNIFIED 002
Сферическая геометрия проверяет конечность и диапазоны координат, количество вершин, уникальность ID, ограничивает область и отбрасывает самопересечения/дубликаты/вырожденные контуры. Вычисление до 500 вершин, выполняется вне главного потока для UI. Оценка тайлов ограничена 500 остановками, масштабом ≤16, допустимыми широтами Web Mercator. Не делает сетевых запросов, не загружает тайлы, не передаёт координаты, не требует разрешений и не меняет хранилища. Повторно пройдены 12 проверок проекта, включая SQLite и манифест. Полноценный Android-аудит, импорт и восстановление, приватность на устройстве не подтверждены.

## UNIFIED 003
Инспектор MBTiles открывает только подготовленную стабильную копию read-only/immutable, запрещает sidecars, views, виртуальные таблицы и неподдерживаемые форматы; trusted_schema=OFF, query_only, ограничение времени, размера файла/тайла и строк. Нет декодирования непроверенных payload, нет загрузки тайлов; проверка не гарантирует безопасность нативного SQLite или рендера. Отсутствие атрибуции фиксируется отдельно, лицензия не подтверждается. Астрономия не делает запросов и не требует GPS-разрешений сверх уже сохранённых координат. Погодный провайдер не активирован, сторонним сервисам координаты не отправлялись. Перепроверены 19 host-сценариев резервного копирования и 12 сценариев структуры. Android-тесты, полноценное восстановление и аудит устройства не выполнены.

## UNIFIED 004
Выделен и проверен ZIP reader: ограничение физических байтов независимо от pushback; отдельно лимит заголовков 64 МиБ. Импорт отвергает некорректный UTF-8 в именах и JSON; проверяется длина пути до выделения массива; дубликаты манифеста проверяются через HashSet; не сохраняются ненужные extra/comment. Большие или нестандартные архивы могут быть отвергнуты; существующие форматы не менялись. 23 проверки backup-логики в новом наборе (включая лимиты/UTF-8/пути/даты) и 19 проверок checkpoint, 30 приватности; полный Android-аудитор и восстановление не запускались. Не сняты ограничения публичного restore; сохранены данные и схема БД. MBTiles: read-only, контроль sidecars и изменения файла, ограниченные растровые образцы, без подтверждения геоданных или безопасности всех тайлов. Файловые гонки не исключены, требуются стабильные локальные копии. Новых разрешений/сети нет. Энциклопедия: 163 приоритетных материала по-прежнему нуждаются в проверке; статус не повышался.

## UNIFIED 005
- GPX marker parsed by exact namespace and route path; misplaced/duplicate/nonempty or endpoint-inconsistent marker rejected. Existing XML size and external entity restrictions retained. Android SAX interoperability pending.
- Invalid weather payloads cannot suppress a refresh or replace a valid current cache. Invalid legacy cache not removed or mutated automatically. Manual refresh respects fresh cache; no network active.
- MET Norway adapter is offline only. No private coordinates or contact sent. Actual consent, terms acceptance by developer, persisted conditional-cache metadata, response size limits, timeout/throttling, and live transport verification must precede activation.
- Fungal evidence limited to taxonomy; no ingestion decisions, identification guarantees or toxicology claims marked confirmed.


## UNIFIED 006 — 2026-12-11
Новая политика MET не выполняет запросы, не передаёт координаты, проверяет сохранённый валидатор, согласие, срок и привязку ответа к месту; не принимает редиректы и ответы без срока действия. Backoff — локальная рекомендация, не реальная блокировка HTTP; перед активацией нужно соблюдать более длинный Retry-After, сохранять заголовки атомарно, ограничить размер и разобрать JSON безопасно. Каталог Mapsforge защищён от повторной проверки и удаления во время неё в одном процессе, включая разные экземпляры каталога; Android/межпроцессные сценарии не проверены. Не менялись права и пользовательские данные.


## UNIFIED 007 — 2026-12-11
MET validators bound to the forecast, source and coordinate key; bad headers, mismatched source/location, lost consent, changed cache and unexpected 304 fail closed. No coordinates sent. Current consent arguments are snapshots; before activation, implement actual consent state/locking, persistent Retry-After (including long delays), global request gate, bounded JSON/HTTP, developer terms/contact. SharedPreferences commit and read-back are not proof of durable crash recovery. Map removal writes index before deleting the file; deletion failure attempts rollback, rollback failure reported. Crash can leave orphan file; recovery not implemented. Full restore remains blocked. No new permissions or live transport.


## UNIFIED 008 — 2026-12-11
Recovery scans only app-private canonical UUID .map files with valid signature and size ≤2 GiB; skips symlinks, limits scan to 100000 entries and 50 results, verifies selected file SHA-256 and basic attributes before index write, no automatic deletion/activation. Damaged index fails closed. Source/name/license cannot be recovered; full file verification and crash durability unconfirmed. MET cooldown stores only provider deadline, atomic rename, corrupt state blocks request, preserves longer server deadline, no coords or contact in retry file. No live transport, Android testing or complete restore.


## UNIFIED 009
ZIP short peek/argument validation; map scan no-follow attributes; MET bounded gzip/deflate/UTF-8, strict HTTPS endpoint and explicit consent callback, no automatic redirects or real requests. Outstanding: secure redirects, total rate/cache coordination, owner terms/contact, cross-border privacy, Android backup restore and full secret/dependency audit. No added credentials or permissions; existing app identity retained.

## UNIFIED 010 — 2026-12-12
JSON limits: max 2 Mi UTF-16 code units (wire and decoded byte cap remains 2 MiB), depth 32, 100000 values, 4096 per collection, 16384 chars per string, strict escapes/duplicate keys/non-finite number rejection. Cancellation checked. MET redirects restricted to HTTPS api.met.no port 443/default, same raw query and path or trailing slash, no userinfo/fragment, bounded attempts/cycle detection. Deadline is cooperative, not hard interruption of blocked sockets. Cross-origin redirects remain rejected; no live requests. Snapshot generation exact entry set and manifest reread; private root/exclusive guard still required and full restore disabled. Map prefix count bounds, scan cancellation. No new secrets or permissions introduced.


## UNIFIED 011 — 2026-12-12
Reserve cooldown atomically within one process before network, block concurrent dispatch, keep server deadlines on normal 429/503 response, recheck consent and protect against malformed retry file. Map scan rechecks metadata after prefix; checkpoint/manifest reads validate byte counts. Tests cover map mutation, symlink rejection, concurrent reservation. Remaining: actual Android storage durability, multiprocess/cross-device/global quota, response cancellation before Retry-After persistence, clock forward jumps, exclusive filesystem isolation, and fail-closed persistence error handling after a response. Do not activate MET/restore.


## UNIFIED 012 — 2026-12-12
Preserve known HTTP 429/503 Retry-After even when cancellation or consent revocation follows HTTP status; no body read in throttle branch. Disable future MET sessions in process if recording server restriction fails. Restart-durable failure marker, aggregate quota, clock-jump semantics and atomic consent/commit gate remain open. Map recovery checks root identity before/after; not a guarantee against malicious concurrent filesystem manipulation.


## UNIFIED 013 — 2026-12-12
Проверки подмены файлов и каталогов усиливают защиту от случайной конкурентной модификации в приватном хранилище. Остаточное окно между проверкой и удалением существует; fileKey может отсутствовать, в таком случае консервативная проверка времени каталога может отклонить удаление после записи индекса. Нужна проверка Android-файловых систем. Полный restore остаётся отключён.
