package ru.dikora.app.ui

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.core.app.ActivityOptionsCompat
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.ui.screens.BackupCenterSection
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w480dp-h1450dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BackupPreviewPickerUiTest {
    @get:Rule val compose = createComposeRule()
    private val syntheticUri = Uri.parse("content://dalveter.test.documents/known-invalid")

    @Test fun missingPickerPreservesAndLabelsPreviousResultAndCanRetry() {
        val picker = FakePicker()
        show(picker)
        chooseInvalidArchive(picker)
        compose.runOnIdle { picker.failure = ActivityNotFoundException("private synthetic detail") }

        verifyButton().performClick()

        compose.onNodeWithText("Не удалось открыть выбор архива.", substring = true).assertExists()
        compose.onNodeWithText("Ниже показан предыдущий результат.", substring = true).assertExists()
        compose.onNodeWithText("Архив не прошёл проверку").assertExists()
        compose.onNodeWithText("private synthetic detail", substring = true).assertDoesNotExist()
        verifyButton().assertIsEnabled()
        compose.onNodeWithText("Восстановить из архива (временно отключено)").assertIsNotEnabled()

        compose.runOnIdle { picker.failure = null }
        verifyButton().performClick()
        compose.runOnIdle { picker.deliver(null) }
        compose.onNodeWithText("Выбор архива отменён.", substring = true).assertExists()
        assertEquals(3, picker.launches)
    }

    @Test fun cancellingPickerDoesNotDiscardPreviousReadOnlyArchiveReport() {
        val picker = FakePicker()
        show(picker)
        chooseInvalidArchive(picker)

        verifyButton().performClick()
        compose.runOnIdle { picker.deliver(null) }

        compose.onNodeWithText("Выбор архива отменён.", substring = true).assertExists()
        compose.onNodeWithText("Ниже показан предыдущий результат.", substring = true).assertExists()
        compose.onNodeWithText("Архив не прошёл проверку").assertExists()
        verifyButton().assertIsEnabled()
    }

    @Test fun blockedPickerReportsPolicyRejectionWithoutFabricatingNewReport() {
        val picker = FakePicker().apply { failure = SecurityException("private synthetic detail") }
        show(picker)

        verifyButton().performClick()

        compose.onNodeWithText("Система не разрешила выбрать архив.", substring = true).assertExists()
        compose.onNodeWithText("Ниже показан предыдущий результат.", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Архив не прошёл проверку").assertDoesNotExist()
        compose.onNodeWithText("private synthetic detail", substring = true).assertDoesNotExist()
        verifyButton().assertIsEnabled()
    }

    @Test fun restoreUnavailablePublishesNoActionWhileReadOnlyVerificationWorks() {
        val picker = FakePicker()
        show(picker)

        compose.onNodeWithText("Восстановить из архива (временно отключено)")
            .assertIsNotEnabled()
            .assertHasNoClickAction()
        assertEquals(0, picker.launches)

        chooseInvalidArchive(picker)
        assertEquals(1, picker.launches)
        compose.onNodeWithText("Восстановить из архива (временно отключено)")
            .assertIsNotEnabled()
            .assertHasNoClickAction()
    }

    private fun verifyButton() = compose.onNodeWithText("Проверить архив")

    private fun chooseInvalidArchive(picker: FakePicker) {
        verifyButton().performClick()
        compose.runOnIdle { picker.deliver(syntheticUri) }
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Архив не прошёл проверку").fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun show(picker: FakePicker) {
        shadowOf(RuntimeEnvironment.getApplication().contentResolver).registerInputStreamSupplier(syntheticUri) {
            "synthetic not-a-zip".toByteArray().inputStream()
        }
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides picker) {
                DikoraTheme(darkTheme = false) { BackupCenterSection() }
            }
        }
    }

    private class FakePicker : ActivityResultRegistry(), ActivityResultRegistryOwner {
        override val activityResultRegistry: ActivityResultRegistry get() = this
        var failure: RuntimeException? = null
        var launches = 0
            private set
        private var request: Int? = null

        override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
            launches++
            failure?.let { throw it }
            request = requestCode
        }

        fun deliver(uri: Uri?) {
            val id = requireNotNull(request)
            request = null
            check(dispatchResult(id, uri))
        }
    }
}
