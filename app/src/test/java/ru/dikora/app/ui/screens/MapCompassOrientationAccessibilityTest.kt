package ru.dikora.app.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performSemanticsAction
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
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.map.MapViewport
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w320dp-h480dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MapCompassOrientationAccessibilityTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun compassExposesCurrentMapRotationOnTheExistingResetButton() {
        val camera = mutableStateOf(MapViewport(PlaceCoordinates(64.7, 177.5), 10, 0f))
        var resetCalls = 0
        compose.setContent {
            val density = Density(LocalDensity.current.density, fontScale = 2f)
            CompositionLocalProvider(LocalDensity provides density) {
                DikoraTheme(darkTheme = false) {
                    MapViewportPanel(
                        showSurface = true,
                        viewportHeight = 240.dp,
                        viewport = camera.value,
                        gpsBusy = false,
                        onGps = {},
                        onLayers = {},
                        onZoom = {},
                        onResetNorth = {
                            resetCalls++
                            camera.value = camera.value.copy(rotationDegrees = 0f)
                        },
                    ) { Box(Modifier.fillMaxSize()) }
                }
            }
        }

        // Match the real button in the merged tree, not the decorative icon's child node.
        val compass = compose.onNode(
            hasContentDescription("Сброс на север") and hasClickAction() and
                SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
        )
        fun orientation(): String? {
            val config = compass.assertIsDisplayed().assertIsEnabled().fetchSemanticsNode().config
            return if (SemanticsProperties.StateDescription in config) config[SemanticsProperties.StateDescription] else null
        }

        val initial = orientation()
        compose.runOnIdle { camera.value = camera.value.copy(rotationDegrees = 90f) }
        val rotated = orientation()
        var handled = false
        compass.performSemanticsAction(SemanticsActions.OnClick) { handled = it() }
        assertTrue("The existing reset action must still be handled", handled)
        compose.runOnIdle { assertEquals(1, resetCalls) }
        val reset = orientation()

        assertEquals(
            "The same accessible action must describe the present map angle, not a fixed label/state",
            listOf("Поворот карты: 0°", "Поворот карты: 90°", "Поворот карты: 0°"),
            listOf(initial, rotated, reset),
        )
    }
}
