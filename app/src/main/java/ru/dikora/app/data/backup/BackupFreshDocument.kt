package ru.dikora.app.data.backup

import android.os.ParcelFileDescriptor
import java.io.IOException
import java.io.OutputStream

/** RED seam: reject until actual no-overwrite descriptor checks are implemented. */
@Suppress("UNUSED_PARAMETER")
internal fun openFreshBackupDescriptor(open: () -> ParcelFileDescriptor?,
                                       checkCancellation: () -> Unit = {}): OutputStream {
    checkCancellation()
    throw IOException("Запись нового документа ещё не проверена.")
}
