# DALVETER — единая source-only матрица backup/restore

Дата: 2026-12-18 (МСК)  
Кандидат: №068 `5ff1e934996712b07248fb018af50e535a16e968`.  
Source-only Actions: [50233907168](https://github.com/turrope13/DALVETER/actions/runs/50233907168).

## Фактическое подтверждение

Workflow завершился `success` двумя job:

- `targeted-and-provenance` — PASS;
- `android-source-only` — PASS;
- полный Android JVM/debug Lint без packaging;
- отдельный шаг package absence завершён PASS.

Новые APK/AAB, эмуляторы и устройства этим прогоном не использовались.

## Матрица всех запрошенных блоков

| Блок | Покрытие исходниками/тестами | Статус |
|---|---|---|
| Версия и схема архива | manifest/schemaVersion, V1 compatibility, V2 mismatch, newer/unknown version | PASS source-only |
| Обязательные модули и coverage | missing module, incomplete claims, discrepant counts, unsupported coverage | PASS source-only |
| Malformed archive | malformed manifest, truncated central directory, CRC, local/central mismatch, Zip64, data descriptor | PASS source-only |
| Duplicate IDs/entries | duplicate ZIP entries, duplicate source paths, duplicate stable IDs, duplicate incoming IDs | PASS source-only |
| Безопасность архива | Zip Slip, Zip Bomb, encrypted/multi-disk, excessive size/file count/path depth, image signature/MIME | PASS source-only |
| SHA/CRC/media | manifest SHA mismatch, media checksum mismatch, corrupted image, same-length mutation | PASS source-only |
| Merge | idempotence, same-ID conflict, orphan relationship analysis, preserves existing records | PASS source-only |
| Full replace | restores previous places, rollback on failure, partial mutation recovery | PASS source-only |
| Отмена/EOF/лимиты | cancellation propagation, temporary-file cleanup, premature EOF, bounded streaming, stalled stream | PASS source-only |
| Потеря lease/isolation | current operation change, rollback phase, isolation loss, close opened streams | PASS source-only |
| Readback | missing/extra/duplicate module, short/extra byte, changed evidence while reading, pinned role | PASS source-only |
| Неизменность состояния | blocked gate, corrupted archive, failed commit/receipt, public overloads fail-closed | PASS source-only |
| Restore admission | exclusive lease, ordinary writers rejected, invalid JSON/duplicate IDs do not self-heal | PASS source-only |
| Реальный SAF restore | фактический выбор файла, установка, cold restart и readback на устройстве | NOT_RUN |
| Полный пользовательский restore | merge/replace с реальными данными, фото, Room, конфликтами после перезапуска | NOT_RUN |

## Основные тестовые источники

- `BackupArchiveTest.kt`: контракт архива, валидация, безопасность, merge/full-replace, rollback, cancellation, limits, public restore gates.
- `RestoreLiveReadbackVerifierTest.kt`: выбранная роль, exact module set, mismatch/extra/duplicate, changed evidence, isolation loss, cancellation и stream cleanup.
- `RestoreSidecarReadbackBoundaryTest.kt`: stale/moved operation и rejected writes не открывают логические readback sources.
- `RestoreFavoriteReceiptAdmissionTest.kt`: exclusive admission и запрет обычным writers менять prefs во время restore barrier.
- `RestoreAdmission.kt`: lease/barrier primitive, при этом файл сам отмечает, что production restore ещё не должен приобретать exclusive mode.

## Важное ограничение

Исходники содержат реализацию `restore(uri, mode)`, merge/full-replace и rollback, но текущая политика и gate намеренно оставляют публичный restore заблокированным, пока все capabilities не доказаны. Поэтому зелёный JVM/source-only прогон не равен доказанному фактическому восстановлению на Android.

## Итог

Все шесть запрошенных логических блоков покрыты source-only тестами и прошли в общем workflow №068. Единственный непокрытый слой — реальный SAF/device restore с cold restart. Его нельзя запускать при действующем запрете APK/AAB и эмуляторов. Дальнейшая работа: укрепить source-only контракт и подготовить отдельный release-stage сценарий, не включая его автоматически.
