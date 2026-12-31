package ru.dikora.app.ui

import android.app.Application
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.BuildConfig
import ru.dikora.app.ReleaseV102App
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.journal.JournalDatabase
import ru.dikora.app.data.journal.OutingKind
import ru.dikora.app.data.journal.OutingStatus
import java.util.UUID

/** Actual V113 root, actual Room store and touch dispatch; only IME inset geometry is synthetic.
 * Physical software-IME acceptance remains a separate API35 emulator gate. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw320dp-w320dp-h844dp-mdpi", fontScale = 2f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV114DiaryImeRootUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun openDiary() {
        compose.onNodeWithTag("release-v102-tab-MAP").performTouchInput { click() }.assertIsSelected()
        compose.onNodeWithTag("map-tools-open").performScrollTo().assertHasClickAction().performTouchInput { click() }
        compose.onNodeWithTag("v102-open-preparation").performScrollTo().performTouchInput { click() }
        val preparation = compose.onNodeWithTag("v1-preparation-scroll").assertExists()
        preparation.performScrollToNode(hasTestTag("v111-journal-open"))
        compose.waitUntil(20_000) {
            compose.onAllNodes(hasTestTag("v111-journal-open") and isEnabled()).fetchSemanticsNodes().size == 1
        }
        compose.onNodeWithTag("v111-journal-open").assertIsEnabled().performTouchInput { click() }
        compose.waitUntil(20_000) {
            compose.onAllNodes(hasTestTag("v111-journal-add") and isEnabled()).fetchSemanticsNodes().size == 1
        }
    }

    private fun newDraft(title: String, note: String) {
        compose.onNodeWithTag("v111-journal-list").performScrollToNode(hasTestTag("v111-journal-add"))
        compose.onNodeWithTag("v111-journal-add").performTouchInput { click() }
        val titleField = compose.onNodeWithTag("v111-journal-title")
        titleField.performScrollTo().performTouchInput { click() }
        titleField.assertIsFocused().performTextReplacement(title)
        val noteField = compose.onNodeWithTag("v111-journal-new-note")
        noteField.performScrollTo().performTouchInput { click() }
        noteField.assertIsFocused().performTextReplacement(note)
    }

    @Test fun softwareInsetKeepsFullSaveTouchableAndPreservesInputThroughBackThenRealRoomWrite() {
        assertTrue("Run exact NEXT root", BuildConfig.DALVETER_RELEASE_NEXT)
        val app = compose.activity.applicationContext
        val dao = JournalDatabase.get(app).journalDao()
        val initial = runBlocking {
            assertNull("Isolated fixture has no open outing", dao.getOpenOuting())
            dao.getAllOutingsForBackup()
        }
        val initialEvents = runBlocking { dao.getAllEventsForBackup() }
        val initialPhotos = runBlocking { dao.getAllPhotosForBackup() }
        val local = LocalStore(app)
        val keyboardHeight = 360 // px == dp at this test's explicit mdpi qualifier
        var forcedIme by mutableStateOf(WindowInsets(0, 0, 0, 0))
        compose.setContent {
            // Existing test override already compiles in V113; shared ordinary editors must
            // respect this same synthetic keyboard inset, not a separately rendered mock.
            ReleaseV102App(app, local, routeImeInsetsOverride = forcedIme)
        }
        val originalMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN or
            WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
        compose.runOnIdle { compose.activity.window.setSoftInputMode(originalMode) }
        openDiary()
        val title = "Тестовая прогулка V114 " + UUID.randomUUID().toString().take(6)
        val note = "Первая строка\nВторая строка"
        newDraft(title, note)
        compose.runOnIdle { forcedIme = WindowInsets(0, 0, 0, keyboardHeight) }
        val shellBottom = compose.onNodeWithTag("release-v102-shell").getBoundsInRoot().bottom.value
        fun saveAboveIme(): SemanticsNodeInteraction {
            val control = compose.onNodeWithTag("v111-journal-save")
                .performScrollTo().assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp)
            val bounds = control.getUnclippedBoundsInRoot()
            val visible = control.getBoundsInRoot()
            assertTrue("Diary Save overlaps synthetic keyboard: $bounds", bounds.bottom.value <= shellBottom-keyboardHeight+1f)
            assertEquals("Diary Save must not be clipped", (bounds.bottom-bounds.top).value,
                (visible.bottom-visible.top).value, 1f)
            return control
        }
        // RED on V113: the actual diary editor ignored the existing inset fixture.
        saveAboveIme()
        compose.runOnIdle {
            assertEquals(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN, compose.activity.window.attributes.softInputMode)
            compose.activity.onBackPressedDispatcher.onBackPressed()
        }
        // Back while the platform IME is visible only closes focus, not the dirty draft.
        compose.onNodeWithTag("v111-journal-editor").assertExists()
        compose.onNodeWithTag("v114-journal-discard-dialog").assertDoesNotExist()
        compose.onNodeWithTag("v111-journal-title").performScrollTo().assertTextContains(title)
        compose.onNodeWithTag("v111-journal-new-note").performScrollTo().assertTextContains(note)
        assertEquals(initial, runBlocking { dao.getAllOutingsForBackup() })
        saveAboveIme().performTouchInput { click() }
        compose.waitUntil(20_000) {
            compose.onAllNodesWithTag("v111-journal-detail").fetchSemanticsNodes().size == 1
        }
        val created = runBlocking { dao.getAllOutingsForBackup().single { it.title == title } }
        assertEquals(OutingKind.REST, created.kind)
        assertEquals(OutingStatus.ACTIVE, created.status)
        assertEquals(note, created.note)
        assertNull(created.place)
        assertEquals("OPEN", created.openSlot)
        compose.runOnIdle { forcedIme = WindowInsets(0, 0, 0, 0) }
        compose.onNodeWithTag("v111-journal-note").performScrollTo().assertTextContains(note)
        compose.onNodeWithTag("v111-journal-finish").performScrollTo().performTouchInput { click() }
        compose.onNodeWithTag("v111-journal-finish-confirm").assertIsDisplayed().performTouchInput { click() }
        compose.waitUntil(20_000) {
            compose.onAllNodesWithText("Отдых · Завершён").fetchSemanticsNodes().size == 1 &&
                compose.onAllNodesWithTag("v111-journal-finish").fetchSemanticsNodes().isEmpty()
        }
        val finished = runBlocking { requireNotNull(dao.getOuting(created.id)) }
        assertEquals(note, finished.note)
        assertNull(finished.openSlot)
        assertNotNull(finished.completedAt)
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag("v111-journal-list").assertExists()
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag("v1-preparation-scroll").assertExists()
        compose.runOnIdle { assertEquals(originalMode, compose.activity.window.attributes.softInputMode) }
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag("map-tools-back").assertExists()
        compose.onNodeWithTag("release-v102-tab-HOME").performTouchInput { click() }.assertIsSelected()
        compose.onNodeWithTag("v104-editorial-weather-hero").assertExists()
        // The route destination acquires the same temporary policy and restores it independently.
        compose.onNodeWithTag("release-v102-tab-MAP").performTouchInput { click() }
        compose.onNodeWithTag("v111-route-open").performScrollTo().performTouchInput { click() }
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("v111-route-add").fetchSemanticsNodes().size == 1 }
        compose.runOnIdle {
            assertEquals(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN, compose.activity.window.attributes.softInputMode)
            compose.activity.onBackPressedDispatcher.onBackPressed()
        }
        compose.onNodeWithContentDescription("Обзор Северной Евразии").assertExists()
        compose.runOnIdle { assertEquals(originalMode, compose.activity.window.attributes.softInputMode) }
        val all = runBlocking { dao.getAllOutingsForBackup() }
        assertEquals(initial.associateBy { it.id }, all.filter { it.id != created.id }.associateBy { it.id })
        assertEquals(initialEvents, runBlocking { dao.getAllEventsForBackup() })
        assertEquals(initialPhotos, runBlocking { dao.getAllPhotosForBackup() })
    }

    @Test fun dirtyDiaryCancelRetainsTitleAndMultilineNoteAndExplicitDiscardNeverWrites() {
        assertTrue("Run exact NEXT root", BuildConfig.DALVETER_RELEASE_NEXT)
        val app = compose.activity.applicationContext
        val dao = JournalDatabase.get(app).journalDao()
        val initial = runBlocking {
            assertNull("Isolated fixture has no open outing", dao.getOpenOuting())
            dao.getAllOutingsForBackup()
        }
        val local = LocalStore(app)
        compose.setContent { ReleaseV102App(app, local, routeImeInsetsOverride = WindowInsets(0,0,0,0)) }
        openDiary()
        val title = "Черновик дневника"
        val note = "Не сохранять автоматически\nВторая строка"
        newDraft(title,note)
        // RED on V113: explicit Cancel silently drops a changed draft.
        compose.onNodeWithText("Отмена").performScrollTo().performTouchInput { click() }
        compose.onNodeWithTag("v114-journal-discard-dialog").assertExists()
        compose.onNodeWithTag("v114-journal-discard-cancel").assertIsDisplayed().performTouchInput { click() }
        compose.onNodeWithTag("release-v102-tab-MAP").assertIsNotEnabled()
        compose.onNodeWithTag("v111-journal-title").performScrollTo().assertTextContains(title)
        compose.onNodeWithTag("v111-journal-new-note").performScrollTo().assertTextContains(note)
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag("v114-journal-discard-dialog").assertExists()
        compose.onNodeWithTag("v114-journal-discard-confirm").assertIsDisplayed().performTouchInput { click() }
        compose.onNodeWithTag("v111-journal-list").assertExists()
        compose.onNodeWithTag("release-v102-tab-MAP").assertIsEnabled()
        assertEquals(initial, runBlocking { dao.getAllOutingsForBackup() })
    }
}
