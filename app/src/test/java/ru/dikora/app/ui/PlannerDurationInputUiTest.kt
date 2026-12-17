package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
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
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.planner.PlannerTripLinksStore
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage
import ru.dikora.app.data.safety.SafetyRepository
import ru.dikora.app.data.safety.SharedPreferencesSafetyStorage
import ru.dikora.app.ui.screens.PlannerScreen
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlannerDurationInputUiTest {
    @get:Rule val compose = createComposeRule()
    private val input = hasSetTextAction() and hasText("Продолжительность, минут")
    private val name = hasSetTextAction() and hasText("Название *")

    @Test fun signedAndFractionalPasteCannotBeSavedAsOtherMinutes() {
        openNewPlan()
        val duration = compose.onNode(input)
        val save = compose.onNodeWithText("Сохранить")
        duration.performScrollTo().performTextReplacement("-90")
        save.assertIsNotEnabled()
        duration.assertTextContains("-90")
        duration.performTextReplacement("1,5")
        save.assertIsNotEnabled()
        duration.assertTextContains("1,5")
    }

    @Test fun sevenDigitPasteCannotBecomeAValidShorterDuration() {
        openNewPlan()
        val duration = compose.onNode(input)
        val save = compose.onNodeWithText("Сохранить")
        duration.performScrollTo().performTextReplacement("1234567")
        save.assertIsNotEnabled()
        duration.assertTextContains("1234567")
        duration.performTextReplacement("525601")
        save.assertIsNotEnabled()
        duration.performTextReplacement("525600")
        duration.assertTextContains("525600")
        save.assertIsEnabled()
    }

    @Test fun ordinaryDurationStaysEditableAndValid() {
        openNewPlan()
        val duration = compose.onNode(input)
        duration.performScrollTo().performTextReplacement("90")
        duration.assertTextContains("90")
        compose.onNodeWithText("Сохранить").assertIsEnabled()
    }

    private fun openNewPlan() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = SharedPreferencesPlannerStorage(context)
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
