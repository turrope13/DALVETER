package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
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
import ru.dikora.app.DikoraApp
import ru.dikora.app.data.journal.JournalDatabase
import ru.dikora.app.data.journal.OutingEntity
import ru.dikora.app.data.journal.OutingKind
import ru.dikora.app.data.journal.OutingStatus

/** RED contract for a private ordinary outdoor diary, not the public community feed. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw320dp-w320dp-h844dp-mdpi", fontScale = 2f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV111LocalJournalRootUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun homePreparationKeepsFiveDestinationsAndExistingGearEntry() {
        assertTrue("Run with -PdalveterReleaseNext=true; do not skip this contract", BuildConfig.DALVETER_RELEASE_NEXT)
        compose.setContent { DikoraApp() }
        assertFiveTabs()
        compose.onNodeWithTag("release-v102-tab-MAP").performClick().assertIsSelected()
        compose.onNodeWithTag("map-tools-open").performScrollTo().assertHasClickAction().performClick()
        compose.onNodeWithTag("v102-open-preparation").performScrollTo().performClick()
        val prep = compose.onNodeWithTag("v1-preparation-scroll").assertExists()
        prep.performScrollToNode(hasTestTag("v110-gear-open"))
        compose.onNodeWithTag("v110-gear-open").assertIsDisplayed().assertHasClickAction().assertHeightIsAtLeast(48.dp)
        back()
        compose.onNodeWithTag("map-tools-back").assertExists()
        compose.onNodeWithTag("release-v102-tab-HOME").performClick().assertIsSelected()
        compose.onNodeWithTag("v104-editorial-weather-hero").assertExists()
        assertFiveTabs()
    }

    @Test fun privateDiaryCreatesCompletesAndReadsBackWithoutChangingOldRows() {
        assertTrue("Run with -PdalveterReleaseNext=true; do not skip this contract", BuildConfig.DALVETER_RELEASE_NEXT)
        // Robolectric's own private Application/database only; no real user data, imports or backup.
        val database = JournalDatabase.get(compose.activity.applicationContext)
        val dao = database.journalDao()
        val old = OutingEntity(id = "v111-fixture-old-completed", kind = OutingKind.REST,
            title = "Старая тестовая прогулка", startedAt = 1_700_000_000_000L,
            note = "Синтетическая старая запись", status = OutingStatus.COMPLETED,
            completedAt = 1_700_000_000_100L, updatedAt = 1_700_000_000_100L, openSlot = null)
        val initial = runBlocking {
            assertNull("Isolated fixture must not have an existing open outing", dao.getOpenOuting())
            dao.insertOuting(old)
            dao.getAllOutingsForBackup()
        }
        val initialEvents = runBlocking { dao.getAllEventsForBackup() }
        val initialPhotos = runBlocking { dao.getAllPhotosForBackup() }
        val newTitle = "Тестовая лесная прогулка V111"
        val newNote = "Тест: наблюдал деревья у тропы"
        compose.setContent { DikoraApp() }
        assertFiveTabs()
        openDiary()
        awaitTag("v111-journal-add")
        val list = compose.onNodeWithTag("v111-journal-list")
        list.performScrollToNode(hasTestTag("v111-journal-item-${old.id}"))
        target("v111-journal-item-${old.id}").performClick()
        compose.onNodeWithTag("v111-journal-note").performScrollTo().assertTextContains(old.note.orEmpty())
        back()
        list.performScrollToNode(hasTestTag("v111-journal-add"))
        target("v111-journal-add").performClick()
        compose.onNodeWithTag("v111-journal-title").performScrollTo().performTextReplacement(newTitle)
        compose.onNodeWithTag("v111-journal-new-note").performScrollTo().performTextReplacement(newNote)
        compose.onNodeWithTag("v111-journal-save").performScrollTo().assertIsEnabled().performClick()
        compose.waitUntil(20_000) { runBlocking { dao.getAllOutingsForBackup().any { it.title == newTitle } } }
        val created = runBlocking { dao.getAllOutingsForBackup().single { it.title == newTitle } }
        assertEquals(OutingKind.REST, created.kind)
        assertEquals(OutingStatus.ACTIVE, created.status)
        assertEquals(newNote, created.note)
        assertEquals("OPEN", created.openSlot)
        assertNull(created.place)
        awaitTag("v111-journal-detail")
        compose.onNodeWithTag("v111-journal-note").performScrollTo().assertTextContains(newNote)
        compose.onNodeWithTag("v111-journal-finish").performScrollTo().assertIsEnabled().performClick()
        awaitTag("v111-journal-finish-confirm")
        target("v111-journal-finish-confirm").performClick()
        compose.waitUntil(20_000) { runBlocking { dao.getOuting(created.id)?.status == OutingStatus.COMPLETED } }
        val finished = runBlocking { requireNotNull(dao.getOuting(created.id)) }
        assertNull(finished.openSlot)
        assertNotNull(finished.completedAt)
        assertEquals(newNote, finished.note)
        // Room can commit before the writer's independent readback and UI refresh.
        val completedLabel = "${OutingKind.REST.label} · ${OutingStatus.COMPLETED.label}"
        compose.waitUntil(20_000) {
            compose.onAllNodesWithText(completedLabel).fetchSemanticsNodes().size == 1 &&
                compose.onAllNodesWithTag("v111-journal-finish").fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithText(completedLabel).assertExists()
        back()
        awaitTag("v111-journal-list")
        back()
        compose.onNodeWithTag("v1-preparation-scroll").assertExists()
        back()
        compose.onNodeWithTag("map-tools-back").assertExists()
        compose.onNodeWithTag("release-v102-tab-HOME").performClick().assertIsSelected()
        compose.onNodeWithTag("v104-editorial-weather-hero").assertExists()
        assertFiveTabs()
        openDiary()
        val newItem = "v111-journal-item-${created.id}"
        // LazyColumn exists during loading; the enabled add button is composed only
        // after successful Room readback with no open/ambiguous outing or pending write.
        compose.waitUntil(20_000) {
            compose.onAllNodes(hasTestTag("v111-journal-add") and isEnabled()).fetchSemanticsNodes().size == 1
        }
        compose.onNodeWithTag("v111-journal-list").performScrollToNode(hasTestTag(newItem))
        target(newItem).performClick()
        compose.onNodeWithTag("v111-journal-note").performScrollTo().assertTextContains(newNote)
        compose.onNodeWithText(completedLabel).assertExists()
        assertEquals(finished, runBlocking { dao.getOuting(created.id) })
        val after = runBlocking { dao.getAllOutingsForBackup() }
        assertEquals(initial.associateBy { it.id }, after.filter { it.id != created.id }.associateBy { it.id })
        assertEquals(initial.size + 1, after.size)
        assertEquals(initialEvents, runBlocking { dao.getAllEventsForBackup() })
        assertEquals(initialPhotos, runBlocking { dao.getAllPhotosForBackup() })
        assertNull(runBlocking { dao.getOpenOuting() })
        back()
        back()
        compose.onNodeWithTag("v1-preparation-scroll").assertExists()
    }

    private fun openDiary() {
        compose.onNodeWithTag("release-v102-tab-MAP").performClick().assertIsSelected()
        compose.onNodeWithTag("map-tools-open").performScrollTo().assertHasClickAction().performClick()
        compose.onNodeWithTag("v102-open-preparation").performScrollTo().performClick()
        val prep = compose.onNodeWithTag("v1-preparation-scroll").assertExists()
        prep.performScrollToNode(hasTestTag("v111-journal-open"))
        compose.waitUntil(20_000) { compose.onAllNodes(hasTestTag("v111-journal-open") and isEnabled()).fetchSemanticsNodes().size == 1 }
        target("v111-journal-open").assertIsEnabled().performClick()
        awaitTag("v111-journal-list")
    }

    private fun assertFiveTabs() {
        listOf("HOME", "MAP", "COMMUNITY", "REFERENCE", "SETTINGS").forEach {
            compose.onNodeWithTag("release-v102-tab-$it").assertIsDisplayed().assertHasClickAction()
                .assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        }
    }
    private fun target(tag: String) = compose.onNodeWithTag(tag).assertIsDisplayed().assertHasClickAction()
        .assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
    private fun awaitTag(tag: String) = compose.waitUntil(20_000) {
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().size == 1
    }
    private fun back() = compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
}
