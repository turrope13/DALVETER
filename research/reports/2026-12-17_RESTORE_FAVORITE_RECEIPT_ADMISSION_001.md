# DALVETER — допуск к квитанции зависимой записи favorites

Основа: [#110](https://github.com/turrope13/DALVETER/pull/110) `852401a11edf0fac297fee824a80da41f3507077`. **Operation-bound production receipt: BLOCKED**; не добавлены production writer, operation callback, изменения схемы или публичного restore.

## Почему переиспользовать нынешний writer как restore receipt нельзя

- `GearFavoriteStore` / `PlannerFavoriteStore` используют разные имя раздела и ключ, но один `preferenceFavoriteIds`: сортированный JSON array и `SharedPreferences.Editor.commit()`. `FavoriteIdStore.setFavorite` сравнивает ожидаемое членство только одного ID, не принимает закреплённый полный документ, UUID или phase/role, и допускает результат только при `commit == true` и последующей сверке. Успешный ordinary setter подтверждает свою запись, но не передаёт proof для другой операции.
- `FavoriteIdStore.setFavorite` обращается к `withRestoreDocumentWrite` *до* входа в lock хранилища. При удерживаемом `LocalRestoreWriteBarrier` exclusive он отказывается до изменения prefs. Release/reacquire или последовательный обход single-ID setter разрушит isolation; прямой доступ к private commit callback либо prefs создаст незапланированный write path в обход допуска. `RestoreAdmission.kt` прямо отмечает pilot-only coverage, а `RestoreExclusiveLease` не содержит UUID, checkpoint role или binding to one trusted runtime.
- `preferenceFavoriteIds.read` трактует отсутствующее значение как empty list, а persisted canonical `[]` даёт тот же результат. Полной квитанции нельзя строить на `load()`: он не различает explicit empty/missing и, как доказал #110, может вернуть in-memory результат после commit=false. Explicit empty должен быть допустимым документом, а missing, bad JSON/ID, wrong UUID или role, failed commit и loss of lease должны исключать выдачу evidence.
- Публичный gate и существующие user-favorite API продолжают работать без изменений; реальный архив, данные и persisted schemas не затронуты.

## Узкий следующий контракт, после отдельного решения об интеграции

1. На стороне доверенного coordinator зарезервировать operation-specific admission, недоступный ordinary callers: exact reference/document identity, UUID, phase/role и real exclusive lease; no protection bypass, no method accepting a raw boolean callback as authority.
2. Переиспользовать codec/lock/commit confirmation из существующего store лишь через этот новый вход, который принимает полный canonical document из закреплённого manifest. Не отпускать lease, отличать explicit `[]` от missing, recheck bound authority before commit/receipt and reject uncertainty; settle recovery semantics for failure after write rather than promising no writes.
3. Сначала проверить на synthetic stores both roles, wrong/foreign operation, stale phase/lease, missing/invalid input, canonical empty success, commit=false with matching logical cache, cancellation after write and restart readback. Только потом интегрировать остальные sidecars/координатор; публичное восстановление остаётся выключено.

Source-only точечный CI: PENDING. Нет upload steps, APK/AAB, устройства, релиза. Новые Robolectric случаи специально проверяют существующие boundary факты, не имитируют несуществующие operation receipts. В workflow также остаётся #110 wrong/stale operation/commit=false negative sample, verifier tests and public fail-closed tests.
