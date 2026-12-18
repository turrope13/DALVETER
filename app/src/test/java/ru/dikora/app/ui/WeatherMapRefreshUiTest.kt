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
class WeatherMapRefreshUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun missingMapDisablesRefreshNow() = assertUnavailableRefresh("Сейчас")
    @Test fun missingMapDisablesDailyRefresh() = assertUnavailableRefresh("Прогноз")
    @Test fun missingMapDisablesHourlyRefresh() = assertUnavailableRefresh("Почасовая")

    @Test fun standaloneLocationCanStillRefresh() {
        showWeather(linked = false)
        awaitText(WeatherDataStatus.NOT_CONFIGURED.label)
        compose.onNodeWithText("Проверить обновление прогноза").assertIsEnabled()
    }

    private fun assertUnavailableRefresh(section: String) {
        showWeather(linked = true)
        awaitText("Связанная точка недоступна", substring = true)
        if (section != "Сейчас") {
            compose.onNodeWithText(section).performScrollTo().performClick()
            awaitText("Связанная точка недоступна", substring = true)
        }
        compose.onNodeWithText("Проверить обновление прогноза").assertIsNotEnabled()
    }

    private fun awaitText(text: String, substring: Boolean = false) {
        compose.waitUntil(timeoutMillis = 10_000L) {
            compose.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun showWeather(linked: Boolean) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val location = WeatherLocation(
            id = "refresh-fixture", name = "Проверочное место",
            mapPlaceId = if (linked) "removed-map-fixture" else null,
            latitude = if (linked) 55.0 else null, longitude = if (linked) 37.0 else null
        )
        val storage = object : WeatherStorage {
            override fun load() = WeatherLoadResult.Success(listOf(location), emptyList())
            override fun update(transform: (WeatherSnapshot) -> WeatherSnapshot): WeatherWriteResult =
                error("Weather should not write data in this test")
        }
        val repository = WeatherRepository(storage, WeatherPhotoStore(context), forecastClock = { 1_700_000_000_000L })
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                WeatherScreen(repository, emptyList(), null, emptyList(), emptyList(),
                    onOpenMapPlace = {}, onBack = {})
            }
        }
    }
}
