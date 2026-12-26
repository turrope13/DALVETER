package ru.dikora.app.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.*
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import kotlin.math.abs

/** Actual Tools/More UI with disposable callback counters, no repositories or system actions. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterHubTypographyUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private var selected = 0
    private var other = 0

    @Test fun toolPairKeepsCenteredCopyAndAlignedSubtitleBaselines() {
        open(tools = true, large = false)
        val proof = verifyPair("dalveter-hub-section-3-action-0", "Справочник", "Виды, статьи и определители",
            "dalveter-hub-section-3-action-1", "Локальный помощник", "Ответы и анализ доступных материалов")
        clickActual("Локальный помощник")
        assertTypographyProof("tools-pair", proof)
    }

    @Test fun morePairKeepsCenteredCopyAndAlignedSubtitleBaselines() {
        open(tools = false, large = false)
        val proof = verifyPair("dalveter-hub-section-1-action-0", "Справочник", "Природа и полезные знания",
            "dalveter-hub-section-1-action-1", "Поиск по приложению", "Найти материалы и личные записи")
        clickActual("Поиск по приложению")
        assertTypographyProof("more-pair", proof)
    }

    @Test @Config(qualifiers = "ru-rRU-w320dp-h760dp-mdpi")
    fun toolLargeTextUsesEqualWidthSingleColumnAndCompleteCenteredCopy() {
        open(tools = true, large = true)
        val proof = verifySingleColumn("dalveter-hub-section-3-action-0", "Справочник", "Виды, статьи и определители",
            "dalveter-hub-section-3-action-1", "Локальный помощник", "Ответы и анализ доступных материалов")
        clickActual("Локальный помощник")
        assertTypographyProof("tools-single", proof)
    }

    @Test @Config(qualifiers = "ru-rRU-w320dp-h760dp-mdpi")
    fun moreLargeTextUsesEqualWidthSingleColumnAndCompleteCenteredCopy() {
        open(tools = false, large = true)
        val proof = verifySingleColumn("dalveter-hub-section-1-action-0", "Справочник", "Природа и полезные знания",
            "dalveter-hub-section-1-action-1", "Поиск по приложению", "Найти материалы и личные записи")
        clickActual("Поиск по приложению")
        assertTypographyProof("more-single", proof)
    }

    private fun open(tools: Boolean, large: Boolean) {
        val ignore: () -> Unit = { other++ }
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, if (large) 2f else 1f)) {
                DikoraAppearanceTheme(darkTheme = large, appearance = AppearanceSettings(
                    basePalette = if (large) AppearanceBasePalette.NATURE else AppearanceBasePalette.PEARL,
                    cardShape = AppearanceCardShape.ROUNDED, density = AppearanceDensity.COMPACT,
                    motion = AppearanceMotion.OFF)) {
                    Box(Modifier.size(if (large) 320.dp else 390.dp, if (large) 760.dp else 844.dp)) {
                        if (tools) ToolsHubScreen(ignore, ignore, { selected++ }, ignore, ignore, ignore, ignore,
                            onOpenFieldMode = ignore, onOpenPlaces = ignore)
                        else MoreHubScreen(ignore, { selected++ }, ignore, ignore, ignore, ignore, ignore,
                            onOpenKnowledge = ignore)
                    }
                }
            }
        }
        compose.runOnIdle { assertEquals(0, selected + other) }
    }

    private fun verifyPair(a: String, aTitle: String, aSubtitle: String, b: String, bTitle: String, bSubtitle: String): TypographyProof {
        val first = card(a).performScrollTo().assertIsDisplayed()
        val second = card(b).assertIsDisplayed()
        val left = first.getUnclippedBoundsInRoot()
        val right = second.getUnclippedBoundsInRoot()
        assertEquals("Peer widths", (left.right-left.left).value, (right.right-right.left).value, 1f)
        assertEquals("Peer heights", (left.bottom-left.top).value, (right.bottom-right.top).value, 1f)
        assertEquals(left.top.value, right.top.value, 1f)
        assertEquals("Symmetric compact gutter", 6f, (right.left-left.right).value, 1f)
        verifyAnchors(a, left)
        verifyAnchors(b, right)
        // Both actual titles and subtitles must fit, be visually centered, and share first-line baselines.
        val at = completeCenteredText(aTitle, 1f)
        val bt = completeCenteredText(bTitle, 1f)
        val asub = completeCenteredText(aSubtitle, 1f)
        val bsub = completeCenteredText(bSubtitle, 1f)
        return TypographyProof(listOf(at, bt, asub, bsub), abs(at.baseline-bt.baseline), abs(asub.baseline-bsub.baseline))
    }

    private fun verifySingleColumn(a: String, aTitle: String, aSubtitle: String, b: String, bTitle: String, bSubtitle: String): TypographyProof {
        val left = card(a).performScrollTo().getUnclippedBoundsInRoot()
        verifyAnchors(a, left)
        val at = completeCenteredText(aTitle, 2f)
        val asub = completeCenteredText(aSubtitle, 2f)
        val right = card(b).performScrollTo().getUnclippedBoundsInRoot()
        verifyAnchors(b, right)
        val bt = completeCenteredText(bTitle, 2f)
        val bsub = completeCenteredText(bSubtitle, 2f)
        assertEquals("Single column start", left.left.value, right.left.value, 1f)
        assertEquals("Single column end", left.right.value, right.right.value, 1f)
        return TypographyProof(listOf(at, bt, asub, bsub))
    }

    private fun card(tag: String) = compose.onNodeWithTag(tag).assertHasClickAction()
        .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)

    private fun verifyAnchors(tag: String, tile: DpRect) {
        val icon = compose.onNodeWithTag("$tag-icon", useUnmergedTree = true).assertHasNoClickAction()
            .getUnclippedBoundsInRoot()
        val arrow = compose.onNodeWithTag("$tag-arrow", useUnmergedTree = true).assertHasNoClickAction()
            .getUnclippedBoundsInRoot()
        assertEquals(44f, (icon.right-icon.left).value, 1f)
        assertEquals(44f, (arrow.right-arrow.left).value, 1f)
        assertEquals((icon.top.value+icon.bottom.value)/2f, (arrow.top.value+arrow.bottom.value)/2f, 1f)
        assertEquals("Symmetric anchor insets", (icon.left-tile.left).value, (tile.right-arrow.right).value, 1f)
    }

    private data class TextProof(val baseline: Float, val maxCenterDelta: Float, val hasCenterStyle: Boolean)
    private data class TypographyProof(val text: List<TextProof>, val titleBaselineDelta: Float = 0f,
        val subtitleBaselineDelta: Float = 0f)

    private fun completeCenteredText(text: String, font: Float): TextProof {
        val node = compose.onNode(hasText(text) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
            useUnmergedTree = true).assertIsDisplayed()
        val results = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(results)) }
        val layout = results.single()
        assertEquals(text, layout.layoutInput.text.text)
        assertEquals(font, layout.layoutInput.density.fontScale, 0f)
        assertTrue("Text clipped: $text", !layout.didOverflowHeight && !layout.didOverflowWidth &&
            (0 until layout.lineCount).none(layout::isLineEllipsized))
        assertEquals(text.length, layout.getLineEnd(layout.lineCount-1, visibleEnd = true))
        val maxCenterDelta = (0 until layout.lineCount).maxOf { line ->
            abs((layout.getLineLeft(line)+layout.getLineRight(line))/2f - layout.size.width/2f)
        }
        return TextProof(node.getUnclippedBoundsInRoot().top.value + layout.getLineBaseline(0),
            maxCenterDelta, layout.layoutInput.style.textAlign == TextAlign.Center)
    }

    private fun assertTypographyProof(case: String, proof: TypographyProof) {
        val center = proof.text.maxOf { it.maxCenterDelta }
        val title = proof.titleBaselineDelta
        val subtitle = proof.subtitleBaselineDelta
        assertTrue(listOf(center,title,subtitle).all { it.isFinite() && it >= 0f })
        // All prior real geometry, text completeness, anchors and physical click controls must pass first.
        println("HUB_CONTROLS_OK case=$case")
        assertTrue("HUB_TYPOGRAPHY_LAYOUT_REJECTED case=$case centerDelta=$center titleBaselineDelta=$title subtitleBaselineDelta=$subtitle",
            center <= 1.5f && title <= 1f && subtitle <= 1f)
        // Metadata alone never qualifies as the intended RED.
        assertTrue("HUB_CENTER_STYLE_MISMATCH case=$case", proof.text.all { it.hasCenterStyle })
        println("HUB_TYPOGRAPHY_LAYOUT_OK case=$case")
    }

    private fun clickActual(title: String) {
        compose.runOnIdle { assertEquals(0, selected+other) }
        compose.onNode(hasText(title) and hasClickAction()).performScrollTo().assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(1, selected); assertEquals(0, other) }
    }
}
