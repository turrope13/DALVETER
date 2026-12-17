package ru.dikora.app.ui

import android.content.Context
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.weather.*
import ru.dikora.app.ui.screens.WeatherScreen
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w320dp-h640dp-port-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherHeadlessScreenMatrixTest {
    @get:Rule val compose = createComposeRule()

    @Test fun freshLight100() = show(dark = false, fontScale = 1f, fresh = true)
    @Test fun freshLight200() = show(dark = false, fontScale = 2f, fresh = true)
    @Test fun freshDark100() = show(dark = true, fontScale = 1f, fresh = true)
    @Test fun freshDark200() = show(dark = true, fontScale = 2f, fresh = true)
    @Test fun missingLight100() = show(dark = false, fontScale = 1f, fresh = false)
    @Test fun missingLight200() = show(dark = false, fontScale = 2f, fresh = false)
    @Test fun missingDark100() = show(dark = true, fontScale = 1f, fresh = false)
    @Test fun missingDark200() = show(dark = true, fontScale = 2f, fresh = false)

    private fun show(dark: Boolean, fontScale: Float, fresh: Boolean) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val location = WeatherLocation(id = "visual-fixture", name = "Место для проверки")
        val now = 1_700_000_000_000L
        val cached = WeatherForecast(
            location.id, now - 60_000L, now + 60_000L, "Визуальная фикстура", "Синтетические данные",
            current = WeatherForecastPoint(now - 30_000L, temperatureC = 7.0)
        )
        val storage = object : WeatherStorage {
            override fun load() = WeatherLoadResult.Success(
                listOf(location), emptyList(), if (fresh) listOf(cached) else emptyList()
            )
            override fun update(transform: (WeatherSnapshot) -> WeatherSnapshot): WeatherWriteResult =
                error("A visual test must not write data")
        }
        // The default NotConfiguredWeatherProvider has no transport.
        val repository = WeatherRepository(storage, WeatherPhotoStore(context), forecastClock = { now })
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                DikoraTheme(darkTheme = dark) {
                    Surface(Modifier.fillMaxSize().testTag("weather-headless-surface")) {
                        WeatherScreen(repository, emptyList(), null, emptyList(), emptyList(),
                            onOpenMapPlace = {}, onBack = {})
                    }
                }
            }
        }
        val status = if (fresh) WeatherDataStatus.CURRENT.label else WeatherDataStatus.NOT_CONFIGURED.label
        compose.waitUntil(timeoutMillis = 10_000L) {
            compose.onAllNodesWithText(status, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        checkTextLayout(status)
        if (fresh) {
            checkTextLayout("Визуальная фикстура", substring = true)
            checkTextLayout("7 °C")
            compose.onNodeWithText(WeatherDataStatus.NOT_CONFIGURED.label).assertDoesNotExist()
        } else {
            checkTextLayout("Погодные значения не запрашиваются", substring = true)
            compose.onNodeWithText("7 °C").assertDoesNotExist()
            compose.onNodeWithText("Температура").assertDoesNotExist()
            compose.onNodeWithText(WeatherDataStatus.CURRENT.label).assertDoesNotExist()
        }
        // Only an in-memory render probe: no goldens, disk writes, uploads, or Android device.
        val image = compose.onNodeWithTag("weather-headless-surface").captureToImage()
        assertTrue("Headless image must have positive dimensions", image.width > 0 && image.height > 0)
        val pixels = image.toPixelMap()
        val first = pixels[0, 0]
        val drawn = (0 until image.height step 8).any { y ->
            (0 until image.width step 8).any { x -> pixels[x, y] != first }
        }
        assertTrue("Rendered surface must contain more than one sampled pixel color", drawn)
    }

    private fun checkTextLayout(text: String, substring: Boolean = false) {
        val node = compose.onNodeWithText(text, substring = substring, useUnmergedTree = true)
            .performScrollTo().assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action ->
            assertTrue("Text layout result not exposed: $text", action(layouts))
        }
        assertTrue("Empty text layout: $text", layouts.isNotEmpty())
        assertFalse("Text layout overflows: $text", layouts.any { it.hasVisualOverflow })
    }
}
