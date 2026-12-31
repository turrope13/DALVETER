package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.ReleaseV102App
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.weather.*
import java.util.concurrent.atomic.AtomicInteger

/** Foreground root uses captured real public MET forecast, only a controlled transport substitute. No actual user location or network. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V149WeatherConnectionUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @Test fun regionFetchRequiresConsentAndHomeReusesActualDecodedCache() {
        val app = compose.activity.applicationContext
        val local = LocalStore(app)
        local.saveHomeRegion("RU-MOS")
        val prefs = app.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        assertTrue(prefs.edit().clear().commit())
        val captured = requireNotNull(javaClass.getResourceAsStream("/v148/gateway-kolomna-envelope.json")).bufferedReader(Charsets.UTF_8).use { it.readText() }
        val calls = AtomicInteger()
        compose.setContent {
            ReleaseV102App(app, local, weatherNowOverride = 1798710054975L, weatherGatewayFetchOverride = { region, check ->
                check()
                calls.incrementAndGet()
                assertEquals("RU-MOS", region)
                WeatherGatewayHttpResult.Ok(captured)
            })
        }
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("release-v2-weather-loading").fetchSemanticsNodes().isEmpty() }
        assertEquals(0, calls.get())
        compose.onNodeWithTag("release-v2-weather-metrics").assertDoesNotExist()
        compose.onNodeWithTag("v105-open-weather").performScrollTo().performClick()
        compose.onNodeWithTag("weather-hub-tab-places").performClick()
        val switch = compose.onNodeWithTag("weather-consent-switch").performScrollTo()
        try { switch.assertIsEnabled() } catch (failure: AssertionError) {
            throw AssertionError("V149_CONFIGURED_REGION_CONSENT_MUST_BE_ENABLED", failure)
        }
        switch.assertIsOff().performClick()
        compose.waitUntil(20_000) { calls.get() == 1 && (SharedPreferencesWeatherStorage(app).load() as? WeatherLoadResult.Success)?.forecasts?.size == 1 }
        compose.onNodeWithTag("weather-hub-back").performClick()
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("release-v2-weather-metrics").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("release-v2-weather-region").assertTextContains("Коломна", substring = true)
        compose.onNodeWithTag("release-v2-weather-source").assertDoesNotExist()
        compose.onNodeWithTag("release-v2-weather-receipt").performScrollTo().assertIsDisplayed().assertTextContains("Получено",substring=true)
        val expected = WeatherGatewayDecoder.decode("RU-MOS", captured, 1798710054975L).forecast.nearbySample(1798710054975L)!!.point.temperatureC!!
        val expectedLabel = java.math.BigDecimal.valueOf(expected).stripTrailingZeros().toPlainString().replace('.', ',') + " °C"
        compose.onNodeWithTag("release-v2-weather-status").assertTextEquals(expectedLabel)
        compose.onNodeWithTag("release-v2-weather-metrics").assertIsDisplayed()
        assertEquals(1, calls.get())
    }
}
