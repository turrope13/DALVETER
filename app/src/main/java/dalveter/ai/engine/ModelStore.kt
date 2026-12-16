package dalveter.ai.engine

import java.io.InputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption.WRITE
import java.nio.file.Path
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean

/** Single owner per private directory, worker-only operations. No cross-process locking. */
enum class StoreCode { BUSY, NOT_FOUND, SIZE, HASH, FORMAT, SPACE, IO, CONSENT, NETWORK }
class StoreFailure(val reason: StoreCode): Exception(reason.name)
data class InstalledArtifact(val sha256: String, val bytes: Long)
class PrivateModelStore(directory: Path, private val reserveBytes: Long = 256L * 1024 * 1024,
    private val freeBytes: (Path) -> Long = { Files.getFileStore(it).usableSpace }) : ModelFiles {
    private val root = directory.toAbsolutePath().normalize()
    private val active = mutableMapOf<String, Int>()
    init {
        require(reserveBytes >= 0)
        Files.createDirectories(root)
        require(Files.isDirectory(root, NOFOLLOW_LINKS))
    }
    private fun path(a: Artifact) = root.resolve(a.sha256 + ".model")
    private fun <T> io(block: () -> T): T = try { block() } catch (_: IOException) { throw StoreFailure(StoreCode.IO) }
    private fun verify(p: Path, a: Artifact, budget: RunBudget): InstalledArtifact {
        budget.check()
        if (!Files.isRegularFile(p, NOFOLLOW_LINKS)) throw StoreFailure(StoreCode.NOT_FOUND)
        if (Files.size(p) != a.bytes) throw StoreFailure(StoreCode.SIZE)
        val digest = MessageDigest.getInstance("SHA-256")
        Files.newInputStream(p, NOFOLLOW_LINKS).use { input ->
            val buf = ByteArray(128 * 1024)
            var seen = 0L
            while (true) {
                budget.check(); val n = input.read(buf)
                if (n == -1) break
                if (n <= 0 || n.toLong() > a.bytes - seen) throw StoreFailure(StoreCode.SIZE)
                digest.update(buf, 0, n); seen += n
            }
            if (seen != a.bytes) throw StoreFailure(StoreCode.SIZE)
        }
        val hash = digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
        if (hash != a.sha256) throw StoreFailure(StoreCode.HASH)
        if (a.format == Format.GGUF) Files.newInputStream(p, NOFOLLOW_LINKS).use {
            try { GgufProbe.inspect(it, a.bytes) } catch (_: BackendFailure) { throw StoreFailure(StoreCode.FORMAT) }
        }
        budget.check()
        return InstalledArtifact(hash, a.bytes)
    }
    /** The caller supplies a trusted, independently reviewed manifest; bytes alone never certify license/runtime. */
    @Synchronized fun install(a: Artifact, budget: RunBudget, open: () -> InputStream): InstalledArtifact = io {
        budget.check()
        val target = path(a)
        if (Files.exists(target, NOFOLLOW_LINKS)) return@io verify(target, a, budget)
        val free = freeBytes(root)
        if (free < reserveBytes || a.bytes > free - reserveBytes) throw StoreFailure(StoreCode.SPACE)
        val tmp = Files.createTempFile(root, ".incoming-", ".part")
        try {
            open().use { input -> Files.newOutputStream(tmp).use { output ->
                val buffer = ByteArray(128 * 1024); var remaining = a.bytes
                while (remaining > 0) {
                    budget.check()
                    val requested = minOf(buffer.size.toLong(), remaining).toInt()
                    val n = input.read(buffer, 0, requested)
                    budget.check()
                    if (n <= 0 || n > requested) throw StoreFailure(StoreCode.SIZE)
                    output.write(buffer, 0, n); remaining -= n
                }
                budget.check()
                if (input.read() != -1) throw StoreFailure(StoreCode.SIZE)
            } }
            // Flush staged bytes before verifying and publishing. Directory-entry
            // durability across power loss is a separate platform guarantee.
            FileChannel.open(tmp, WRITE, NOFOLLOW_LINKS).use { it.force(true) }
            budget.check()
            val verified = verify(tmp, a, budget)
            budget.check()
            // Publish only verified immutable content. A failed atomic move is not downgraded to a copy.
            Files.move(tmp, target, ATOMIC_MOVE)
            verified
        } finally { Files.deleteIfExists(tmp) }
    }
    @Synchronized fun inspect(a: Artifact, budget: RunBudget): InstalledArtifact = io { verify(path(a), a, budget) }
    @Synchronized fun remove(a: Artifact): Boolean = io {
        if ((active[a.sha256] ?: 0) > 0) throw StoreFailure(StoreCode.BUSY)
        Files.deleteIfExists(path(a))
    }
    /** Call on exclusive startup only; removes abandoned staging files, never committed models. */
    @Synchronized fun recoverStaging(): Int = io {
        var removed = 0
        Files.newDirectoryStream(root, ".incoming-*.part").use { entries ->
            for (p in entries) if (Files.isRegularFile(p, NOFOLLOW_LINKS) && Files.deleteIfExists(p)) removed++
        }
        removed
    }
    @Synchronized override fun acquire(artifact: Artifact, budget: RunBudget): ModelLease {
        try { inspect(artifact, budget) } catch (_: StoreFailure) { throw BackendFailure(ErrorCode.MODEL_INVALID) }
        val key = artifact.sha256
        active[key] = (active[key] ?: 0) + 1
        return object : ModelLease {
            override val path = this@PrivateModelStore.path(artifact).toString()
            private val closed = AtomicBoolean(false)
            override fun close() { if (closed.compareAndSet(false, true)) release(key) }
        }
    }
    @Synchronized private fun release(key: String) {
        val count = checkNotNull(active[key]); if (count == 1) active.remove(key) else active[key] = count - 1
    }
}
