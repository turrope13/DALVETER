package ru.dikora.app.ui.screens

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.SideEffect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceMotion
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.ui.theme.DikoraAppearanceTheme

/** True synthetic native compact component, no GPS/GPX or external actions. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw320dp-w320dp-h640dp-mdpi",
    application = Application::class, fontScale = 2f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FieldCalculatorsPremiumUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun pearlCompactAllHeadersAndLocalInputRetention() = exercise(false)
    @Test fun natureCompactAllHeadersAndLocalInputRetention() = exercise(true)

    private val button = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
    private val collapsed = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Свёрнуто")
    private val expanded = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Развёрнуто")
    private val labels = listOf("Время движения", "Расстояние и азимут", "Масштаб карты",
        "Форматы координат", "Код местоположения", "Запись GPS-трека", "Просмотр GPX-треков",
        "Точка по азимуту", "Расход топлива", "Запас хода", "Запас энергии",
        "Запасы воды и продуктов", "Бюджет поездки")
    private val warning = "Расчёты автономные и ориентировочные. Не учитывают проходимость, рельеф, погоду и препятствия."

    private fun exercise(dark: Boolean) {
        var width = 0
        var fontScale = 0f
        val appearance = AppearanceSettings(
            basePalette = if (dark) AppearanceBasePalette.NATURE else AppearanceBasePalette.PEARL,
            motion = AppearanceMotion.OFF
        )
        compose.setContent {
            val configuration = LocalConfiguration.current
            val density = LocalDensity.current
            SideEffect { width = configuration.screenWidthDp; fontScale = density.fontScale }
            DikoraAppearanceTheme(darkTheme = dark, appearance = appearance) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                    FieldCalculatorsPanel()
                }
            }
        }
        compose.runOnIdle { assertEquals(320, width); assertEquals(2f, fontScale, 0f) }
        compose.onAllNodes(button and collapsed and hasClickAction()).assertCountEquals(13)
        for (label in labels) {
            val header = compose.onNode(button and collapsed and hasText(label)).performScrollTo()
                .assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(56.dp)
            assertUnclipped(header, "header")
            assertReadable(label)
        }
        assertReadable(warning)
        compose.onAllNodes(hasSetTextAction()).assertCountEquals(0)

        // Exercise only the two purely local calculators from the existing retention
        // regression. Never open the GPS recording or GPX preview panels.
        val travel = compose.onNode(button and hasText("Время движения")).performScrollTo()
        travel.performClick().assert(expanded)
        compose.onNode(hasSetTextAction() and hasText("Расстояние по маршруту, км"))
            .performScrollTo().performTextInput("12.5")
        compose.onNode(button and hasText("Масштаб карты")).performScrollTo().performClick().assert(expanded)
        travel.performScrollTo().assert(collapsed).performClick().assert(expanded)
        compose.onNodeWithText("12.5").assertExists()
        compose.onNodeWithText("Свернуть: Время движения").performScrollTo().assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performClick()
        travel.performScrollTo().assert(collapsed)
        compose.onAllNodes(button and collapsed and hasClickAction()).assertCountEquals(13)
    }

    private fun assertReadable(label: String) {
        val node = compose.onNodeWithText(label, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        assertUnclipped(node, "text")
        val results = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action -> assertTrue(action(results)) }
        val layout = results.single()
        assertEquals(2f, layout.layoutInput.density.fontScale, 0f)
        val lines = layout.lineCount
        val lastEnd = if (lines > 0) layout.getLineEnd(lines - 1, visibleEnd = true) else -1
        val ellipsized = (0 until lines).any(layout::isLineEllipsized)
        val left = (0 until lines).minOfOrNull(layout::getLineLeft) ?: 0f
        val right = (0 until lines).maxOfOrNull(layout::getLineRight) ?: 0f
        val top = if (lines > 0) layout.getLineTop(0) else 0f
        val bottom = if (lines > 0) layout.getLineBottom(lines - 1) else 0f
        val diagnostic = "DV_FIELD_CALCULATOR_LAYOUT widthPx=${layout.size.width} heightPx=${layout.size.height} " +
            "paragraphWidthPx=${layout.multiParagraph.width} paragraphHeightPx=${layout.multiParagraph.height} " +
            "lines=$lines lastEnd=$lastEnd expectedEnd=${label.length} ellipsized=$ellipsized " +
            "leftPx=$left rightPx=$right topPx=$top bottomPx=$bottom"
        assertTrue(diagnostic, lines > 0 && !layout.multiParagraph.didExceedMaxLines && !ellipsized)
        assertEquals(diagnostic, label.length, lastEnd)
        assertTrue(diagnostic, !layout.didOverflowHeight && !layout.multiParagraph.didExceedMaxLines)
        assertTrue(diagnostic, listOf(left, right, top, bottom).all { it.isFinite() } &&
            left >= -1f && top >= -1f && right <= layout.size.width + 1f && bottom <= layout.size.height + 1f)
    }

    private fun assertUnclipped(node: SemanticsNodeInteraction, label: String) {
        val full = node.getUnclippedBoundsInRoot()
        val visible = node.getBoundsInRoot()
        assertEquals("$label clipped width", (full.right - full.left).value, (visible.right - visible.left).value, 1f)
        assertEquals("$label clipped height", (full.bottom - full.top).value, (visible.bottom - visible.top).value, 1f)
    }
}
