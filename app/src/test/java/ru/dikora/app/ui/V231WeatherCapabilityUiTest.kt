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
import ru.dikora.app.BuildConfig
import ru.dikora.app.ReleaseV102App
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.weather.*
import java.util.concurrent.atomic.AtomicInteger

// Special CI build sets reserved dummy domain weather-test.example. Real transport must
// never run: region transport is injected; GPS remains disabled and no consent is given.
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V231WeatherCapabilityUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    @Test fun regionOnlyGatewayOffersWorkingRegionButNoGpsConsent() {
        assertEquals("weather-test.example", BuildConfig.DALVETER_WEATHER_GATEWAY_HOST)
        val app=compose.activity.applicationContext
        val local=LocalStore(app)
        local.saveHomeRegion("RU-MOS")
        val prefs=app.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME,Context.MODE_PRIVATE)
        assertTrue(prefs.edit().clear().commit())
        val captured=requireNotNull(javaClass.getResourceAsStream("/v148/gateway-kolomna-envelope.json")).bufferedReader(Charsets.UTF_8).use{it.readText()}
        val calls=AtomicInteger()
        compose.setContent {
            ReleaseV102App(app,local,weatherNowOverride=1798710054975L,weatherGatewayFetchOverride={region,check->
                check()
                assertEquals("RU-MOS",region)
                calls.incrementAndGet()
                WeatherGatewayHttpResult.Ok(captured)
            })
        }
        compose.waitUntil(20_000){compose.onAllNodesWithTag("release-v2-weather-loading").fetchSemanticsNodes().isEmpty()}
        compose.onNodeWithTag("v105-open-weather").performScrollTo().performClick()
        compose.onNodeWithTag("weather-hub-tab-places").performClick()
        val region=compose.onNodeWithTag("weather-consent-switch").performScrollTo()
        region.assertIsEnabled().assertIsOff()
        try {
            compose.onNodeWithTag("weather-gps-consent-switch").assertDoesNotExist()
        } catch (e:AssertionError) {
            throw AssertionError("V231_REGION_ONLY_MUST_NOT_OFFER_GPS",e)
        }
        assertEquals(0,calls.get())
        region.performClick()
        compose.waitUntil(20_000){calls.get()==1 && (SharedPreferencesWeatherStorage(app).load() as? WeatherLoadResult.Success)?.forecasts?.size==1}
        compose.onNodeWithTag("weather-hub-back").performClick()
        compose.waitUntil(20_000){compose.onAllNodesWithTag("release-v2-weather-metrics").fetchSemanticsNodes().isNotEmpty()}
        // Source attribution now lives in Settings; the compact Home retains receipt and metrics.
        compose.onNodeWithTag("release-v2-weather-source").assertDoesNotExist()
        compose.onNodeWithTag("release-v2-weather-receipt").performScrollTo().assertIsDisplayed()
            .assertTextContains("Получено",substring=true)
        val saved=(SharedPreferencesWeatherStorage(app).load() as WeatherLoadResult.Success).forecasts.single()
        assertTrue(saved.sourceName.contains("MET Norway"))
        assertNotNull(saved.metCache)
        assertEquals(1,calls.get())
    }
}
