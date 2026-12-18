# DALVETER — source-only backup/restore audit

Дата: 2026-12-18 (МСК)  
Каноническая проверка: candidate №068 `5ff1e934996712b07248fb018af50e535a16e968`.

## Findings

### Реальное сохранение

PR #415 и отчёт `2026-12-18_ANDROID35_BACKUP_SAF_SAVE_068.md` подтверждают сценарий Save через SAF в ограниченном Android 35 прогоне. Часть раннего прогона не получила независимый readback по ожидаемому имени; последующий прогон описан как PASS для фактического сохранения и байтовой проверки. Это не проверка restore.

### Restore admission

PR #113 содержит source-only Robolectric/JVM тесты границы допуска зависимых записей (favorites). Отчёт прямо запрещает переиспользовать обычный single-ID writer как restore receipt и требует operation-specific admission, UUID/phase/role, exclusive lease и подтверждение commit. Production restore-контракт этим PR не добавлен.

### Invalid/unsupported preview

PR #198/#200 показывают read-only поведение для INVALID/UNSUPPORTED архивов: не выводить ложные нулевые количества, не показывать неподтверждённые checksum/media/relationship данные и блокировать восстановление. Это UI/guard proof, не восстановление валидного архива.

### Interrupted export

PR #224 отделяет реальную отмену от положительного возврата URI после пересоздания экрана, когда BackupPlan уже отсутствует. Export не стартует автоматически, URI не переиспользуется. Это защита экспорта, не restore.

## Общий вывод

Фактическое восстановление полной резервной копии на чистом профиле, с readback после cold restart и проверкой конфликтов, **не подтверждено**. Имеются хорошие source-only барьеры и admission-тесты, но нет доказательства полного restore цикла.

## Следующий source-only контракт

До отдельного разрешения упаковки/устройства допустим только JVM/host-план:

1. определить canonical archive schema/version и обязательные manifest fields;
2. проверить parse/validation/unsupported/malformed/duplicate-ID cases;
3. проверить merge/replace policy на synthetic in-memory stores;
4. проверить atomicity: commit failure, lease loss, cancellation и unchanged state;
5. проверить readback receipt после успешного coordinator commit;
6. не принимать raw boolean/callback от обычного writer как доказательство restore;
7. оставить actual SAF/device restore и APK/AAB заблокированными политикой `AGENTS.md`.

## Границы

Не запускались новые эмуляторы, не создавались APK/AAB, не изменялась main, пользовательские данные не использовались. Отчёт сохранён в изолированной ветке аудита.
