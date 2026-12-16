package ru.dikora.app.data.backup

import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.FileNotFoundException
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupArchiveDocumentTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private val uri = Uri.parse("content://dalveter.test.documents/selected")
    private val manager get() = BackupArchiveManager(context)

    @Test
    fun revokedPermissionIsNotReportedAsCorruptArchive() = runBlocking {
        shadowOf(context.contentResolver).registerInputStreamSupplier(uri) {
            throw SecurityException("synthetic-private-provider-detail")
        }

        val failure = runCatching { manager.validate(uri) }.exceptionOrNull()
        assertTrue(failure is IOException)
        assertEquals("Нет доступа к выбранному архиву. Выберите его заново.", failure?.message)
    }

    @Test
    fun removedFileFailsBeforeRestoreStaging() = runBlocking {
        val before = stagingDirs()
        shadowOf(context.contentResolver).registerInputStreamSupplier(uri) {
            throw FileNotFoundException("synthetic-private-provider-detail")
        }

        val failure = manager.restore(uri, BackupRestoreMode.MERGE_ADD_NEW).exceptionOrNull()
        assertTrue(failure is IOException)
        assertEquals("Выбранный архив больше недоступен. Выберите его заново.", failure?.message)
        assertEquals(before, stagingDirs())
    }

    @Test
    fun providerOpenFailureIsReportedWithoutRetryOrStaging() = runBlocking {
        val before = stagingDirs()
        val privateDetail = "synthetic private provider open"
        var openAttempts = 0
        shadowOf(context.contentResolver).registerInputStreamSupplier(uri) {
            openAttempts++
            throw IOException(privateDetail)
        }

        val failure = manager.restore(uri, BackupRestoreMode.MERGE_ADD_NEW).exceptionOrNull()
        assertTrue(failure is IOException)
        assertEquals("Не удалось открыть выбранный архив. Выберите его заново.", failure?.message)
        assertFalse(failure?.message.orEmpty().contains(privateDetail))
        assertEquals(1, openAttempts)
        assertEquals(before, stagingDirs())
    }

    @Test
    fun readableButInvalidDocumentIsClosedAndCannotChangeData() = runBlocking {
        val before = stagingDirs()
        val prefs = context.getSharedPreferences("test-backup-document", 0)
        assertTrue(prefs.edit().putString("sentinel", "keep").commit())
        var closed = false
        shadowOf(context.contentResolver).registerInputStreamSupplier(uri) {
            object : ByteArrayInputStream("not a portable archive".toByteArray()) {
                override fun close() {
                    closed = true
                    super.close()
                }
            }
        }

        assertEquals(BackupValidationStatus.INVALID, manager.validate(uri).status)
        assertTrue(closed)
        closed = false
        assertTrue(manager.restore(uri, BackupRestoreMode.FULL_REPLACE).isFailure)
        assertTrue(closed)
        assertEquals(before, stagingDirs())
        assertEquals("keep", prefs.getString("sentinel", null))
        assertFalse(context.filesDir.resolve("snapshot.dikora").exists())
    }

    @Test
    fun cancellationFromDocumentProviderIsNotReturnedAsRestoreFailure() = runBlocking {
        val before = stagingDirs()
        shadowOf(context.contentResolver).registerInputStreamSupplier(uri) {
            throw CancellationException("document selection interrupted")
        }

        val failure = runCatching { manager.restore(uri, BackupRestoreMode.MERGE_ADD_NEW) }.exceptionOrNull()
        assertTrue(failure is CancellationException)
        assertEquals("document selection interrupted", failure?.message)
        assertEquals(before, stagingDirs())
    }

    @Test
    fun sourceCloseFailureStaysInsideRestoreResult() = runBlocking {
        val before = stagingDirs()
        val privateDetail = "synthetic private provider close"
        shadowOf(context.contentResolver).registerInputStreamSupplier(uri) {
            object : ByteArrayInputStream("not a portable archive".toByteArray()) {
                override fun close() { throw IOException(privateDetail) }
            }
        }

        val failure = manager.restore(uri, BackupRestoreMode.MERGE_ADD_NEW).exceptionOrNull()
        assertTrue(failure is IOException)
        assertEquals("Не удалось завершить чтение выбранного архива.", failure?.message)
        assertFalse(failure?.message.orEmpty().contains(privateDetail))
        assertEquals(before, stagingDirs())
    }

    @Test
    fun readFailureIsNotTreatedAsAnInvalidArchiveDuringPreview() = runBlocking {
        val privateDetail = "synthetic private provider read"
        var closed = false
        shadowOf(context.contentResolver).registerInputStreamSupplier(uri) {
            object : ByteArrayInputStream(ByteArray(1)) {
                override fun read(): Int = throw IOException(privateDetail)
                override fun read(buffer: ByteArray, offset: Int, length: Int): Int = throw IOException(privateDetail)
                override fun close() { closed = true }
            }
        }

        val failure = runCatching { manager.validate(uri) }.exceptionOrNull()
        assertTrue(failure is IOException)
        assertEquals("Не удалось прочитать выбранный архив. Проверьте доступ к файлу.", failure?.message)
        assertTrue(closed)
    }

    @Test
    fun providerReadFailureHasStableRestoreMessageAndReleasesStaging() = runBlocking {
        val before = stagingDirs()
        val privateDetail = "synthetic private provider read after opening"
        shadowOf(context.contentResolver).registerInputStreamSupplier(uri) {
            object : ByteArrayInputStream(ByteArray(1)) {
                override fun read(): Int = throw IOException(privateDetail)
                override fun read(buffer: ByteArray, offset: Int, length: Int): Int = throw IOException(privateDetail)
            }
        }

        val failure = manager.restore(uri, BackupRestoreMode.FULL_REPLACE).exceptionOrNull()
        assertEquals("Не удалось прочитать выбранный архив. Проверьте доступ к файлу.", failure?.message)
        assertFalse(failure?.message.orEmpty().contains(privateDetail))
        assertEquals(before, stagingDirs())
    }

    @Test
    fun lateProviderCancellationStillClosesArchiveAndDoesNotReturnResult() = runBlocking {
        val before = stagingDirs()
        var closed = false
        shadowOf(context.contentResolver).registerInputStreamSupplier(uri) {
            object : ByteArrayInputStream(ByteArray(1)) {
                override fun read(): Int = throw CancellationException("synthetic read cancelled")
                override fun read(buffer: ByteArray, offset: Int, length: Int): Int = throw CancellationException("synthetic read cancelled")
                override fun close() { closed = true }
            }
        }

        val failure = runCatching { manager.restore(uri, BackupRestoreMode.MERGE_ADD_NEW) }.exceptionOrNull()
        assertTrue(failure is CancellationException)
        assertTrue(closed)
        assertEquals(before, stagingDirs())
    }

    private fun stagingDirs() = context.cacheDir.list().orEmpty().filter { it.startsWith("restore-staging-") }.toSet()
}
