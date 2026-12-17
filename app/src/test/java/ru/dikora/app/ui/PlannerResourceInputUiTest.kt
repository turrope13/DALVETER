package ru.dikora.app.ui

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.planner.*
import ru.dikora.app.ui.screens.PlannerResourcePanel
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlannerResourceInputUiTest {
    @get:Rule val compose = createComposeRule()
    private val participants = hasSetTextAction() and hasText("Участников (1–1000)")
    private val reserve = hasSetTextAction() and hasText("Резерв, % (0–100)")
    private val water = hasSetTextAction() and hasText("Вода, л/чел./сутки")
    private var receipt: TripResourceProfile? = null
    private var expectedProfile: TripResourceProfile? = null

    @Test fun oversizedParticipantAndReservePasteCannotSilentlyBecomeValid() {
        open()
        val save = compose.onNodeWithText("Сохранить параметры ресурсов")
        compose.onNode(participants).performScrollTo().performTextReplacement("10001")
        save.assertIsNotEnabled()
        compose.onNode(participants).assertTextContains("10001")
        compose.onNode(participants).performTextReplacement("2")
        compose.onNode(reserve).performScrollTo().performTextReplacement("1001")
        save.assertIsNotEnabled()
        compose.onNode(reserve).assertTextContains("1001")
    }

    @Test fun russianDecimalAndOrdinaryIntStillReachSaveCallbackUnchanged() {
        open()
        compose.onNode(participants).performScrollTo().performTextReplacement("2")
        compose.onNode(water).performScrollTo().performTextReplacement("1,5")
        compose.onNodeWithText("Сохранить параметры ресурсов").performScrollTo().assertIsEnabled().performClick()
        compose.runOnIdle {
            assertEquals(2, receipt?.participants)
            assertEquals("1.5", receipt?.waterRate?.stripTrailingZeros()?.toPlainString())
        }
    }

    @Test fun editedResourcesSurviveRecreationWithoutSavingUntilExplicitTap() {
        val restoration = StateRestorationTester(compose)
        open(restoration)
        compose.onNode(participants).performScrollTo().performTextReplacement("4")
        compose.onNode(water).performScrollTo().performTextReplacement("1,5")
        val budget = hasSetTextAction() and hasText("Бюджет: в наличии, ₽")
        compose.onNode(budget).performScrollTo().performTextReplacement("3000")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNode(participants).assertTextContains("4")
        compose.onNode(water).assertTextContains("1,5")
        compose.onNode(budget).assertTextContains("3000")
        compose.runOnIdle { assertNull(receipt) }
        compose.onNodeWithText("Сохранить параметры ресурсов").performScrollTo().assertIsEnabled().performClick()
        compose.runOnIdle {
            assertEquals(4, receipt?.participants)
            assertEquals("1.5", receipt?.waterRate?.stripTrailingZeros()?.toPlainString())
            assertEquals("3000", receipt?.budgetStock?.toPlainString())
        }
    }

    @Test fun invalidOpenDraftCannotRecreateAsAValidDefault() {
        val restoration = StateRestorationTester(compose)
        open(restoration)
        compose.onNode(participants).performScrollTo().performTextReplacement("10001")
        compose.onNodeWithText("Сохранить параметры ресурсов").assertIsNotEnabled()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Сохранить параметры ресурсов").assertIsNotEnabled()
        compose.onNode(participants).assertTextContains("10001")
        compose.runOnIdle { assertNull(receipt) }
    }

    @Test fun oldDraftDoesNotOverwriteAChangedStoredProfileOnRecreation() {
        val restoration = StateRestorationTester(compose)
        var stored = TripResourceProfile(participants = 2)
        open(restoration) { stored }
        compose.onNode(participants).performScrollTo().performTextReplacement("4")
        compose.onNodeWithText("Сохранить параметры ресурсов").assertIsEnabled()
        compose.runOnIdle { stored = TripResourceProfile(participants = 3) }
        restoration.emulateSavedInstanceStateRestore()
        compose.onNode(participants).assertTextContains("3")
        compose.onNodeWithText("Сохранить параметры ресурсов").assertIsNotEnabled()
        compose.runOnIdle { assertNull(receipt) }
    }

    @Test fun invalidDraftExplainsExactFieldsAndCanBeCorrectedAtDoubleTextSize() {
        val storedProfile = TripResourceProfile(participants = 3, waterRate = java.math.BigDecimal("2"))
        open(fontScale = 2f) { storedProfile }
        val save = compose.onNodeWithText("Сохранить параметры ресурсов")
        val hasError = SemanticsMatcher.keyIsDefined(SemanticsProperties.Error)
        val availableWater = hasSetTextAction() and hasText("Вода: в наличии, л")
        val budget = hasSetTextAction() and hasText("Бюджет: в наличии, ₽")
        compose.onNode(participants).performScrollTo().performTextReplacement("1001")
        compose.onNode(water).performScrollTo().performTextReplacement("-1")
        compose.onNode(availableWater).performScrollTo().performTextReplacement("0")
        compose.onNode(budget).performScrollTo().performTextReplacement("1,00001")
        save.assertIsNotEnabled()
        compose.onNode(participants).assert(hasError)
        compose.onNode(water).assert(hasError)
        compose.onNode(budget).assert(hasError)
        compose.onNode(availableWater).assert(!hasError)
        val message = "Исправьте поля: 3. Сохранённые параметры плана не изменены."
        compose.onNode(hasText(message) and SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
            .performScrollTo().assertIsDisplayed()
        compose.runOnIdle { assertNull(receipt) }

        compose.onNode(participants).performScrollTo().performTextReplacement("2")
        compose.onNode(water).performScrollTo().performTextReplacement("1,5")
        compose.onNode(budget).performScrollTo().performTextReplacement("")
        compose.onNode(participants).assert(!hasError)
        compose.onNode(water).assert(!hasError)
        compose.onNode(budget).assert(!hasError)
        compose.onNodeWithText(message).assertDoesNotExist()
        save.performScrollTo().assertIsEnabled().performClick()
        compose.runOnIdle {
            assertEquals(storedProfile, expectedProfile)
            assertEquals(2, receipt?.participants)
            assertEquals("1.5", receipt?.waterRate?.stripTrailingZeros()?.toPlainString())
            assertEquals(0, receipt?.waterStock?.signum())
            assertNull(receipt?.budgetStock)
        }
    }

    private fun open(restoration: StateRestorationTester? = null, fontScale: Float = 1f,
        stored: () -> TripResourceProfile? = { null }) {
        val row = PlannerPlan("synthetic", "Синтетический план", PlannerTripType.REST,
            1_700_000_000_000L, 60, null, "", "", PlannerStatus.PLANNED,
            emptyList(), emptyList(), emptyList(), 1L, 1L)
        val content: @androidx.compose.runtime.Composable () -> Unit = {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                DikoraTheme(darkTheme = false) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        PlannerResourcePanel(row.copy(resourceProfile = stored()), saving = false) { profile, expected ->
                            receipt = profile
                            expectedProfile = expected
                        }
                    }
                }
            }
        }
        if (restoration == null) compose.setContent(content) else restoration.setContent(content)
        compose.onNodeWithText("Рассчитать ресурсы группы").performScrollTo().performClick()
    }
}
