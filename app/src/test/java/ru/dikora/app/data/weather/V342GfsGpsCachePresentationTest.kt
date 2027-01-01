package ru.dikora.app.data.weather

import android.app.Application
import android.content.Context
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Only synthetic coordinates and a historical public GFS receipt with identity adapted to the same grid. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class)
class V342GfsGpsCachePresentationTest {
    private val now = 1798777290863L
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val cell = requireNotNull(WeatherGpsCell.fromGfsCoordinates(58.5,49.75))
    private fun prefs(name: String) = context.getSharedPreferences(name,Context.MODE_PRIVATE)
    private fun store() = SharedPreferencesWeatherStorage.gfsGpsForecastCache(context)
    private fun coverage() = requireNotNull(GfsRussiaCoverage.load(context))
    private fun original() = requireNotNull(javaClass.getResourceAsStream("/v321/gfs-point-kirov-v311.json"))
        .bufferedReader(Charsets.UTF_8).use { it.readText() }
    private fun body() = original()
        .replace("\"requested\":{\"latitude\":58.59,\"longitude\":49.6699}", "\"requested\":{\"latitude\":58.5,\"longitude\":49.75}")
        .replace("DALVETER_REGION_RU-KIR","DALVETER_GPS_GRID")
    private fun snapshot(storage: WeatherStorage) = (storage.load() as WeatherLoadResult.Success).let {
        WeatherSnapshot(it.locations,it.observations,it.forecasts)
    }
    @Before fun clearStores() {
        listOf(SharedPreferencesWeatherStorage.PREFERENCES_NAME,
            SharedPreferencesWeatherStorage.GPS_FORECAST_PREFERENCES_NAME,
            SharedPreferencesWeatherStorage.GFS_GPS_FORECAST_PREFERENCES_NAME).forEach {
            assertTrue(prefs(it).edit().clear().commit())
        }
    }

    @Test fun locationIsLocallyCoveredBeforeRoundingAndForeignCellsNeverDispatch() {
        var calls = 0
        val bridge = GfsGpsForecastBridge(coverage(),store(),{ _,_ -> calls++; WeatherGatewayHttpResult.Ok(body()) },{now})
        assertEquals(cell,bridge.cellForCoordinates(58.512345,49.741234))
        assertNull(bridge.cellForCoordinates(52.23,21.01))
        assertNull(bridge.cellForCoordinates(Double.NaN,49.75))
        val foreign = requireNotNull(WeatherGpsCell.fromGfsCoordinates(52.23,21.01))
        val met = requireNotNull(WeatherGpsCell.fromCoordinates(58.5,49.75))
        assertTrue(bridge.refresh(foreign,{true},{true}) is GpsWeatherResult.Unavailable)
        assertTrue(bridge.refresh(met,{true},{true}) is GpsWeatherResult.Unavailable)
        assertEquals(0,calls)
        assertTrue(snapshot(store()).forecasts.isEmpty())
    }

    @Test fun currentModelPersistsOnlyDedicatedCoarseCacheAndReusesWithoutDispatch() {
        var calls = 0
        val normalBefore=prefs(SharedPreferencesWeatherStorage.PREFERENCES_NAME).all.toMap()
        val metBefore=prefs(SharedPreferencesWeatherStorage.GPS_FORECAST_PREFERENCES_NAME).all.toMap()
        fun bridge()=GfsGpsForecastBridge(coverage(),store(),{ c,check -> check(); assertEquals(cell,c); calls++; WeatherGatewayHttpResult.Ok(body()) },{now})
        val first=bridge().refresh(cell,{true},{true})
        assertTrue(first is GpsWeatherResult.Available)
        first as GpsWeatherResult.Available
        assertEquals(cell,first.cell)
        assertFalse(first.savedOnly)
        assertEquals(1798740000000L,first.sourceTimeMs)
        assertEquals(130,first.forecast.hourly.size)
        assertEquals(1,calls)
        val again=bridge().refresh(cell,{true},{true}) as GpsWeatherResult.Available
        assertEquals(first.forecast,again.forecast)
        assertFalse(again.savedOnly)
        assertEquals(1,calls)
        val saved=bridge().lastSaved() as GpsWeatherResult.Available
        assertTrue(saved.savedOnly)
        assertEquals(cell,saved.cell)
        val persisted=snapshot(store())
        assertEquals(listOf(cell.location(now)),persisted.locations)
        assertTrue(persisted.observations.isEmpty())
        assertEquals(listOf(first.forecast),persisted.forecasts)
        assertEquals(normalBefore,prefs(SharedPreferencesWeatherStorage.PREFERENCES_NAME).all)
        assertEquals(metBefore,prefs(SharedPreferencesWeatherStorage.GPS_FORECAST_PREFERENCES_NAME).all)
        val raw=prefs(SharedPreferencesWeatherStorage.GFS_GPS_FORECAST_PREFERENCES_NAME).all.toString()
        assertFalse(raw.contains("58.512345"))
        assertFalse(raw.contains("49.741234"))
        assertTrue(raw.contains(cell.id))
    }

