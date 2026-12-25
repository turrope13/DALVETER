package ru.dikora.app.ui.theme

import android.graphics.Bitmap
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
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
import ru.dikora.app.data.appearance.AppearanceIconStyle
import ru.dikora.app.ui.screens.DalveterHubAction
import ru.dikora.app.ui.screens.DalveterHubScreen
import ru.dikora.app.ui.screens.DalveterHubSection

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h1000dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppearanceIconConsumersUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun changingStyleRepaintsAllFiveNavIconsWithoutChangingDestinations() {
        val style = mutableStateOf(AppearanceIconStyle.OUTLINE)
        val selected = mutableStateOf(AppTab.HOME)
        val clicks = mutableListOf<AppTab>()
        val labels = listOf("Главная", "Карта", "Выезд", "Инструменты", "Ещё")
        val destinations = listOf(AppTab.HOME, AppTab.PLACES, AppTab.OUTING, AppTab.TOOLS, AppTab.MORE)
        val role = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                CompositionLocalProvider(LocalAppearanceIconStyle provides style.value) {
                    DikoraBottomNavigation(selected.value, onSelectTab = { clicks += it; selected.value = it })
                }
            }
        }
        compose.onAllNodes(role and hasClickAction()).assertCountEquals(5)
        val outline = labels.indices.map { bitmap("dv_nav_icon_$it") }
        compose.runOnIdle { style.value = AppearanceIconStyle.ROUNDED }
        compose.waitForIdle()
        labels.indices.forEach { index ->
            val rounded = bitmap("dv_nav_icon_$index")
            assertFalse("navigation glyph $index did not repaint", outline[index].sameAs(rounded))
        }
        compose.runOnIdle { assertTrue(clicks.isEmpty()); assertEquals(AppTab.HOME, selected.value) }
        for (pack in AppearanceIconStyle.entries) {
            compose.runOnIdle { style.value = pack }
            compose.onAllNodes(role and hasClickAction()).assertCountEquals(5)
            labels.forEach { label ->
                compose.onNode(role and (hasText(label) or hasContentDescription(label)))
                    .assertIsDisplayed().performTouchInput { click(center) }.assertIsSelected()
            }
        }
        compose.runOnIdle { assertEquals(destinations + destinations, clicks) }
    }

    @Test fun knownHubArtworkChangesButSpecializedArtworkAndCallbacksStayExact() {
        val style = mutableStateOf(AppearanceIconStyle.OUTLINE)
        val clicks = mutableListOf<String>()
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                CompositionLocalProvider(LocalAppearanceIconStyle provides style.value) {
                    DalveterHubScreen("Пример", sections = listOf(DalveterHubSection("Раздел", listOf(
                        DalveterHubAction("Карта", icon = Icons.Rounded.Map) { clicks += "map" },
                        DalveterHubAction("Рельеф", icon = Icons.Rounded.Terrain) { clicks += "terrain" },
                    ))))
                }
            }
        }
        val mapTag = "dalveter-hub-section-0-action-0"
        val terrainTag = "dalveter-hub-section-0-action-1"
        val outlineMap = bitmap(mapTag)
        val originalTerrain = bitmap(terrainTag)
        compose.runOnIdle { style.value = AppearanceIconStyle.ROUNDED }
        compose.waitForIdle()
        assertFalse("mapped hub icon should repaint", outlineMap.sameAs(bitmap(mapTag)))
        assertTrue("unmapped terrain glyph must remain unchanged", originalTerrain.sameAs(bitmap(terrainTag)))
        compose.runOnIdle { assertTrue(clicks.isEmpty()) }
        compose.onNodeWithTag(mapTag).performScrollTo().performTouchInput { click(center) }
        compose.onNodeWithTag(terrainTag).performScrollTo().performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(listOf("map", "terrain"), clicks) }
    }

    private fun bitmap(tag: String): Bitmap = requireNotNull(
        compose.onNodeWithTag(tag, useUnmergedTree = true).assertIsDisplayed().captureToImage()
            .asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false)
    )
}
