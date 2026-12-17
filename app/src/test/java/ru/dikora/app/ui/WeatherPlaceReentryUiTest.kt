package ru.dikora.app.ui

import android.content.Context
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.semantics.SemanticsActions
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherPlaceReentryUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun choosesMostRecentlySelectedSavedTownOnIndependentScreenEntry() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val a = WeatherLocation(id = "town-a", name = "Точка А", lastUsedAt = 10L)
        val b = WeatherLocation(id = "town-b", name = "Точка Б", lastUsedAt = 5L)
        val now = 1_700_000_000_000L
        fun cache(location: WeatherLocation, value: Double) = WeatherForecast(
            location.id, now - 60_000L, now + 60_000L, "Синтетический источник", "Тестовый кэш",
            current = WeatherForecastPoint(now - 30_000L, temperatureC = value)
        )
        val caches = listOf(cache(a, 7.0), cache(b, 12.0))
        val storage = object : WeatherStorage {
            @Volatile var saved = WeatherSnapshot(locations = listOf(a, b), forecasts = caches)
            override fun load() = WeatherLoadResult.Success(saved.locations, saved.observations, saved.forecasts)
            override fun update(transform: (WeatherSnapshot) -> WeatherSnapshot): WeatherWriteResult {
                saved = transform(saved)
                return WeatherWriteResult.Updated(saved)
            }
        }
        val entry = mutableIntStateOf(0)
        compose.setContent { key(entry.intValue) {
            val repository = androidx.compose.runtime.remember {
                WeatherRepository(storage, WeatherPhotoStore(context), forecastClock = { now })
            }
            DikoraTheme(darkTheme = false) {
                WeatherScreen(repository, emptyList(), null, emptyList(), emptyList(),
                    onOpenMapPlace = {}, onBack = {})
            }
        } }
        awaitText("7 °C")
        compose.onNodeWithText("Места").performSemanticsAction(SemanticsActions.OnClick)
        compose.onAllNodesWithText("Выбрать")[1].performSemanticsAction(SemanticsActions.OnClick)
        awaitText("12 °C")
        assertEquals(caches, storage.saved.forecasts)
        compose.runOnIdle { entry.intValue++ }
        awaitText(WeatherDataStatus.CURRENT.label)
        compose.onNodeWithText("12 °C").assertExists()
        compose.onNodeWithText("7 °C").assertDoesNotExist()
        assertEquals(b.id, storage.saved.locations.first().id)
        assertEquals(b, storage.saved.locations.first().copy(lastUsedAt = b.lastUsedAt))
        assertEquals(caches, storage.saved.forecasts)
    }

    private fun awaitText(text: String) {
        compose.waitUntil(timeoutMillis = 10_000L) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
