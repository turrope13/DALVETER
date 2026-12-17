package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.gear.GearCategory
import ru.dikora.app.data.gear.GearCondition
import ru.dikora.app.data.gear.GearDirection
import ru.dikora.app.data.gear.GearDraft
import ru.dikora.app.data.gear.GearFavoriteStore
import ru.dikora.app.data.gear.GearLoadResult
import ru.dikora.app.data.gear.GearMaintenanceStore
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.gear.InternalGearPhotoStorage
import ru.dikora.app.data.gear.SharedPreferencesGearStorage
import ru.dikora.app.data.journal.JournalGearRepository
import ru.dikora.app.data.journal.SharedPreferencesJournalGearStorage
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage
import ru.dikora.app.ui.screens.GearScreen
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GearItemCostInputUiTest {
    @get:Rule val compose = createComposeRule()
    private val costInput = hasSetTextAction() and hasText("Стоимость (необязательно)")
    private val name = hasSetTextAction() and hasText("Название *")

    @Test fun negativeAndScientificPasteStayVisibleAndDisableSaving() {
        openNewItem()
        val cost = compose.onNode(costInput)
        val save = compose.onNodeWithText("Сохранить")
        cost.performScrollTo().performTextReplacement("-120")
        save.assertIsNotEnabled()
        cost.assertTextContains("-120")
        cost.performTextReplacement("1e3")
        save.assertIsNotEnabled()
        cost.assertTextContains("1e3")
    }

    @Test fun oversizedPasteCannotBeSavedAsATruncatedNumber() {
        openNewItem()
        val cost = compose.onNode(costInput)
        cost.performScrollTo().performTextReplacement("12345678901234569")
        compose.onNodeWithText("Сохранить").assertIsNotEnabled()
        cost.assertTextContains("1234567890123456")
    }

    @Test fun russianDecimalIsSavedThroughTheRealEditor() {
        val repository = openNewItem()
        val cost = compose.onNode(costInput)
        val save = compose.onNodeWithText("Сохранить")
        save.assertIsEnabled()
        cost.performScrollTo().performTextReplacement("1234,50")
        save.assertIsEnabled().performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            (repository.load() as? GearLoadResult.Success)?.snapshot?.items?.any { it.name == "Тестовый фонарь" } == true
        }
        val saved = (repository.load() as GearLoadResult.Success).snapshot.items.single { it.name == "Тестовый фонарь" }
        assertEquals(1234.5, saved.cost ?: Double.NaN, 0.0)
    }

    @Test fun editingNameDoesNotRoundAnUntouchedStoredPrice() {
        val repository = openEditor(existingCost = 1234.56789)
        compose.onNode(costInput).performScrollTo().assertTextContains("1234.56789")
        compose.onNode(name).performScrollTo().performTextReplacement("Переименованный фонарь")
        compose.onNodeWithText("Сохранить").assertIsEnabled().performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            (repository.load() as? GearLoadResult.Success)?.snapshot?.items?.any { it.name == "Переименованный фонарь" } == true
        }
        val saved = (repository.load() as GearLoadResult.Success).snapshot.items.single { it.name == "Переименованный фонарь" }
        assertEquals(1234.56789, saved.cost ?: Double.NaN, 0.0)
    }

    private fun openNewItem(): GearRepository = openEditor(existingCost = null)

    private fun openEditor(existingCost: Double?): GearRepository {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = SharedPreferencesGearStorage(context)
        val repository = GearRepository(storage, InternalGearPhotoStorage(context))
        val favorites = GearFavoriteStore(context)
        val maintenance = GearMaintenanceStore(context)
        val planner = PlannerRepository(SharedPreferencesPlannerStorage(context))
        val journal = JournalGearRepository(SharedPreferencesJournalGearStorage(context))
        val original = existingCost?.let { amount ->
            runBlocking {
                repository.saveItem(
                    GearDraft(id = null, name = "Сохранённый фонарь", category = GearCategory.OTHER,
                        direction = GearDirection.UNIVERSAL, photoFileName = null, brand = "", model = "",
                        purchasedAt = null, condition = GearCondition.GOOD, cost = amount, quantity = 1,
                        description = "", notes = ""), emptySet()
                ).getOrThrow().item
            }
        }
        val creating = mutableIntStateOf(if (original == null) 1 else 0)
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                GearScreen(repository, favorites, maintenance, planner, journal,
                    onBack = {}, initialItemId = original?.id, initialCreateRequest = creating.intValue,
                    onInitialCreateConsumed = { creating.intValue = 0 })
            }
        }
        if (original != null) {
            compose.waitUntil(timeoutMillis = 10_000) {
                compose.onAllNodesWithContentDescription("Редактировать").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithContentDescription("Редактировать").performClick()
        }
        compose.waitUntil(timeoutMillis = 10_000) { compose.onAllNodes(name).fetchSemanticsNodes().isNotEmpty() }
        if (original == null) compose.onNode(name).performTextReplacement("Тестовый фонарь")
        return repository
    }
}
