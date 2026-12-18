package ru.dikora.app.ui.screens

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.ai.AiModelManager
import ru.dikora.app.data.ai.AiModelRegistry
import ru.dikora.app.data.ai.AiModelState

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class AiLocalModelStatusTest {
    @Test fun matchingSizeAndHeaderWithWrongDigestIsNeverAdvertisedAsVerifiedOrReady() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = AiModelManager(context)
        val bytes = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
            .put(byteArrayOf(0x47, 0x47, 0x55, 0x46)).putInt(3).putLong(1).putLong(0).array()
        val meta = AiModelRegistry.QWEN_2_5_0_5B.copy(id = "synthetic-status-only",
            downloadSizeBytes = bytes.size.toLong(), sha256Checksum = "0".repeat(64))
        val file = manager.getModelFile(meta)
        file.writeBytes(bytes)
        try {
            val state = manager.getModelState(meta)
            assertEquals(AiModelState.FileHeaderMatched, state)
            assertFalse(manager.verifyIntegrity(meta))
            val status = aiLocalModelStatusText(state, true)
            assertFalse(status.contains("GGUF верифицирован"))
            assertFalse(status.contains("Готова к локальному инференсу"))
            assertTrue(status.contains("размер и заголовок GGUF"))
            assertTrue(status.contains("Генерация не проверялась"))
        } finally {
            file.delete()
        }
    }

    @Test fun installedCandidateWithMissingRuntimeIsAnExplicitBlocker() {
        val status = aiLocalModelStatusText(AiModelState.FileHeaderMatched, false)
        assertTrue(status.contains("библиотека не загружена", ignoreCase = true))
        assertFalse(status.contains("Готова к локальному инференсу"))
    }

    @Test fun fileOnlyStatusKeepsRuntimeUnknownUntilExplicitlyObserved() {
        val status = aiLocalModelStatusText(AiModelState.FileHeaderMatched)
        assertTrue(status.contains("Нативная библиотека не проверялась"))
        assertTrue(status.contains("SHA-256 здесь не проверяется"))
        assertTrue(status.contains("Генерация не проверялась"))
        assertFalse(status.contains("Нативная библиотека загружена"))
    }

    @Test fun diskShortageShowsModelSizeAndFreeSpace() {
        val status = aiLocalModelStatusText(AiModelState.InsufficientStorage(491_400_032L, 299_900_000L))
        assertTrue(status, status.contains("Размер файла модели: ≈492 МБ"))
        assertTrue(status, status.contains("Свободно: 299 МБ"))
    }

    @Test fun modelThatFitsStillExplainsTheExtraDownloadReserve() {
        val status = aiLocalModelStatusText(AiModelState.InsufficientStorage(491_400_032L, 505_000_000L))
        assertTrue(status, status.contains("Свободно: 505 МБ"))
        assertTrue(status, status.contains("Для загрузки нужен запас сверх размера файла"))
        assertTrue(status, status.contains("Освободите место или выберите более компактную модель"))
    }

    @Test fun almostFullDiskIsNotReportedAsExactlyEmpty() {
        val status = aiLocalModelStatusText(AiModelState.InsufficientStorage(491_400_032L, 250_000L))
        assertTrue(status, status.contains("Свободно: менее 1 МБ"))
    }

    @Test fun missingMalformedAndUnsupportedRemainDistinct() {
        assertTrue(aiLocalModelStatusText(AiModelState.NotInstalled, null).contains("Не установлена"))
        assertTrue(aiLocalModelStatusText(AiModelState.Error("Синтетическая ошибка"), null).contains("Синтетическая ошибка"))
        assertTrue(aiLocalModelStatusText(AiModelState.UnsupportedDevice("Синтетический ABI"), null).contains("Синтетический ABI"))
    }

}
