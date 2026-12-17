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
            assertEquals(AiModelState.Ready, state)
            assertFalse(manager.verifyIntegrity(meta))
            val status = statusForScreen(state, true)
            assertFalse(status.contains("GGUF верифицирован"))
            assertFalse(status.contains("Готова к локальному инференсу"))
            assertTrue(status.contains("Генерация не проверялась"))
        } finally {
            file.delete()
        }
    }

    @Test fun installedCandidateWithMissingRuntimeIsAnExplicitBlocker() {
        val status = statusForScreen(AiModelState.Ready, false)
        assertTrue(status.contains("библиотека не загружена", ignoreCase = true))
        assertFalse(status.contains("Готова к локальному инференсу"))
    }

    @Test fun missingMalformedAndUnsupportedRemainDistinct() {
        assertTrue(statusForScreen(AiModelState.NotInstalled, null).contains("Не установлена"))
        assertTrue(statusForScreen(AiModelState.Error("Синтетическая ошибка"), null).contains("Синтетическая ошибка"))
        assertTrue(statusForScreen(AiModelState.UnsupportedDevice("Синтетический ABI"), null).contains("Синтетический ABI"))
    }

    // Exact previous UI label semantics; the runtime value was not read at all.
    private fun statusForScreen(state: AiModelState, @Suppress("UNUSED_PARAMETER") runtimeLoaded: Boolean?): String =
        when (state) {
            AiModelState.Ready -> "Статус: ✓ Готова к локальному инференсу (GGUF верифицирован)"
            AiModelState.NotInstalled -> "Статус: Не установлена (файлы весов отсутствуют)"
            is AiModelState.Error -> "Статус: ✗ Ошибка: ${state.message}"
            is AiModelState.InsufficientStorage -> "Статус: ✗ Недостаточно места на накопителе"
            is AiModelState.UnsupportedDevice -> "Статус: ✗ Неподдерживаемое устройство: ${state.reason}"
            else -> "Статус: Проверка..."
        }
}
