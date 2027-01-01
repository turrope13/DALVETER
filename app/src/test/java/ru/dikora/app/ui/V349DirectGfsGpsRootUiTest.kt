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
import ru.dikora.app.V154GpsDevice
import ru.dikora.app.V154GpsTestHooks
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.weather.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.URL
import java.security.cert.Certificate
import javax.net.ssl.HttpsURLConnection
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** Real Home/Weather route, synthetic fix, fake HTTPS, same-grid adapted historical public model. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V349DirectGfsGpsRootUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val now = 1798777290863L
    private val cell = requireNotNull(WeatherGpsCell.fromGfsCoordinates(58.5,49.75))
    private fun body()=requireNotNull(javaClass.getResourceAsStream("/v321/gfs-point-kirov-v311.json"))
        .bufferedReader(Charsets.UTF_8).use { it.readText() }
        .replace("\"requested\":{\"latitude\":58.59,\"longitude\":49.6699}", "\"requested\":{\"latitude\":58.5,\"longitude\":49.75}")
        .replace("DALVETER_REGION_RU-KIR","DALVETER_GPS_GRID").toByteArray(Charsets.UTF_8)
    private class Fake(url: URL, private val reply:ByteArray, private val onRead:()->Unit) : HttpsURLConnection(url) {
        private val request=ByteArrayOutputStream()
        override fun connect(){}
        override fun disconnect(){}
        override fun usingProxy()=false
        override fun getCipherSuite()="FAKE_TEST_ONLY"
        override fun getLocalCertificates():Array<Certificate>?=null
        override fun getServerCertificates():Array<Certificate>?=null
        override fun getOutputStream()=request
        override fun getResponseCode():Int {
            assertEquals("https://api.dynamical.org/v1/forecasts",url.toString())
            val s=request.toString("UTF-8")
            assertTrue(s.contains("DALVETER_GPS_GRID"))
            assertTrue(s.contains("\"latitude\":58.5"))
            assertTrue(s.contains("\"longitude\":49.75"))
            assertFalse(s.contains("DALVETER_REGION_"))
            return 200
        }
        override fun getInputStream():ByteArrayInputStream { onRead(); return ByteArrayInputStream(reply) }
        override fun getContentLengthLong()=reply.size.toLong()
        override fun getHeaderField(name:String?)=when(name){
            "Content-Type"->"application/json";"Content-Encoding"->"identity";else->null
        }
    }

    private fun mount(
        fixes:AtomicInteger, requests:AtomicInteger, ready:Boolean=true, target:WeatherGpsCell=cell,
        enabled:Boolean=true, onRead:()->Unit={},
    ) {
        val app=compose.activity.applicationContext
        val local=LocalStore(app); local.saveHomeRegion("RU-MOS")
        listOf(SharedPreferencesWeatherStorage.PREFERENCES_NAME,
            SharedPreferencesWeatherStorage.GPS_FORECAST_PREFERENCES_NAME,
            SharedPreferencesWeatherStorage.GFS_GPS_FORECAST_PREFERENCES_NAME,
            DynamicalRequestGate.PREFERENCES_NAME).forEach {
            assertTrue(app.getSharedPreferences(it,Context.MODE_PRIVATE).edit().clear().commit())
        }
        val payload=body()
        val transport=DynamicalPointTransport(open={url -> requests.incrementAndGet(); Fake(url,payload,onRead)})
        compose.setContent { ReleaseV102App(app,local,weatherNowOverride=now,directGfsTestTransport=transport,
            directGfsGpsTestEnabled=enabled,gpsTestHooks=V154GpsTestHooks(
                device={V154GpsDevice(permission=ready,enabled=true)},
                acquireCell={fixes.incrementAndGet();target},
                fetchCell={_,_->error("direct GFS GPS must never use MET fetch")}
            )) }
    }
    private fun places() {
        compose.onNodeWithTag("v105-open-weather").performScrollTo().performClick()
        compose.onNodeWithTag("weather-hub-tab-places").performClick()
    }
    private fun turnOn() {
        compose.onNodeWithTag("weather-gps-consent-switch").assertExists()
        compose.onNodeWithTag("weather-gps-consent-switch").performScrollTo().assertIsOff().performClick()
    }
    private fun stored()=(SharedPreferencesWeatherStorage.gfsGpsForecastCache(compose.activity.applicationContext)
        .load() as WeatherLoadResult.Success).forecasts
    private fun homeRegion() {
        compose.onNodeWithTag("weather-hub-back").performClick()
        compose.waitUntil(20_000){compose.onAllNodesWithTag("release-v2-weather-region").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("release-v2-weather-region").assertTextEquals("Коломна")
        compose.onNodeWithTag("release-v2-weather-gps-location").assertDoesNotExist()
    }

    @Test fun directGpsOptInUsesOnlyGfsCacheAndOffRestoresSelectedRegion() {
        val fixes=AtomicInteger();val requests=AtomicInteger()
        mount(fixes,requests)
        assertEquals(0,fixes.get());assertEquals(0,requests.get())
        places()
        compose.onNodeWithTag("weather-gps-consent-switch").assertExists()
        compose.onNodeWithText("0,25°",substring=true).assertExists()
        turnOn()
        compose.waitUntil(20_000){requests.get()==1 && stored().size==1}
        compose.onNodeWithTag("weather-hub-tab-now").performClick()
        compose.waitUntil(20_000){compose.onAllNodesWithTag("weather-gps-state-banner").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("weather-gps-state-banner").assertExists()
        compose.onNodeWithTag("weather-hub-back").performClick()
        compose.waitUntil(20_000){compose.onAllNodesWithTag("release-v2-weather-gps-location").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("release-v2-weather-gps-location").assertTextEquals("Приблизительная геопозиция")
        compose.onNodeWithTag("release-v2-weather-region").assertDoesNotExist()
        val saved=stored().single()
        assertEquals(cell.id,saved.locationId)
        assertEquals(GFS_SOURCE_NAME,saved.sourceName)
        assertNull(saved.metCache)
        assertEquals(130,saved.hourly.size)
        assertEquals(-7.78125,saved.hourly.first().temperatureC!!,0.0)
        assertTrue((SharedPreferencesWeatherStorage.gpsForecastCache(compose.activity.applicationContext).load() as WeatherLoadResult.Success).forecasts.isEmpty())
        assertEquals(1,requests.get())
        compose.onAllNodesWithText(cell.latitudeKey,substring=true).assertCountEquals(0)
        compose.onAllNodesWithText(cell.longitudeKey,substring=true).assertCountEquals(0)
        places()
        compose.onNodeWithTag("weather-gps-consent-switch").performScrollTo().assertIsOn().performClick()
        homeRegion()
        assertEquals(1,requests.get())
    }

    @Test fun deniedGpsPermissionDoesNotAcquireOrDispatch() {
        val fixes=AtomicInteger();val requests=AtomicInteger()
        mount(fixes,requests,ready=false);places();turnOn();homeRegion()
        assertEquals(0,fixes.get());assertEquals(0,requests.get());assertTrue(stored().isEmpty())
    }

    @Test fun outOfCoverageCoarseCellFallsBackWithoutDispatch() {
        val fixes=AtomicInteger();val requests=AtomicInteger()
        val abroad=requireNotNull(WeatherGpsCell.fromGfsCoordinates(52.23,21.01))
        mount(fixes,requests,target=abroad);places();turnOn()
        compose.waitUntil(20_000){fixes.get()>0}
        homeRegion()
        assertEquals(0,requests.get());assertTrue(stored().isEmpty())
    }

    @Test fun revokingDirectGpsDuringFakeRequestKeepsCacheEmpty() {
        val fixes=AtomicInteger();val requests=AtomicInteger()
        val entered=CountDownLatch(1);val release=CountDownLatch(1);val returned=CountDownLatch(1)
        mount(fixes,requests,onRead={entered.countDown();try { check(release.await(20,TimeUnit.SECONDS)) } finally {returned.countDown()} })
        try {
            places();turnOn()
            compose.waitUntil(20_000){entered.count==0L}
            compose.onNodeWithTag("weather-hub-tab-places").performClick()
            compose.onNodeWithTag("weather-gps-consent-switch").performScrollTo().assertIsOn().performClick()
            release.countDown()
            compose.waitUntil(20_000){returned.count==0L}
            homeRegion()
            assertTrue(stored().isEmpty())
            assertEquals(1,requests.get())
        } finally { release.countDown() }
    }

    @Test fun directRegionModeWithoutExplicitGpsFlagNeverMountsGps() {
        val fixes=AtomicInteger();val requests=AtomicInteger()
        mount(fixes,requests,enabled=false);places()
        compose.onNodeWithTag("weather-gps-consent-switch").assertDoesNotExist()
        assertEquals(0,requests.get());assertEquals(0,fixes.get())
    }
}
