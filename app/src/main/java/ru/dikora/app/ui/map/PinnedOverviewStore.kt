package ru.dikora.app.ui.map

import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.channels.FileLock
import java.nio.channels.OverlappingFileLockException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardOpenOption.CREATE_NEW
import java.nio.file.StandardOpenOption.READ
import java.nio.file.StandardOpenOption.WRITE
import java.nio.file.attribute.BasicFileAttributes
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean

/** Exact existing test fixture, not a production map source or a navigation service. */
internal const val PINNED_OVERVIEW_SIZE = 3_186_688L
internal const val PINNED_OVERVIEW_SHA256 = "e57cccee65c6609ff2882a37b3da9945cba87b8db0e8b1325e47945fcaa8b1d9"
internal const val PINNED_OVERVIEW_DIRECTORY = "dalveter-pinned-overview-v1"
private const val LOCK = "session.lock"
private const val CLAIM = "session.claim"
private const val PART = "overview.part"
private const val COPY = "overview.mbtiles"
private const val BUFFER_SIZE = 32 * 1024
private const val MAX_TILE_BYTES = 15_157
private val SIDECARS = listOf("$COPY-wal", "$COPY-shm", "$COPY-journal")
private val SQLITE_SIGNATURE = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

private fun checkedDirectory(file: File): Path {
    require(file.isAbsolute && file.canonicalFile == file.absoluteFile) { "Неподтверждённый каталог обзора" }
    val path = file.toPath()
    require(Files.isDirectory(path, NOFOLLOW_LINKS) && !Files.isSymbolicLink(path))
    return path
}
private fun absent(path: Path) = Files.notExists(path, NOFOLLOW_LINKS)
private fun attributes(path: Path): BasicFileAttributes =
    Files.readAttributes(path, BasicFileAttributes::class.java, NOFOLLOW_LINKS)

/** An unrecognized/replaced object is never removed, even on failure. */
private class OwnedOverviewFile(val path: Path, private val identity: Any) {
    fun checkOwned() {
        val observed = attributes(path)
        check(observed.isRegularFile && observed.fileKey() == identity && !Files.isSymbolicLink(path)) {
            "Объект обзора изменился"
        }
    }
    fun remove() {
        if (absent(path)) return
        checkOwned()
        Files.delete(path)
    }
}

private class OverviewOwnership(private val directory: Path) {
    private var lockChannel: FileChannel? = null
    private var lock: FileLock? = null
    private var claim: OwnedOverviewFile? = null
    private val owned = mutableListOf<OwnedOverviewFile>()

    fun acquire() {
        // Claim a distinct inode before touching the FileChannel lock. On POSIX, closing
        // a second channel to a locked inode can release process-level advisory locks.
        // CREATE_NEW excludes competing instances (and processes) without a global gate.
        // A crash-left claim is deliberately not recovered or removed automatically.
        val claimPath = directory.resolve(CLAIM)
        FileChannel.open(claimPath, CREATE_NEW, WRITE, NOFOLLOW_LINKS).use {
            val observed = attributes(claimPath)
            require(observed.isRegularFile && !Files.isSymbolicLink(claimPath))
            claim = OwnedOverviewFile(claimPath, requireNotNull(observed.fileKey()))
        }
        val path = directory.resolve(LOCK)
        // Never unlink the persistent lock inode: a waiter could otherwise lock a detached inode.
        try { FileChannel.open(path, CREATE_NEW, WRITE, NOFOLLOW_LINKS).use { } }
        catch (_: FileAlreadyExistsException) { /* Validate the existing fixed lock below. */ }
        val before = attributes(path)
        require(before.isRegularFile && !Files.isSymbolicLink(path) && before.fileKey() != null)
        val channel = FileChannel.open(path, WRITE, NOFOLLOW_LINKS)
        lockChannel = channel
        val acquired = try { channel.tryLock() } catch (_: OverlappingFileLockException) { null }
        checkNotNull(acquired) { "Другой сеанс обзора открыт" }
        lock = acquired
        val after = attributes(path)
        check(after.isRegularFile && after.fileKey() == before.fileKey()) { "Блокировка обзора изменилась" }
        require((listOf(PART, COPY) + SIDECARS).all { absent(directory.resolve(it)) }) {
            "Каталог обзора содержит неподтверждённые файлы"
        }
    }

    /** CREATE_NEW is atomic and never replaces an existing path, even after a precheck. */
    suspend fun create(name: String, write: suspend (FileChannel) -> Unit): OwnedOverviewFile {
        require(name == PART || name == COPY)
        val path = directory.resolve(name)
        return FileChannel.open(path, CREATE_NEW, WRITE, NOFOLLOW_LINKS).use { channel ->
            val observed = attributes(path)
            require(observed.isRegularFile && !Files.isSymbolicLink(path))
            val file = OwnedOverviewFile(path, requireNotNull(observed.fileKey()) { "Нет идентификатора файла" })
            owned.add(file)
            write(channel)
            channel.force(true)
            file.checkOwned()
            file
        }
    }

