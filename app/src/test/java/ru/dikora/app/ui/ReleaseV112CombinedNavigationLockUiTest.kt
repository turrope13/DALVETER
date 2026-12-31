package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.BuildConfig
import ru.dikora.app.ReleaseV102App
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.journal.JournalDatabase
import ru.dikora.app.data.journal.OutingEntity
import ru.dikora.app.data.journal.OutingKind
import ru.dikora.app.data.map.RouteStore
import ru.dikora.app.ui.screens.*
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/** Synthetic concurrent writer seam tests the one changed root lock composition.
 * Separate immutable root and Room guards still test actual durable data operations. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw320dp-w320dp-h844dp-mdpi", fontScale = 2f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV112CombinedNavigationLockUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun dirtyRouteAndJournalMutationLocksAreIndependentAndReleaseToFiveTabRoot() {
        assertTrue("Run with -PdalveterReleaseNext=true", BuildConfig.DALVETER_RELEASE_NEXT)
        val app = RuntimeEnvironment.getApplication()
        val raw = app.getSharedPreferences("v112-union-" + UUID.randomUUID(), Context.MODE_PRIVATE)
        val routes = RouteStore(raw)
        val routeWriter = LocalRouteWriter()
        val journalWriter = processLocalJournalWriter
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val memory = AtomicReference<List<OutingEntity>>(emptyList())
        val draft = OrdinaryDiaryDraft(UUID.randomUUID(), "Синтетическая запись", null, 100L)
        val fake = object : OrdinaryDiaryStore {
            override suspend fun load(): List<OutingEntity> = memory.get()
            override suspend fun create(draft: OrdinaryDiaryDraft): OutingEntity {
                entered.countDown()
                check(release.await(15, TimeUnit.SECONDS))
                val row = OutingEntity(id = draft.id.toString(), kind = OutingKind.REST,
                    title = draft.title, note = draft.note, startedAt = draft.startedAt, updatedAt = draft.startedAt)
                memory.set(listOf(row))
                return row
            }
            override suspend fun finish(expected: OutingEntity): OutingEntity = error("Not requested")
        }
        val tabs = listOf("HOME", "MAP", "COMMUNITY", "REFERENCE", "SETTINGS")
        fun tab(name: String) = compose.onNodeWithTag("release-v102-tab-$name")
        fun editorBack() = compose.onNodeWithTag("v111-route-editor-back")
        compose.setContent { ReleaseV102App(app, LocalStore(app), routeStoreOverride = routes,
            routeWriterOverride = routeWriter) }
        try {
            tabs.forEach { tab(it).assertIsEnabled() }
            tab("MAP").performClick()
            compose.onNodeWithTag("v111-route-open").performScrollTo().performClick()
            compose.waitUntil(20_000) { compose.onAllNodes(hasTestTag("v111-route-add") and isEnabled()).fetchSemanticsNodes().size == 1 }
            compose.onNodeWithTag("v111-route-list").performScrollToNode(hasTestTag("v111-route-add"))
            compose.onNodeWithTag("v111-route-add").performClick()
            compose.onNodeWithTag("v111-route-title").performScrollTo().performTextReplacement("Несохранённый маршрут")
            tabs.forEach { tab(it).assertIsNotEnabled() }
            editorBack().performScrollTo().assertIsEnabled()
            // A process-scoped journal writer can be active independently after recreation;
            // emulate such a write, using only private synthetic memory (no actual store mutation).
            compose.runOnIdle { assertTrue(journalWriter.start(fake, DiaryOperation.Create(draft))) }
            compose.waitUntil(5_000) { entered.count == 0L }
            tabs.forEach { tab(it).assertIsNotEnabled() }
            editorBack().assertIsNotEnabled()
            compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
            compose.onNodeWithTag("v111-route-title").assertExists()
            compose.onNodeWithTag("v112-route-discard-dialog").assertDoesNotExist()
            release.countDown()
            compose.waitUntil(20_000) { compose.onAllNodes(hasTestTag("v111-route-editor-back") and isEnabled()).fetchSemanticsNodes().size == 1 }
            tabs.forEach { tab(it).assertIsNotEnabled() }
            compose.onNodeWithTag("v111-route-title").performScrollTo().assertTextContains("Несохранённый маршрут")
            editorBack().performScrollTo().performTouchInput { click() }
            compose.onNodeWithTag("v112-route-discard-dialog").assertExists()
            compose.onNodeWithTag("v112-route-discard-confirm").assertIsDisplayed().performTouchInput { click() }
            compose.onNodeWithTag("v111-route-list").assertExists()
            tabs.forEach { tab(it).assertIsEnabled() }
            assertTrue(raw.all.isEmpty())
            assertTrue(routes.load().getOrThrow().isEmpty())
            assertEquals(draft.id.toString(), memory.get().single().id)
            tab("HOME").performClick().assertIsSelected()
            compose.onNodeWithTag("v102-open-preparation").assertDoesNotExist()
            tab("MAP").performClick().assertIsSelected()
            compose.onNodeWithTag("map-tools-open").performScrollTo().assertHasClickAction().performClick()
            compose.onNodeWithTag("v102-open-preparation").performScrollTo().performClick()
            compose.onNodeWithTag("v1-preparation-scroll").performScrollToNode(hasTestTag("v111-journal-open"))
            compose.waitUntil(20_000) { compose.onAllNodes(hasTestTag("v111-journal-open") and isEnabled()).fetchSemanticsNodes().size == 1 }
            compose.onNodeWithTag("v111-journal-open").performClick()
            compose.waitUntil(20_000) { compose.onAllNodes(hasTestTag("v111-journal-add") and isEnabled()).fetchSemanticsNodes().size == 1 }
            assertNull(runBlocking { JournalDatabase.get(app).journalDao().getOuting(draft.id.toString()) })
            compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
            compose.onNodeWithTag("v1-preparation-scroll").assertExists()
            tab("SETTINGS").performClick()
            compose.onNodeWithTag("home-region-picker").performScrollTo().assertIsDisplayed().assertIsEnabled()
            tabs.forEach { tab(it).assertIsEnabled() }
        } finally { release.countDown() }
    }
}
