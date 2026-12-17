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
import ru.dikora.app.data.gear.GearFavoriteStore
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
class GearItemQuantityUiTest {
    @get:Rule val compose = createComposeRule()
    private val input = hasSetTextAction() and hasText("Количество *")
    private val name = hasSetTextAction() and hasText("Название *")

    @Test fun signedAndFractionalPasteRemainsInvalidInsteadOfIncreasingStock() {
        openNewItem()
        val quantity = compose.onNode(input)
        val save = compose.onNodeWithText("Сохранить")
        quantity.performScrollTo().performTextReplacement("-2")
        save.assertIsNotEnabled()
        quantity.assertTextContains("-2")
        quantity.performTextReplacement("1,5")
        save.assertIsNotEnabled()
        quantity.assertTextContains("1,5")
        quantity.performTextReplacement("42")
        save.assertIsEnabled()
        quantity.assertTextContains("42")
    }

    @Test fun existingPositiveIntRangeIsNotTruncatedAndOverflowIsRejected() {
        openNewItem()
        val quantity = compose.onNode(input)
        val save = compose.onNodeWithText("Сохранить")
        quantity.performScrollTo().performTextReplacement("2147483647")
        quantity.assertTextContains("2147483647")
        save.assertIsEnabled()
        quantity.performTextReplacement("2147483648")
        save.assertIsNotEnabled()
        quantity.performTextReplacement("123456789012345")
        save.assertIsNotEnabled()
    }

    @Test fun ordinaryPositiveQuantityRemainsEditableAndValid() {
        openNewItem()
        val quantity = compose.onNode(input)
        quantity.performScrollTo().performTextReplacement("7")
        quantity.assertTextContains("7")
        compose.onNodeWithText("Сохранить").assertIsEnabled()
    }

    private fun openNewItem() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = SharedPreferencesGearStorage(context)
        val repository = GearRepository(storage, InternalGearPhotoStorage(context))
        val favorites = GearFavoriteStore(context)
        val maintenance = GearMaintenanceStore(context)
        val planner = PlannerRepository(SharedPreferencesPlannerStorage(context))
        val journal = JournalGearRepository(SharedPreferencesJournalGearStorage(context))
        val creating = mutableIntStateOf(1)
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                GearScreen(repository, favorites, maintenance, planner, journal,
                    onBack = {}, initialCreateRequest = creating.intValue,
                    onInitialCreateConsumed = { creating.intValue = 0 })
            }
        }
        compose.waitUntil(timeoutMillis = 10_000) { compose.onAllNodes(name).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(name).performTextReplacement("Тестовый фонарь")
    }
}
