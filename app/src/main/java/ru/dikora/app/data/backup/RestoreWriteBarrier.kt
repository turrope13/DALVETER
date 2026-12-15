package ru.dikora.app.data.backup

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Leases span suspension and media cleanup; cancellation releases them in finally. */
internal suspend fun <T> Mutex.withRestoreWriterResult(block: suspend () -> Result<T>): Result<T> {
    val lease = LocalRestoreWriteBarrier.instance.tryWriter()
        ?: return Result.failure(IllegalStateException("Запись временно заблокирована."))
    return lease.use { withLock { block() } }
}

internal suspend fun <T> withRestoreWriter(block: suspend () -> T): T {
    val lease = LocalRestoreWriteBarrier.instance.tryWriter()
        ?: error("Запись временно заблокирована.")
    return lease.use { block() }
}

internal suspend fun <T> Mutex.withRestoreWriterLock(block: suspend () -> T): T =
    withRestoreWriter { withLock { block() } }
