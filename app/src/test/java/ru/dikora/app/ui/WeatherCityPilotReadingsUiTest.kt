package ru.dikora.app.ui

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import java.time.Instant
import java.time.ZoneId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.weather.MET_SOURCE_NAME
import ru.dikora.app.data.weather.MetCacheMetadata
import ru.dikora.app.data.weather.MetRegionCenters
import ru.dikora.app.data.weather.WeatherForecast
import ru.dikora.app.data.weather.WeatherForecastPoint
import ru.dikora.app.data.weather.WeatherForecastResult
import ru.dikora.app.data.weather.metCoordinates
import ru.dikora.app.ui.screens.PilotForecastReadings
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w360dp-h600dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherCityPilotReadingsUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun expiredPilotReadingsPrecedeSourceAndStayReadableWhenDetailsOpenAt200Percent() {
        val now = 1_700_000_000_000L
        val point = WeatherForecastPoint(now - 30_000L, temperatureC = -7.5, windSpeedMps = 3.5)
        val attribution = "MET Norway — CC BY 4.0; локальный тестовый снимок"
        val result = WeatherForecastResult.Available(
            WeatherForecast("synthetic-city", now - 60_000L, now, "MET Norway", attribution,
                hourly = listOf(point)),
            fromCache = true,
        )
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                DikoraTheme(darkTheme = false) {
                    Column(Modifier.verticalScroll(rememberScrollState())) { PilotForecastReadings(result, now) }
                }
            }
        }
        val stale = compose.onNode(hasText("Данные устарели") and
            SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        val temperature = compose.onNodeWithText("-7.5 °C")
        val wind = compose.onNodeWithText("Ветер: 3.5 м/с")
        val source = compose.onNodeWithText("Источник: MET Norway / CC BY 4.0 · Сроки и лицензия")
        stale.assertIsDisplayed()
        temperature.assertIsDisplayed()
        check(temperature.fetchSemanticsNode().positionInRoot.y < source.fetchSemanticsNode().positionInRoot.y)
        check(wind.fetchSemanticsNode().positionInRoot.y < source.fetchSemanticsNode().positionInRoot.y)
        assertTextFits(temperature)
        assertTextFits(wind)
        compose.onNodeWithText(attribution, substring = true).assertDoesNotExist()
        source.performScrollTo().assertIsDisplayed().assertHasClickAction().performClick()
        val details = compose.onNode(hasText(attribution, substring = true) and
            hasText("срок действия истёк", substring = true))
        assertTextFits(details)
        stale.performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Источник: MET Norway / CC BY 4.0 · Скрыть детали")
            .performScrollTo().performClick()
        details.assertDoesNotExist()
        stale.performScrollTo().assertIsDisplayed()
    }

    @Test fun canonicalPilotShowsCompactCityTimesAcrossMidnightAt200Percent() {
        showCachedPilot("RU-PRI", "13:55", "14:00", "14:05")
        assertPilotTimes(
            basis = "время места",
            sample = "21.12.2026 · 00:00",
            receipt = "20.12.2026 · 23:55",
            expiry = "21.12.2026 · 00:05",
        )
        compose.onNodeWithText("время устройства").assertDoesNotExist()
        compose.onNodeWithText("20.12.2026 · 17:00").assertDoesNotExist()
    }

    @Test fun unlistedPilotLabelsCompactDeviceTimeWithoutBorrowingNeighborOffset() {
        // Kamchatka is a genuine pilot center, but is deliberately not in the two-city timezone list.
        showCachedPilot("RU-KAM", "20:55", "21:00", "21:05")
        assertPilotTimes(
            basis = "время устройства",
            sample = "21.12.2026 · 00:00",
            receipt = "20.12.2026 · 23:55",
            expiry = "21.12.2026 · 00:05",
        )
        compose.onNodeWithText("время места").assertDoesNotExist()
        compose.onNodeWithText("21.12.2026 · 09:00").assertDoesNotExist()
    }

    private fun showCachedPilot(regionId: String, received: String, sample: String, validUntil: String) {
        fun epoch(time: String) = Instant.parse("2026-12-20T$time:00Z").toEpochMilli()
        val center = checkNotNull(MetRegionCenters.find(regionId))
        val location = center.location()
        val (latitude, longitude) = checkNotNull(location.metCoordinates())
        val point = WeatherForecastPoint(epoch(sample), temperatureC = 12.0)
        val result = WeatherForecastResult.Available(
            WeatherForecast(location.id, epoch(received), epoch(validUntil), MET_SOURCE_NAME, "synthetic cache",
                hourly = listOf(point), metCache = MetCacheMetadata(latitude, longitude, null)),
            fromCache = true,
        )
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                DikoraTheme(darkTheme = false) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        PilotForecastReadings(result, point.time, center, deviceZone = ZoneId.of("Europe/Moscow"))
                    }
                }
            }
        }
    }

    private fun assertPilotTimes(basis: String, sample: String, receipt: String, expiry: String) {
        assertTextFits(compose.onNodeWithText(basis))
        assertTextFits(compose.onNodeWithText(sample), singleLine = true)
        val details = compose.onNode(hasText("получено $receipt", substring = true) and
            hasText("действует до $expiry", substring = true) and
            hasText("Локальный кэш", substring = true))
        details.assertDoesNotExist()
        compose.onNodeWithText("Источник: MET Norway / CC BY 4.0 · Сроки и лицензия")
            .performScrollTo().assertIsDisplayed().performClick()
        assertTextFits(details)
        // The timezone is stated once, not repeated in each long receipt and expiry line.
        compose.onAllNodesWithText(basis, substring = true).assertCountEquals(1)
    }

    private fun assertTextFits(node: SemanticsNodeInteraction, singleLine: Boolean = false) {
        node.performScrollTo().assertIsDisplayed()
        val semantics = node.fetchSemanticsNode()
        val label = semantics.config.getOrNull(SemanticsProperties.Text)?.joinToString { it.text }
            ?: "(unknown text)"
        val action = semantics.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action
        check(action != null) {
            "Missing GetTextLayoutResult action: text=$label bounds=${semantics.boundsInRoot}"
        }
        val layouts = mutableListOf<TextLayoutResult>()
        var actionReturned: Boolean? = null
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) {
            actionReturned = it(layouts)
        }
        val summary = "text=$label actionReturned=$actionReturned bounds=${semantics.boundsInRoot}"
        check(layouts.isNotEmpty()) { "No text layout result: $summary" }
        layouts.forEachIndexed { index, layout ->
            check(!singleLine || layout.lineCount == 1) { "Compact sample time wrapped: $summary" }
            // hasVisualOverflow/didOverflowWidth is a known Compose false positive for text that
            // fits on one line (muviss-kmp#1240: intrinsic within maxWidth, lineCount=1, flag=true;
            // reproduced here at fontScale=2 with size=156x36 inside maxWidth=360, ellipsized=false).
            // Assert real truncation instead: intrinsic width beyond the bound, a cut last line,
            // or height overflow — these keep the original teeth for genuine clipping.
            val intrinsicTooWide =
                layout.multiParagraph.width > layout.layoutInput.constraints.maxWidth
            val lastLineCut = layout.lineCount > 0 &&
                layout.getLineEnd(layout.lineCount - 1, visibleEnd = true) < layout.layoutInput.text.length
            check(!intrinsicTooWide && !lastLineCut && !layout.didOverflowHeight) {
                "Text overflow: $summary layout=$index size=${layout.size}" +
                    " constraints=${layout.layoutInput.constraints} lines=${layout.lineCount}" +
                    " maxLines=${layout.layoutInput.maxLines} softWrap=${layout.layoutInput.softWrap}" +
                    " overflowWidth=${layout.didOverflowWidth} overflowHeight=${layout.didOverflowHeight}" +
                    " ellipsized=${(0 until layout.lineCount).any(layout::isLineEllipsized)}" +
                    " intrinsicWidth=${layout.multiParagraph.width} lastLineCut=$lastLineCut"
            }
        }
    }
}
