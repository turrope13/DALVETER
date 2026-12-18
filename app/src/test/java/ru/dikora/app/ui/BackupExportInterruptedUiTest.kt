package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.ui.screens.BackupCenterScreen
import ru.dikora.app.ui.theme.DikoraTheme
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w480dp-h1100dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BackupExportInterruptedUiTest {
    @get:Rule val compose = createComposeRule()
    private val registry = SyntheticPicker()

    @Test fun acceptedDestinationAfterRestorationIsNotLabelledCancelledOrAutomaticallyWritten() {
        val state = launchDestination()
        val context = ApplicationProvider.getApplicationContext<Context>()
        // Model a document created by the picker; this does not assert that real providers all do so.
        val scratch = File.createTempFile("synthetic-backup", ".zip", context.cacheDir)
        try {
            state.emulateSavedInstanceStateRestore()
            compose.runOnIdle { assertTrue(registry.dispatchResult(registry.requestCode, Uri.fromFile(scratch))) }
            assertTrue(scratch.isFile)
            assertEquals(0L, scratch.length())
            compose.onNodeWithText("Место было выбрано, но экспорт не начался", substring = true).assertExists()
            compose.onNodeWithText("Выбранный документ может остаться пустым.", substring = true).assertExists()
            compose.onNodeWithText("заново выберите место.", substring = true).assertExists()
            compose.onNodeWithText("Создание отменено.", substring = true).assertDoesNotExist()
            compose.onNodeWithText("Архив проверен до записи", substring = true).assertDoesNotExist()
            compose.onNodeWithText("Создать копию").assertIsEnabled()
        } finally {
            scratch.delete()
        }
    }

    @Test fun actualPickerCancellationKeepsExistingCancellationMessageAndAllowsExplicitRetry() {
        launchDestination()
        compose.runOnIdle { assertTrue(registry.dispatchResult<Uri?>(registry.requestCode, null)) }
        compose.onNodeWithText("Создание отменено.", substring = true).assertExists()
        compose.onNodeWithText("Создать копию").assertIsEnabled()
    }

    @Test fun previousReviewedPlanCanBeResumedAndPickerCancelledAgain() {
        launchDestination()
        compose.runOnIdle { assertTrue(registry.dispatchResult<Uri?>(registry.requestCode, null)) }
        compose.onNodeWithText("Вернуться к составу копии").performClick()
        compose.onNodeWithText("Состав локального архива").assertExists()
        compose.onNodeWithText("Выбрать место").performClick()
        compose.runOnIdle {
            assertEquals(2, registry.launchCount)
            assertTrue(registry.dispatchResult<Uri?>(registry.requestCode, null))
        }
        compose.onNodeWithText("Создание отменено.", substring = true).assertExists()
        compose.onNodeWithText("Архив проверен до записи", substring = true).assertDoesNotExist()
    }

    private fun launchDestination(): StateRestorationTester {
        val owner = object : ActivityResultRegistryOwner { override val activityResultRegistry = registry }
        val state = StateRestorationTester(compose)
        state.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                DikoraTheme(darkTheme = false) { BackupCenterScreen(onBack = {}) }
            }
        }
        compose.onNodeWithText("Создать копию").performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(hasText("Выбрать место")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Выбрать место").performClick()
        compose.runOnIdle { assertTrue(registry.requestCode >= 0) }
        return state
    }

    private class SyntheticPicker : ActivityResultRegistry() {
        var launchCount = 0
            private set
        var requestCode = -1
            private set

        override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
            check(contract is ActivityResultContracts.CreateDocument)
            launchCount++
            this.requestCode = requestCode
        }
    }
}
