package ru.dikora.app.data.ai

import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.attribute.FileTime
import java.time.Instant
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

    @Test fun inspectionStampRetainsFilesystemPrecision() {
        val file = folder.newFile("synthetic-stamp-only.gguf").apply { writeBytes(bytes) }
        val path = file.toPath()
        val second = 1_700_000_000L
        Files.setLastModifiedTime(path, FileTime.from(Instant.ofEpochSecond(second, 101_000L)))
        val firstTime = Files.getLastModifiedTime(path)
        val first = requireNotNull(modelFileStamp(file))
        assertEquals(first, modelFileStamp(file))

        Files.setLastModifiedTime(path, FileTime.from(Instant.ofEpochSecond(second, 809_000L)))
        val secondTime = Files.getLastModifiedTime(path)
        val secondStamp = requireNotNull(modelFileStamp(file))
        org.junit.Assume.assumeTrue("Temporary filesystem must expose sub-millisecond modification times",
            firstTime != secondTime && firstTime.toMillis() == secondTime.toMillis())
        assertEquals(first.modifiedMillis, secondStamp.modifiedMillis)
        assertNotEquals("Inspections must compare full filesystem precision", first, secondStamp)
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
