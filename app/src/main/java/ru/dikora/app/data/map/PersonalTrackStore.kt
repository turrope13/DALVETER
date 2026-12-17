package ru.dikora.app.data.map

import ru.dikora.app.data.CoordinateValidator
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.backup.withRestoreDocumentWrite
import java.io.*
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.NoSuchFileException
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.READ
import java.nio.file.StandardOpenOption.WRITE
import java.security.MessageDigest
import java.util.UUID

/** Private local checkpoint. Recovery displays saved geometry; never starts GPS. */
data class StoredPersonalTrack(val snapshot: PersonalTrackSnapshot, val revision: String)

data class PersonalTrackEntry(val id: String, val modified: Long)

/** Selection is a stable identity, not a position in the changing inventory. */
fun selectPersonalTrackId(entries: List<PersonalTrackEntry>, previousId: String?): String? =
    previousId?.takeIf { id -> entries.any { it.id == id } } ?: entries.firstOrNull()?.id

internal object PersonalTrackCodec {
    const val MAX_BYTES = 330_000
    private const val MAGIC = 0x44565431 // DVT1
    private const val HEADER_BYTES = 14
    private const val DIGEST_BYTES = 32
    private const val POINT_BYTES = 28
    private const val HEX = "0123456789abcdef"
    private fun hash(bytes: ByteArray, bodySize: Int): ByteArray =
        MessageDigest.getInstance("SHA-256").apply { update(bytes, 0, bodySize) }.digest()
    private fun hex(bytes: ByteArray): String = buildString(bytes.size * 2) {
        for (byte in bytes) {
            val n = byte.toInt() and 255
            append(HEX[n ushr 4]); append(HEX[n and 15])
        }
    }

    fun encode(snapshot: PersonalTrackSnapshot): ByteArray {
        require(snapshot.pointCount in 0..10_000 && snapshot.segments.size <= snapshot.pointCount)
        require(snapshot.segments.all { it.isNotEmpty() } && snapshot.segments.sumOf { it.size.toLong() } == snapshot.pointCount.toLong())
        // Same big-endian DVT1 bytes; one exact-sized buffer instead of multiple growing copies.
        val bodySize = HEADER_BYTES + 4 * snapshot.segments.size + POINT_BYTES * snapshot.pointCount
        require(bodySize + DIGEST_BYTES <= MAX_BYTES)
        val bytes = ByteArray(bodySize + DIGEST_BYTES)
        val out = ByteBuffer.wrap(bytes)
        out.putInt(MAGIC); out.putInt(snapshot.pointCount); out.putInt(snapshot.segments.size)
        out.put(if (snapshot.paused) 1.toByte() else 0.toByte()); out.put(if (snapshot.full) 1.toByte() else 0.toByte())
        var last = -1L
        for (segment in snapshot.segments) {
            out.putInt(segment.size)
            for (p in segment) {
                require(CoordinateValidator.isValid(p.coordinates.latitude, p.coordinates.longitude) &&
                    p.elapsedNanos > last && p.accuracyMeters.isFinite() && p.accuracyMeters in 0f..50f)
                last = p.elapsedNanos
                out.putDouble(p.coordinates.latitude); out.putDouble(p.coordinates.longitude)
                out.putLong(p.elapsedNanos); out.putFloat(p.accuracyMeters)
            }
        }
        check(out.position() == bodySize)
        out.put(hash(bytes, bodySize))
        return bytes
    }

    fun decode(bytes: ByteArray): StoredPersonalTrack {
        require(bytes.size in (HEADER_BYTES + DIGEST_BYTES)..MAX_BYTES)
        val bodySize = bytes.size - DIGEST_BYTES
        val digest = hash(bytes, bodySize)
        require(MessageDigest.isEqual(digest, bytes.copyOfRange(bodySize, bytes.size))) { "Контрольная сумма трека не совпадает" }
        return DataInputStream(ByteArrayInputStream(bytes, 0, bodySize)).use { input ->
            require(input.readInt() == MAGIC) { "Неизвестный формат трека" }
            val count = input.readInt(); val parts = input.readInt()
            require(count in 0..10_000 && parts in 0..count && (count == 0) == (parts == 0))
            fun flag(): Boolean { val value = input.readUnsignedByte(); require(value in 0..1); return value == 1 }
            val paused = flag(); val full = flag()
            var left = count; var last = -1L; var meters = 0.0
            val segments = List(parts) {
                val n = input.readInt(); require(n in 1..left); left -= n
                var previous: PersonalTrackFix? = null
                List(n) {
                    val lat = input.readDouble(); val lon = input.readDouble(); val time = input.readLong(); val accuracy = input.readFloat()
                    require(CoordinateValidator.isValid(lat, lon) && time > last && accuracy.isFinite() && accuracy in 0f..50f)
                    val fix = PersonalTrackFix(PlaceCoordinates(lat, lon), time, accuracy)
                    previous?.let { meters += requireNotNull(OfflineGeodesy.leg(it.coordinates, fix.coordinates)).meters }
                    previous = fix; last = time; fix
                }
            }
            require(left == 0 && input.read() == -1)
            StoredPersonalTrack(PersonalTrackSnapshot(segments, count, meters, paused, full), hex(digest))
        }
    }
}

