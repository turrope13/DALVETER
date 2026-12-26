package ru.dikora.app.ui.screens

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.data.appearance.AppearanceMotion
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.data.weather.WeatherForecastPoint
import ru.dikora.app.ui.theme.DikoraAppearanceTheme

/**
 * TEST-ONLY visual component sample, NOT a weather screen with a connected provider.
 * Direct compositions of the actual forecast point card and chart with fixed in-memory values.
 * The visible synthetic banner stays in every image; no app root, repository, preference,
 * location, map, permission, GPS, provider consent or network code is used.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [34],
    qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi",
    application = Application::class,
    fontScale = 1f
)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterWeatherSyntheticCaptureTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun syntheticForecastPanelsLight() = render(false, "redesign-weather-synthetic-light")
    @Test fun syntheticForecastPanelsDark() = render(true, "redesign-weather-synthetic-dark")

    @Test fun premiumPearlLightSyntheticForecastPanels() = render(
        false, "redesign-weather-premium-pearl-light",
        appearance.copy(basePalette = AppearanceBasePalette.PEARL, glassMode = AppearanceGlassMode.OFF)
    )

    @Test fun premiumNatureDarkSyntheticForecastPanels() = render(
        true, "redesign-weather-premium-nature-dark",
        appearance.copy(basePalette = AppearanceBasePalette.NATURE, glassMode = AppearanceGlassMode.FROST)
    )

    private val appearance = AppearanceSettings(
        glassMode = AppearanceGlassMode.FROST,
        glassIntensity = 75,
        motion = AppearanceMotion.OFF
    )

    private fun render(dark: Boolean, name: String, themeAppearance: AppearanceSettings = appearance) {
        // Deliberately fixed historic timestamps; no real town, source, ID, or measured values.
        val t = 1_700_000_000_000L
        val points = listOf(
            WeatherForecastPoint(
                t, temperatureC = -7.5, feelsLikeC = -10.3,
                precipitationProbabilityPercent = 35, windSpeedMps = 3.5,
                windDirectionDegrees = 90, humidityPercent = 72, pressureHpa = 1016.0
            ),
            WeatherForecastPoint(t + 3_600_000L, temperatureC = -4.0),
            WeatherForecastPoint(t + 7_200_000L),
            WeatherForecastPoint(t + 10_800_000L, temperatureC = 2.5),
            WeatherForecastPoint(t + 14_400_000L, temperatureC = 5.0)
        )
        compose.activityRule.scenario.onActivity { it.enableEdgeToEdge() }
        var width = 0
        var height = 0
        var density = 0f
        var font = 0f
        var renderedBackground = Color.Unspecified
        var renderedSurface = Color.Unspecified
        compose.setContent {
            val configuration = LocalConfiguration.current
            val localDensity = LocalDensity.current
            SideEffect {
                width = configuration.screenWidthDp
                height = configuration.screenHeightDp
                density = localDensity.density
                font = localDensity.fontScale
            }
            DikoraAppearanceTheme(darkTheme = dark, appearance = themeAppearance) {
                val scheme = MaterialTheme.colorScheme
                SideEffect {
                    renderedBackground = scheme.background
                    renderedSurface = scheme.surface
                }
                Column(
                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
                        .safeDrawingPadding().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        "СИНТЕТИЧЕСКИЙ ПРИМЕР · НЕ ПРОГНОЗ",
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        "Тестовые значения · не показания источника",
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    WeatherForecastPointCard(points.first())
                    WeatherTemperatureChart(points)
                    WeatherForecastPointCard(points[2])
                }
            }
        }
        compose.runOnIdle {
            assertEquals(390, width)
            assertEquals(844, height)
            assertEquals(1f, density, 0f)
            assertEquals(1f, font, 0f)
            if (themeAppearance.basePalette == AppearanceBasePalette.PEARL) {
                assertEquals(Color(0xFFEDF1F8), renderedBackground)
                assertEquals(Color.White, renderedSurface)
            } else if (themeAppearance.basePalette == AppearanceBasePalette.NATURE) {
                assertEquals(Color(0xFF13231D), renderedBackground)
                assertEquals(Color(0xFF233C31), renderedSurface)
            }
        }

        // All displayed controls and values must fit together without scrolling/cropping.
        for (label in listOf(
            "СИНТЕТИЧЕСКИЙ ПРИМЕР · НЕ ПРОГНОЗ",
            "Тестовые значения · не показания источника",
            "-7.5 °C",
            "Ощущается как: -10.3 °C",
            "Вероятность осадков: 35%",
            "Ветер: 3.5 м/с · 90°",
            "Влажность: 72%",
            "Давление: 1016 гПа",
            "мин ${"%.1f".format(-7.5)}°C",
            "макс ${"%.1f".format(5.0)}°C",
            "График по данным источника; пропуски не восполняются.",
            "Источник не предоставил значений для этой точки времени."
        )) assertReadable(label)
        val chartDescription = "График температуры: от ${"%.1f".format(-7.5)} до ${"%.1f".format(5.0)} градусов, 4 значений"
        compose.onAllNodes(hasContentDescription("График температуры:", substring = true)).assertCountEquals(1)
        val chart = compose.onNodeWithContentDescription(chartDescription).assertIsDisplayed()
        chart.assertHeightIsAtLeast(100.dp)
        assertUnclipped(chart, "Chart")
        compose.onNodeWithText("0 °C").assertDoesNotExist()
        compose.onAllNodes(hasClickAction()).assertCountEquals(0)
        capture(name)
    }

    private fun assertReadable(label: String) {
        val node = compose.onNodeWithText(label, useUnmergedTree = true).assertIsDisplayed()
        assertUnclipped(node, label)
        val layouts = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action -> assertTrue(action(layouts)) }
        val layout = layouts.single()
        assertEquals(1f, layout.layoutInput.density.fontScale, 0f)
        val lines = layout.lineCount
        val lastEnd = if (lines > 0) layout.getLineEnd(lines - 1, visibleEnd = true) else -1
        val ellipsized = (0 until lines).any(layout::isLineEllipsized)
        val left = (0 until lines).minOfOrNull(layout::getLineLeft) ?: 0f
        val right = (0 until lines).maxOfOrNull(layout::getLineRight) ?: 0f
        val top = if (lines > 0) layout.getLineTop(0) else 0f
        val bottom = if (lines > 0) layout.getLineBottom(lines - 1) else 0f
        val paragraphWidth = layout.multiParagraph.width
        val paragraphHeight = layout.multiParagraph.height
        val diagnostic = "DV_WEATHER_SYNTHETIC_LAYOUT widthPx=${layout.size.width} heightPx=${layout.size.height} " +
            "paragraphWidthPx=$paragraphWidth paragraphHeightPx=$paragraphHeight " +
            "overflowWidth=${layout.didOverflowWidth} overflowHeight=${layout.didOverflowHeight} " +
            "lines=$lines lastEnd=$lastEnd expectedEnd=${label.length} ellipsized=$ellipsized " +
            "leftPx=$left rightPx=$right topPx=$top bottomPx=$bottom"
        if (layout.hasVisualOverflow) println(diagnostic)
        val allTextPresent = lines > 0 && !layout.multiParagraph.didExceedMaxLines &&
            !ellipsized && lastEnd == label.length
        val onlyFractionalRounding = listOf(paragraphWidth, paragraphHeight, left, right, top, bottom).all { it.isFinite() } &&
            paragraphWidth <= layout.size.width + 1f && paragraphHeight <= layout.size.height + 1f &&
            left >= -1f && right <= layout.size.width + 1f && top >= -1f && bottom <= layout.size.height + 1f
        // TextLayoutResult may flag a fractional paragraph-vs-integer-pixel rounding,
        // but only permit at most 1px and require every glyph/line and actual node to fit.
        assertTrue(diagnostic, allTextPresent)
        assertTrue(diagnostic, onlyFractionalRounding)
        assertTrue(diagnostic, (!layout.didOverflowHeight && !layout.multiParagraph.didExceedMaxLines) || (allTextPresent && onlyFractionalRounding))
    }

    private fun assertUnclipped(node: SemanticsNodeInteraction, label: String) {
        val visible = node.getBoundsInRoot()
        val full = node.getUnclippedBoundsInRoot()
        assertEquals("$label clipped width", (full.right - full.left).value, (visible.right - visible.left).value, 1f)
        assertEquals("$label clipped height", (full.bottom - full.top).value, (visible.bottom - visible.top).value, 1f)
    }

    private fun capture(name: String) {
        check(name in CAPTURE_NAMES)
        val output = System.getProperty("dalveter.previewDir") ?: return
        val directory = File(output)
        check(directory.isDirectory)
        compose.waitForIdle()
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            check(view.width == 390 && view.height == 844) { "Expected exact 390x844 synthetic host" }
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                val colors = mutableSetOf<Int>()
                for (y in 20 until bitmap.height step 20) for (x in 20 until bitmap.width step 20) {
                    colors.add(bitmap.getPixel(x, y))
                }
                check(colors.size >= 6) { "Capture has insufficient pixel variation" }
                Files.newOutputStream(
                    File(directory, "$name.png").toPath(),
                    StandardOpenOption.CREATE_NEW,
                    StandardOpenOption.WRITE
                ).use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            } finally { bitmap.recycle() }
        }
    }

    private companion object {
        val CAPTURE_NAMES = setOf(
            "redesign-weather-synthetic-light", "redesign-weather-synthetic-dark",
            "redesign-weather-premium-pearl-light", "redesign-weather-premium-nature-dark"
        )
    }
}
