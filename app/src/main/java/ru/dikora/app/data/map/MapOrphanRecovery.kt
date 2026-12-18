package ru.dikora.app.data.map

import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes
import java.nio.file.attribute.FileTime
import java.nio.file.NoSuchFileException
import java.security.MessageDigest
import java.util.UUID

/** Explicit recovery only: interrupted deletion and import cannot be distinguished reliably. */
internal object MapOrphanRecovery {
    const val MAX_BYTES = 2L * 1024 * 1024 * 1024
    private const val MAX_SCAN = 100_000
    private const val MAX_RESULTS = 50

    fun scan(root: File, indexedIds: Set<String>, checkCancellation: () -> Unit = {}): MapRecoveryScan {
        val dir = root.toPath()
        require(!Files.isSymbolicLink(dir)) { "Недопустимый каталог карт." }
        if (Files.notExists(dir, NOFOLLOW_LINKS)) return MapRecoveryScan(emptyList(), false)
        val rootBefore = attributes(dir)
        require(rootBefore.isDirectory) { "Каталог карт недоступен." }
        val found = mutableListOf<MapRecoveryCandidate>()
        var visited = 0
        var limited = false
        Files.newDirectoryStream(dir).use { paths ->
            for (path in paths) {
                checkCancellation()
                if (++visited > MAX_SCAN) { limited = true; break }
                val id = path.fileName.toString().removeSuffix(".map")
                if (path.fileName.toString() != "$id.map" || !canonicalId(id) || id in indexedIds) continue
                val attr = try { attributes(path) } catch (_: java.nio.file.NoSuchFileException) { continue }
                if (!attr.isRegularFile) continue
                val size = attr.size()
                if (size !in 24..MAX_BYTES) continue
                val validPrefix = try { Files.newInputStream(path, NOFOLLOW_LINKS).use { readMapsforgePrefix(it, checkCancellation) }; true }
                    catch (_: java.io.IOException) { false }
                if (!validPrefix) continue
                val after = try { attributes(path) } catch (_: java.nio.file.NoSuchFileException) { continue }
                if (!sameFile(attr, after)) continue
                if (found.size == MAX_RESULTS) { limited = true; break }
                found += MapRecoveryCandidate(id, size, after.lastModifiedTime(), after.fileKey())
            }
        }
        checkCancellation()
        require(sameDirectory(rootBefore, attributes(dir))) { "Каталог карт изменился во время поиска." }
        return MapRecoveryScan(found.sortedBy { it.id }, limited)
    }

    /** Read only, no deletion or rename. Verify the selected file again, not a stale scan result. */
    fun inspect(root: File, candidate: MapRecoveryCandidate, checkCancellation: () -> Unit = {}): RecoveredMap {
        require(canonicalId(candidate.id)) { "Некорректный идентификатор карты." }
        val dir = root.toPath()
        val rootBefore = attributes(dir)
        require(rootBefore.isDirectory) { "Каталог карт недоступен." }
        val path = dir.resolve("${candidate.id}.map")
        val before = try { attributes(path) } catch (_: NoSuchFileException) {
            error("Файл карты больше недоступен. Повторите поиск.")
        }
        require(before.isRegularFile && before.size() == candidate.byteCount && before.size() in 24..MAX_BYTES &&
            before.lastModifiedTime() == candidate.scanModifiedTime && before.fileKey() == candidate.scanFileKey) {
            "Файл карты изменился после поиска. Повторите поиск."
        }
        val digest = MessageDigest.getInstance("SHA-256")
        var size = 0L
        Files.newInputStream(path, NOFOLLOW_LINKS).use { input ->
            val prefix = readMapsforgePrefix(input, checkCancellation)
            digest.update(prefix)
            size += prefix.size
            val buffer = ByteArray(64 * 1024)
            while (true) {
                checkCancellation()
                val count = input.read(buffer)
                if (count < 0) break
                require(count in 1..buffer.size) { "Чтение карты остановилось или вернуло неверный размер." }
                size += count
                require(size <= before.size()) { "Размер карты изменился." }
                digest.update(buffer, 0, count)
            }
        }
        checkCancellation()
        val after = attributes(path)
        require(after.isRegularFile && size == before.size() && after.size() == size &&
            sameFile(before, after)) { "Файл карты изменился во время проверки." }
        require(sameDirectory(rootBefore, attributes(dir))) { "Каталог карт изменился во время проверки." }
        return RecoveredMap(size, digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) })
    }

    private fun sameDirectory(before: BasicFileAttributes, after: BasicFileAttributes) =
        after.isDirectory && before.fileKey() == after.fileKey() &&
            (before.fileKey() != null || before.lastModifiedTime() == after.lastModifiedTime())

    private fun sameFile(before: BasicFileAttributes, after: BasicFileAttributes) =
        after.isRegularFile && before.size() == after.size() &&
            before.lastModifiedTime() == after.lastModifiedTime() && before.fileKey() == after.fileKey()

    private fun attributes(path: Path) = Files.readAttributes(path, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
    private fun canonicalId(id: String) = runCatching { UUID.fromString(id).toString() }.getOrNull() == id
    data class RecoveredMap(val byteCount: Long, val sha256: String)
}

data class MapRecoveryCandidate(
    val id: String,
    val byteCount: Long,
    internal val scanModifiedTime: FileTime,
    internal val scanFileKey: Any?,
)
data class MapRecoveryScan(val candidates: List<MapRecoveryCandidate>, val limited: Boolean)