/** Caller supplies an app-private directory, not external storage. All I/O belongs on an IO thread. */
class PersonalTrackStore internal constructor(
    directory: File,
    private val readInventoryAttributes: (Path) -> BasicFileAttributes
) {
    constructor(directory: File) : this(directory, {
        Files.readAttributes(it, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
    })

    private val root = directory.canonicalFile
    private fun validId(id: String) = runCatching { UUID.fromString(id).toString() == id }.getOrDefault(false)
    private fun path(id: String): File {
        require(validId(id)) { "Некорректный ID трека" }
        return File(root, "$id.dvt")
    }
    // Even list/load create the directory or lock file. Admit before taking
    // either store lock and retain the lease through verification and cleanup.
    private fun <T> locked(block: () -> T): T = withRestoreDocumentWrite(
        { error("Запись временно заблокирована.") }
    ) {
        synchronized(processLock) {
            Files.createDirectories(root.toPath())
            val lockPath = File(root, ".track.lock").toPath()
            FileChannel.open(lockPath, CREATE, WRITE, NOFOLLOW_LINKS).use { channel ->
                channel.lock().use { block() }
            }
        }
    }
    private fun read(file: File): StoredPersonalTrack? {
        val p = file.toPath()
        if (Files.notExists(p, NOFOLLOW_LINKS)) return null
        require(Files.isRegularFile(p, NOFOLLOW_LINKS)) { "Недопустимый файл трека" }
        // The size and bytes must belong to the same opened file. Never follow a
        // link that replaced the directory entry after the regular-file check.
        return FileChannel.open(p, READ, NOFOLLOW_LINKS).use { channel ->
            val size = channel.size()
            require(size in 46L..PersonalTrackCodec.MAX_BYTES.toLong())
            val bytes = ByteArray(size.toInt())
            val buffer = ByteBuffer.wrap(bytes)
            while (buffer.hasRemaining()) {
                if (channel.read(buffer) <= 0) throw IOException("Не удалось полностью прочитать трек")
            }
            if (channel.read(ByteBuffer.allocate(1)) != -1) throw IOException("Размер трека изменился")
            PersonalTrackCodec.decode(bytes)
        }
    }
    fun load(id: String): StoredPersonalTrack? = locked { read(path(id)) }

    /** Include damaged regular records for diagnosis; never follow links or expose temp files. */
    fun list(): List<PersonalTrackEntry> = locked {
        Files.newDirectoryStream(root.toPath(), "*.dvt").use { stream ->
            stream.mapNotNull { entry ->
                val id = entry.fileName.toString().removeSuffix(".dvt")
                if (!validId(id)) return@mapNotNull null
                // One no-follow observation supplies both the type and timestamp.
                val attributes = try {
                    readInventoryAttributes(entry)
                } catch (_: NoSuchFileException) {
                    return@mapNotNull null // Entry disappeared after directory iteration.
                }
                if (attributes.isRegularFile) PersonalTrackEntry(id, attributes.lastModifiedTime().toMillis()) else null
            }.sortedWith(compareByDescending<PersonalTrackEntry> { it.modified }.thenBy { it.id })
        }
    }

    /** Explicitly confirmed deletion of one reviewed revision. Missing, damaged or changed files fail closed. */
    fun deleteReviewed(id: String, expectedRevision: String) = locked {
        val target = path(id)
        val current = checkNotNull(read(target)) { "Файл трека не найден" }
        check(current.revision == expectedRevision) { "Запись трека изменилась" }
        Files.delete(target.toPath())
    }

    /** null revision permits creation only. A damaged or changed record is never overwritten. */
    fun save(id: String, snapshot: PersonalTrackSnapshot, expectedRevision: String?): StoredPersonalTrack {
        val target = path(id)
        val bytes = PersonalTrackCodec.encode(snapshot)
        return locked {
            val current = read(target)
            check(current?.revision == expectedRevision) { "Запись трека изменилась" }
            val next = PersonalTrackCodec.decode(bytes)
            // No I/O write or mtime change for identical, already verified content.
            // This check is under the same lock, after validating the on-disk revision.
            if (current != null && current.revision == next.revision) return@locked current
            // Checkpoints are append-only in geometry. An old point or gap cannot be erased by a stale writer.
            if (current != null) {
                val old = current.snapshot.segments; val new = next.snapshot.segments
                require(new.size >= old.size && old.indices.all { i ->
                    if (i < old.lastIndex) old[i] == new[i] else new[i].size >= old[i].size && new[i].subList(0, old[i].size) == old[i]
                }) { "Контрольный снимок теряет записанные точки" }
                if (current.snapshot.paused && old.isNotEmpty()) {
                    require(new[old.lastIndex].size == old.last().size) {
                        "После паузы необходим новый сегмент трека"
                    }
                    require(next.snapshot.paused || next.snapshot.pointCount > current.snapshot.pointCount) {
                        "До первой новой точки контрольный снимок должен сохранять паузу"
                    }
                }
                require(!current.snapshot.full || next.snapshot.full && next.snapshot.pointCount == current.snapshot.pointCount)
            }
            val temp = Files.createTempFile(root.toPath(), ".track-", ".tmp")
            try {
                FileOutputStream(temp.toFile()).use { it.write(bytes); it.fd.sync() }
                Files.move(temp, target.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
                val stored = requireNotNull(read(target))
                check(stored.revision == next.revision)
                stored
            } finally { Files.deleteIfExists(temp) }
        }
    }
    private companion object { val processLock = Any() }
}
