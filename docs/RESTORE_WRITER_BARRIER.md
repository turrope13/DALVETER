# Restore writer admission — cycle 056

The non-blocking in-process primitive provides ordinary writer leases and a mutually exclusive lease. Two normal writers may coexist; exclusive admission succeeds only when no writer is admitted. Every lease is idempotently released even on exceptions. Lock order: acquire admission before store lock; no waiting for exclusive while holding a store lock.

Pilot coverage: only the SharedPreferences plan and gear document update methods. This does not cover repository-level photo copy/deletion, journal Room transactions, other preferences, alarms, model files, other processes or all reads. Exclusive acquisition is used only in tests. No production restore path is authorized. Do not mark RestoreOperationGuard active until the complete write inventory is covered and process-death recovery is proven.

Next: inventory mutation entry points, move leases outward to entire logical mutations, cover media and background work, distinguish normal writers from the exclusive restore owner, and exercise concurrent cancellation and process restart. The public restore gate remains blocked.

## Cycles 057–058

Repository-level leases cover journal, place and gear mutations, including their associated media operations. Document-level admission now also covers Weather, Safety, Community, AI, Knowledge catalog, personal records and collections. AI legacy-key cleanup takes a nonblocking writer lease even when initiated by a read. Ordinary reads are not globally isolated. Direct storage and file writers, visit/route/link stores, separate preferences, scheduled jobs and notification side effects still need auditing. No production exclusive acquisition or restore authorization.

## Cycle 059

Added admission at LocalStore place updates, all PlaceVisitStore edge mutations, RouteStore save/delete/link/import, PlannerTripLinksStore, PlannerGearPreparationStore and three favorite stores. Existing read paths remain available; blocked writes preserve their result contracts. Nested leases keep outer journal or route operations admitted until their inner changes finish. Legacy trips/theme/welcome setters, other settings, independent media and alarms remain outside coverage. No public restore activation.

## Cycle 060

Guarded direct photo copy and deletion in MAP, GEAR, JOURNAL, WEATHER and COMMUNITY; journal temporary-file cleanup also participates, including initialization cleanup. Journal and gear directories are created on admitted copy instead of on construction. Workspace shortcut settings and gear maintenance entries are guarded. This is operation-level admission only: independent multi-step UI edits, repository-level Weather/Community photo+metadata sequences, other preferences, model downloads, offline maps, alarms, direct DAO and file access, and cross-process/restart isolation remain to be audited. No public restore enabled.

## Cycle 061

Admission now covers OfflineMapCatalog import, verification (which writes index state), activation, deactivation and removal; AI model import, download, deletion and temporary part cleanup, plus incidental model-directory creation and verification-cache writes. Leases survive suspension and are released in finally. These are ordinary writer leases, not mutual exclusion between normal writers. Alarm delivery is deliberately not suppressed. Remaining gaps include cross-store read isolation, running model/renderer sessions, background alarm reconciliation, raw DAO and preference paths, independent UI sequences, and restart recovery. Public restore stays blocked.

## DATA-SAFETY-003 — track storage admission

PersonalTrackStore now acquires the common process admission before its process and file locks, including reads that create the service lock file. Save/delete admission includes durable confirmation and cleanup. Reviewed continuation holds an outer ordinary lease across source read and destination creation. Existing DVT1 format and readback/revision rules unchanged. Pure admission primitive lives in RestoreAdmission.kt; coroutine wrappers remain in RestoreWriteBarrier.kt. Ordinary writer leases do not exclude other ordinary writers. GPS sessions between checkpoints, renderer/provider lifetimes, asynchronous viewport preference writes, and external GPX output are not covered by this change. Public restore remains blocked; no app-wide isolation claim.

CONNECT profile/history/credential mutation, live GPX writes and standalone restore into an empty store now use ordinary admission before store lock; the devicePreferences read can migrate old credentials, so it participates too. MET retry reservations and deadline updates hold admission through confirmation; a blocked reservation never authorizes request dispatch. Read-only cooldown and CONNECT history queries remain available. No network service activated, no new storage formats. Android SharedPreferences.apply() remains a gap; it is asynchronous and an admission around apply() alone is not durable isolation (https://developer.android.com/reference/android/content/SharedPreferences.Editor). Do not replace UI-thread apply() with blocking commit() without addressing dispatch and lifecycle.

## DATA-SAFETY-004 — photo and metadata operations

WeatherRepository save/delete observation and unreferenced-photo discard; CommunityRepository save profile/draft, prepare, duplicate, delete and unreferenced-photo discard now acquire admission before repository photo lock, retaining it through metadata update, recheck and cleanup. Existing storage and photo-store leases remain nested. A failed or uncertain metadata update must never authorize cleanup. This is operation-level isolation, not an atomic filesystem/database transaction or guarantee that separately staged UI photos are quiescent. No public restore activation.

## DATA-SAFETY-005 — legacy trip history

LegacyTripDocument serializes append operations across LocalStore instances and acquires ordinary admission before its lock. It validates existing JSON with the bounded strict scanner and Android parser before writing, inserts a new object without reserializing any existing content, validates the combined document, requires a true commit and exact raw readback. Invalid syntax, duplicate keys or scanner limits reject the append and retain the original. Unknown fields and valid JSON entries not supported by the legacy display model remain intact. Failure after commit is uncertain; reload before any retry. The legacy synchronous API is worker-thread-only by contract; active callers require audit, not a blanket conversion of all UI preferences to commit. Public restore remains blocked.

## SETTINGS-001 — confirmed preferences

Theme, welcome completion and knowledge reader text size now use a shared synchronous commit/readback helper under ordinary writer admission, with a lock across the confirmation interval. Known Compose callbacks dispatch writes to Dispatchers.IO, suppress concurrent taps while pending, and update displayed state only on confirmed writes. The welcome button is disabled during a write. False commit or readback mismatch is uncertain rather than a rollback. Compatibility LocalStore setters require a worker thread and throw if not confirmed. JVM checks cover confirmation, refusal, failure and concurrent writers; Android adapters and lifecycle behavior require later device verification. SharedPreferences in-memory state may change even when commit returns false; rotation and process death during a write remain to be tested. Map viewport and other apply() paths remain outside coverage. No public restore or production exclusive acquisition enabled.

## MAP-VIEWPORT-001 / GPS-ADMISSION-001

MapViewportStore now validates existing per-map preference values with a pure codec, confirms all four written values through the shared preference writer, and returns explicit outcomes. PlacesScreen keeps its 600 ms debounce and serializes IO saves through a composition-owned Mutex with a cancellation check before commit; a failed write is surfaced. Leaving the screen before the debounce expires may discard the latest camera position; no process-death guarantee. Foreground TrackRecordingPanel acquires an ordinary recording lease before the first GPS request and releases it in finally after non-cancellable final checkpoint handling. This covers the panel-owned recording loop, including gaps without storage operations, but not every possible GPS or CONNECT owner. Production restore remains blocked. Host run 49607297571 passed all 8 jobs / 36 named groups. Android compilation, instrumentation, lifecycle and actual restore quiescence NOT_RUN.
