package ru.dikora.app.ui

import android.Manifest
import android.app.Application
import android.os.Build
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import ru.dikora.app.data.safety.SafetyLoadResult
import ru.dikora.app.data.safety.SafetyReminderScheduler
import ru.dikora.app.data.safety.SafetyRepository
import ru.dikora.app.data.safety.SafetySnapshot
import ru.dikora.app.data.safety.SafetyStorage
import ru.dikora.app.data.safety.SafetyWriteResult
import ru.dikora.app.ui.screens.SafetyScreen
import ru.dikora.app.ui.theme.DikoraTheme

/** In-process semantic editor test. Not an external IME or alarm delivery test. */
@RunWith(JUnit4::class)
class SafetyEditorDeviceTest {
    @get:Rule val compose = createComposeRule()

    @Test fun titleAcceptsExactInputAndCancelDoesNotSaveOrRequestPermission() {
        assertEquals("This device check must execute on API 35", 35, Build.VERSION.SDK_INT)
        val app = ApplicationProvider.getApplicationContext<Application>()
        val permission = app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
        val snapshot = SafetySnapshot()
        val writeAttempts = AtomicInteger()
        val createdCallbacks = AtomicInteger()
        val externalLaunchAttempts = AtomicInteger()
        val storage = object : SafetyStorage {
            override fun load() = SafetyLoadResult.Success(snapshot)
            override fun update(transform: (SafetySnapshot) -> SafetySnapshot): SafetyWriteResult {
                writeAttempts.incrementAndGet()
                return SafetyWriteResult.Failure("Editor fixture must not save")
            }
        }
        val repository = SafetyRepository(storage)
        val registryOwner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(
                    requestCode: Int,
                    contract: ActivityResultContract<I, O>,
                    input: I,
                    options: ActivityOptionsCompat?
                ) {
                    externalLaunchAttempts.incrementAndGet()
                    error("Editor fixture must not launch permission or Settings activity")
                }
            }
        }
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registryOwner) {
                DikoraTheme(darkTheme = false) {
                    SafetyScreen(
                        repository, SafetyReminderScheduler(app),
                        onSafetyPlanCreated = { createdCallbacks.incrementAndGet(); null },
                        onBack = {}
                    )
                }
            }
        }

        val newPlan = "Создать план безопасности"
        val dialogTitle = "Новый план безопасности"
        val editorTag = "dv_safety_name"
        val emptyPlans = "Планов пока нет"
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText(emptyPlans).fetchSemanticsNodes().isNotEmpty()
        }

        fun openEditor() {
            compose.onNodeWithText(newPlan).assertIsEnabled().performClick()
            compose.onNodeWithText(dialogTitle).assertIsDisplayed()
            compose.onAllNodesWithTag(editorTag, useUnmergedTree = true).assertCountEquals(1)
        }
        fun editor() = compose.onNodeWithTag(editorTag, useUnmergedTree = true)
        fun textIs(value: String) = SemanticsMatcher.expectValue(
            SemanticsProperties.EditableText, AnnotatedString(value)
        )
        fun cancelEditor() {
            compose.onNodeWithText("Отмена").assertIsEnabled().performClick()
            compose.onNodeWithText(dialogTitle).assertDoesNotExist()
            compose.onNodeWithText(emptyPlans).assertIsDisplayed()
        }

        openEditor()
        val focusedEditor = editor().assertIsDisplayed().assertIsEnabled().assert(textIs(""))
        focusedEditor.performSemanticsAction(SemanticsActions.RequestFocus) { requestFocus ->
            assertTrue("The Safety title must accept app-owned semantic focus", requestFocus())
        }
        val title = "SAFETYEDITORFIXTURE"
        focusedEditor.assertIsFocused().performTextInput(title)
        editor().assertIsDisplayed().assertIsFocused().assert(textIs(title))
        cancelEditor()

        openEditor()
        editor().assert(textIs(""))
        cancelEditor()
        compose.waitForIdle()
        assertTrue((repository.load() as SafetyLoadResult.Success).snapshot.plans.isEmpty())
        assertEquals("No attempt to save a Safety plan", 0, writeAttempts.get())
        assertEquals("No Safety-plan creation callback", 0, createdCallbacks.get())
        assertEquals("No permission or Settings activity launch attempted", 0, externalLaunchAttempts.get())
        assertEquals("Notification permission remains unchanged", permission,
            app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS))
    }
}
