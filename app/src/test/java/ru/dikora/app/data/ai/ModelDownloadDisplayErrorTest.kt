package ru.dikora.app.data.ai

import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ModelDownloadDisplayErrorTest {
    @get:Rule val work = TemporaryFolder()

    @Test fun fileErrorDoesNotExposeAppPrivatePath() {
        val privateFile = File(work.root, "synthetic-private-model-path.gguf")
        val error = runCatching { FileInputStream(privateFile).use { } }.exceptionOrNull()
        assertTrue(error is FileNotFoundException)
        assertTrue(error?.message.orEmpty().contains(privateFile.name))
        val state = AiModelDownloadManager.DownloadState.Error(modelDownloadDisplayError(error))
        val notice = modelDownloadFailureNotice(Result.failure<Unit>(requireNotNull(error)).exceptionOrNull())
        val display = state.message
        assertFalse(display.contains(privateFile.name))
        assertFalse(notice.contains(privateFile.name))
        assertEquals("Ошибка загрузки: $display", notice)
        assertEquals("Не удалось открыть файл модели или временный файл (FileNotFoundException).", display)
    }

    @Test fun otherDiagnosticAndUnknownFallbackAreUnchanged() {
        assertEquals("Ошибка HTTP: 503", modelDownloadDisplayError(IOException("Ошибка HTTP: 503")))
        assertEquals("Ошибка загрузки файла модели.", modelDownloadDisplayError(null))
    }
}
