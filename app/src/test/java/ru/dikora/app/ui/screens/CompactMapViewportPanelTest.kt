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
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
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

    @Test fun activeMeasurementLtr() = activeMeasurement(LayoutDirection.Ltr)
    @Test fun activeMeasurementRtl() = activeMeasurement(LayoutDirection.Rtl)

    /** Checks measured Compose geometry and center taps, not full physical hit areas or rendered tiles. */
    @Config(sdk = [34], qualifiers = "ru-rRU-sw320dp-w320dp-h480dp-mdpi", fontScale = 2f)
    @Test fun allSixToolbarActionsRemainSeparateAtActualDoubleFont() {
        val calls = mutableListOf<String>()
        var actualWidthDp = 0
        var androidFontScale = 0f
        var composeFontScale = 0f
        var pixelsPerDp = 0f
        var actualDirection: LayoutDirection? = null
        compose.setContent {
            val configuration = LocalContext.current.resources.configuration
            val density = LocalDensity.current
            val direction = LocalLayoutDirection.current
            SideEffect {
                actualWidthDp = configuration.screenWidthDp
                androidFontScale = configuration.fontScale
                composeFontScale = density.fontScale
                pixelsPerDp = density.density
                actualDirection = direction
            }
            // Use the effective Android/Compose density, rather than the synthetic host override.
            DikoraTheme(darkTheme = false) {
                Box(Modifier.fillMaxSize().testTag("compact-toolbar-viewport")) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                        MapViewportPanel(
                            showSurface = true,
                            viewportHeight = 240.dp,
                            viewport = camera,
                            gpsBusy = false,
                            onGps = { calls.add("gps") },
                            onLayers = { calls.add("layers") },
                            onZoom = { calls.add("zoom:$it") },
                            onResetNorth = { calls.add("north") },
                            onMeasureToggle = { calls.add("measure") },
                        ) {
                            // This fixture proves control layout, not map-renderer readiness.
                            Box(Modifier.fillMaxSize().testTag("provider-slot"))
                        }
                    }
                }
            }
        }
        compose.runOnIdle {
            assertEquals(320, actualWidthDp)
            assertEquals(2f, androidFontScale, 0f)
            assertEquals(2f, composeFontScale, 0f)
            assertEquals(1f, pixelsPerDp, 0f)
            assertEquals(LayoutDirection.Ltr, actualDirection)
            assertTrue(calls.isEmpty())
        }
        val viewport = compose.onNodeWithTag("compact-toolbar-viewport").assertWidthIsEqualTo(320.dp)
        val provider = compose.onNodeWithTag("provider-slot")
            .assertWidthIsEqualTo(288.dp).assertHeightIsEqualTo(240.dp).assertIsDisplayed()
        assertUnclipped(provider, "provider slot")
        val area = provider.fetchSemanticsNode().boundsInRoot
        val visibleViewport = viewport.fetchSemanticsNode().boundsInRoot
        val controls = listOf(
            "Сброс на север" to "north",
            "Моё местоположение" to "gps",
            "Слои карты" to "layers",
            "Приблизить" to "zoom:1",
            "Отдалить" to "zoom:-1",
            "Измерить расстояние" to "measure",
        )
        val minTouch = with(compose.density) { 48.dp.toPx() }
        val nodes = controls.map { (label, _) ->
            compose.onNode(hasContentDescription(label) and hasClickAction())
        }
        // Fetch all six rectangles without scrolling between them, including the wrapped action.
        val touches = nodes.mapIndexed { index, target ->
            val label = controls[index].first
            target.assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            assertUnclipped(target, label)
            val bounds = target.fetchSemanticsNode().touchBoundsInRoot
            assertTrue("$label has a small reported touch rectangle", bounds.width >= minTouch && bounds.height >= minTouch)
            assertTrue(
                "$label touch rectangle outside viewport or overlapping map",
                bounds.left >= visibleViewport.left && bounds.right <= visibleViewport.right &&
                    bounds.top >= visibleViewport.top && bounds.bottom <= area.top,
            )
            bounds
        }
        for (i in touches.indices) {
            for (j in 0 until i) {
                assertTrue(
                    "${controls[i].first} overlaps ${controls[j].first}",
                    !touches[i].overlaps(touches[j]),
                )
            }
        }
        // Exactly one distinct callback per center tap; measuring must not trigger GPS or compass.
        nodes.forEachIndexed { index, target ->
            target.performTouchInput { click() }
            compose.runOnIdle {
                assertEquals(controls.take(index + 1).map { it.second }, calls.toList())
            }
        }
    }

    private fun activeMeasurement(direction: LayoutDirection) {
        val summary = "Измерение: 3 точек · 132 м · последний 18 м"
        lateinit var clipboard: androidx.compose.ui.platform.ClipboardManager
        var requested = 0
        host(direction) {
            clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
            MapViewportPanel(true, 240.dp, camera, false, {}, {}, {}, {},
                measureActive = true, measureSummary = summary, measureCanCopy = true,
                onMeasurePinGps = { requested++ }, measureGpsReady = true, measureCanClose = true,
            ) { Box(Modifier.fillMaxSize().testTag("provider-slot")) }
        }
        val text = compose.onNodeWithText(summary)
        text.performScrollTo().assertIsDisplayed()
        assertUnclipped(text, "measurement summary")
        text.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { get ->
            val results = mutableListOf<TextLayoutResult>()
            assertTrue("measurement summary: GetTextLayoutResult failed", get(results))
            assertTrue(layoutDiagnostic("measurement summary", results), results.isNotEmpty() && results.all { it.size.width > 0 && !it.hasVisualOverflow })
        }
        val actions = listOf("Замкнуть", "1-я от GPS", "− точка", "Сбросить", "Копировать")
        for (label in actions) {
            val node = compose.onNodeWithText(label)
            node.performScrollTo().assertIsDisplayed().assertIsEnabled()
            assertUnclipped(node, label)
            val bounds = node.fetchSemanticsNode().touchBoundsInRoot
            val minimum = with(compose.density) { 48.dp.toPx() }
            assertTrue("$label has a small hit target", bounds.width >= minimum && bounds.height >= minimum)
            val labelText = compose.onNodeWithText(label, useUnmergedTree = true)
            assertUnclipped(labelText, "$label text")
            labelText.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { get ->
                val results = mutableListOf<TextLayoutResult>()
                assertTrue("$label: GetTextLayoutResult failed", get(results))
                assertTrue(layoutDiagnostic(label, results), results.isNotEmpty() && results.all { !it.hasVisualOverflow })
            }
        }
        compose.onNodeWithText("1-я от GPS").performScrollTo().performTouchInput { click() }
        compose.onNodeWithText("Копировать").performScrollTo().performTouchInput { click() }
        compose.runOnIdle {
            assertEquals(1, requested)
            assertEquals(summary, clipboard.getText()?.text)
        }
        // The extra wrapped controls may scroll above the viewport, but must not shrink or
        // obstruct the map rectangle. Scrolling back must bring its controls into reach.
        val surface = compose.onNodeWithTag("provider-slot")
        surface.performScrollTo().assertIsDisplayed().assertHeightIsEqualTo(240.dp)
        assertUnclipped(surface, "provider slot")
        val compass = compose.onNodeWithContentDescription("Сброс на север")
        compass.performScrollTo().assertIsDisplayed().assertIsEnabled()
        assertUnclipped(compass, "compass")
    }

    private fun layoutDiagnostic(label: String, layouts: List<TextLayoutResult>): String =
        "$label text layout count=${layouts.size}: " + layouts.joinToString { layout ->
            "size=${layout.size.width}x${layout.size.height}, paragraph=${layout.multiParagraph.width}x${layout.multiParagraph.height}, " +
                "overflow=${layout.hasVisualOverflow} width=${layout.didOverflowWidth} height=${layout.didOverflowHeight}, lines=${layout.lineCount}"
        }

    private fun assertUnclipped(target: SemanticsNodeInteraction, label: String) {
        val node = target.fetchSemanticsNode()
        val bounds = node.boundsInRoot
        assertTrue("$label has empty bounds", !bounds.isEmpty)
        assertEquals("$label clipped horizontally", node.size.width.toFloat(), bounds.width, 1f)
        assertEquals("$label clipped vertically", node.size.height.toFloat(), bounds.height, 1f)
    }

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
