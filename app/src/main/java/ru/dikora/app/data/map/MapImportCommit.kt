package ru.dikora.app.data.map

import java.util.concurrent.CancellationException

internal enum class MapImportIndexReceipt { PRESENT, MISSING, UNKNOWN }

/** Only called with the lock held, after bounded copy and sync into a private temp file. */
internal fun commitPromotedMapImport(
    promote: () -> Unit,
    writeIndex: () -> Unit,
    observeIndex: () -> MapImportIndexReceipt,
) {
    promote()
    try {
        writeIndex()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        val receipt = try { observeIndex() } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (readFailure: Exception) {
            if (readFailure !== failure) failure.addSuppressed(readFailure)
            MapImportIndexReceipt.UNKNOWN
        }
        // Never remove the promoted bytes: the catalog may already refer to them.
        when (receipt) {
            MapImportIndexReceipt.PRESENT -> return
            MapImportIndexReceipt.MISSING -> throw IllegalStateException(
                "Файл карты сохранён локально, но не добавлен в каталог. Запустите поиск карт для восстановления вместо повторного импорта.", failure)
            MapImportIndexReceipt.UNKNOWN -> throw IllegalStateException(
                "Файл карты сохранён локально, но запись в каталоге не подтверждена. Перечитайте каталог; если карты нет, запустите поиск для восстановления.", failure)
        }
    }
}
