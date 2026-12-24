package ru.dikora.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.ceil
import kotlin.math.floor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.weather.WeatherDataStatus
import ru.dikora.app.data.weather.WeatherForecastProvider
import ru.dikora.app.data.weather.WeatherForecastResult
import ru.dikora.app.data.weather.WeatherLoadResult
import ru.dikora.app.data.weather.WeatherLocation
import ru.dikora.app.data.weather.WeatherPhotoStore
import ru.dikora.app.data.weather.WeatherRepository
import ru.dikora.app.data.weather.WeatherSnapshot
import ru.dikora.app.data.weather.WeatherStorage
import ru.dikora.app.data.weather.WeatherWriteResult
import ru.dikora.app.ui.screens.WeatherScreen
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w320dp-h480dp-port-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherForecastWarningCompactUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun warningFitsInForecastAt320dpAnd200Percent() = checkWarning("dv_weather_forecast")
    @Test fun warningFitsInHourlyAt320dpAnd200Percent() = checkWarning("dv_weather_hourly")

    private val warning = "Время получения прогноза ещё не наступило по часам устройства. Проверь дату и время."
    private val footer = "Погодные данные не предназначены для решений, связанных с безопасностью. Сверяйся с официальными службами."

    private fun checkWarning(sectionTag: String) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        clearWeatherRegionFixture(context)
        val now = 1_700_000_000_000L
        val location = WeatherLocation(id = "compact-warning-fixture", name = "Синтетическое место", lastUsedAt = now)
        val storage = object : WeatherStorage {
            override fun load() = WeatherLoadResult.Success(listOf(location), emptyList(), emptyList())

            override fun update(transform: (WeatherSnapshot) -> WeatherSnapshot): WeatherWriteResult =
                error("Warning layout must not write weather data")
        }
        // Exercise the real unavailable status card with the exact production copy at a fixed time.
        // Clock rollback/cache admission and networking deliberately do not participate in this test.
        val requestedLocations = ConcurrentLinkedQueue<String>()
        val provider = object : WeatherForecastProvider {
            override suspend fun fetch(location: WeatherLocation): WeatherForecastResult {
                requestedLocations.add(location.id)
                return WeatherForecastResult.Unavailable(warning)
            }
        }
        val repository = WeatherRepository(storage, WeatherPhotoStore(context), provider) { now }
        lateinit var host: View
        compose.setContent {
            host = LocalView.current
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                DikoraTheme(darkTheme = false) {
                    Surface(Modifier.fillMaxSize().testTag("compact-weather-host")) {
                        WeatherScreen(repository, emptyList(), null, emptyList(), emptyList(),
                            onOpenMapPlace = {}, onBack = {})
                    }
                }
            }
        }

        compose.onNodeWithTag("compact-weather-host").assertWidthIsEqualTo(320.dp)
        // The only stored place is selected when the snapshot loads. Entry is cache-only.
        compose.onNodeWithTag(sectionTag).performScrollTo().assertIsDisplayed().performClick().assertIsSelected()
        val emptyCache = "Сохранённого прогноза для этого места нет. Обнови прогноз вручную."
        compose.waitUntil(10_000L) {
            compose.onAllNodesWithText(emptyCache, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue("Opening a forecast must not request the provider", requestedLocations.isEmpty())
        compose.onNodeWithText("Проверить обновление прогноза").performScrollTo()
            .assertIsDisplayed().assertIsEnabled().performClick()
        compose.waitUntil(10_000L) {
            compose.onAllNodesWithText(warning, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals("Refresh must request only the fixture location once", listOf(location.id), requestedLocations.toList())
        compose.onNodeWithText(WeatherDataStatus.UNAVAILABLE.label).assertExists()
        // The refresh button is below the status card. Reset the reading position before testing the footer.
        compose.onNodeWithText("Сохранённые наблюдения пользователя не являются прогнозом.", useUnmergedTree = true)
            .performScrollTo().assertIsDisplayed()
        val scroll = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
            .fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        val beforeFooter = compose.runOnIdle { scroll.value() }
        compose.onNodeWithText(footer, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        assertTrue("The compact body should scroll down to reach the footer", compose.runOnIdle { scroll.value() } > beforeFooter)

        val target = compose.onNodeWithText(warning, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        target.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action ->
            assertTrue("TextLayoutResult unavailable for the warning", action(layouts))
        }
        val layout = layouts.single()
        assertEquals(warning, layout.layoutInput.text.text)
        assertEquals(2f, layout.layoutInput.density.fontScale, 0f)
        assertTrue("The long warning should wrap on this preset", layout.lineCount > 1)
        assertFalse("Warning dropped lines", layout.multiParagraph.didExceedMaxLines)
        assertEquals("The final line must include the final character", warning.length,
            layout.getLineEnd(layout.lineCount - 1, visibleEnd = true))
        assertTrue(layout.multiParagraph.height <= layout.size.height + 1f)
        for (line in 0 until layout.lineCount) {
            assertFalse("Warning line ${line + 1} was ellipsized", layout.isLineEllipsized(line))
            assertTrue("Warning line ${line + 1} overflows horizontally",
                layout.getLineLeft(line) >= -1f && layout.getLineRight(line) <= layout.size.width + 1f)
        }

        val textNode = target.fetchSemanticsNode()
        val bounds = textNode.boundsInRoot
        assertEquals("Warning clipped by an ancestor, horizontally", textNode.size.width.toFloat(), bounds.width, 1f)
        assertEquals("Warning clipped by an ancestor, vertically", textNode.size.height.toFloat(), bounds.height, 1f)

        // The clipped-bounds comparison above tests geometry. This separate in-memory probe checks
        // that the warning region was painted, without exporting a screenshot or requiring an APK.
        compose.runOnIdle {
            val left = floor(bounds.left).toInt()
            val top = floor(bounds.top).toInt()
            val right = ceil(bounds.right).toInt()
            val bottom = ceil(bounds.bottom).toInt()
            assertTrue(left >= 0 && top >= 0 && right <= host.width && bottom <= host.height)
            val image = Bitmap.createBitmap(host.width, host.height, Bitmap.Config.ARGB_8888)
            try {
                host.draw(Canvas(image))
                val first = image.getPixel(left, top)
                val hasInk = (top until bottom).any { y ->
                    (left until right).any { x -> image.getPixel(x, y) != first }
                }
                assertTrue("Warning region contains no rendered foreground pixels", hasInk)
            } finally {
                image.recycle()
            }
        }
    }
}
