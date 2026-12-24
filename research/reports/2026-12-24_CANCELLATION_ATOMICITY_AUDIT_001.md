# SYSTEMATIC CANCELLATION & ATOMICITY AUDIT (ЭТАП016 §5/§36-C)
Дата: 2026-12-24 · База: 23c00515e (green) · Триггер: cancellationAfterSourceReadPreventsWritingPhotoBytes (RC2 #120-132)

## Метод
Цепочка Read → Validate → Transform → Write → Commit на каждый домен; точки отмены: после чтения/декодирования,
перед записью/внутри записи/перед публикацией/перед транзакцией/перед заменой. Механические добавления НЕ вносились.

## Результаты по доменам

| Домен | Read/Validate | Cancel-точки | Write-атомарность | Вердикт |
|---|---|---|---|---|
| **Export фото (E1/E5)** | BoundedInput + SHA-256 snapshot | checkCancellation ДО и **ПОСЛЕ чтения, ДО записи** (фикс RC2: ExportImageFormat copyIfUnchanged), внутри validate/encode | output в ZIP-поток (откат на уровне архива) | **PASS** (регрессия #120-132 закрыта) |
| **Journal фото** | size/space checks | copyContext.ensureActive() в copy, beforeWrite space-guard | temp→sync(fd)→staging→length-check→renameTo; fd.sync перед публикацией | **PASS** |
| **Backup/Restore** | capturePhoto budget (MAX_TOTAL_BYTES), require(decode==snapshot) | checkCancellation в addPhoto/копировании | RestoreTransactionCoordinator: isolationStillHeld + admission + journal.transition | **PASS** |
| **Gear** | encode→decode roundtrip require | WriteFailed-статусы (receipt-held) | SharedPreferences.commit() (sync+atomic), write-receipt | **PASS** |
| **Tracks/GPX** | continuation snapshot require (segments+estimatedMetrics) | encodePersonalTrackGpx checkCancellation ×4; exportContext.ensureActive в UI | PersonalTrackStore Files.move ATOMIC_MOVE | **PASS** |
| **Map import/catalog** | budget-before-I/O (MAPSFORGE_PREFIX) | checkCancellation в каталоге | OfflineMapCatalog ATOMIC_MOVE; MapOrphanRecovery | **PASS** |
| **Community/Weather photos** | mime/size | (в составе backup capturePhoto) | renameTo temp→target; MetRetryStore ATOMIC_MOVE | **PASS** |
| **GGUF (Native AI)** | SHA-256 verifyModelContent + reject-while-inspect | streaming: emitToken ensureActive+isCancelled (AiResponseStream:93) + 2 теста | ModelVerificationCache (process-local) | **PASS** |
| **Room (JournalDB)** | FK+indices, no dynamic @Query | Room cancellation (coroutine) | Room transactions | **PASS** (RawQuery-проверка: отсутствуют) |

## Найденные пробелы (без фиксов — требуют отдельного решения)
1. **File.renameTo** в Journal/Community/Weather photos — POSIX-атомарен на одной ФС; НЕ跨-ФС (tmp→filesDir — обычно одна ФС, риск минимален; зафиксировать как известное ограничение).
2. **journal 2/27 / gear 3/18 файлов с cancellation** — большинство файлов = чистые модели/чтение (без write-путей) → НЕ является пробелом после аудита write-путей.
3. Нет частично опубликованных файлов: во всех аудированных путях staging+rename/sync перед публикацией ✓.

## Подтверждающие тесты (в зелёном 2208)
- BoundedExportImageInputTest#cancellationAfterSourceReadPreventsWritingPhotoBytes (RED→GREEN, RC2)
- AiStreamingIntegrityTest (onCancel stops=1, replay exactly once)
- DikoraExportTest (E5 structural: PNG CRC, JPEG scan, HEIF boxes)
- Journal/Gear/Backup write-receipt тесты (HEAD)

## Итог: 9/9 доменов PASS; частично опубликованных данных не обнаружено; механические cancellation-добавления не требовались.
