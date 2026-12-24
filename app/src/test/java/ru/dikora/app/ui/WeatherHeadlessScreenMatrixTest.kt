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
import androidx.compose.ui.semantics.getOrNull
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
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.weather.*
import ru.dikora.app.ui.screens.WeatherScreen
import ru.dikora.app.ui.screens.metCityPilotEnabled
import ru.dikora.app.ui.theme.DikoraTheme
import java.util.concurrent.atomic.AtomicInteger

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
        clearWeatherRegionFixture(context)
        val regionBeforeNull = LocalStore(context).homeRegionId == null
        val location = WeatherLocation(id = "visual-fixture", name = "Место для проверки")
        val now = 1_700_000_000_000L
        val cached = WeatherForecast(
            location.id, now - 60_000L, now + 60_000L, "Визуальная фикстура", "Синтетические данные",
            current = WeatherForecastPoint(now - 30_000L, temperatureC = 7.0)
        )
        val loadEntered = AtomicInteger()
        val loadReturned = AtomicInteger()
        val writeAttempts = AtomicInteger()
        val storage = object : WeatherStorage {
            override fun load(): WeatherLoadResult {
                loadEntered.incrementAndGet()
                return WeatherLoadResult.Success(
                    listOf(location), emptyList(), if (fresh) listOf(cached) else emptyList()
                ).also { loadReturned.incrementAndGet() }
            }
            override fun update(transform: (WeatherSnapshot) -> WeatherSnapshot): WeatherWriteResult {
                writeAttempts.incrementAndGet()
                error("A visual test must not write data")
            }
        }
        // The default NotConfiguredWeatherProvider has no transport.
        val repository = WeatherRepository(storage, WeatherPhotoStore(context), forecastClock = { now })
        lateinit var host: View
        compose.setContent {
            host = LocalView.current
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
        val status = if (fresh) WeatherDataStatus.CURRENT.label else unconfiguredNowHint()
        try {
            compose.waitUntil(timeoutMillis = 20_000L) {
                compose.onAllNodesWithText(status, substring = !fresh, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
            }
        } catch (timeout: ComposeTimeoutException) {
            // Preserve the original deadline and failure; never retry or explicitly advance time.
            // These are post-timeout observations: a suspended read may complete before the tree probe.
            // Do not expose the actual region or dump text.
            val enteredAfterTimeout = loadEntered.get()
            val returnedAfterTimeout = loadReturned.get()
            val writesAfterTimeout = writeAttempts.get()
            val regionAfterTimeout = runCatching { LocalStore(context).homeRegionId == null }
                .fold({ it.toString() }, { "unavailable" })
            val ui = timeoutUiCounts(status, substring = !fresh, locationName = location.name)
            throw AssertionError(
                "WEATHER-MATRIX-DIAG timeoutMs=20000 fresh=$fresh dark=$dark fontScale=$fontScale " +
                    "expectedRegional=${isRegionalWeatherTestApp()} pilotEnabled=${metCityPilotEnabled()} " +
                    "regionNullBefore=$regionBeforeNull regionNullAfterTimeout=$regionAfterTimeout " +
                    "loadEntered=$enteredAfterTimeout loadReturned=$returnedAfterTimeout writes=$writesAfterTimeout $ui",
                timeout,
            )
        }
        checkTextLayout(status, substring = !fresh)
        compose.onNodeWithText("Получить прогноз").assertDoesNotExist()
        if (fresh) {
            checkTextLayout("Визуальная фикстура", substring = true)
            checkTextLayout("7 °C")
            // Cached values and an unconfigured online source can coexist in the ordinary build.
            if (isRegionalWeatherTestApp()) compose.onNodeWithText(WeatherDataStatus.NOT_CONFIGURED.label).assertDoesNotExist()
            else compose.onNodeWithText(WeatherDataStatus.NOT_CONFIGURED.label).assertExists()
        } else {
            compose.onNodeWithText("Проверить обновление прогноза").assertDoesNotExist()
            compose.onNodeWithText("7 °C").assertDoesNotExist()
            compose.onNodeWithText("Температура").assertDoesNotExist()
            compose.onNodeWithText(WeatherDataStatus.CURRENT.label).assertDoesNotExist()
        }
        // Only an in-memory render probe: no goldens, disk writes, uploads, or Android device.
        compose.onNodeWithTag("weather-headless-surface").assertIsDisplayed()
        compose.runOnIdle {
            assertTrue("Headless host must have positive dimensions", host.width > 0 && host.height > 0)
            val image = Bitmap.createBitmap(host.width, host.height, Bitmap.Config.ARGB_8888)
            try {
                host.draw(Canvas(image))
                val first = image.getPixel(0, 0)
                val drawn = (0 until image.height step 8).any { y ->
                    (0 until image.width step 8).any { x -> image.getPixel(x, y) != first }
                }
                assertTrue("Rendered surface must contain more than one sampled pixel color", drawn)
            } finally {
                image.recycle()
            }
        }
    }

    /** Failure-only counts of fixed synthetic/copy markers, never a raw semantics tree. */
    private fun timeoutUiCounts(expected: String, substring: Boolean, locationName: String): String = runCatching {
        val nodes = compose.onAllNodes(SemanticsMatcher("weather matrix diagnostic nodes") { true },
            useUnmergedTree = true).fetchSemanticsNodes()
        val texts = nodes.map { node ->
            node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
        }
        fun count(text: String, contains: Boolean = false): Int = texts.count { labels ->
            labels.any { if (contains) it.contains(text) else it == text }
        }
        val nowSelected = nodes.count {
            it.config.getOrNull(SemanticsProperties.TestTag) == "dv_weather_now" &&
                it.config.getOrNull(SemanticsProperties.Selected) == true
        }
        "treeAfterTimeout=available nodes=${nodes.size} nowSelected=$nowSelected " +
            "hero=${count("Погода")} nowHeading=${count("Погода сейчас")} " +
            "loading=${count("Читаем сохранённые погодные данные…")} " +
            "error=${count("Не удалось выполнить действие")} location=${count(locationName)} " +
            "choosePlace=${count("Выбрать место")} expected=${count(expected, substring)} " +
            "current=${count(WeatherDataStatus.CURRENT.label)} " +
            "ordinaryStatus=${count(WeatherDataStatus.NOT_CONFIGURED.label)} " +
            "ordinaryHint=${count("Онлайн-прогноз не подключён.", true)} " +
            "pilotHint=${count("Выбери регион в настройках.")} " +
            "otherRegionHint=${count("Для этого региона нет проверенного центра прогноза.")} " +
            "pilotFetch=${count("Получить прогноз")}"
    }.getOrElse { "treeAfterTimeout=unavailable" }

    private fun checkTextLayout(text: String, substring: Boolean = false) {
        val node = compose.onNodeWithText(text, substring = substring, useUnmergedTree = true)
            .performScrollTo().assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action ->
            assertTrue("Text layout result not exposed: $text", action(layouts))
        }
        assertTrue("Empty text layout: $text", layouts.isNotEmpty())
        // The existing Home/Field matrix permits 1px for fractional paragraph rounding.
        val overflow = layouts.firstOrNull { layout ->
            layout.multiParagraph.didExceedMaxLines ||
                layout.multiParagraph.height > layout.size.height + 1f ||
                (0 until layout.lineCount).any { line ->
                    layout.isLineEllipsized(line) || layout.getLineLeft(line) < -1f ||
                        layout.getLineRight(line) - layout.getLineLeft(line) > layout.size.width + 1f
                }
        }
        assertFalse("Text layout overflows: $text ${overflow?.size} h=${overflow?.multiParagraph?.height}", overflow != null)
    }
}