    @Test fun expiredSameCellFallbackIsSavedOnlyAndDifferentCellNeverReusesIt() {
        var clock=now
        var online=true
        var calls=0
        val bridge=GfsGpsForecastBridge(coverage(),store(),{ _,_ ->
            calls++; if(online) WeatherGatewayHttpResult.Ok(body()) else WeatherGatewayHttpResult.Unavailable(503)
        },{clock})
        assertTrue(bridge.refresh(cell,{true},{true}) is GpsWeatherResult.Available)
        val saved=snapshot(store())
        clock=now+3*3_600_000L+1; online=false
        val stale=bridge.refresh(cell,{true},{true}) as GpsWeatherResult.Available
        assertTrue(stale.savedOnly)
        assertFalse(forecastMayServeWithoutRequest(stale.forecast,clock))
        val other=requireNotNull(bridge.cellForCoordinates(58.75,49.75))
        assertNotEquals(cell,other)
        assertTrue(bridge.refresh(other,{true},{true}) is GpsWeatherResult.Unavailable)
        assertEquals(saved,snapshot(store()))
        assertEquals(3,calls)
    }

    @Test fun consentRevocationInsideGuardedTransactionDoesNotReplaceAnyCache() {
        var allowed=true
        var calls=0
        val underlying=store()
        val guarded=object : WeatherStorage by underlying {
            override fun updateGuarded(beforeCommit: ()->Boolean, transform: (WeatherSnapshot)->WeatherSnapshot): WeatherWriteResult =
                underlying.updateGuarded(beforeCommit) { old -> transform(old).also { allowed=false } }
        }
        val bridge=GfsGpsForecastBridge(coverage(),guarded,{ _,_ -> calls++; WeatherGatewayHttpResult.Ok(body()) },{now})
        assertTrue(bridge.refresh(cell,{allowed},{allowed}) is GpsWeatherResult.Unavailable)
        assertEquals(1,calls)
        assertFalse(allowed)
        assertTrue(snapshot(underlying).forecasts.isEmpty())
    }

    @Test fun rejectsRegionalCacheInGpsStoreWithoutOverwritingIt() {
        val storage=store()
        val regional=DynamicalPointDecoder.decode("RU-KIR","DALVETER_REGION_RU-KIR",original(),now)
        val location=requireNotNull(MetRegionCenters.find("RU-KIR")).location()
        assertTrue(storage.update { WeatherSnapshot(locations=listOf(location),forecasts=listOf(regional)) } is WeatherWriteResult.Updated)
        val before=snapshot(storage)
        var calls=0
        val bridge=GfsGpsForecastBridge(coverage(),storage,{ _,_ -> calls++; WeatherGatewayHttpResult.Ok(body()) },{now})
        assertTrue(bridge.lastSaved() is GpsWeatherResult.Unavailable)
        assertTrue(bridge.refresh(cell,{true},{true}) is GpsWeatherResult.Unavailable)
        assertEquals(0,calls)
        assertEquals(before,snapshot(storage))
    }

    @Test fun gfsPresentationBindsCellAndHonestFreshnessWithoutMetMetadata() {
        val f=DynamicalPointDecoder.decodeGps(cell,body(),now)
        val result=GpsWeatherResult.Available(cell,f,false,f.gfsCache!!.modelRunAt)
        val display=gpsWeatherPresentation(result,cell,false,now)
        assertNotNull(display)
        val p=requireNotNull(display)
        assertEquals(cell,p.cell)
        assertFalse(p.stale)
        assertNotNull(p.sample)
        assertNull(p.forecast.metCache)
        assertNull(gpsWeatherPresentation(result,null,true,now))
        val stale=gpsWeatherPresentation(result.copy(savedOnly=true),null,true,now+3*3_600_000L+1)
        assertTrue(stale?.stale==true && stale.savedOnly)
        val wrong=requireNotNull(WeatherGpsCell.fromGfsCoordinates(58.75,49.75))
        assertNull(gpsWeatherPresentation(result,wrong,false,now))
        val met=requireNotNull(WeatherGpsCell.fromCoordinates(58.5,49.75))
        assertNull(gpsWeatherPresentation(result.copy(cell=met),met,false,now))
    }
}
