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
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w480dp-h1100dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherForecastFallbackUiTest {
    @get:Rule val compose = createComposeRule()

    private val a = WeatherLocation(id = "first", name = "Полевой лагерь A", lastUsedAt = 2500L)
    private val b = WeatherLocation(id = "second", name = "Полевой лагерь B", lastUsedAt = 2400L)
    private val cacheMarker = "fixture-cache-first"
    private val stale = WeatherDataStatus.STALE.label
    private val oldTemperature = "7 °C"
    private val retry = "Проверить обновление прогноза"
    private val retrying = "Проверяем обновление…"

    @Test fun staleValuesStayVisibleWhileRetryRunsAndAfterItFailsWithoutChangingReceiptTime() {
        val calls = AtomicInteger()
        val completion = CompletableDeferred<WeatherForecastResult>()
        showWeather { location ->
            check(location.id == a.id)
            if (calls.incrementAndGet() == 1) WeatherForecastResult.Unavailable("fixture offline")
            else completion.await()
        }

        waitFor(hasText(cacheMarker, substring = true))
        assertEquals(0, calls.get())
        compose.onNodeWithText(stale).assertIsDisplayed()
        compose.onNodeWithText(retry).assertIsEnabled().performScrollTo().performClick()
        waitFor(hasText(WeatherForecastFallback.UNAVAILABLE.label, substring = true))
        assertEquals(1, calls.get())
        compose.onNodeWithText(stale).assertIsDisplayed()
        compose.onNodeWithText(WeatherDataStatus.CURRENT.label).assertDoesNotExist()
        // Last-known cache is allowed on Now only when it is explicitly labeled not current.
        compose.onNodeWithText("Последние сохранённые значения · не текущая погода").assertIsDisplayed()
        compose.onNodeWithText(oldTemperature).assertIsDisplayed()
        compose.onNodeWithText("Расчёт на указанное время").assertDoesNotExist()
        compose.onNodeWithText("Ближайший почасовой прогноз").assertDoesNotExist()
        compose.onNodeWithText("Прогноз").performClick()
        compose.onNodeWithText(oldTemperature).assertIsDisplayed()
        val receiptBefore = cachedReceipt()

        try {
            compose.onNodeWithText(retry).performClick()
            waitFor(hasText(retrying))
            compose.waitUntil(timeoutMillis = 10_000L) { calls.get() == 2 }
            compose.onNodeWithText(retrying).assertIsNotEnabled()
            compose.onNodeWithText(stale).assertIsDisplayed()
            compose.onNodeWithText(oldTemperature).assertIsDisplayed()
            assertEquals(receiptBefore, cachedReceipt())

            completion.complete(WeatherForecastResult.Failure("fixture failure"))
            waitFor(hasText(WeatherForecastFallback.ERROR.label, substring = true))
            compose.onNodeWithText(WeatherForecastFallback.UNAVAILABLE.label, substring = true).assertDoesNotExist()
            compose.onNodeWithText(stale).assertIsDisplayed()
            compose.onNodeWithText(oldTemperature).assertIsDisplayed()
            compose.onNodeWithText(retry).assertIsEnabled()
            assertEquals(receiptBefore, cachedReceipt())
        } finally {
            completion.cancel()
        }
    }

    @Test fun switchingPlaceHidesOldForecastWhileNewPlaceLoadsAndAfterOldRequestFinishes() {
        val aCalls = AtomicInteger()
        val bCalls = AtomicInteger()
        val oldRequest = CompletableDeferred<WeatherForecastResult>()
        val newRequest = CompletableDeferred<WeatherForecastResult>()
        showWeather { location ->
            when (location.id) {
                a.id -> { aCalls.incrementAndGet(); oldRequest.await() }
                b.id -> { bCalls.incrementAndGet(); newRequest.await() }
                else -> error("Unexpected fixture location")
            }
        }

        waitFor(hasText(cacheMarker, substring = true))
        try {
            assertEquals(0, aCalls.get())
            assertEquals(0, bCalls.get())
            compose.onNodeWithText(retry).assertIsEnabled().performScrollTo().performClick()
            compose.waitUntil(timeoutMillis = 10_000L) { aCalls.get() == 1 }
            compose.onNodeWithText(a.name).performClick()
            compose.onNodeWithText(b.name).performClick()
            waitFor(hasText("Сохранённого прогноза для этого места нет.", substring = true))
            assertOldPlaceIsAbsent()
            assertEquals(0, bCalls.get())

            compose.onNodeWithText(retry).assertIsEnabled().performScrollTo().performClick()
            compose.waitUntil(timeoutMillis = 10_000L) { bCalls.get() == 1 }
            compose.onNodeWithText(retrying).assertIsNotEnabled()
            assertOldPlaceIsAbsent()

            oldRequest.complete(WeatherForecastResult.Failure("late old place fixture"))
            newRequest.complete(WeatherForecastResult.Unavailable("Для точки B нет сохранённых данных"))
            waitFor(hasText("Для точки B нет сохранённых данных"))
            compose.onNodeWithText(WeatherDataStatus.UNAVAILABLE.label).assertIsDisplayed()
            assertOldPlaceIsAbsent()
            assertEquals(1, aCalls.get())
            assertEquals(1, bCalls.get())
        } finally {
            oldRequest.cancel()
            newRequest.cancel()
        }
    }

    private fun assertOldPlaceIsAbsent() {
        compose.onNodeWithText(cacheMarker, substring = true).assertDoesNotExist()
        compose.onNodeWithText(oldTemperature).assertDoesNotExist()
        compose.onNodeWithText(stale).assertDoesNotExist()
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
            a.id, 1000L, 2000L, cacheMarker, "fixture attribution",
            current = WeatherForecastPoint(1100L, temperatureC = 7.0),
            daily = listOf(WeatherForecastPoint(1100L, temperatureC = 7.0))
        )
        val state = AtomicReference(WeatherSnapshot(locations = listOf(a, b), forecasts = listOf(forecast)))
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
