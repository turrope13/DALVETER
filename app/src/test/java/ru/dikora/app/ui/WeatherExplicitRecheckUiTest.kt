package ru.dikora.app.ui

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CompletableDeferred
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
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w480dp-h1100dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherExplicitRecheckUiTest {
    @get:Rule val compose = createComposeRule()

    private val a = WeatherLocation(id = "first", name = "Полевой лагерь A", lastUsedAt = 2500L)
    private val b = WeatherLocation(id = "second", name = "Полевой лагерь B", lastUsedAt = 2400L)
    private val cacheMarker = "fixture-cache-first"
    private val oldTemperature = "7 °C"
    private val retry = "Проверить обновление прогноза"
    private val retrying = "Проверяем обновление…"

    @Test fun explicitRecheckDoesNotDisappearIntoFreshCacheOrFollowAnotherPlace() {
        val calls = mutableListOf<String>()
        val completion = CompletableDeferred<WeatherForecastResult>()
        showWeather { location ->
            synchronized(calls) { calls.add(location.id) }
            completion.await()
        }
        try {
            waitFor(hasText(cacheMarker, substring = true))
            val receiptBefore = cachedReceipt()
            compose.onNodeWithText(WeatherDataStatus.CURRENT.label).assertExists()
            assertEquals(emptyList<String>(), synchronized(calls) { calls.toList() })

            compose.onNodeWithText(retry).performClick()
            waitFor(hasText(retrying))
            compose.waitUntil(10_000L) { synchronized(calls) { calls.size == 1 } }
            assertEquals(listOf(a.id), synchronized(calls) { calls.toList() })
            compose.onNodeWithText(retrying).assertIsNotEnabled()
            compose.onNodeWithText(oldTemperature).assertExists()
            assertEquals(receiptBefore, cachedReceipt())

            completion.complete(WeatherForecastResult.Unavailable("fixture offline"))
            waitFor(hasText(WeatherForecastFallback.UNAVAILABLE.label, substring = true))
            compose.onNodeWithText(WeatherDataStatus.CURRENT.label).assertExists()
            compose.onNodeWithText(oldTemperature).assertExists()
            assertEquals(receiptBefore, cachedReceipt())

            compose.onNodeWithText(a.name).performClick()
            compose.onNodeWithText(b.name).performClick()
            waitFor(hasText("12 °C"))
            compose.onNodeWithText(oldTemperature).assertDoesNotExist()
            assertEquals(listOf(a.id), synchronized(calls) { calls.toList() })
        } finally {
            completion.cancel()
        }
    }

    @Test fun unconfiguredFirstLaunchExplainsNextStepAndKeepsDiaryWithoutRefresh() {
        showUnconfigured(WeatherSnapshot())
        waitFor(hasText(unconfiguredNowHint(), substring = true))
        compose.onNodeWithText(retry).assertDoesNotExist()
        compose.onNodeWithText("Получить прогноз").assertDoesNotExist()
        compose.onNodeWithText("Дневник").assertExists()
        // The regional opt-in is exclusive to Now. The ordinary source is still unconfigured.
        compose.onNode(hasText("Прогноз") and hasClickAction()).performScrollTo().performClick()
        compose.onNode(hasText("Прогноз") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)).assertExists()
        waitFor(hasText("Онлайн-прогноз не подключён.", substring = true))
        compose.onNodeWithText(WeatherDataStatus.NOT_CONFIGURED.label).assertExists()
        compose.onNodeWithText(retry).assertDoesNotExist()
        compose.onNodeWithText("Получить прогноз").assertDoesNotExist()
    }

    @Test fun unconfiguredProviderKeepsCacheButDoesNotOfferRefresh() {
        val point = WeatherForecastPoint(1100L, temperatureC = 7.0)
        val forecast = WeatherForecast(a.id, 1000L, 3500L, cacheMarker, "fixture attribution", current = point, daily = listOf(point))
        showUnconfigured(WeatherSnapshot(locations = listOf(a), forecasts = listOf(forecast)))
        waitFor(hasText(cacheMarker, substring = true))
        waitFor(hasText(unconfiguredNowHint(), substring = true))
        compose.onNodeWithText(oldTemperature).assertExists()
        compose.onNodeWithText(retry).assertDoesNotExist()
        compose.onNodeWithText("Получить прогноз").assertDoesNotExist()
    }

    private fun showUnconfigured(snapshot: WeatherSnapshot) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        clearWeatherRegionFixture(context)
        val storage = object : WeatherStorage {
            override fun load(): WeatherLoadResult =
                WeatherLoadResult.Success(snapshot.locations, snapshot.observations, snapshot.forecasts)
            override fun update(transform: (WeatherSnapshot) -> WeatherSnapshot): WeatherWriteResult =
                error("Forecast read must not write")
        }
        val repository = WeatherRepository(storage, WeatherPhotoStore(context), forecastClock = { 2500L })
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                WeatherScreen(repository = repository, mapPlaces = emptyList(), mapLoadError = null,
                    outings = emptyList(), plans = emptyList(), onOpenMapPlace = {}, onBack = {})
            }
        }
    }

    private fun cachedReceipt(): String =
        compose.onNodeWithText(cacheMarker, substring = true).fetchSemanticsNode()
            .config[SemanticsProperties.Text].single().text
            .substringAfter(" · получено ").substringBefore(" · действует до ")

    private fun waitFor(matcher: SemanticsMatcher) {
        compose.waitUntil(timeoutMillis = 10_000L) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun showWeather(request: suspend (WeatherLocation) -> WeatherForecastResult) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val forecast = WeatherForecast(
            a.id, 1000L, 3500L, cacheMarker, "fixture attribution",
            current = WeatherForecastPoint(1100L, temperatureC = 7.0),
            daily = listOf(WeatherForecastPoint(1100L, temperatureC = 7.0))
        )
        val state = AtomicReference(WeatherSnapshot(locations = listOf(a, b), forecasts = listOf(forecast, forecast.copy(locationId = b.id, sourceName = "fixture-b",
            current = WeatherForecastPoint(1100L, temperatureC = 12.0)))))
        val storage = object : WeatherStorage {
            override fun load(): WeatherLoadResult = state.get().let {
                WeatherLoadResult.Success(it.locations, it.observations, it.forecasts)
            }

            override fun update(transform: (WeatherSnapshot) -> WeatherSnapshot): WeatherWriteResult =
                WeatherWriteResult.Updated(state.updateAndGet { transform(it) })
        }
        val provider = object : WeatherForecastProvider {
            override suspend fun fetch(location: WeatherLocation): WeatherForecastResult = request(location)
        }
        val repository = WeatherRepository(storage, WeatherPhotoStore(context), provider) { 2500L }
        val initial = mutableStateOf<String?>(a.id)
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                WeatherScreen(
                    repository = repository,
                    mapPlaces = emptyList(),
                    mapLoadError = null,
                    outings = emptyList(),
                    plans = emptyList(),
                    initialForecastLocationId = initial.value,
                    onInitialForecastConsumed = { initial.value = null },
                    onOpenMapPlace = {},
                    onBack = {}
                )
            }
        }
    }
}
