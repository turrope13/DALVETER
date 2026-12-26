package ru.dikora.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.AppTab
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.DikoraBottomNavigation

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SwissBottomDockUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val names = listOf("Главная", "Карта", "Выезд", "Инструменты", "Ещё")
    private val routes = listOf(AppTab.HOME, AppTab.PLACES, AppTab.OUTING, AppTab.TOOLS, AppTab.MORE)
    private val tabRole = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
    private fun tab(name: String) = compose.onNode(tabRole and (hasText(name) or hasContentDescription(name)))

    @Test fun swissDockKeepsAllFiveRoutesAndMapDockLegacy() = verify(390, 1f)
    @Test @Config(qualifiers = "w320dp-h760dp-mdpi", fontScale = 2f)
    fun swissDockKeepsDoubleFontTargets() = verify(320, 2f)

    private fun verify(width: Int, font: Float) {
        val selected = mutableStateOf(AppTab.HOME)
        val clicks = mutableListOf<AppTab>()
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, font)) {
                DikoraAppearanceTheme(darkTheme = false, appearance = AppearanceSettings(basePalette = AppearanceBasePalette.SWISS)) {
                    Box(Modifier.width(width.dp)) {
                        DikoraBottomNavigation(selected.value, { clicks += it; selected.value = it })
                    }
                }
            }
        }
        compose.onAllNodes(tabRole).assertCountEquals(5)
        names.forEach { tab(it).assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp) }
        tab("Главная").assertIsSelected()
        val bounds = names.map { tab(it).fetchSemanticsNode().boundsInRoot }
        assertTrue(bounds.zipWithNext().all { (a,b) -> a.right <= b.left + 1f })
        // Direct dock fixture, never opens a map or accesses map data.
        names.forEachIndexed { index, name ->
            tab(name).performTouchInput { click(center) }
            tab(name).assertIsSelected()
            compose.runOnIdle { assertEquals(routes[index], clicks.last()) }
            if (name == "Карта") {
                compose.onNodeWithTag("dv_nav_glass_surface").assertIsDisplayed()
                compose.onNodeWithTag("dv_nav_swiss_surface").assertDoesNotExist()
            }
        }
        compose.runOnIdle { assertEquals(routes, clicks) }
        val docks = compose.onAllNodesWithTag("dv_nav_swiss_surface").fetchSemanticsNodes().size
        assertEquals("SWISS_DOCK_REQUIRED width=$width font=$font actual=$docks", 1, docks)
        compose.onNodeWithTag("dv_nav_swiss_surface").assertIsDisplayed()
        compose.onNodeWithTag("dv_nav_swiss_selected_4", useUnmergedTree = true).assertIsDisplayed()
    }
}
