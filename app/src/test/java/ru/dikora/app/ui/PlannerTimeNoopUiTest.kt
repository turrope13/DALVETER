package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import java.time.Instant
import java.util.Locale
import java.util.TimeZone
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.PlannerPlanDraft
import ru.dikora.app.data.planner.PlannerStatus
import ru.dikora.app.data.planner.PlannerTripType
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
class PlannerTimeNoopUiTest {
    @get:Rule val compose = createComposeRule()
    private val name = hasSetTextAction() and hasText("Название *")

    @Test fun confirmingSameMinuteKeepsExactStoredSecondOccurrence() =
        checkExistingPlan("2014-10-25T22:30:45.123Z", confirmTime = true)

    @Test fun editingOnlyTitleKeepsExactStoredFirstOccurrence() =
        checkExistingPlan("2014-10-25T21:30:45.123Z", confirmTime = false)

    private fun checkExistingPlan(utc: String, confirmTime: Boolean) {
        val oldZone = TimeZone.getDefault()
        val oldLocale = Locale.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Europe/Moscow"))
            Locale.setDefault(Locale.forLanguageTag("ru-RU"))
            val original = Instant.parse(utc).toEpochMilli()
            val context = ApplicationProvider.getApplicationContext<Context>()
            val storage = SharedPreferencesPlannerStorage(context)
            val repository = PlannerRepository(storage)
            val created = runBlocking {
                repository.save(PlannerPlanDraft(title = "Исходный план", type = PlannerTripType.REST,
                    startsAt = original, durationMinutes = 90, placeId = null, notes = "", goals = "",
                    status = PlannerStatus.PLANNED, gearKitIds = emptySet())).getOrThrow()
            }
            openExistingPlan(context, repository, created.id)
            compose.onNodeWithText("Изменить").performClick()
            compose.onNode(name).performTextReplacement("Изменён только заголовок")
            if (confirmTime) {
                compose.onNodeWithText("Изменить время").performScrollTo().performClick()
                compose.onNodeWithText("Время начала").assertExists()
                compose.onNodeWithText("Готово").performClick()
            }
            compose.onNodeWithText("Сохранить").performClick()
            fun reloaded() = (SharedPreferencesPlannerStorage(context).load() as PlannerLoadResult.Success).plans.single()
            compose.waitUntil(timeoutMillis = 10_000) { reloaded().title == "Изменён только заголовок" }
            val row = reloaded()
            assertEquals(created.id, row.id)
            assertEquals(created.durationMinutes, row.durationMinutes)
            assertEquals(original, row.startsAt)
        } finally {
            Locale.setDefault(oldLocale)
            TimeZone.setDefault(oldZone)
        }
    }

    private fun openExistingPlan(context: Context, repository: PlannerRepository, id: String) {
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
        val selected = mutableStateOf<String?>(id)
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                PlannerScreen(repository, places, gear, preparation, tripLinks, safety, knowledge, favorites,
                    liveOutings = emptyList(), onBack = {}, onStartOuting = {},
                    initialPlanId = selected.value, onInitialPlanConsumed = { selected.value = null })
            }
        }
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(hasText("Изменить")).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
