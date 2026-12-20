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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.weather.MetCacheMetadata
import ru.dikora.app.data.weather.MetForecastAdapter
import ru.dikora.app.data.weather.MetPilotCity
import ru.dikora.app.data.weather.WeatherForecast
import ru.dikora.app.data.weather.WeatherForecastPoint
import ru.dikora.app.data.weather.WeatherForecastResult
import ru.dikora.app.data.weather.belongsTo
import ru.dikora.app.data.weather.metCoordinates
import ru.dikora.app.ui.screens.PilotForecastReadings
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w360dp-h600dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherCityPilotReadingsUiTest {
    @get:Rule val compose = createComposeRule()
    private val now = 1_700_000_000_000L
    private val twoHours = 2L * 60 * 60 * 1000

    @Test fun expiredPilotReadingsPrecedeSourceAndStayReadableWhenDetailsOpenAt200Percent() {
        val point = WeatherForecastPoint(now - 30_000L, temperatureC = -7.5, windSpeedMps = 3.5)
        val upcoming = WeatherForecastPoint(now + 30_000L, temperatureC = 12.0)
        val attribution = MetForecastAdapter.CREDIT
        renderAtDoubleFontScale(metFixture(hourly = listOf(point, upcoming), expires = now))
        val stale = compose.onNode(hasText("Данные устарели") and
            SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        val temperature = compose.onNodeWithText("-7.5 °C")
        val wind = compose.onNodeWithText("Ветер: 3.5 м/с")
        val source = compose.onNodeWithText("Источник: MET Norway / CC BY 4.0 · Сроки и лицензия")
        stale.assertIsDisplayed()
        val lastKnown = compose.onNodeWithText("Последние сохранённые значения · не текущая погода")
        compose.onNodeWithText("Ближайший почасовой прогноз").assertDoesNotExist()
        compose.onNodeWithText("12 °C").assertDoesNotExist()
        check(lastKnown.fetchSemanticsNode().positionInRoot.y < temperature.fetchSemanticsNode().positionInRoot.y)
        assertTextFits(lastKnown)
        temperature.performScrollTo().assertIsDisplayed()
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

    @Test fun elapsedMetHorizonIsStaleEvenWithFutureExpiry() {
        renderAtDoubleFontScale(metFixture(hourly = listOf(
            WeatherForecastPoint(now - 30_000L, temperatureC = -2.0),
        )))
        compose.onNode(hasText("Данные устарели") and
            SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
            .assertIsDisplayed()
        assertTextFits(compose.onNodeWithText("Последние сохранённые значения · не текущая погода"))
        assertTextFits(compose.onNodeWithText("-2 °C"))
        compose.onNodeWithText("Ближайший почасовой прогноз").assertDoesNotExist()
        compose.onNodeWithText("Расчёт на указанное время").assertDoesNotExist()
    }

    @Test fun pastOutsideTwoHoursIsLabelledHistoricalEvenWithFreshCache() {
        renderAtDoubleFontScale(metFixture(
            hourly = listOf(
                WeatherForecastPoint(now - twoHours - 60_000L, temperatureC = 1.0),
                WeatherForecastPoint(now - twoHours - 1L, temperatureC = -6.5),
                WeatherForecastPoint(now + twoHours + 1L, temperatureC = 11.0),
            ),
        ))
        assertTextFits(compose.onNodeWithText("Последние сохранённые значения · не текущая погода"))
        assertTextFits(compose.onNodeWithText("-6.5 °C"))
        compose.onNodeWithText("1 °C").assertDoesNotExist()
        compose.onNodeWithText("11 °C").assertDoesNotExist()
        compose.onNodeWithText("Данные устарели").assertDoesNotExist()
    }

    @Test fun futureAtTwoHourBoundaryIsLabelledUpcoming() {
        renderAtDoubleFontScale(metFixture(hourly = listOf(
            WeatherForecastPoint(now + twoHours, temperatureC = 7.0),
        )))
        assertTextFits(compose.onNodeWithText("Ближайший почасовой прогноз"))
        assertTextFits(compose.onNodeWithText("7 °C"))
        compose.onNodeWithText("Последние сохранённые значения · не текущая погода").assertDoesNotExist()
    }

    @Test fun currentAtTwoHourBoundaryRetainsCalculationLabel() {
        // Generic provider control: MET models their timestamps in hourly, not current.
        renderAtDoubleFontScale(WeatherForecastResult.Available(
            WeatherForecast("generic-current", now - 60_000L, now + 60_000L, "Локальная фикстура", "Тест",
                current = WeatherForecastPoint(now - twoHours, temperatureC = 4.0)),
            fromCache = true,
        ))
        assertTextFits(compose.onNodeWithText("Расчёт на указанное время"))
        assertTextFits(compose.onNodeWithText("4 °C"))
        compose.onNodeWithText("Последние сохранённые значения · не текущая погода").assertDoesNotExist()
    }

    @Test fun onlyFarFutureValuesDoNotLookLikeCurrentWeather() {
        renderAtDoubleFontScale(metFixture(hourly = listOf(
            WeatherForecastPoint(now + twoHours + 1L, temperatureC = 9.0),
        )))
        assertNoPointAndSourceStillAvailable()
        compose.onNodeWithText("Данные устарели").assertDoesNotExist()
    }

    @Test fun invalidPastTimestampCannotBecomeLastKnownWeather() {
        renderAtDoubleFontScale(metFixture(hourly = listOf(
            WeatherForecastPoint(0L, temperatureC = -4.0),
        )))
        assertNoPointAndSourceStillAvailable()
    }

    private fun assertNoPointAndSourceStillAvailable() {
        assertTextFits(compose.onNodeWithText("Нет сохранённых значений, которые можно показать как текущие или предыдущие."))
        compose.onNodeWithText("Температура").assertDoesNotExist()
        compose.onNodeWithText("Последние сохранённые значения · не текущая погода").assertDoesNotExist()
        compose.onNodeWithText("Источник: MET Norway / CC BY 4.0 · Сроки и лицензия")
            .performScrollTo().assertIsDisplayed()
    }

    private fun metFixture(
        hourly: List<WeatherForecastPoint>,
        expires: Long = now + 60_000L,
    ): WeatherForecastResult.Available {
        // Fixed public center; no preferences, live provider, transport or GPS involved.
        val center = MetPilotCity.KAZAN.location()
        val (latitude, longitude) = checkNotNull(center.metCoordinates())
        val forecast = WeatherForecast(
            center.id, now - 60_000L, expires, MetForecastAdapter.SOURCE, MetForecastAdapter.CREDIT,
            hourly = hourly,
            metCache = MetCacheMetadata(latitude, longitude, "Tue, 14 Nov 2023 22:12:00 GMT"),
        )
        check(forecast.belongsTo(center))
        return WeatherForecastResult.Available(forecast, fromCache = true)
    }

    private fun renderAtDoubleFontScale(result: WeatherForecastResult.Available) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                DikoraTheme(darkTheme = false) {
                    Column(Modifier.verticalScroll(rememberScrollState())) { PilotForecastReadings(result, now) }
                }
            }
        }
    }

    private fun assertTextFits(node: SemanticsNodeInteraction) {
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
            check(!layout.hasVisualOverflow) {
                "Text overflow: $summary layout=$index size=${layout.size}" +
                    " constraints=${layout.layoutInput.constraints} lines=${layout.lineCount}" +
                    " maxLines=${layout.layoutInput.maxLines} softWrap=${layout.layoutInput.softWrap}" +
                    " overflowWidth=${layout.didOverflowWidth} overflowHeight=${layout.didOverflowHeight}" +
                    " ellipsized=${(0 until layout.lineCount).any(layout::isLineEllipsized)}"
            }
        }
    }
}
