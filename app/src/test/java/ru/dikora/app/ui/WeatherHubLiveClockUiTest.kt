package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.weather.*
import ru.dikora.app.ui.screens.WeatherHubScreen
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-w480dp-h1100dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherHubLiveClockUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val receipt = Instant.parse("2026-06-15T06:00:00Z").toEpochMilli()
    private val expiry = receipt + 3_600_000L
    private val clock = mutableLongStateOf(receipt + 60_000L)
    private val center = MetRegionCenters.find("RU-TA")!!
    private val point = WeatherForecastPoint(receipt + 600_000L, temperatureC = 12.0, windSpeedMps = 4.0)
    private val forecast = WeatherForecast(center.location().id, receipt, expiry, "synthetic", "synthetic",
        hourly = listOf(point))
    private fun open() {
        compose.setContent {
            MaterialTheme {
                WeatherHubScreen(
                    uiState = WeatherUiState.ValidCache(center, forecast, ForecastSample(point, true)),
                    selectedRegionId = "RU-TA",
                    consentGranted = false,
                    nowMs = clock.longValue,
                    onSelectRegion = {},
                    onToggleConsent = {},
                    onRefresh = { error("Clock tick must not initiate network or refresh") },
                    onBack = {},
                )
            }
        }
        compose.onNodeWithText("Актуальный кэш").assertExists()
        compose.onNodeWithTag("weather-now-caption").assertTextContains("Ближайший расчёт", substring = true)
    }

    @Test fun mountedCacheBecomesHistoricalAtExactExpiryWithoutRefresh() {
        open()
        compose.runOnIdle { clock.longValue = expiry }
        compose.onNodeWithText("Данные устарели (офлайн)").assertExists()
        compose.onNodeWithTag("weather-now-caption").assertTextContains("не текущая погода", substring = true)
        compose.onNodeWithText("Актуальный кэш").assertDoesNotExist()
    }

    @Test fun mountedCacheWithFutureReceiptHidesNumbersAcrossTabsAndRecovers() {
        open()
        compose.runOnIdle { clock.longValue = receipt - 1L }
        compose.onNodeWithText("Ошибка системных часов").assertExists()
        compose.onNodeWithTag("weather-now-caption").assertDoesNotExist()
        compose.onNodeWithTag("weather-hub-tab-hourly").performClick()
        compose.onNodeWithText("Нет почасовых точек от источника.").assertExists()
        compose.onNodeWithTag("weather-hub-tab-now").performClick()
        compose.onNodeWithTag("weather-now-caption").assertDoesNotExist()
        compose.runOnIdle { clock.longValue = receipt }
        compose.onNodeWithText("Актуальный кэш").assertExists()
        compose.onNodeWithTag("weather-now-caption").assertTextContains("Ближайший расчёт", substring = true)
    }
}