    fun cleanup(removeOwned: Boolean = true) {
        var failure: Throwable? = null
        fun attempt(action: () -> Unit) {
            try { action() } catch (error: Throwable) {
                if (failure == null) failure = error else failure?.addSuppressed(error)
            }
        }
        if (removeOwned) owned.asReversed().forEach { file -> attempt { file.remove() } }
        var releaseConfirmed = true
        try { lock?.release() } catch (error: Throwable) {
            releaseConfirmed = false; attempt { throw error }
        }
        try { lockChannel?.close() } catch (error: Throwable) {
            releaseConfirmed = false; attempt { throw error }
        }
        lock = null; lockChannel = null
        // Do not admit a fresh owner while close/lock release remains unconfirmed.
        if (removeOwned && releaseConfirmed) attempt { claim?.remove() }
        claim = null
        failure?.let { throw it }
    }
}

private fun shaHex(bytes: ByteArray) = bytes.joinToString("") { (it.toInt() and 255).toString(16).padStart(2, '0') }

/** Consume at most the pinned byte count plus one byte, never buffer the entire source. */
private suspend fun transferPinned(input: InputStream, output: FileChannel?) {
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(BUFFER_SIZE)
    var total = 0L
    var signatureOffset = 0
    while (true) {
        currentCoroutineContext().ensureActive()
        val limit = minOf(buffer.size.toLong(), PINNED_OVERVIEW_SIZE - total + 1L).toInt()
        val n = input.read(buffer, 0, limit)
        if (n < 0) break
        require(n in 1..limit && total + n <= PINNED_OVERVIEW_SIZE) { "Неверный размер обзора" }
        val signatureBytes = minOf(n, SQLITE_SIGNATURE.size - signatureOffset)
        for (i in 0 until signatureBytes) require(buffer[i] == SQLITE_SIGNATURE[signatureOffset + i]) { "Не SQLite" }
        signatureOffset += signatureBytes
        digest.update(buffer, 0, n)
        if (output != null) {
            val bytes = ByteBuffer.wrap(buffer, 0, n)
            while (bytes.hasRemaining()) {
                currentCoroutineContext().ensureActive()
                check(output.write(bytes) > 0) { "Запись обзора прервана" }
            }
        }
        total += n
    }
    currentCoroutineContext().ensureActive()
    require(total == PINNED_OVERVIEW_SIZE && signatureOffset == SQLITE_SIGNATURE.size &&
        shaHex(digest.digest()) == PINNED_OVERVIEW_SHA256) { "Контрольная сумма обзора не подтверждена" }
}

private suspend fun verifyPinned(file: OwnedOverviewFile) {
    file.checkOwned()
    require(Files.size(file.path) == PINNED_OVERVIEW_SIZE)
    Files.newInputStream(file.path, READ, NOFOLLOW_LINKS).use { transferPinned(it, null) }
    file.checkOwned()
}

private fun checkedReader(db: SQLiteDatabase): MbTilesReader {
    check(db.isReadOnly)
    db.rawQuery("PRAGMA quick_check", null).use {
        check(it.moveToFirst() && it.getString(0) == "ok" && !it.moveToNext())
    }
    fun meta(key: String) = db.rawQuery(RasterSql.META, arrayOf(key)).use {
        require(it.moveToFirst() && !it.isNull(0)); val value = it.getString(0)
        require(!it.moveToNext()); value
    }
    require(meta("format") == "png" && meta("scheme") == "tms")
    db.rawQuery("SELECT zoom_level,count(*),count(DISTINCT tile_column||':'||tile_row) FROM tiles GROUP BY zoom_level ORDER BY zoom_level", null).use { c ->
        for (z in 0..5) require(c.moveToNext() && c.getInt(0) == z && c.getLong(1) == (1L shl (2*z)) && c.getLong(1) == c.getLong(2))
        require(!c.moveToNext())
    }
    db.rawQuery("SELECT count(*) FROM tiles WHERE typeof(zoom_level)!='integer' OR zoom_level NOT BETWEEN 0 AND 5 OR typeof(tile_column)!='integer' OR typeof(tile_row)!='integer' OR tile_column NOT BETWEEN 0 AND (1 << zoom_level)-1 OR tile_row NOT BETWEEN 0 AND (1 << zoom_level)-1 OR typeof(tile_data)!='blob' OR length(tile_data) NOT BETWEEN 1 AND $MAX_TILE_BYTES", null).use {
        require(it.moveToFirst() && it.getLong(0) == 0L && !it.moveToNext())
    }
    return MbTilesReader(db).also {
        require(it.levels == (0..5).toList() && it.credit.contains("Natural Earth", ignoreCase = true))
    }
}

