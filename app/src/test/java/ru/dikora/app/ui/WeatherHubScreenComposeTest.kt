package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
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
@Config(sdk = [34], qualifiers = "ru-rRU-sw320dp-w320dp-h640dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherHubScreenComposeTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun staleStateNeverClaimsCurrentWeatherAndSwitchesTabsAt200PercentFont() {
        val now = Instant.parse("2026-12-29T12:00:00Z").toEpochMilli()
        val center = MetRegionCenters.find("RU-TA")!!
        val staleForecast = WeatherForecast(
            locationId = center.location().id,
            fetchedAt = now - 7_200_000L,
            validUntil = now - 3_600_000L,
            sourceName = MET_SOURCE_NAME,
            attribution = MetForecastAdapter.CREDIT,
            hourly = listOf(WeatherForecastPoint(now - 3_600_000L, temperatureC = -5.0, windSpeedMps = 3.0)),
        )
        var pickedRegion: String? = null
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2.0f)) {
                MaterialTheme {
                    WeatherHubScreen(
                        uiState = WeatherUiState.StaleOffline(center, staleForecast, "Нет сети."),
                        selectedRegionId = "RU-TA",
                        consentGranted = true,
                        nowMs = now,
                        onSelectRegion = { pickedRegion = it },
                        onToggleConsent = {},
                        onRefresh = {},
                        onBack = {},
                    )
                }
            }
        }
        for (tab in listOf("now", "hourly", "weekly", "places", "diary")) {
            compose.onNodeWithTag("weather-hub-tab-$tab").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        }
        compose.onNodeWithTag("weather-now-caption").assertTextContains("не текущая погода", substring = true)
        compose.onNodeWithTag("weather-hub-tab-hourly").performClick()
        compose.onNodeWithTag("weather-hourly-accessible-table").assertIsDisplayed()
        compose.onNodeWithTag("weather-hub-tab-places").assertIsDisplayed().performClick().assertIsSelected()
        compose.onNodeWithTag("weather-region-search").performScrollTo().assertIsDisplayed().performTextInput("Владивосток")
        compose.onNodeWithTag("weather-region-RU-PRI").performScrollTo().assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals("RU-PRI", pickedRegion) }
    }

    @Test fun cachedForecastKeepsCreditsPeriodsAndHourlyTargetsWithoutInventingValues() {
        val now = Instant.parse("2026-12-29T12:00:00Z").toEpochMilli()
        val center = MetRegionCenters.find("RU-TA")!!
        val point = WeatherForecastPoint(
            now - 3_600_000L,
            temperatureC = -5.0,
            windSpeedMps = 3.0,
            windDirectionDegrees = 90,
            windGustMps = 4.0,
            humidityPercent = 0,
            pressureHpa = 1013.0,
            precipitationMm = 0.0002,
            precipitationNext6hMm = 0.0,
            sunriseAt = now - 7_200_000L,
        )
        val forecast = WeatherForecast(
            locationId = center.location().id,
            fetchedAt = now - 7_200_000L,
            validUntil = now - 3_600_000L,
            sourceName = MET_SOURCE_NAME,
            attribution = MetForecastAdapter.CREDIT,
            hourly = listOf(point),
        )
        val state = mutableStateOf<WeatherUiState>(WeatherUiState.StaleOffline(center, forecast, "Нет сети."))
        compose.setContent {
            MaterialTheme {
                WeatherHubScreen(
                    uiState = state.value, selectedRegionId = center.regionId, consentGranted = true,
                    nowMs = now, onSelectRegion = {}, onToggleConsent = {}, onRefresh = {}, onBack = {},
                )
            }
        }
        fun assertCredit() {
            compose.onNodeWithTag("weather-forecast-credit")
                .performScrollTo().assertIsDisplayed()
                .assertTextContains(MET_SOURCE_NAME, substring = true)
                .assertTextContains(MetForecastAdapter.CREDIT, substring = true)
            compose.onNodeWithTag("weather-forecast-warning").assertExists()
        }
        compose.onNodeWithTag("weather-now-caption").assertTextContains("не текущая погода", substring = true)
        assertCredit()
        compose.onNodeWithText("Давление на уровне моря: 1013 гПа").performScrollTo().assertIsDisplayed()
        val sunrise = WeatherRegionTimezones.formatFull(point.sunriseAt!!, WeatherRegionTimezones.resolve(center.regionId))
        compose.onNodeWithText("Восход: $sunrise").assertExists()
        compose.onNodeWithText("Планирование выезда (справочно)").assertExists()

        compose.onNodeWithTag("weather-hub-tab-hourly").performClick()
        compose.onNodeWithTag("weather-hourly-accessible-table").assertExists()
        assertCredit()
        val row = compose.onNodeWithTag("weather-hourly-row-0")
        row.performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
            .assertHasClickAction()
            .assertTextContains("осадки за 1 ч: < 0,001 мм", substring = true)
            .assertTextContains("осадки за следующие 6 ч: 0 мм", substring = true)
            .assertTextContains("давление на уровне моря 1013 гПа", substring = true)
            .assertTextContains("влажность 0%", substring = true)
            .assertTextContains("ветер откуда 90°", substring = true)
            .assertTextContains("порывы 4 м/с", substring = true)
            .performClick()

        compose.onNodeWithTag("weather-hub-tab-weekly").performClick()
        assertCredit()
        compose.runOnIdle { state.value = WeatherUiState.OfflineWithoutData(center) }
        compose.onNodeWithTag("weather-forecast-credit").assertDoesNotExist()
        compose.onNodeWithTag("weather-forecast-warning").assertDoesNotExist()
    }

    @Test fun offlineBannerOffersOnlyRealLocalActionsAndConfiguredControlStillWorks() {
        val center = MetRegionCenters.find("RU-TA")!!
        val state = mutableStateOf<WeatherUiState>(WeatherUiState.Loading(center))
        val configured = mutableStateOf(false)
        var refreshes = 0
        var cancels = 0
        var consents = 0
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2.0f)) {
                MaterialTheme {
                    WeatherHubScreen(uiState = state.value, selectedRegionId = "RU-TA", consentGranted = false,
                        nowMs = Instant.parse("2026-12-29T12:00:00Z").toEpochMilli(),
                        onSelectRegion = {}, onToggleConsent = { if (it) consents++ },
                        onRefresh = { refreshes++ }, onCancelRefresh = { cancels++ },
                        onBack = {}, gatewayConfigured = configured.value)
                }
            }
        }
        compose.onNodeWithText("Отменить").assertDoesNotExist()
        compose.onNodeWithTag("weather-banner-cancel").assertDoesNotExist()
        compose.onNodeWithTag("weather-hub-refresh").assertIsNotEnabled()
        compose.runOnIdle { state.value = WeatherUiState.OfflineWithoutData(center) }
        compose.onNodeWithText("Пока нет данных").assertExists()
        compose.onNodeWithTag("weather-state-info").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithText("Нет сохранённого прогноза").assertExists()
        compose.onNodeWithText("Нет сети и нет кэша").assertDoesNotExist()
        compose.onNodeWithTag("weather-banner-retry").performScrollTo().assertHeightIsAtLeast(48.dp).assertTextEquals("Перечитать данные").performClick()
        compose.runOnIdle { assertEquals(1, refreshes); state.value = WeatherUiState.NoConsent(center) }
        compose.onNodeWithTag("weather-banner-consent").assertDoesNotExist()
        compose.onNodeWithText("Пока нет данных").assertExists()
        compose.onNodeWithTag("weather-state-info").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithText("Онлайн-источник не подключён").assertExists()
        compose.runOnIdle { assertEquals(0, consents); assertEquals(0, cancels); configured.value = true }
        compose.onNodeWithTag("weather-banner-consent").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, consents); state.value = WeatherUiState.Loading(center) }
        compose.onNodeWithTag("weather-banner-cancel").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, cancels); assertEquals(1, refreshes) }
    }
}
