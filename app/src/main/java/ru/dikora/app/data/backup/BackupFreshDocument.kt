package ru.dikora.app.data.backup

import android.os.ParcelFileDescriptor
import android.system.Os
import android.system.OsConstants
import java.io.IOException
import java.io.OutputStream
import java.util.concurrent.CancellationException

/** No truncation or replacement: only a confirmed empty descriptor with append mode is accepted. */
internal fun openFreshBackupDescriptor(
    open: () -> ParcelFileDescriptor?,
    checkCancellation: () -> Unit = {},
): OutputStream {
    checkCancellation()
    val fd = try {
        open() ?: throw IOException("Нет нового документа.")
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        throw IOException("Не удалось открыть новый документ без перезаписи.", error)
    }
    var handedOff = false
    try {
        checkCancellation()
        if (fd.statSize != 0L) throw IOException("Документ не пуст или его размер не подтверждён. Выберите новый файл.")
        val file = fd.fileDescriptor
        try {
            val original = Os.fcntlInt(file, OsConstants.F_GETFL, 0)
            Os.fcntlInt(file, OsConstants.F_SETFL, original or OsConstants.O_APPEND)
            if ((Os.fcntlInt(file, OsConstants.F_GETFL, 0) and OsConstants.O_APPEND) == 0)
                throw IOException("Режим без перезаписи не подтверждён.")
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            throw IOException("Хранилище не поддерживает запись без перезаписи.", error)
        }
        checkCancellation()
        if (fd.statSize != 0L) throw IOException("Документ изменился. Выберите новый файл.")
        return ParcelFileDescriptor.AutoCloseOutputStream(fd).also { handedOff = true }
    } finally {
        if (!handedOff) runCatching { fd.close() }
    }
}
