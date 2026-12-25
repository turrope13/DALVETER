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
        awaitText("7 °C", ::awaitInitialTownA)
        compose.onNodeWithText("Места").performSemanticsAction(SemanticsActions.OnClick)
        compose.onAllNodesWithText("Выбрать")[1].performSemanticsAction(SemanticsActions.OnClick)
        awaitText("12 °C", ::awaitSelectedTownB)
        assertEquals(caches, storage.saved.forecasts)
        compose.runOnIdle { entry.intValue++ }
        awaitText(WeatherDataStatus.CURRENT.label, ::awaitColdReentryCurrent)
        compose.onNodeWithText("12 °C").assertExists()
        compose.onNodeWithText("7 °C").assertDoesNotExist()
        assertEquals(b.id, storage.saved.locations.first().id)
        assertEquals(b, storage.saved.locations.first().copy(lastUsedAt = b.lastUsedAt))
        assertEquals(caches, storage.saved.forecasts)
    }

    @Test fun mapChipSelectionSurvivesColdReentryAfterClockRollback() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val olderChoice = WeatherLocation(id = "other", name = "Прежний город", lastUsedAt = 4_102_444_800_000L)
        val place = ru.dikora.app.data.PlaceEntry("map-recency", "Тестовая точка MAP", "", 1L,
            latitude = 0.0, longitude = 20.0)
        val savedMap = WeatherLocation(id = "weather-map-recency", name = place.name, mapPlaceId = place.id,
            latitude = place.latitude, longitude = place.longitude, lastUsedAt = 1L)
        val storage = fixtureStorage(listOf(olderChoice, savedMap))
        val entry = mutableIntStateOf(0)
        val chip = "Тестовая точка MAP"
        compose.setContent { key(entry.intValue) {
            val repository = androidx.compose.runtime.remember {
                WeatherRepository(storage, WeatherPhotoStore(context))
            }
            DikoraTheme(darkTheme = false) {
                WeatherScreen(repository, listOf(place), null, emptyList(), emptyList(),
                    onOpenMapPlace = {}, onBack = {})
            }
        } }
        awaitText(chip)
        compose.onNode(hasText(chip) and isSelectable()).assertIsNotSelected()
        compose.onNode(hasText(chip) and isSelectable()).performSemanticsAction(SemanticsActions.OnClick)
        compose.onNode(hasText(chip) and isSelectable()).assertIsSelected()
        compose.runOnIdle { entry.intValue++ }
        compose.waitUntil(timeoutMillis = 10_000L) {
            compose.onAllNodes(hasText(chip) and isSelected()).fetchSemanticsNodes().size == 1
        }
        assertEquals(savedMap.id, storage.saved.locations.first().id)
        assertEquals(olderChoice, storage.saved.locations.single { it.id == olderChoice.id })
    }

    @Test fun namedAndGpsSavesRankAheadOfAnUnrelatedFutureTimestamp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val other = WeatherLocation(id = "other", name = "Прежний город", lastUsedAt = 4_102_444_800_000L)
        val storage = fixtureStorage(listOf(other))
        val repository = WeatherRepository(storage, WeatherPhotoStore(context))
        val named = repository.saveNamedPlace("Новый город") as WeatherWriteResult.Updated
        val city = named.snapshot.locations.first()
        assertEquals("Новый город", city.name)
        val gps = repository.saveGpsPlace(12.34567, -34.56789) as WeatherWriteResult.Updated
        val point = gps.snapshot.locations.first()
        assertEquals("Текущая точка", point.name)
        assertEquals(12.3457, point.latitude!!, 0.0)
        assertEquals(-34.5679, point.longitude!!, 0.0)
        assertEquals(city, gps.snapshot.locations[1])
        assertEquals(other, gps.snapshot.locations[2])
    }

    private class FixtureStorage(locations: List<WeatherLocation>) : WeatherStorage {
        @Volatile var saved = WeatherSnapshot(locations = locations)
        override fun load(): WeatherLoadResult = WeatherLoadResult.Success(saved.locations, saved.observations, saved.forecasts)
        override fun update(transform: (WeatherSnapshot) -> WeatherSnapshot): WeatherWriteResult {
            saved = transform(saved)
            return WeatherWriteResult.Updated(saved)
        }
    }

    private fun fixtureStorage(locations: List<WeatherLocation>) = FixtureStorage(locations)

    // Separate named timeout boundaries keep phase identity in the sanitized fixture stack frame.
    private fun awaitInitialTownA(condition: () -> Boolean) =
        compose.waitUntil(timeoutMillis = 10_000L, condition = condition)

    private fun awaitSelectedTownB(condition: () -> Boolean) =
        compose.waitUntil(timeoutMillis = 10_000L, condition = condition)

    private fun awaitColdReentryCurrent(condition: () -> Boolean) =
        compose.waitUntil(timeoutMillis = 10_000L, condition = condition)

    private fun awaitText(text: String, phase: ((() -> Boolean) -> Unit)? = null) {
        val condition = { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        if (phase == null) compose.waitUntil(timeoutMillis = 10_000L, condition = condition)
        else phase(condition)
    }
}
