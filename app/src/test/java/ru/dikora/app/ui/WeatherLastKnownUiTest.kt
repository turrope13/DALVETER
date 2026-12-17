package ru.dikora.app.ui

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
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
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherLastKnownUiTest {
    @get:Rule val compose = createComposeRule()
    private val now = 1_700_000_000_000L

    @Test fun expiredCurrentOnlyCacheKeepsLastKnownValueVisible() {
        render(now - 10_800_000L, now - 60_000L)
        awaitText(WeatherDataStatus.STALE.label)
        compose.onNodeWithText("Последние сохранённые значения · не текущая погода").assertExists()
        compose.onNodeWithText("7 °C").assertExists()
    }

    @Test fun expiredFuturePointIsNotPresentedAsLastKnownWeather() {
        render(now + 60_000L, now - 30_000L)
        awaitText(WeatherDataStatus.STALE.label)
        compose.onNodeWithText("Последние сохранённые значения · не текущая погода").assertDoesNotExist()
        compose.onNodeWithText("7 °C").assertDoesNotExist()
    }

    @Test fun freshNearbyValuesAreStillShownNormally() {
        render(now - 30_000L, now + 60_000L)
        awaitText(WeatherDataStatus.CURRENT.label)
        compose.onNodeWithText("Расчёт на указанное время").assertExists()
        compose.onNodeWithText("7 °C").assertExists()
    }

    private fun awaitText(label: String) {
        compose.waitUntil(timeoutMillis = 10_000L) {
            compose.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun render(time: Long, validUntil: Long) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val location = WeatherLocation(id = "stale-fixture", name = "Место для проверки",
            latitude = 55.0, longitude = 37.0)
        val reading = WeatherForecastPoint(time, temperatureC = 7.0)
        val forecast = WeatherForecast(
            location.id, now - 60_000L, validUntil, "Синтетический источник", "Тестовая копия",
            current = reading
        )
        val storage = object : WeatherStorage {
            override fun load() = WeatherLoadResult.Success(listOf(location), emptyList(), listOf(forecast))
            override fun update(transform: (WeatherSnapshot) -> WeatherSnapshot): WeatherWriteResult =
                error("Status regression must not write weather data")
        }
        // Default NotConfiguredWeatherProvider has no transport nor calls.
        val repository = WeatherRepository(storage, WeatherPhotoStore(context), forecastClock = { now })
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                WeatherScreen(repository, emptyList(), null, emptyList(), emptyList(),
                    onOpenMapPlace = {}, onBack = {})
            }
        }
    }
}
