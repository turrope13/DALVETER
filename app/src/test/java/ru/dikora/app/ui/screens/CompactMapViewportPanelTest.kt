package ru.dikora.app.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.map.MapViewport
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w320dp-h480dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CompactMapViewportPanelTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun availableLtr() = available(LayoutDirection.Ltr)
    @Test fun availableRtl() = available(LayoutDirection.Rtl)
    @Test fun unavailableLtr() = unavailable(LayoutDirection.Ltr)
    @Test fun unavailableRtl() = unavailable(LayoutDirection.Rtl)

    private fun host(direction: LayoutDirection, content: @Composable () -> Unit) {
        compose.setContent {
            val density = Density(LocalDensity.current.density, fontScale = 2f)
            CompositionLocalProvider(LocalDensity provides density, LocalLayoutDirection provides direction) {
                DikoraTheme(darkTheme = false) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                        content()
                    }
                }
            }
        }
    }

    private val camera = MapViewport(PlaceCoordinates(64.7, 177.5), 10, 30f)

    private fun available(direction: LayoutDirection) {
        val calls = mutableListOf<String>()
        host(direction) {
            MapViewportPanel(true, 240.dp, camera, false,
                onGps = { calls.add("gps") }, onLayers = { calls.add("layers") },
                onZoom = { calls.add("zoom:$it") }, onResetNorth = { calls.add("north") }) {
                // A synthetic rectangle, intentionally not a tile or a renderer-success signal.
                Box(Modifier.fillMaxSize().testTag("provider-slot"))
            }
        }
        val compass = compose.onNodeWithContentDescription("Сброс на север")
        val gps = compose.onNodeWithContentDescription("Моё местоположение")
        val layers = compose.onNodeWithContentDescription("Слои карты")
        val plus = compose.onNodeWithContentDescription("Приблизить")
        val minus = compose.onNodeWithContentDescription("Отдалить")
        val area = compose.onNodeWithTag("provider-slot").assertHeightIsEqualTo(240.dp).fetchSemanticsNode().boundsInRoot
        val nodes = listOf(compass, gps, layers, plus, minus)
        val touches = nodes.map {
            it.assertIsDisplayed().assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp)
            it.fetchSemanticsNode().touchBoundsInRoot
        }
        for (i in touches.indices) {
            assertTrue(touches[i].bottom <= area.top)
            for (j in 0 until i) assertTrue("touch $i overlaps $j", !touches[i].overlaps(touches[j]))
        }
        if (direction == LayoutDirection.Ltr) assertTrue(touches[0].right < touches[1].left)
        else assertTrue(touches[1].right < touches[0].left)
        nodes.forEach { it.performTouchInput { click() } }
        compose.runOnIdle { assertEquals(listOf("north", "gps", "layers", "zoom:1", "zoom:-1"), calls) }
    }

    private fun unavailable(direction: LayoutDirection) {
        val calls = mutableListOf<String>()
        val retry = "Повторить чтение офлайн-карты"
        host(direction) {
            // Even a previously known camera must not put camera controls over a blocking card.
            MapViewportPanel(false, 240.dp, camera, false,
                onGps = { calls.add("gps") }, onLayers = { calls.add("layers") },
                onZoom = { error("Unavailable") }, onResetNorth = { error("Unavailable") }) {
                MapUnavailableCard(0, null,
                    explanation = "Выбранная офлайн-карта недоступна. ".repeat(12),
                    onRetrySource = { calls.add("retry") })
            }
        }
        compose.onNodeWithContentDescription("Сброс на север").assertDoesNotExist()
        compose.onNodeWithContentDescription("Приблизить").assertDoesNotExist()
        compose.onNodeWithContentDescription("Моё местоположение").performTouchInput { click() }
        compose.onNodeWithContentDescription("Слои карты").performTouchInput { click() }
        compose.onNodeWithText(retry).performScrollTo().assertIsDisplayed().performTouchInput { click() }
        compose.runOnIdle { assertEquals(listOf("gps", "layers", "retry"), calls) }
    }
}
