package ru.dikora.app.data.ai

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LocalAiMemoryDiagnosticsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val meta = AiModelRegistry.QWEN_2_5_1_5B

    @Test fun largerModelReportsItsOwnAvailableMemoryRequirement() {
        memory(total = 4_000_000_000L, available = 1_000_000_000L)
        val report = LocalLlmProvider(AiModelManager(context), meta).runDiagnostics()
        assertFalse(report.isMemorySufficient)
        val reason = requireNotNull(report.failureReason)
        assertTrue(reason, reason.contains("свободно 1000 МБ, нужно не менее 1238 МБ"))
    }

    @Test fun insufficientTotalMemoryIsNotReportedAsInsufficientFreeMemory() {
        memory(total = 2_800_000_000L, available = 1_500_000_000L)
        val report = LocalLlmProvider(AiModelManager(context), meta).runDiagnostics()
        assertFalse(report.isMemorySufficient)
        val reason = requireNotNull(report.failureReason)
        assertTrue(reason, reason.contains("всего 2800 МБ, нужно не менее 2850 МБ"))
        assertFalse(reason, reason.contains("свободно 1500 МБ, нужно"))
    }

    @Test fun halfBillionFitsTwoGigabytePhonesWhileKeepingHeavierModelGate() {
        memory(total = 2_000_000_000L, available = 800_000_000L)
        val light = AiModelRegistry.QWEN_2_5_0_5B
        assertTrue(AiModelManager(context).checkDeviceRamSufficient(light))
        val lightReport = LocalLlmProvider(AiModelManager(context), light).runDiagnostics()
        assertTrue(lightReport.isMemorySufficient)
        assertFalse(AiModelManager(context).checkDeviceRamSufficient(meta))
    }

    @Test fun androidMemoryPressureIsExplicitEvenWhenBothThresholdsAreMet() {
        memory(total = 4_000_000_000L, available = 2_000_000_000L, low = true)
        val report = LocalLlmProvider(AiModelManager(context), meta).runDiagnostics()
        assertFalse(report.isMemorySufficient)
        val reason = requireNotNull(report.failureReason)
        assertTrue(reason, reason.contains("Android сообщает о нехватке памяти"))
        memory(total = 4_000_000_000L, available = 2_000_000_000L)
        assertTrue(AiModelManager(context).checkDeviceRamSufficient(meta))
    }

    private fun memory(total: Long, available: Long, low: Boolean = false) {
        val am = requireNotNull(context.getSystemService(ActivityManager::class.java))
        shadowOf(am).setMemoryInfo(ActivityManager.MemoryInfo().apply {
            totalMem = total
            availMem = available
            lowMemory = low
        })
    }
}
