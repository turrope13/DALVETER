package ru.dikora.app.ui.screens

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w360dp-h600dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FieldCalculatorReturnUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun footerReturnsToFuelHeaderAndDoesNotLoseDraftAtDoubleFontSize() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                DikoraTheme(darkTheme = false) {
                    Column(Modifier.verticalScroll(rememberScrollState())) { FieldCalculatorsPanel() }
                }
            }
        }
        val header = compose.onNodeWithText("Расход топлива")
        header.performScrollTo().performClick()
        compose.onNode(hasSetTextAction() and hasText("Полный путь, км"))
            .performScrollTo().performTextReplacement("122")
        compose.onNode(hasSetTextAction() and hasText("Расход, л/100 км"))
            .performScrollTo().performTextReplacement("7")
        val footer = compose.onNodeWithText("Свернуть: Расход топлива")
        footer.performScrollTo()
        header.assertIsNotDisplayed()
        footer.performClick()
        footer.assertDoesNotExist()
        header.assertIsDisplayed().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Свёрнуто"))
        header.performClick()
        compose.onNode(hasSetTextAction() and hasText("122")).performScrollTo().assertIsDisplayed()
        compose.onNode(hasSetTextAction() and hasText("7")).performScrollTo().assertIsDisplayed()
    }
}
