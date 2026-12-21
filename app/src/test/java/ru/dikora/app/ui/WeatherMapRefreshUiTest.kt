package ru.dikora.app.ui

import android.content.Context
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.weather.*
import ru.dikora.app.ui.screens.WeatherScreen
import ru.dikora.app.ui.theme.DikoraTheme
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherMapRefreshUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun missingMapDisablesRefreshNow() = assertUnavailableRefresh("Сейчас")
    @Test fun missingMapDisablesDailyRefresh() = assertUnavailableRefresh("Прогноз")
    @Test fun missingMapDisablesHourlyRefresh() = assertUnavailableRefresh("Почасовая")

    @Test fun standaloneLocationCanStillRefresh() {
        val calls = showWeather(linked = false)
        awaitText("Сохранённого прогноза для этого места нет.", substring = true)
        assertEquals(emptyList<String>(), calls.toList())
        compose.onNodeWithText("Проверить обновление прогноза").assertIsEnabled().performScrollTo().performClick()
        awaitText("Тестовый источник временно недоступен")
        assertEquals(listOf("refresh-fixture"), calls.toList())
    }

    private fun assertUnavailableRefresh(section: String) {
        val calls = showWeather(linked = true)
        awaitText("Связанная точка недоступна", substring = true)
        if (section == "Сейчас") {
            compose.onNodeWithText("Добавить населённый пункт вручную").assertExists()
        } else {
            compose.onNode(hasText(section) and hasClickAction()).performScrollTo().performClick()
            val heading = if (section == "Прогноз") "Прогноз" else "Почасовая погода"
            compose.onNode(hasText(heading) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)).assertExists()
            awaitText("Связанная точка недоступна", substring = true)
        }
        compose.onNodeWithText("Получить прогноз").assertDoesNotExist()
        compose.onNodeWithText("Проверить обновление прогноза").assertIsNotEnabled()
        assertEquals(emptyList<String>(), calls.toList())
    }

    private fun awaitText(text: String, substring: Boolean = false) {
        compose.waitUntil(timeoutMillis = 10_000L) {
            compose.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun showWeather(linked: Boolean): List<String> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        clearWeatherRegionFixture(context)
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
        // These scenarios require a configured source; no transport or real coordinates leave the fixture.
        val calls = CopyOnWriteArrayList<String>()
        val source = object : WeatherForecastProvider {
            override suspend fun fetch(location: WeatherLocation): WeatherForecastResult {
                calls.add(location.id)
                return WeatherForecastResult.Unavailable("Тестовый источник временно недоступен")
            }
        }
        val repository = WeatherRepository(storage, WeatherPhotoStore(context), source) { 1_700_000_000_000L }
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                WeatherScreen(repository, emptyList(), null, emptyList(), emptyList(),
                    onOpenMapPlace = {}, onBack = {})
            }
        }
        return calls
    }
}
