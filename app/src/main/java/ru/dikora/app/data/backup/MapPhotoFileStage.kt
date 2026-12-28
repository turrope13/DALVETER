package ru.dikora.app.data.backup

import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardOpenOption.CREATE_NEW
import java.nio.file.StandardOpenOption.WRITE
import java.security.MessageDigest
import java.util.Locale

/**
 * File-only staging primitive. NOT a restore transaction: caller must hold exclusive
 * ownership of the supplied real directory throughout, coordinate the domain write,
 * and implement durable recovery before production use. Unsupported hard links fail closed.
 */
internal class MapPhotoFileStage private constructor(
    private val dir: Path,
    private val stage: Path,
    private val intents: List<MapPhotoRestoreIntent>
) {
    private enum class State { STAGED, PUBLISHED, CLOSED }
    private var state = State.STAGED
    private val linked = mutableSetOf<String>()

    private fun staged(intent: MapPhotoRestoreIntent) = stage.resolve(intent.localName)
    private fun target(intent: MapPhotoRestoreIntent) = dir.resolve(intent.localName)

    private fun checkOwnedDirectories() {
        require(realDirectory(dir) && realDirectory(stage) && stage.parent == dir)
    }

    private fun checkTarget(intent: MapPhotoRestoreIntent) {
        val dst = target(intent)
        Files.newDirectoryStream(dir).use { entries ->
            require(entries.none { it.fileName.toString() != intent.localName &&
                it.fileName.toString().equals(intent.localName, ignoreCase = true) })
        }
        if (intent.targetAlreadyMatches) require(matches(dst, intent))
        else require(Files.notExists(dst, NOFOLLOW_LINKS))
    }

    /** Publishes only absent, fully staged files, using an atomic no-overwrite hard link. */
    fun publish(beforeLink: (Int) -> Unit = {}) {
        check(state == State.STAGED)
        try {
            checkOwnedDirectories()
            intents.forEach { require(matches(staged(it), it)); checkTarget(it) }
            intents.filterNot { it.targetAlreadyMatches }.forEachIndexed { index, intent ->
                beforeLink(index)
                checkOwnedDirectories()
                checkTarget(intent)
                require(matches(staged(intent), intent))
                Files.createLink(target(intent), staged(intent))
                linked.add(intent.localName)
                require(matches(target(intent), intent) && Files.isSameFile(target(intent), staged(intent)))
            }
            state = State.PUBLISHED
        } catch (failure: Exception) {
            try { rollback() } catch (rollbackFailure: Exception) { failure.addSuppressed(rollbackFailure) }
            throw failure
        }
    }

    /** Roll back only links owned by this stage; on interference, preserve evidence and fail. */
    fun rollback() {
        check(state != State.CLOSED)
        checkOwnedDirectories()
        for (intent in intents.filter { it.localName in linked }.asReversed()) {
            val dst = target(intent)
            if (!Files.notExists(dst, NOFOLLOW_LINKS)) {
                require(matches(dst, intent) && matches(staged(intent), intent) && Files.isSameFile(dst, staged(intent))) {
                    "MAP_PHOTO_STAGE_ROLLBACK_CONFLICT"
                }
                Files.delete(dst)
            }
            linked.remove(intent.localName)
        }
        cleanStage()
    }

    /** File publication accepted by caller; this does not certify any domain write. */
    fun finish() {
        check(state == State.PUBLISHED)
        checkOwnedDirectories()
        require(intents.all { matches(target(it), it) && matches(staged(it), it) })
        require(intents.filterNot { it.targetAlreadyMatches }.all { Files.isSameFile(target(it), staged(it)) })
        cleanStage()
    }

    private fun cleanStage() {
        checkOwnedDirectories()
        val expected = intents.map { it.localName }.toSet()
        Files.newDirectoryStream(stage).use { entries ->
            require(entries.all { it.fileName.toString() in expected && Files.isRegularFile(it, NOFOLLOW_LINKS) })
        }
        for (intent in intents) {
            val path = staged(intent)
            if (!Files.notExists(path, NOFOLLOW_LINKS)) {
                require(matches(path, intent))
                Files.delete(path)
            }
        }
        Files.delete(stage)
        state = State.CLOSED
    }

    companion object {
        private val namePattern = Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,119}\\.(?:jpg|jpeg|png|webp)")
        private val digestPattern = Regex("[0-9a-f]{64}")
        private fun realDirectory(path: Path): Boolean = Files.isDirectory(path, NOFOLLOW_LINKS) &&
            path == path.toAbsolutePath().normalize() && path == path.toRealPath()
        private fun sha(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) }
        private fun matches(path: Path, intent: MapPhotoRestoreIntent): Boolean {
            if (!Files.isRegularFile(path, NOFOLLOW_LINKS) || Files.size(path) != intent.byteCount.toLong()) return false
            val md = MessageDigest.getInstance("SHA-256")
            Files.newInputStream(path, NOFOLLOW_LINKS).use { input ->
                val buffer = ByteArray(8192)
                var total = 0L
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    if (count == 0) return false
                    total += count
                    if (total > intent.byteCount) return false
                    md.update(buffer, 0, count)
                }
                return total == intent.byteCount.toLong() && md.digest().joinToString("") { "%02x".format(it.toInt() and 255) } == intent.sha256
            }
        }

        fun create(dir: Path, intents: List<MapPhotoRestoreIntent>, media: List<Pair<String, ByteArray>>): MapPhotoFileStage {
            require(realDirectory(dir) && intents.size in 1..64 && media.size == intents.size)
            val reviewed = intents.toList()
            require(reviewed.map { it.localName.lowercase(Locale.ROOT) }.toSet().size == reviewed.size)
            require(reviewed.map { it.archivePath }.toSet().size == reviewed.size)
            require(reviewed.all { namePattern.matches(it.localName) && !it.localName.contains("..") &&
                digestPattern.matches(it.sha256) && it.byteCount in 1..8_388_608 })
            require(reviewed.sumOf { it.byteCount.toLong() } <= 64L * 1024 * 1024)
            val byPath = media.toMap()
            require(byPath.size == media.size && byPath.keys == reviewed.map { it.archivePath }.toSet())
            val owned = Files.createTempDirectory(dir, ".dalveter-photo-stage-")
            val handle = MapPhotoFileStage(dir, owned, reviewed)
            val created = mutableListOf<Path>()
            try {
                handle.checkOwnedDirectories()
                reviewed.forEach(handle::checkTarget)
                for (intent in reviewed) {
                    val bytes = requireNotNull(byPath[intent.archivePath])
                    require(bytes.size == intent.byteCount)
                    val copy = bytes.copyOf()
                    require(sha(copy) == intent.sha256)
                    val path = handle.staged(intent)
                    Files.newOutputStream(path, CREATE_NEW, WRITE).use { out ->
                        created.add(path)
                        out.write(copy)
                    }
                    require(matches(path, intent))
                }
                return handle
            } catch (failure: Exception) {
                try {
                    handle.checkOwnedDirectories()
                    // These exact names were created exclusively by this attempt, under caller ownership.
                    for (path in created.asReversed()) {
                        require(path.parent == owned && Files.isRegularFile(path, NOFOLLOW_LINKS))
                        Files.delete(path)
                    }
                    Files.delete(owned)
                } catch (cleanupFailure: Exception) { failure.addSuppressed(cleanupFailure) }
                throw failure
            }
        }
    }
}
