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
import java.time.Instant
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V154GpsWeatherUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val now = 1798710054975L
    private val cell = WeatherGpsCell.fromCoordinates(55.071,38.781)!!
    private fun body(at:Long=now):String = """
      {"schemaVersion":3,"targetKind":"GPS_CELL","locationId":"${cell.id}","locationLabel":"Приблизительная геопозиция","timezone":null,
       "latitude":"${cell.latitudeKey}","longitude":"${cell.longitudeKey}","sourceName":"MET Norway Locationforecast 2.0",
       "attribution":"MET Norway / CC BY 4.0 · https://api.met.no/ · https://creativecommons.org/licenses/by/4.0/ · преобразованные данные прогноза",
       "sourceTime":${at - 10000},"receivedAt":${at - 1000},"expiresAt":${at + 3600000},"fetchedAt":${at - 1000},"validUntil":${at + 3600000},"freshness":"CURRENT",
       "forecast":{"type":"Feature","geometry":{"type":"Point","coordinates":[${cell.longitudeKey},${cell.latitudeKey}]},"properties":{"meta":{"units":{"air_temperature":"celsius","wind_speed":"m/s","precipitation_amount":"mm"}},"timeseries":[{"time":"${Instant.ofEpochMilli(at + 600000)}","data":{"instant":{"details":{"air_temperature":2.0,"wind_speed":3.0}},"next_6_hours":{"details":{"precipitation_amount":1.2}}}}]}}}
    """.trimIndent()
    @Test fun gpsConsentLoadsOneCoarseForecastAndOffRestoresSelectedRegion() {
        val app = compose.activity.applicationContext
        val local=LocalStore(app);local.saveHomeRegion("RU-MOS")
        assertTrue(app.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME,Context.MODE_PRIVATE).edit().clear().commit())
        assertTrue(app.getSharedPreferences(SharedPreferencesWeatherStorage.GPS_FORECAST_PREFERENCES_NAME,Context.MODE_PRIVATE).edit().clear().commit())
        val fixes=AtomicInteger();val requests=AtomicInteger()
        compose.setContent { ReleaseV102App(app,local,weatherNowOverride=now,gpsTestHooks=V154GpsTestHooks(
            device={V154GpsDevice(permission=true,enabled=true)},
            acquireCell={fixes.incrementAndGet();cell},
            fetchCell={target,check->check();assertEquals(cell,target);requests.incrementAndGet();WeatherGatewayHttpResult.Ok(body())}
        )) }
        compose.onNodeWithTag("release-v2-weather-gps-location").assertDoesNotExist()
        assertEquals(0,fixes.get());assertEquals(0,requests.get())
        compose.onNodeWithTag("v105-open-weather").performScrollTo().performClick()
        compose.onNodeWithTag("weather-hub-tab-places").performClick()
        val switch = compose.onNodeWithTag("weather-gps-consent-switch").performScrollTo().assertIsOff()
        println("V161_GPS_BEFORE bounds="+switch.getUnclippedBoundsInRoot()+" displayed="+runCatching { switch.assertIsDisplayed() }.isSuccess)
        switch.performClick()
        try {
            compose.waitUntil(20_000){requests.get()==1 && (SharedPreferencesWeatherStorage.gpsForecastCache(app).load() as? WeatherLoadResult.Success)?.forecasts?.size==1}
        } catch (e: Throwable) {
            val cache = SharedPreferencesWeatherStorage.gpsForecastCache(app).load()
            val active = listOf("now","hourly","weekly","places","diary").filter { tab ->
                runCatching { compose.onNodeWithTag("weather-hub-tab-$tab").assertIsSelected() }.isSuccess
            }
            val toggled = runCatching { compose.onNodeWithTag("weather-gps-consent-switch").assertIsOn() }.isSuccess
            val exists = compose.onAllNodesWithTag("weather-gps-consent-switch").fetchSemanticsNodes().isNotEmpty()
            println("V161_GPS_TIMEOUT fixes="+fixes.get()+" requests="+requests.get()+" cached="+((cache as? WeatherLoadResult.Success)?.forecasts?.size ?: -1)+" activeTabs="+active+" switchExists="+exists+" switchOn="+toggled)
            throw e
        }
        compose.onNodeWithTag("weather-hub-tab-now").performClick()
        compose.waitUntil(20_000){compose.onAllNodesWithTag("weather-gps-state-banner").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("weather-gps-state-banner").assertExists()
        compose.onNodeWithTag("weather-hub-back").performClick()
        compose.waitUntil(20_000){compose.onAllNodesWithTag("release-v2-weather-gps-location").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("release-v2-weather-gps-location").assertTextEquals("Приблизительная геопозиция")
        compose.onNodeWithTag("release-v2-weather-region").assertDoesNotExist()
        compose.onNodeWithTag("release-v2-weather-status").assertTextEquals("2 °C")
        compose.onNodeWithTag("release-v2-weather-source").assertTextContains("MET Norway",substring=true)
        assertEquals(1,requests.get())
        compose.onAllNodesWithText(cell.latitudeKey,substring=true).assertCountEquals(0)
        compose.onAllNodesWithText(cell.longitudeKey,substring=true).assertCountEquals(0)
        compose.onNodeWithTag("v105-open-weather").performScrollTo().performClick()
        compose.onNodeWithTag("weather-hub-tab-places").performClick()
        compose.onNodeWithTag("weather-gps-consent-switch").performScrollTo().assertIsOn().performClick()
        compose.onNodeWithTag("weather-hub-back").performClick()
        compose.waitUntil(20_000){compose.onAllNodesWithTag("release-v2-weather-region").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("release-v2-weather-region").assertTextEquals("Коломна")
        compose.onNodeWithTag("release-v2-weather-gps-location").assertDoesNotExist()
        assertEquals(1,requests.get())
    }
    @Test fun deniedGpsPermissionDoesNotAcquireOrFetch() {
        val app=compose.activity.applicationContext;val local=LocalStore(app);local.saveHomeRegion("RU-MOS")
        val calls=AtomicInteger()
        compose.setContent {ReleaseV102App(app,local,weatherNowOverride=now,gpsTestHooks=V154GpsTestHooks(
            device={V154GpsDevice(permission=false,enabled=true)},
            acquireCell={calls.incrementAndGet();cell},fetchCell={_,_->calls.incrementAndGet();WeatherGatewayHttpResult.Ok(body())}
        ))}
        compose.onNodeWithTag("v105-open-weather").performScrollTo().performClick()
        compose.onNodeWithTag("weather-hub-tab-places").performClick()
        compose.onNodeWithTag("weather-gps-consent-switch").performScrollTo().performClick()
        compose.onNodeWithTag("weather-hub-back").performClick()
        compose.waitUntil(20_000){compose.onAllNodesWithTag("release-v2-weather-region").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("release-v2-weather-region").assertTextEquals("Коломна")
        compose.onNodeWithTag("release-v2-weather-gps-location").assertDoesNotExist()
        assertEquals(0,calls.get())
    }
    @Test fun revokingGpsDuringFetchKeepsDedicatedCacheEmpty() {
        val app=compose.activity.applicationContext;val local=LocalStore(app);local.saveHomeRegion("RU-MOS")
        assertTrue(app.getSharedPreferences(SharedPreferencesWeatherStorage.GPS_FORECAST_PREFERENCES_NAME,Context.MODE_PRIVATE).edit().clear().commit())
        val entered=CountDownLatch(1);val release=CountDownLatch(1);val returned=CountDownLatch(1)
        compose.setContent {ReleaseV102App(app,local,weatherNowOverride=now,gpsTestHooks=V154GpsTestHooks(
            device={V154GpsDevice(permission=true,enabled=true)},acquireCell={cell},
            fetchCell={_,check->check();entered.countDown();try {
                kotlin.check(release.await(20,TimeUnit.SECONDS));WeatherGatewayHttpResult.Ok(body())
            } finally {returned.countDown()}}
        ))}
        try {
            compose.onNodeWithTag("v105-open-weather").performScrollTo().performClick()
            compose.onNodeWithTag("weather-hub-tab-places").performClick()
            compose.onNodeWithTag("weather-gps-consent-switch").performScrollTo().performClick()
            compose.waitUntil(20_000){entered.count==0L}
            compose.onNodeWithTag("weather-hub-tab-places").performClick()
            compose.onNodeWithTag("weather-gps-consent-switch").performScrollTo().assertIsOn().performClick()
            release.countDown()
            compose.waitUntil(20_000){returned.count==0L}
            compose.onNodeWithTag("weather-hub-back").performClick()
            compose.waitUntil(20_000){compose.onAllNodesWithTag("release-v2-weather-region").fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithTag("release-v2-weather-gps-location").assertDoesNotExist()
            assertTrue((SharedPreferencesWeatherStorage.gpsForecastCache(app).load() as WeatherLoadResult.Success).forecasts.isEmpty())
        } finally {release.countDown()}
    }
    @Test fun presentationNeverRelabelsForeignOrFutureCells() {
        val forecast=WeatherGpsCellDecoder.decode(cell,body(),now).forecast
        val result=GpsWeatherResult.Available(cell,forecast,savedOnly=false)
        assertNotNull(gpsWeatherPresentation(result,cell,false,now))
        val foreign=WeatherGpsCell.fromCoordinates(56.0,39.0)!!
        assertNull(gpsWeatherPresentation(result,foreign,false,now))
        assertNull(gpsWeatherPresentation(result,null,true,now))
        assertNull(gpsWeatherPresentation(result,cell,false,now-2000))
        val saved=gpsWeatherPresentation(result.copy(savedOnly=true),null,true,now)!!
        assertEquals("Последняя сохранённая геопозиция",saved.label)
        assertTrue(gpsWeatherPresentation(result,cell,false,now+3600001L)!!.stale)
    }
}
