package ru.dikora.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.AppTab
import ru.dikora.app.ui.theme.DikoraBottomNavigation
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h892dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DikoraBottomNavigationTest {
    @get:Rule val compose = createComposeRule()

    private val visible = listOf(AppTab.HOME, AppTab.PLACES, AppTab.OUTING, AppTab.TOOLS, AppTab.MORE)
    private val labels = listOf("Главная", "Карта", "Выезд", "Инструменты", "Ещё")
    private val role = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
    private fun tab(label: String) = compose.onNode(role and (hasText(label) or hasContentDescription(label)))

    @Test fun showsFiveVisibleDestinationsInOrderAndRoutesEachClick() {
        val selected = mutableStateOf(AppTab.PLACES)
        val clicks = mutableListOf<AppTab>()
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                DikoraBottomNavigation(selectedTab = selected.value,
                    onSelectTab = { clicks.add(it); selected.value = it })
            }
        }
        compose.onAllNodes(role and hasClickAction()).assertCountEquals(5)
        tab("Карта").assertIsSelected()
        // At ordinary font scale the five labels must be actual visible text,
        // not merely content descriptions on icon-only controls.
        val positions = labels.map { label ->
            compose.onNode(role and hasText(label)).assertIsDisplayed()
                .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
                .fetchSemanticsNode().positionInRoot.x
        }
        assertTrue("Wrong navigation order: $positions", positions.zipWithNext().all { (a, b) -> a < b })
        listOf("Дневник", "Профиль", "Знания", "План", "ИИ").forEach { tab(it).assertDoesNotExist() }
        for (i in labels.indices) {
            tab(labels[i]).performClick().assertIsSelected()
            compose.onAllNodes(role and SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
                .assertCountEquals(1)
        }
        compose.runOnIdle { assertEquals(visible, clicks) }
    }

    @Test @Config(qualifiers = "w390dp-h844dp-mdpi")
    fun fiveFullLabelsFitOnOneBaselineAtScreenshotWidth() = verifySingleLineLabels(390, false)

    @Test @Config(qualifiers = "w390dp-h844dp-mdpi")
    fun fiveFullLabelsFitOnOneBaselineAtScreenshotWidthInDarkTheme() = verifySingleLineLabels(390, true)

    @Test @Config(qualifiers = "w320dp-h640dp-mdpi")
    fun narrowNormalWidthKeepsAllLabelsOnlyWhenTheyFitOrAllAccessibleIcons() = verifySingleLineLabels(320, true)

    private fun verifySingleLineLabels(width: Int, dark: Boolean) {
        val selected = mutableStateOf(AppTab.HOME)
        val clicks = mutableListOf<AppTab>()
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) {
                DikoraTheme(darkTheme = dark) {
                    Box(Modifier.width(width.dp)) {
                        DikoraBottomNavigation(selectedTab = selected.value,
                            onSelectTab = { clicks += it; selected.value = it })
                    }
                }
            }
        }
        fun readGeometry(): List<androidx.compose.ui.geometry.Rect> {
            compose.onAllNodes(role and hasClickAction()).assertCountEquals(5)
            val bounds = labels.map { label -> tab(label).assertIsDisplayed().assertHasClickAction()
                .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).fetchSemanticsNode().boundsInRoot }
            assertTrue("Five targets must not overlap", bounds.zipWithNext().all { (left, right) -> left.right <= right.left })
            bounds.forEach {
                assertEquals("Equal target height", bounds.first().height, it.height, 1f)
                assertEquals("Equal target width", bounds.first().width, it.width, 1f)
            }
            val iconBounds = labels.indices.map { index ->
                compose.onNodeWithTag("dv_nav_icon_$index", useUnmergedTree = true).assertIsDisplayed()
                    .fetchSemanticsNode().boundsInRoot
            }
            iconBounds.forEachIndexed { index, icon ->
                assertEquals("Icon is centered in its touch cell", bounds[index].center.x, icon.center.x, 1f)
                assertEquals("All icon centers share one height", iconBounds.first().center.y, icon.center.y, 1f)
            }
            val steps = iconBounds.zipWithNext().map { (left, right) -> right.center.x - left.center.x }
            steps.forEach { assertEquals("Equidistant icons", steps.first(), it, 1f) }
            val visibleLabels = labels.count { compose.onAllNodes(role and hasText(it)).fetchSemanticsNodes().isNotEmpty() }
            if (width == 320 && visibleLabels == 0) {
                // The measured fallback must be consistent: no partial names or missing destinations.
                labels.forEach { label -> compose.onNode(role and hasContentDescription(label)).assertIsDisplayed() }
                return bounds
            }
            assertEquals("All five full labels required at 390dp (and when labels fit at 320dp)", 5, visibleLabels)
            val textGeometry = labels.mapIndexed { index, label ->
                // The merged name alone used to pass even when the visible word split into two lines.
                val textNodeMatcher = hasText(label) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
                compose.onAllNodes(textNodeMatcher, useUnmergedTree = true).assertCountEquals(1)
                val textNode = compose.onNode(textNodeMatcher, useUnmergedTree = true).assertIsDisplayed()
                val layouts = mutableListOf<TextLayoutResult>()
                textNode.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { get ->
                    assertTrue("Actual label layout required: $label", get(layouts))
                }
                val layout = layouts.single()
                assertEquals("Exact label", label, layout.layoutInput.text.text)
                assertEquals("Label wrapped: $label", 1, layout.lineCount)
                assertFalse("Label ellipsized: $label", layout.isLineEllipsized(0))
                assertFalse("NAV_LABEL_OVERFLOW index=$index width=${layout.size.width} height=${layout.size.height} " +
                    "didOverflowWidth=${layout.didOverflowWidth} didOverflowHeight=${layout.didOverflowHeight}", layout.hasVisualOverflow)
                assertEquals("Label has hidden characters: $label", label.length, layout.getLineEnd(0, visibleEnd = true))
                val position = textNode.fetchSemanticsNode().positionInRoot
                Triple(position.x + layout.getLineLeft(0), position.x + layout.getLineRight(0), position.y + layout.firstBaseline)
            }
            textGeometry.forEachIndexed { index, (left, right, baseline) ->
                assertEquals("Common label baseline", textGeometry.first().third, baseline, 1f)
                assertEquals("Label centered under its icon", iconBounds[index].center.x, (left + right) / 2f, 1.5f)
            }
            assertTrue("Every adjacent pair must have at least 4dp visible gap", textGeometry.zipWithNext().all { (left, right) -> right.first - left.second >= 4f })
            assertTrue("First label fits left edge", textGeometry.first().first >= bounds.first().left)
            assertTrue("Last label fits right edge", textGeometry.last().second <= bounds.last().right)
            return bounds
        }
        val initial = readGeometry()
        for (i in labels.indices) {
            tab(labels[i]).performClick().assertIsSelected()
            compose.onAllNodes(role and SemanticsMatcher.expectValue(SemanticsProperties.Selected, true)).assertCountEquals(1)
        }
        // Bold selection must not move any neighbouring target or reflow the widest label.
        tab("Инструменты").performClick().assertIsSelected()
        val selectedTools = readGeometry()
        initial.zip(selectedTools).forEach { (before, after) ->
            assertEquals("Target x stable across selection", before.left, after.left, 1f)
            assertEquals("Target width stable across selection", before.width, after.width, 1f)
        }
        compose.runOnIdle { assertEquals(visible + AppTab.TOOLS, clicks) }
    }

    @Test fun hiddenJournalAndProfileProjectToTheirVisibleParents() {
        val selected = mutableStateOf(AppTab.DIARY)
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                DikoraBottomNavigation(selectedTab = selected.value, onSelectTab = {})
            }
        }
        tab("Выезд").assertIsSelected()
        compose.onAllNodes(role and SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
            .assertCountEquals(1)
        tab("Дневник").assertDoesNotExist()
        compose.runOnIdle { selected.value = AppTab.PROFILE }
        tab("Ещё").assertIsSelected()
        tab("Выезд").assertIsNotSelected()
        tab("Профиль").assertDoesNotExist()
        compose.onAllNodes(role and SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
            .assertCountEquals(1)
    }

    @Test fun compactNavigationKeepsAccessibleTabNamesTargetsAndSelection() {
        var selected: AppTab? = null
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                DikoraTheme(darkTheme = true) {
                    Box(Modifier.width(240.dp)) {
                        DikoraBottomNavigation(selectedTab = AppTab.HOME, onSelectTab = { selected = it })
                    }
                }
            }
        }
        compose.onAllNodes(role and hasClickAction(), useUnmergedTree = true).assertCountEquals(5)
        compose.onAllNodes(role and SemanticsMatcher.expectValue(SemanticsProperties.Selected, true)).assertCountEquals(1)
        for (label in labels) {
            // The navigation container adds padding; 240dp can require horizontal scrolling.
            // Every destination must be explicitly reachable with its minimum layout target.
            compose.onNode(role and hasContentDescription(label)).performScrollTo().assertIsDisplayed()
                .assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
            compose.onNode(role and hasText(label)).assertDoesNotExist()
        }
        tab("Главная").performScrollTo().assertIsSelected()
        tab("Карта").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(AppTab.PLACES, selected) }
    }
}
