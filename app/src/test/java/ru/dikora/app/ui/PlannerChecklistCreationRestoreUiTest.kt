package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.InternalPlacePhotoStorage
import ru.dikora.app.data.LocalPlaceRepository
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.gear.InternalGearPhotoStorage
import ru.dikora.app.data.gear.SharedPreferencesGearStorage
import ru.dikora.app.data.knowledge.KnowledgeCatalog
import ru.dikora.app.data.knowledge.KnowledgeCatalogLoadResult
import ru.dikora.app.data.knowledge.KnowledgeCatalogProvider
import ru.dikora.app.data.knowledge.KnowledgeCatalogStorage
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.knowledge.KnowledgeWriteResult
import ru.dikora.app.data.knowledge.SharedPreferencesKnowledgePersonalStorage
import ru.dikora.app.data.planner.PlannerFavoriteStore
import ru.dikora.app.data.planner.PlannerGearPreparationStore
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.PlannerPlan
import ru.dikora.app.data.planner.PlannerStorage
import ru.dikora.app.data.planner.PlannerUpdateResult
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.planner.PlannerTripLinksStore
import ru.dikora.app.data.safety.SafetyRepository
import ru.dikora.app.data.safety.SharedPreferencesSafetyStorage
import ru.dikora.app.ui.screens.PlannerScreen
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlannerChecklistCreationRestoreUiTest {
    @get:Rule val compose = createComposeRule()
    private val name = hasSetTextAction() and hasText("Название *")

    @Test fun unsavedChecklistTaskReturnsAfterSavedStateRestoreWithoutDuplicates() {
        val storage = MemoryStorage()
        val restoration = StateRestorationTester(compose)
        openNewPlan(storage, restoration)
        compose.onNodeWithText("Сохранить").performClick()
        // Persistence precedes the asynchronous refresh that opens the details dialog.
        // Wait for both using the original single ten-second budget.
        val taskNodes = compose.onAllNodesWithText("Задача")
        var planCount = -1
        var taskCount = -1
        var enabledCount = -1
        var clickableCount = -1
        try {
            compose.waitUntil(10_000) {
                planCount = storage.load().plans.size
                val nodes = taskNodes.fetchSemanticsNodes()
                taskCount = nodes.size
                enabledCount = nodes.count { isEnabled().matches(it) }
                clickableCount = nodes.count { hasClickAction().matches(it) }
                planCount == 1 && taskCount == 1 && enabledCount == 1 && clickableCount == 1
            }
        } catch (failure: ComposeTimeoutException) {
            throw AssertionError(
                "planner_phase=after_save_wait plans=$planCount task_nodes=$taskCount enabled=$enabledCount clickable=$clickableCount",
                failure,
            )
        }
        assertEquals("planner_phase=stored_plan_count", 1, storage.load().plans.size)
        taskNodes.assertCountEquals(1)
        val task = "Синтетическая задача"
        val taskButton = compose.onNodeWithText("Задача")
        taskButton.assertIsEnabled()
        taskButton.assertHasClickAction()
        taskButton.performScrollTo()
        taskButton.assertIsDisplayed()
        taskButton.performClick()
        compose.onNodeWithText("Новая задача").assertExists()
        compose.onNode(hasSetTextAction() and hasText("Название")).performTextReplacement(task)
        val field = compose.onNode(hasSetTextAction() and hasText("Название"))
        field.performTextReplacement("x".repeat(1025))
        compose.onNodeWithText("Слишком длинный текст", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Сохранить").assertIsNotEnabled()
        restoration.emulateSavedInstanceStateRestore()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Новая задача").fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasSetTextAction() and hasText("Название")).assertTextContains(task)
        compose.onNodeWithText("Слишком длинный текст", substring = true).assertExists()
        compose.onNodeWithText("Сохранить").assertIsNotEnabled()
        field.performTextReplacement(task + " после восстановления")
        assertTrue(storage.load().plans.single().checklist.isEmpty())
        compose.onNodeWithText("Сохранить").performClick()
        compose.waitUntil(10_000) { storage.load().plans.single().checklist.size == 1 }
        val item = storage.load().plans.single().checklist.single()
        assertEquals(task + " после восстановления", item.title)
        val plan = storage.load().plans.single()
        kotlinx.coroutines.runBlocking {
            assertTrue(PlannerRepository(storage).addChecklistEntry(plan.id, item.title, item.kind, item.id).isSuccess)
            assertTrue(PlannerRepository(storage).addChecklistEntry(plan.id, "Другой текст", item.kind, item.id).isFailure)
        }
        assertEquals(plan, storage.load().plans.single())
    }

    private class MemoryStorage : PlannerStorage {
        @Volatile private var rows: List<PlannerPlan> = emptyList()
        override fun load(): PlannerLoadResult.Success = PlannerLoadResult.Success(rows)
        override fun update(transform: (List<PlannerPlan>) -> List<PlannerPlan>): PlannerUpdateResult {
            rows = try { transform(rows) } catch (error: IllegalArgumentException) {
                return PlannerUpdateResult.Rejected(error.message.orEmpty())
            }
            return PlannerUpdateResult.Updated(rows)
        }
    }

    private fun openNewPlan(storage: PlannerStorage, restoration: StateRestorationTester) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = PlannerRepository(storage)
        val places = LocalPlaceRepository(LocalStore(context), InternalPlacePhotoStorage(context))
        val gear = GearRepository(SharedPreferencesGearStorage(context), InternalGearPhotoStorage(context))
        val preparation = PlannerGearPreparationStore(context)
        val tripLinks = PlannerTripLinksStore(context)
        val safety = SafetyRepository(SharedPreferencesSafetyStorage(context))
        val favorites = PlannerFavoriteStore(context)
        val knowledge = KnowledgeRepository(
            object : KnowledgeCatalogStorage {
                override fun load() = KnowledgeCatalogLoadResult.Success(null)
                override fun replace(catalog: KnowledgeCatalog): KnowledgeWriteResult = KnowledgeWriteResult.Updated
            },
            SharedPreferencesKnowledgePersonalStorage(context),
            KnowledgeCatalogProvider { Result.failure(IllegalStateException("Synthetic catalogue unavailable")) }
        )
        val creating = mutableIntStateOf(1)
        restoration.setContent {
            DikoraTheme(darkTheme = false) {
                PlannerScreen(repository, places, gear, preparation, tripLinks, safety, knowledge, favorites,
                    liveOutings = emptyList(), onBack = {}, onStartOuting = {},
                    initialCreateRequest = creating.intValue, onInitialCreateConsumed = { creating.intValue = 0 })
            }
        }
        compose.waitUntil(timeoutMillis = 10_000) { compose.onAllNodes(name).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(name).performTextReplacement("Синтетический план")
    }
}
