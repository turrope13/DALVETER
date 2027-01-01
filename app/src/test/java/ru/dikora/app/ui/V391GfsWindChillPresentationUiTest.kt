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
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.URL
import java.security.cert.Certificate
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.HttpsURLConnection

/** Actual public point-source model receipt, controlled HTTPS connection, real consent, gate, decoder and cache. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V391GfsWindChillPresentationUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val now=1798769430143L
    private fun fixture()=requireNotNull(javaClass.getResourceAsStream("/v286/gfs-point-kirov-v285.json"))
        .bufferedReader(Charsets.UTF_8).use { it.readText() }
        .replace("DALVETER_PUBLIC_KIROV_MODEL_COMPARISON","DALVETER_REGION_RU-KIR")

    private class PublicConnection(url: URL, body: String, private val code: Int=200) : HttpsURLConnection(url) {
        private val bytes=body.toByteArray(Charsets.UTF_8)
        val sent=ByteArrayOutputStream()
        override fun getResponseCode()=code
        override fun getHeaderField(name: String?)=when(name) {
            "Content-Type" -> "application/json"
            "Retry-After" -> if(code==429) "900" else null
            else -> null
        }
        override fun getContentLengthLong()=bytes.size.toLong()
        override fun getOutputStream()=sent
        override fun getInputStream()=ByteArrayInputStream(bytes)
        override fun disconnect() {}
        override fun usingProxy()=false
        override fun connect() {}
        override fun getCipherSuite()="test"
        override fun getLocalCertificates(): Array<Certificate>?=null
        override fun getServerCertificates(): Array<Certificate> = emptyArray()
    }

    private fun clear(app: Context) {
        assertTrue(app.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME,Context.MODE_PRIVATE).edit().clear().commit())
        assertTrue(app.getSharedPreferences(DynamicalRequestGate.PREFERENCES_NAME,Context.MODE_PRIVATE).edit().clear().commit())
    }

    @Test fun actualGfsColdSampleShowsIdentifiedLocalWindChillWithoutChangingSourceValue() {
        val app=compose.activity.applicationContext
        val local=LocalStore(app)
        local.saveHomeRegion("RU-KIR")
        clear(app)
        val calls=AtomicInteger()
        val transport=DynamicalPointTransport(open={ url ->
            calls.incrementAndGet()
            assertEquals("https://api.dynamical.org/v1/forecasts",url.toString())
            PublicConnection(url,fixture())
        })
        compose.setContent {
            ReleaseV102App(app,local,weatherNowOverride=now,directGfsTestTransport=transport)
        }
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("release-v2-weather-loading").fetchSemanticsNodes().isEmpty() }
        assertEquals(0,calls.get())
        compose.onNodeWithTag("release-v2-weather-metrics").assertDoesNotExist()
        compose.onNodeWithTag("v105-open-weather").performScrollTo().performClick()
        compose.onNodeWithTag("weather-hub-tab-places").performClick()
        val switch=compose.onNodeWithTag("weather-consent-switch")
        try {
            switch.performScrollTo().assertIsEnabled()
        } catch (failure:AssertionError) {
            throw AssertionError("V300_DIRECT_CONSENT_AVAILABLE",failure)
        }
        assertTrue(compose.onAllNodesWithText("dynamical.org",substring=true).fetchSemanticsNodes().isNotEmpty())
        compose.onNodeWithTag("weather-gps-consent-switch").assertDoesNotExist()
        switch.assertIsOff().performClick()
        compose.waitUntil(20_000) {
            calls.get()==1 && (SharedPreferencesWeatherStorage(app).load() as? WeatherLoadResult.Success)?.forecasts?.singleOrNull()?.gfsCache!=null
        }
        val f=(SharedPreferencesWeatherStorage(app).load() as WeatherLoadResult.Success).forecasts.single()
        assertEquals("NOAA GFS · dynamical.org",f.sourceName)
        assertNull(f.metCache)
        assertEquals(4,f.hourly.size)
        compose.onNodeWithTag("weather-hub-back").performClick()
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("release-v2-weather-metrics").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("release-v2-weather-region").assertTextContains("Киров",substring=true)
        compose.onNodeWithTag("release-v2-weather-status").assertTextEquals("-7,8 °C")
        compose.onNodeWithTag("release-v2-weather-source").assertDoesNotExist()
        compose.onNodeWithTag("release-v2-weather-receipt").assertExists()
        assertEquals(1,calls.get())
        assertTrue(f.hourly.all { it.feelsLikeC == null })
        compose.onNodeWithTag("weather-calculated-windchill").assertExists().assertTextContains("-13",substring=true)
        compose.onNodeWithTag("v105-open-weather").performScrollTo().performClick()
        compose.onNodeWithTag("weather-hub-tab-now").performClick()
        compose.onNodeWithTag("v146-detail-calculated-windchill").assertExists().assertTextContains("-13",substring=true)
        assertTrue((SharedPreferencesWeatherStorage(app).load() as WeatherLoadResult.Success).forecasts.single().hourly.all { it.feelsLikeC == null })
        assertEquals(1,calls.get())
    }
}
