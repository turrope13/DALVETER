package ru.dikora.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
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
            tab(label).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        }
        tab("Главная").performScrollTo().assertIsSelected()
        tab("Карта").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(AppTab.PLACES, selected) }
    }
}
