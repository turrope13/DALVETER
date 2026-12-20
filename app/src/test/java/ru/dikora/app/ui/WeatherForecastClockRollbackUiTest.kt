package ru.dikora.app.ui

import android.content.Context
import androidx.compose.runtime.mutableLongStateOf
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
@Config(sdk = [34], qualifiers = "w480dp-h1100dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherForecastClockRollbackUiTest {
    @get:Rule val compose = createComposeRule()

    private val fixtureFetchedAt = 2_000L
    private val clock = mutableLongStateOf(2500L)
    private val location = WeatherLocation(id = "synthetic-clock", name = "Синтетическое место")
    private val futureReceipt = "Время получения прогноза ещё не наступило по часам устройства."

    @Test fun rollingClockBackHidesAlreadyReadForecastUntilTimeIsCorrected() {
        showWeather()
        openDaily()
        await(hasText("7 °C"))

        compose.runOnIdle { clock.longValue = 1500L }
        // Force the held result to be rendered in another forecast section too.
        compose.onNodeWithText("Почасовая").performClick()
        compose.onNodeWithText("8 °C").assertDoesNotExist()
        compose.onNodeWithText(futureReceipt, substring = true).assertExists()
        openDaily()
        compose.onNodeWithText("7 °C").assertDoesNotExist()
        compose.onNodeWithText(futureReceipt, substring = true).assertExists()

        compose.runOnIdle { clock.longValue = 2500L }
        await(hasText("7 °C"))
        compose.onNodeWithText(futureReceipt, substring = true).assertDoesNotExist()
    }

    @Test fun mountedForecastReturnsAtExactReceiptTime() {
        showWeather()
        openDaily()
        await(hasText("7 °C"))

        // Keep the daily forecast mounted; only the injected clock changes.
        compose.runOnIdle { clock.longValue = fixtureFetchedAt - 1L }
        await(hasText(futureReceipt, substring = true))
        compose.onNodeWithText("7 °C").assertDoesNotExist()

        compose.runOnIdle { clock.longValue = fixtureFetchedAt }
        await(hasText("7 °C"))
        compose.onNodeWithText(WeatherDataStatus.CURRENT.label).assertExists()
        compose.onNodeWithText(futureReceipt, substring = true).assertDoesNotExist()
    }

    @Test fun elapsedValidityDoesNotHideConfirmedHistoricalValues() {
        clock.longValue = 3100L
        showWeather()
        openDaily()
        await(hasText("7 °C"))
        compose.onNodeWithText(WeatherDataStatus.STALE.label).assertExists()
        compose.onNodeWithText(futureReceipt, substring = true).assertDoesNotExist()
    }

    private fun openDaily() = compose.onNodeWithText("Прогноз").performClick()

    private fun await(matcher: SemanticsMatcher) {
        compose.waitUntil(timeoutMillis = 10_000L) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun showWeather() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val forecast = WeatherForecast(location.id, fixtureFetchedAt, 3000L, "fixture-receipt", "fixture attribution",
            hourly = listOf(WeatherForecastPoint(2700L, temperatureC = 8.0)),
            daily = listOf(WeatherForecastPoint(4000L, temperatureC = 7.0)))
        val storage = object : WeatherStorage {
            override fun load() = WeatherLoadResult.Success(listOf(location), emptyList(), listOf(forecast))
            override fun update(transform: (WeatherSnapshot) -> WeatherSnapshot): WeatherWriteResult =
                error("No storage writes allowed")
        }
        val repository = WeatherRepository(storage, WeatherPhotoStore(context), forecastClock = { clock.longValue })
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                WeatherScreen(repository, emptyList(), null, emptyList(), emptyList(),
                    onOpenMapPlace = {}, onBack = {})
            }
        }
    }
}
