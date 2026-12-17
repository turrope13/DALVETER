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
class WeatherStaleStatusUiTest {
    @get:Rule val compose = createComposeRule()
    private val now = 1_700_000_000_000L

    @Test fun cachedForecastAtExpiryIsNotDescribedAsStillValid() {
        render(validUntil = now)
        assertStatus(WeatherDataStatus.STALE, "срок действия истёк")
        compose.onNodeWithText("действует до", substring = true).assertDoesNotExist()
    }

    @Test fun staleWithFutureSourceExpiryDoesNotClaimFreshCoverage() {
        render(validUntil = now + 60_000L, elapsedMetCoverage = true)
        assertStatus(WeatherDataStatus.STALE, "указанный источником срок")
        compose.onNodeWithText("действует до", substring = true).assertDoesNotExist()
    }

    @Test fun freshCacheStillShowsValidity() {
        render(validUntil = now + 60_000L)
        assertStatus(WeatherDataStatus.CURRENT, "действует до")
    }

    private fun assertStatus(status: WeatherDataStatus, detail: String) {
        compose.waitUntil(timeoutMillis = 10_000L) {
            compose.onAllNodesWithText(status.label).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(detail, substring = true).assertExists()
    }

    private fun render(validUntil: Long, elapsedMetCoverage: Boolean = false) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val location = WeatherLocation(id = "stale-fixture", name = "Место для проверки",
            latitude = 55.0, longitude = 37.0)
        val reading = WeatherForecastPoint(now - 30_000L, temperatureC = 7.0)
        val forecast = WeatherForecast(
            location.id, now - 60_000L, validUntil,
            if (elapsedMetCoverage) MET_SOURCE_NAME else "Синтетический источник", "Тестовая копия",
            current = reading,
            hourly = if (elapsedMetCoverage) listOf(reading) else emptyList(),
            metCache = if (elapsedMetCoverage) MetCacheMetadata("55", "37", null) else null
        )
        val storage = object : WeatherStorage {
            override fun load() = WeatherLoadResult.Success(listOf(location), emptyList(), listOf(forecast))
            override fun update(transform: (WeatherSnapshot) -> WeatherSnapshot): WeatherWriteResult =
                error("Status regression must not write weather data")
        }
        // Default NotConfiguredWeatherProvider has no transport; MET metadata is fixture data only.
        val repository = WeatherRepository(storage, WeatherPhotoStore(context), forecastClock = { now })
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                WeatherScreen(repository, emptyList(), null, emptyList(), emptyList(),
                    onOpenMapPlace = {}, onBack = {})
            }
        }
    }
}
