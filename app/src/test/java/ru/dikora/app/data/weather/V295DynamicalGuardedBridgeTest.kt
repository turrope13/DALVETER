package ru.dikora.app.data.weather

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class)
class V295DynamicalGuardedBridgeTest {
    private val now=1798769430143L
    /** The historical public model values are unchanged; only the transport's fixed public query ID is substituted. */
    private fun fixture()=requireNotNull(javaClass.getResourceAsStream("/v286/gfs-point-kirov-v285.json"))
        .bufferedReader(Charsets.UTF_8).use { it.readText() }
        .replace("DALVETER_PUBLIC_KIROV_MODEL_COMPARISON","DALVETER_REGION_RU-KIR")
    private fun storage(): SharedPreferencesWeatherStorage {
        val ctx=ApplicationProvider.getApplicationContext<Context>()
        assertTrue(ctx.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME,Context.MODE_PRIVATE).edit().clear().commit())
        return SharedPreferencesWeatherStorage(ctx)
    }

    @Test fun directPointReceiptUsesGuardedRegionCacheAndNoExtraRequest() {
        val store=storage()
        var calls=0
        val bridge=WeatherGatewayRepositoryBridge.forDynamicalPoint(store,{region,check ->
            assertEquals("RU-KIR",region);check();calls++
            WeatherGatewayHttpResult.Ok(fixture())
        },{now})
        val result=bridge.refreshRegion("RU-KIR",{true},{true})
        assertTrue("V295_DIRECT_GUARDED_RECEIPT",result is WeatherUiState.FreshOnline)
        result as WeatherUiState.FreshOnline
        assertEquals(1798740000000L,result.sourceTimeMs)
        assertEquals("NOAA GFS · dynamical.org",result.forecast.sourceName)
        assertNotNull(result.forecast.gfsCache)
        assertNull(result.forecast.metCache)
        assertEquals(result.forecast,(store.load() as WeatherLoadResult.Success).forecasts.single())
        assertTrue(readOfflineWeatherRegion(store,"RU-KIR",now) is WeatherUiState.ValidCache)
        assertTrue(bridge.refreshRegion("RU-KIR",{false},{true}) is WeatherUiState.ValidCache)
        assertEquals(1,calls)
    }

    @Test fun directPointNeverWritesAfterRevocationOrRegionSwitch() {
        val store=storage()
        var granted=false
        var selected=true
        var calls=0
        val bridge=WeatherGatewayRepositoryBridge.forDynamicalPoint(store,{_,check ->
            check();calls++;granted=false
            WeatherGatewayHttpResult.Ok(fixture())
        },{now})
        assertTrue(bridge.refreshRegion("RU-KIR",{granted},{selected}) is WeatherUiState.NoConsent)
        assertEquals(0,calls)
        granted=true
        assertTrue(bridge.refreshRegion("RU-KIR",{granted},{selected}) is WeatherUiState.NoConsent)
        assertEquals(1,calls)
        assertTrue((store.load() as WeatherLoadResult.Success).forecasts.isEmpty())
        val changed=WeatherGatewayRepositoryBridge.forDynamicalPoint(store,{_,check ->
            check();selected=false
            WeatherGatewayHttpResult.Ok(fixture())
        },{now})
        assertTrue(changed.refreshRegion("RU-KIR",{true},{selected}) is WeatherUiState.ChangedLocationPending)
        assertTrue((store.load() as WeatherLoadResult.Success).forecasts.isEmpty())
    }

    @Test fun directPointCannotSubstituteAnotherRegionOrPassThroughMetRoute() {
        val store=storage()
        val met=WeatherGatewayRepositoryBridge(store,{_,check -> check();WeatherGatewayHttpResult.Ok(fixture()) },{now})
        assertTrue(met.refreshRegion("RU-KIR",{true},{true}) is WeatherUiState.InvalidSchema)
        val direct=WeatherGatewayRepositoryBridge.forDynamicalPoint(store,{_,check -> check();WeatherGatewayHttpResult.Ok(fixture()) },{now})
        assertTrue(direct.refreshRegion("RU-PRI",{true},{true}) is WeatherUiState.InvalidSchema)
        assertTrue((store.load() as WeatherLoadResult.Success).forecasts.isEmpty())
    }
}
