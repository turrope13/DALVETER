package ru.dikora.app.data.ai

import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.security.MessageDigest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AiModelFileIntegrityTest {
    @get:Rule val folder = TemporaryFolder()
    private val bytes = "GGUF model".toByteArray()
    private val hash = MessageDigest.getInstance("SHA-256").digest(bytes)
        .joinToString("") { "%02x".format(it.toInt() and 0xff) }

    @Test fun exactContentAndDigestRequired() {
        assertTrue(verifyModelContent(bytes.inputStream(), bytes.size.toLong(), hash))
        assertFalse(verifyModelContent(bytes.inputStream(), bytes.size.toLong(), ""))
        assertFalse(verifyModelContent(bytes.inputStream(), bytes.size.toLong(), "0".repeat(64)))
        assertFalse(verifyModelContent(bytes.inputStream(), bytes.size.toLong() - 1, hash))
        assertFalse(verifyModelContent(bytes.inputStream(), bytes.size.toLong() + 1, hash))
    }

    @Test fun cancellationBeforeReadingDoesNotConsumeModelBytes() {
        val stream = bytes.inputStream()
        val failure = runCatching {
            verifyModelContent(stream, bytes.size.toLong(), hash) {
                throw java.util.concurrent.CancellationException("before read")
            }
        }.exceptionOrNull()
        assertTrue(failure is java.util.concurrent.CancellationException)
        assertEquals(bytes.size, stream.available())
    }

    @Test fun cancellationAfterReadPropagatesBeforeDigestSucceeds() {
        val stream = bytes.inputStream()
        val failure = runCatching {
            verifyModelContent(stream, bytes.size.toLong(), hash) {
                if (stream.available() == 0) throw java.util.concurrent.CancellationException("after read")
            }
        }.exceptionOrNull()
        assertTrue(failure is java.util.concurrent.CancellationException)
    }

    @Test fun impossibleReadCountFailsWithoutHashingUninitializedBytes() {
        val invalid = object : InputStream() {
            override fun read(): Int = -1
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int = length + 1
        }
        assertFalse(verifyModelContent(invalid, bytes.size.toLong(), hash))
    }

    @Test fun stalledStreamFails() {
        val stalled = object : InputStream() {
            override fun read(): Int = 0
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int = 0
        }
        assertFalse(verifyModelContent(stalled, bytes.size.toLong(), hash))
    }

    @Test fun verificationCacheRequiresMatchingIdentityHashAndModel() {
        val stamp = ModelFileStamp(64, java.nio.file.attribute.FileTime.fromMillis(100), "file-a")
        val cache = ModelVerificationCache()
        assertFalse(cache.matches("model-a", hash, stamp))
        cache.remember("model-a", hash, stamp)
        assertTrue(cache.matches("model-a", hash.uppercase(java.util.Locale.ROOT), stamp))
        assertFalse(cache.matches("model-b", hash, stamp))
        assertFalse(cache.matches("model-a", "0".repeat(64), stamp))
        assertFalse(cache.matches("model-a", hash, stamp.copy(fileKey = "file-b")))
        assertFalse(cache.matches("model-a", hash, stamp.copy(size = 65)))
        assertFalse(cache.matches("model-a", hash, stamp.copy(modifiedTime = java.nio.file.attribute.FileTime.fromMillis(101))))
    }

    @Test fun missingFileIdentityNeverGrantsCachedTrust() {
        val cache = ModelVerificationCache()
        val stamp = ModelFileStamp(64, java.nio.file.attribute.FileTime.fromMillis(100), null)
        cache.remember("model-a", hash, stamp)
        assertFalse(cache.matches("model-a", hash, stamp))
    }

    @Test fun newManagerCacheAndExplicitClearRequireFreshVerification() {
        val stamp = ModelFileStamp(64, java.nio.file.attribute.FileTime.fromMillis(100), "file-a")
        val first = ModelVerificationCache()
        first.remember("model-a", hash, stamp)
        assertFalse(ModelVerificationCache().matches("model-a", hash, stamp))
        first.clear()
        assertFalse(first.matches("model-a", hash, stamp))
    }

    @Test fun replacementWithSameSizeAndTimeCannotReuseOldFileIdentity() {
        val root = folder.newFolder("replace-model")
        val original = File(root, "original.gguf").apply { writeBytes(bytes) }
        val replacement = File(root, "replacement.gguf").apply { writeBytes(ByteArray(bytes.size) { 7 }) }
        val old = requireNotNull(modelFileStamp(original))
        Files.setLastModifiedTime(replacement.toPath(), old.modifiedTime)
        val cache = ModelVerificationCache()
        cache.remember("model-a", hash, old)
        Files.move(replacement.toPath(), original.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        val changed = requireNotNull(modelFileStamp(original))
        assertEquals(old.size, changed.size)
        assertEquals(old.modifiedTime, changed.modifiedTime)
        assertFalse(cache.matches("model-a", hash, changed))
        assertFalse(original.inputStream().use { verifyModelContent(it, old.size, hash) })
    }

    @Test fun symbolicLinksAndDirectoriesAreNotModelFiles() {
        val root = folder.newFolder("models")
        val file = File(root, "model.gguf").apply { writeBytes(bytes) }
        val link = File(root, "alias.gguf")
        Files.createSymbolicLink(link.toPath(), file.toPath())
        val aliasRoot = File(folder.root, "alias-root")
        Files.createSymbolicLink(aliasRoot.toPath(), root.toPath())
        assertEquals(bytes.size.toLong(), modelFileStamp(file)?.size)
        assertNull(modelFileStamp(link))
        assertNull(modelFileStamp(root))
        assertNull(modelFileStamp(File(aliasRoot, file.name)))
    }
}
