package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.*
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.gear.InternalGearPhotoStorage
import ru.dikora.app.data.gear.SharedPreferencesGearStorage
import ru.dikora.app.data.journal.*
import ru.dikora.app.data.planner.*
import ru.dikora.app.ui.screens.JournalScreen
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class JournalFinishDraftUiTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var db: JournalDatabase
    private var outingId = ""
    private val comment = hasSetTextAction() and hasText("Итоговый комментарий")
    private val draft = "Синтетический черновик итога"
    private val startedAt = 1_700_000_000_000L

    @After fun closeDb() { if (::db.isInitialized) db.close() }

    @Test fun recreationRestoresPendingCommentWithoutCompletingOuting() {
        val restoration = openOuting()
        openFinish()
        compose.onNode(comment).performTextReplacement(draft)
        restoration.emulateSavedInstanceStateRestore()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(hasText("Синтетический выезд")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Завершить выезд?").assertExists()
        compose.onNode(comment).assertTextContains(draft)
        assertUnchanged()
    }

    @Test fun explicitlyCancellingDiscardsPendingCommentWithoutCompletingOuting() {
        openOuting()
        openFinish()
        compose.onNode(comment).performTextReplacement(draft)
        compose.onNodeWithText("Продолжить выезд").performClick()
        compose.onNodeWithText("Завершить выезд?").assertDoesNotExist()
        openFinish()
        compose.onNodeWithText(draft).assertDoesNotExist()
        assertUnchanged()
    }

    @Test fun oversizeCommentWarnsAndNeverRestoresATruncatedDraft() {
        val restoration = openOuting()
        openFinish()
        compose.onNode(comment).performTextReplacement("а".repeat(16 * 1024 + 1))
        compose.onNodeWithText("Этот длинный черновик не восстановится при пересоздании экрана.")
            .assertExists()
        restoration.emulateSavedInstanceStateRestore()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(hasText("Синтетический выезд")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Завершить выезд?").assertDoesNotExist()
        assertUnchanged()
    }

    @Test fun earlyCompletionShowsErrorInsideDialogAndRetriesWithSameComment() {
        val clock = AtomicLong(startedAt - 1L)
        openOuting(clock::get)
        openFinish()
        compose.onNode(comment).performTextReplacement(draft)
        compose.onNodeWithText("Завершить").assertIsEnabled().performClick()

        val message = "Выезд нельзя завершить раньше его начала. Проверь дату начала и часы устройства."
        val inlineError = hasText(message) and hasAnyAncestor(isDialog())
        compose.waitUntil(10_000L) { compose.onAllNodes(inlineError).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(inlineError).assertIsDisplayed()
        compose.onNode(comment).assertTextContains(draft)
        assertUnchanged()

        clock.set(startedAt)
        compose.onNodeWithText("Завершить").assertIsEnabled().performClick()
        compose.waitUntil(10_000L) {
            compose.onAllNodesWithText("Завершить выезд?").fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithText(message).assertDoesNotExist()
        val finished = runBlocking { requireNotNull(db.journalDao().getOuting(outingId)) }
        assertEquals(OutingStatus.COMPLETED, finished.status)
        assertEquals(startedAt, finished.completedAt)
        assertEquals(draft, finished.finalComment)
    }

    private fun openFinish() {
        val finish = hasText("Завершить выезд")
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(finish).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(finish).performScrollTo().performClick()
    }

    private fun assertUnchanged() {
        val row = runBlocking { requireNotNull(db.journalDao().getOuting(outingId)) }
        assertEquals(OutingStatus.ACTIVE, row.status)
        assertNull(row.finalComment)
    }

    private fun openOuting(completionClockMillis: () -> Long = System::currentTimeMillis): StateRestorationTester {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, JournalDatabase::class.java).build()
        val repository = JournalRepository(db, InternalJournalPhotoStore(ctx), completionClockMillis = completionClockMillis)
        outingId = runBlocking {
            repository.startOuting(OutingKind.REST, "Синтетический выезд", startedAt, null, null).id
        }
        val gear = GearRepository(SharedPreferencesGearStorage(ctx), InternalGearPhotoStorage(ctx))
        val journalGear = JournalGearRepository(object : JournalGearStorage {
            override fun load() = JournalGearListResult.Success(emptyMap())
            override fun update(transform: (Map<String, JournalGearSelection>) -> Map<String, JournalGearSelection>): JournalGearUpdateResult =
                error("Unexpected write in finish dialog test")
        })
        val planner = PlannerRepository(object : PlannerStorage {
            override fun load() = PlannerLoadResult.Success(emptyList())
            override fun update(transform: (List<PlannerPlan>) -> List<PlannerPlan>): PlannerUpdateResult =
                error("Unexpected write in finish dialog test")
        })
        val places = LocalPlaceRepository(LocalStore(ctx), InternalPlacePhotoStorage(ctx))
        val links = PlaceVisitStore(ctx)
        val favorites = JournalFavoriteStore(ctx)
        return StateRestorationTester(compose).also { restoration ->
            restoration.setContent {
                DikoraTheme(darkTheme = false) {
                    JournalScreen(repository, gear, journalGear, places, links, favorites, planner,
                        onOpenPlan = {}, onOpenGearCatalog = {}, initialOutingId = outingId)
                }
            }
        }
    }
}
