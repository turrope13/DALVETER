package ru.dikora.app.data.ai

import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.attribute.BasicFileAttributes
import java.nio.file.attribute.FileTime
import java.security.MessageDigest

internal data class ModelFileStamp(val size: Long, val modifiedTime: FileTime, val fileKey: Any?)

internal fun modelFileStamp(file: File): ModelFileStamp? = try {
    val attrs = Files.readAttributes(file.toPath(), BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
    if (!attrs.isRegularFile || file.parentFile?.let { Files.isSymbolicLink(it.toPath()) } == true) null
    else ModelFileStamp(attrs.size(), attrs.lastModifiedTime(), attrs.fileKey())
} catch (_: java.io.IOException) {
    null
} catch (_: SecurityException) {
    null
}

/**
 * Process-local performance hint, populated only after a successful full digest.
 * A missing file identity is not sufficient for cache reuse. Never persist trust.
 */
internal class ModelVerificationCache {
    private data class Entry(val modelId: String, val expectedHash: String, val stamp: ModelFileStamp)

    @Volatile
    private var verified: Entry? = null

    fun matches(modelId: String, expectedHash: String, stamp: ModelFileStamp): Boolean {
        val entry = verified ?: return false
        return stamp.fileKey != null && entry.modelId == modelId &&
            entry.expectedHash.equals(expectedHash, ignoreCase = true) && entry.stamp == stamp
    }

    fun remember(modelId: String, expectedHash: String, stamp: ModelFileStamp) {
        verified = if (stamp.fileKey != null) Entry(modelId, expectedHash, stamp) else null
    }

    fun clear() {
        verified = null
    }
}

/** Caller owns the stream. Exact size, progress and an expected cryptographic digest are required. */
internal fun verifyModelContent(input: InputStream, expectedBytes: Long, expectedHash: String,
    checkCancellation: () -> Unit = {}): Boolean {
    checkCancellation()
    if (expectedBytes <= 0 || !expectedHash.matches(Regex("[0-9a-fA-F]{64}"))) return false
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(64 * 1024)
    var remaining = expectedBytes
    while (remaining > 0) {
        checkCancellation()
        val requested = minOf(remaining, buffer.size.toLong()).toInt()
        val count = input.read(buffer, 0, requested)
        checkCancellation()
        if (count <= 0 || count > requested) return false
        digest.update(buffer, 0, count)
        remaining -= count
    }
    checkCancellation()
    val trailing = input.read()
    checkCancellation()
    if (trailing != -1) return false
    return digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
        .equals(expectedHash, ignoreCase = true)
}

/** A GGUF signature by itself is insufficient. Verify the supported version and bounded counts,
 * and reject a file that changes while being inspected. SHA-256 verification is still required. */
internal fun verifyModelHeader(file: File): Boolean {
    val before = modelFileStamp(file) ?: return false
    return try {
        Files.newInputStream(file.toPath(), LinkOption.NOFOLLOW_LINKS).use {
            dalveter.ai.engine.GgufProbe.inspect(it, before.size)
        }
        modelFileStamp(file) == before
    } catch (_: Exception) { false }
}
