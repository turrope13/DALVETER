package ru.dikora.app.data.backup

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.security.MessageDigest
import java.util.UUID

internal enum class RestoreSnapshotKind { BASELINE, CANDIDATE }

internal data class RestoreSnapshotSource(val name: String, val open: () -> InputStream)
internal data class RestoreSnapshotReference(
    val operationId: UUID,
    val kind: RestoreSnapshotKind,
    val manifestSha256: String
)

/**
 * Experimental write-once snapshot container, not a live database copier.
 * Sources must be consistent logical exports supplied under an external exclusive guard.
 * A failed attempt leaves evidence intact; it cannot overwrite an existing generation.
 * The caller must persist the returned reference independently before authorizing restore.
 */
internal class RestoreSnapshotStore(private val root: File, private val maxBytes: Long) {
    internal fun storageRoot() = checkedRestoreRoot(root)

    private val safeName = Regex("[A-Za-z0-9][A-Za-z0-9_.-]{0,127}")
    private val hashPattern = Regex("[0-9a-f]{64}")

    fun create(
        operationId: UUID,
        kind: RestoreSnapshotKind,
        sources: List<RestoreSnapshotSource>,
        checkCancellation: () -> Unit = {}
    ): RestoreSnapshotReference {
        val sourceList = sources.toList()
        require(maxBytes > 0 && sourceList.size in 1..64)
        require(sourceList.all { safeName.matches(it.name) } && sourceList.map { it.name }.distinct().size == sourceList.size)
        val rootPath = root.toPath()
        require(Files.isDirectory(rootPath, LinkOption.NOFOLLOW_LINKS)) { "Private snapshot root required" }
        checkCancellation()
        val operation = rootPath.resolve(operationId.toString())
        try {
            Files.createDirectory(operation)
        } catch (_: FileAlreadyExistsException) {
            require(Files.isDirectory(operation, LinkOption.NOFOLLOW_LINKS)) { "Invalid operation directory" }
        }
        val generation = Files.createDirectory(operation.resolve(kind.name))
        val data = Files.createDirectory(generation.resolve("data"))
        val buffer = ByteArray(64 * 1024)
        val bytes = ByteBuffer.wrap(buffer)
        var total = 0L
        val files = try {
            sourceList.sortedBy { it.name }.map { source ->
                checkCancellation()
                val digest = MessageDigest.getInstance("SHA-256")
                var size = 0L
                FileChannel.open(data.resolve(source.name), StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE).use { output ->
                    source.open().use { input ->
                        while (true) {
                            checkCancellation()
                            val remaining = maxBytes - total
                            val requested = if (remaining >= buffer.size) buffer.size else remaining.toInt() + 1
                            val count = input.read(buffer, 0, requested)
                            checkCancellation()
                            if (count == -1) break
                            if (count <= 0 || count > requested) throw IOException("Snapshot input stalled or invalid")
                            if (count.toLong() > remaining) throw IOException("Snapshot exceeds byte budget")
                            bytes.clear()
                            bytes.limit(count)
                            while (bytes.hasRemaining()) {
                                checkCancellation()
                                if (output.write(bytes) <= 0) throw IOException("Snapshot output stalled")
                            }
                            digest.update(buffer, 0, count)
                            total += count.toLong()
                            size += count.toLong()
                        }
                    }
                    checkCancellation()
                    output.force(true)
                    checkCancellation()
                }
                RestoreCheckpointFile(source.name, size, digest.digest().hex())
            }
        } finally {
            buffer.fill(0)
        }
        val verification = verifyRestoreCheckpoint(data.toFile(), files, maxBytes, checkCancellation)
        if (!verification.verified) throw IOException("Snapshot verification failed: " + verification.reason)
        val manifest = encode(operationId, kind, files)
        checkCancellation()
        FileChannel.open(generation.resolve("manifest.txt"), StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE).use { output ->
            val bytes = ByteBuffer.wrap(manifest)
            while (bytes.hasRemaining()) {
                checkCancellation()
                if (output.write(bytes) <= 0) throw IOException("Manifest output stalled")
            }
            checkCancellation()
            output.force(true)
            checkCancellation()
        }
        val reference = RestoreSnapshotReference(operationId, kind, sha256(manifest))
        val reopened = verify(reference, checkCancellation)
        if (!reopened.verified) throw IOException("Snapshot readback failed: " + reopened.reason)
        checkCancellation()
        return reference
    }

    /** Reopen only against an independently retained reference; never trust a manifest on its own. */
    fun verify(reference: RestoreSnapshotReference, checkCancellation: () -> Unit = {}): RestoreCheckpointVerification =
        verifyGeneration(reference, checkCancellation, null)

    /** Compare live logical exports only after authenticating the pinned staged generation. */
    internal fun verifyReadback(
        reference: RestoreSnapshotReference,
        readbackSources: () -> List<RestoreSnapshotSource>,
        checkCancellation: () -> Unit
    ): RestoreCheckpointVerification = verifyGeneration(reference, checkCancellation) { expected ->
        compareRestoreReadback(expected, readbackSources(), checkCancellation)
    }

