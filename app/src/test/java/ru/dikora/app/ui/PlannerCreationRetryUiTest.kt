package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.test.*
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
class PlannerCreationRetryUiTest {
    @get:Rule val compose = createComposeRule()
    private val input = hasSetTextAction() and hasText("Продолжительность, минут")
    private val name = hasSetTextAction() and hasText("Название *")

    @Test fun creationConflictVisibleAndEditedDraftRemainsOpen() {
        val storage = UnconfirmedOnceStorage()
        openNewPlan(storage)
        val save = compose.onNodeWithText("Сохранить")
        save.performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasText("Первичная запись не подтверждена")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.mainClock.advanceTimeBy(15_000)
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasText("Сохранить") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
        }
        val old = (storage.load() as PlannerLoadResult.Success).plans.single()
        compose.onNode(name).performTextReplacement("Новый черновик")
        save.performClick()
        val message = "Эти правки не применены"
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasText(message, substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onAllNodes(hasText(message, substring = true))[0].assertIsDisplayed()
        compose.onNode(name).assertTextContains("Новый черновик")
        compose.onNodeWithText("Новый план").assertExists()
        assertEquals(listOf(old), (storage.load() as PlannerLoadResult.Success).plans)
    }

    private class UnconfirmedOnceStorage : PlannerStorage {
        @Volatile private var rows: List<PlannerPlan> = emptyList()
        private var firstWrite = true
        override fun load(): PlannerLoadResult = PlannerLoadResult.Success(rows)
        override fun update(transform: (List<PlannerPlan>) -> List<PlannerPlan>): PlannerUpdateResult {
            val next = try { transform(rows) } catch (error: IllegalArgumentException) {
                return PlannerUpdateResult.Rejected(error.message.orEmpty())
            }
            rows = next
            if (firstWrite) {
                firstWrite = false
                return PlannerUpdateResult.WriteFailed("Первичная запись не подтверждена")
            }
            return PlannerUpdateResult.Updated(rows)
        }
    }

    private fun openNewPlan(storage: PlannerStorage) {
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
        compose.setContent {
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
