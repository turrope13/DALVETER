package ru.dikora.app.ui.screens

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceCardShape
import ru.dikora.app.data.appearance.AppearanceDensity
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.data.weather.WeatherForecastPoint
import ru.dikora.app.data.weather.WeatherObservation
import ru.dikora.app.ui.theme.DikoraAppearanceTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw320dp-w320dp-h640dp-mdpi", application = Application::class, fontScale = 2f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherVisualPanelsUiTest {
    @get:Rule val compose = createComposeRule()

    private val appearance = AppearanceSettings(
        glassMode = AppearanceGlassMode.CLEAR,
        glassIntensity = 100,
        cardShape = AppearanceCardShape.ROUNDED,
        density = AppearanceDensity.COMPACT
    )

    @Test
    fun realForecastLabelsAndChartRangeRemainReadableAndMissingGapsAreNotFilled() =
        assertForecastPanel(dark = true, themeAppearance = appearance)

    @Test
    fun premiumPearlOpaqueForecastRemainsReadableAtDoubleFont() =
        assertForecastPanel(dark = false, themeAppearance = appearance.copy(
            basePalette = AppearanceBasePalette.PEARL, glassMode = AppearanceGlassMode.OFF
        ))

    @Test
    fun premiumNatureGlassForecastRemainsReadableAtDoubleFont() =
        assertForecastPanel(dark = true, themeAppearance = appearance.copy(
            basePalette = AppearanceBasePalette.NATURE, glassMode = AppearanceGlassMode.FROST
        ))

    private fun assertForecastPanel(dark: Boolean, themeAppearance: AppearanceSettings) {
        val t = 1_700_000_000_000L
        val points = listOf(
            WeatherForecastPoint(t, temperatureC = -7.5, windSpeedMps = 3.5, windDirectionDegrees = 90),
            WeatherForecastPoint(t + 3_600_000L, temperatureC = -4.0),
            WeatherForecastPoint(t + 7_200_000L),
            WeatherForecastPoint(t + 10_800_000L, temperatureC = 2.5),
            WeatherForecastPoint(t + 14_400_000L, temperatureC = 5.0),
        )
        compose.setContent {
            DikoraAppearanceTheme(darkTheme = dark, appearance = themeAppearance) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    WeatherForecastPointCard(points.first(), fullWidthTemperature = true)
                    WeatherForecastPointCard(points[2], fullWidthTemperature = true)
                    WeatherTemperatureChart(points)
                    // Two isolated temperatures separated by a missing sample must not draw a line.
                    WeatherTemperatureChart(listOf(points.first(), points[2], points.last()))
                }
            }
        }
        assertReadable("-7.5 °C")
        assertReadable("Ветер: 3.5 м/с · 90°")
        assertReadable("Источник не предоставил значений для этой точки времени.")
        compose.onNodeWithText("0 °C").assertDoesNotExist()
        val description = "График температуры: от ${"%.1f".format(-7.5)} до ${"%.1f".format(5.0)} градусов, 4 значений"
        compose.onAllNodes(hasContentDescription("График температуры:", substring = true)).assertCountEquals(1)
        compose.onNodeWithContentDescription(description).performScrollTo().assertIsDisplayed()
        assertReadable("мин ${"%.1f".format(-7.5)}°C")
        assertReadable("макс ${"%.1f".format(5.0)}°C")
        assertReadable("График по данным источника; пропуски не восполняются.")
    }

    @Test
    fun diaryActionsKeepTheirOwnFullTargetsAndOriginalCallbacksAtDoubleFont() {
        val actions = mutableListOf<String>()
        val row = WeatherObservation(
            id = "synthetic-visual-observation",
            observedAt = 1_700_000_000_000L,
            locationName = "Синтетическое место",
            outingId = "synthetic-visual-outing",
            windSpeedMps = 3.0
        )
        compose.setContent {
            DikoraAppearanceTheme(darkTheme = false, appearance = appearance) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                    WeatherObservationCard(
                        row,
                        onEdit = { actions += "edit" },
                        onDelete = { actions += "delete" },
                        onFavorite = { actions += "favorite" },
                        onOpenOuting = { actions += "outing" }
                    )
                }
            }
        }
        assertReadable("Ручное наблюдение · не официальное измерение и не прогноз")
        compose.onAllNodes(hasClickAction()).assertCountEquals(4)
        compose.onNodeWithContentDescription("В избранное").performScrollTo()
            .assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performClick()
        for (label in listOf("Изменить", "Удалить", "Связанный выезд")) {
            compose.onNode(hasText(label) and hasClickAction()).performScrollTo()
                .assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performClick()
        }
        compose.runOnIdle { assertEquals(listOf("favorite", "edit", "delete", "outing"), actions) }
    }

    private fun assertReadable(text: String) {
        val node = compose.onNodeWithText(text, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action -> assertTrue(action(layouts)) }
        val layout = layouts.single()
        assertEquals(2f, layout.layoutInput.density.fontScale, 0f)
        val lines = layout.lineCount
        val end = if (lines > 0) layout.getLineEnd(lines - 1, visibleEnd = true) else -1
        val ellipsized = (0 until lines).any(layout::isLineEllipsized)
        val left = (0 until lines).minOfOrNull(layout::getLineLeft) ?: 0f
        val right = (0 until lines).maxOfOrNull(layout::getLineRight) ?: 0f
        val bottom = if (lines > 0) layout.getLineBottom(lines - 1) else 0f
        val diagnostic = "DV_WEATHER_LAYOUT widthPx=${layout.size.width} heightPx=${layout.size.height} " +
            "paragraphWidthPx=${layout.multiParagraph.width} paragraphHeightPx=${layout.multiParagraph.height} " +
            "overflowWidth=${layout.didOverflowWidth} overflowHeight=${layout.didOverflowHeight} " +
            "lines=$lines lastEnd=$end expectedEnd=${text.length} ellipsized=$ellipsized " +
            "leftPx=$left rightPx=$right bottomPx=$bottom"
        assertTrue(diagnostic, !layout.didOverflowHeight && !layout.multiParagraph.didExceedMaxLines)
        assertTrue(diagnostic, lines > 0 && !layout.multiParagraph.didExceedMaxLines && !ellipsized)
        assertEquals(diagnostic, text.length, end)
    }
}