    private fun verifyGeneration(
        reference: RestoreSnapshotReference,
        checkCancellation: () -> Unit,
        verifyReadback: ((List<RestoreCheckpointFile>) -> RestoreCheckpointVerification)?
    ): RestoreCheckpointVerification {
        fun fail(reason: String) = RestoreCheckpointVerification(false, reason)
        if (maxBytes <= 0 || !hashPattern.matches(reference.manifestSha256)) return fail("Invalid snapshot reference")
        return try {
            checkCancellation()
            val rootPath = root.toPath()
            val operation = rootPath.resolve(reference.operationId.toString())
            val generation = operation.resolve(reference.kind.name)
            val directories = listOf(rootPath, operation, generation)
            val identities = directories.map { restoreAttributes(it) }
            if (identities.any { !it.isDirectory })
                return fail("Snapshot generation unavailable")
            fun exactGeneration(): Boolean {
                val expected = setOf("manifest.txt", "data")
                val actual = mutableSetOf<String>()
                Files.newDirectoryStream(generation).use { children ->
                    for (child in children) {
                        checkCancellation()
                        if (child.fileName.toString() !in expected || !actual.add(child.fileName.toString())) return false
                    }
                }
                return actual == expected
            }
            if (!exactGeneration()) return fail("Unexpected snapshot generation entries")
            val manifestPath = generation.resolve("manifest.txt")
            val manifestBefore = restoreAttributes(manifestPath)
            if (!manifestBefore.isRegularFile) return fail("Snapshot manifest missing")
            val manifest = readBounded(manifestPath, checkCancellation)
            if (sha256(manifest) != reference.manifestSha256) return fail("Snapshot manifest checksum mismatch")
            val lines = manifest.toString(Charsets.UTF_8).split('\n')
            if (lines.size !in 3..66 || lines.last() != "" ||
                lines.first() != "1|${reference.operationId}|${reference.kind.name}") return fail("Snapshot identity mismatch")
            val files = lines.drop(1).dropLast(1).map { line ->
                val fields = line.split('|')
                if (fields.size != 3) return fail("Invalid snapshot entry")
                val size = fields[1].toLongOrNull() ?: return fail("Invalid snapshot size")
                RestoreCheckpointFile(fields[0], size, fields[2])
            }
            if (!encode(reference.operationId, reference.kind, files).contentEquals(manifest))
                return fail("Noncanonical snapshot manifest")
            val verified = verifyRestoreCheckpoint(generation.resolve("data").toFile(), files, maxBytes, checkCancellation)
            if (!verified.verified) return verified
            if (verifyReadback != null) {
                val matched = verifyReadback(files)
                if (!matched.verified) return matched
                // The staged evidence must still agree after potentially lengthy live reads.
                val rechecked = verifyRestoreCheckpoint(generation.resolve("data").toFile(), files, maxBytes, checkCancellation)
                if (!rechecked.verified) return rechecked
            }
            if (!exactGeneration() || !manifest.contentEquals(readBounded(manifestPath, checkCancellation)) ||
                !sameRestoreFile(manifestBefore, restoreAttributes(manifestPath)) ||
                directories.indices.any { !sameRestoreDirectory(identities[it], restoreAttributes(directories[it])) })
                return fail("Snapshot generation changed during verification")
            verified
        } catch (_: IOException) {
            fail("Snapshot cannot be read")
        } catch (_: java.nio.file.DirectoryIteratorException) {
            fail("Snapshot directory cannot be read")
        } catch (_: SecurityException) {
            fail("Snapshot access denied")
        }
    }

    private fun readBounded(path: Path, checkCancellation: () -> Unit): ByteArray =
        Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS).use { input ->
            val buffer = ByteArray(16 * 1024 + 1)
            var size = 0
            while (size < buffer.size) {
                checkCancellation()
                val count = input.read(buffer, size, buffer.size - size)
                checkCancellation()
                if (count == -1) break
                if (count !in 1..(buffer.size - size)) throw IOException("Manifest read stalled or invalid")
                size += count
            }
            if (size == buffer.size) throw IOException("Manifest too large")
            buffer.copyOf(size)
        }

    private fun encode(id: UUID, kind: RestoreSnapshotKind, files: List<RestoreCheckpointFile>): ByteArray =
        buildString {
            append("1|").append(id).append('|').append(kind.name).append('\n')
            files.sortedBy { it.name }.forEach {
                append(it.name).append('|').append(it.size).append('|').append(it.sha256).append('\n')
            }
        }.toByteArray(Charsets.UTF_8)

    private fun sha256(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).hex()
    private fun ByteArray.hex() = joinToString("") { "%02x".format(it.toInt() and 0xff) }
}