/** Per-session read admission. No database or reader is exposed to caller. */
internal class PinnedOverviewSession private constructor(
    private val db: SQLiteDatabase,
    private val reader: MbTilesReader,
    private val ownership: OverviewOwnership,
    private val file: OwnedOverviewFile,
    private val readAdmitted: suspend () -> Unit,
) {
    private val admission = Mutex()
    private val closing = AtomicBoolean(false)
    private var closed = false
    val levels: List<Int> get() = reader.levels.toList()
    val credit: String get() = reader.credit

    suspend fun readTile(tile: OnlineTileCoordinates): ByteArray {
        currentCoroutineContext().ensureActive()
        if (closing.get()) throw CancellationException("Сеанс обзора закрывается")
        return admission.withLock {
            currentCoroutineContext().ensureActive()
            if (closing.get() || closed) throw CancellationException("Сеанс обзора закрывается")
            if (tile.zoom !in 0..5) throw OnlineTileMissingException("За пределами обзорного набора")
            readAdmitted()
            currentCoroutineContext().ensureActive()
            // Return only bounded bytes, never a cursor, database, reader or file handle.
            reader.load(tile).also { require(it.size in 1..MAX_TILE_BYTES) }
        }
    }

    suspend fun close() {
        // Close admission before waiting for a currently active read; waiting reads are rejected.
        closing.set(true)
        withContext(NonCancellable + Dispatchers.IO) {
            admission.withLock {
                if (closed) return@withLock
                closed = true
                var dbClosed = false
                var failure: Throwable? = null
                try {
                    db.close()
                    dbClosed = !db.isOpen
                    check(dbClosed) { "База обзора не закрыта" }
                    verifyPinned(file)
                    require(SIDECARS.all { absent(file.path.parent.resolve(it)) })
                } catch (error: Throwable) { failure = error }
                try { ownership.cleanup(removeOwned = dbClosed) }
                catch (error: Throwable) {
                    if (failure == null) failure = error else failure?.addSuppressed(error)
                }
                failure?.let { throw it }
            }
        }
    }

    companion object {
        private suspend fun create(cache: File, source: () -> InputStream,
            readAdmitted: suspend () -> Unit): PinnedOverviewSession {
            val parent = checkedDirectory(cache)
            val directory = parent.resolve(PINNED_OVERVIEW_DIRECTORY)
            try { Files.createDirectory(directory) } catch (_: FileAlreadyExistsException) { }
            checkedDirectory(directory.toFile())
            require(directory.toFile().usableSpace >= PINNED_OVERVIEW_SIZE * 2L + 1_048_576L)
            val ownership = OverviewOwnership(directory)
            var db: SQLiteDatabase? = null
            try {
                ownership.acquire()
                val part = ownership.create(PART) { channel -> source().use { transferPinned(it, channel) } }
                verifyPinned(part)
                val copy = ownership.create(COPY) { channel ->
                    part.checkOwned(); Files.newInputStream(part.path, READ, NOFOLLOW_LINKS).use { transferPinned(it, channel) }
                }
                verifyPinned(copy)
                currentCoroutineContext().ensureActive()
                require(SIDECARS.all { absent(directory.resolve(it)) })
                val opened = SQLiteDatabase.openDatabase(copy.path.toString(), null,
                    SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS, DatabaseErrorHandler { })
                db = opened
                val reader = checkedReader(opened)
                currentCoroutineContext().ensureActive()
                return PinnedOverviewSession(opened, reader, ownership, copy, readAdmitted)
            } catch (failure: Throwable) {
                withContext(NonCancellable + Dispatchers.IO) {
                    var dbClosed = db == null
                    try { db?.close(); dbClosed = db?.isOpen != true }
                    catch (error: Throwable) { failure.addSuppressed(error) }
                    try { ownership.cleanup(removeOwned = dbClosed) }
                    catch (error: Throwable) { failure.addSuppressed(error) }
                }
                throw failure
            }
        }
        /** Publish ownership before returning to a possibly cancelled scope. No unscoped opener. */
        internal suspend fun <T> scoped(cache: File, source: () -> InputStream,
            readAdmitted: suspend () -> Unit, block: suspend (PinnedOverviewSession) -> T): T {
            var session: PinnedOverviewSession? = null
            var primaryFailure: Throwable? = null
            try {
                withContext(Dispatchers.IO) { session = create(cache, source, readAdmitted) }
                currentCoroutineContext().ensureActive()
                return block(requireNotNull(session))
            } catch (error: Throwable) {
                primaryFailure = error
                throw error
            } finally {
                try { session?.close() }
                catch (cleanup: Throwable) {
                    if (primaryFailure == null) throw cleanup else primaryFailure?.addSuppressed(cleanup)
                }
            }
        }
    }
}

/** Scope owns cancellation-safe publication and cleanup. No Android asset is bundled here. */
internal class PinnedOverviewStore(
    private val cache: File,
    private val source: () -> InputStream,
    private val readAdmitted: suspend () -> Unit = {},
) {
    suspend fun <T> withSession(block: suspend (PinnedOverviewSession) -> T): T =
        PinnedOverviewSession.scoped(cache, source, readAdmitted, block)
}
