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
class V281GfsPreparationTest {
    private val now=1798766465771L
    private fun storage(): SharedPreferencesWeatherStorage {
        val ctx=ApplicationProvider.getApplicationContext<Context>()
        assertTrue(ctx.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME,Context.MODE_PRIVATE).edit().clear().commit())
        return SharedPreferencesWeatherStorage(ctx)
    }
    private fun fixture()=requireNotNull(javaClass.getResourceAsStream("/v273/gfs-kirov-horizon-envelope-v3.json")).bufferedReader(Charsets.UTF_8).use { it.readText() }

    @Test fun queuedPublicRegionIsPreparingNotErrorOrInventedData() {
        val store=storage()
        val bridge=GfsRegionGatewayBridge(store,{region,check ->
            assertEquals("RU-KIR",region);check()
            WeatherGatewayHttpResult.Unavailable(202)
        },{now})
        val result=bridge.refreshRegion("RU-KIR",{true},{true})
        assertTrue("V281_GFS_PREPARING",result is WeatherUiState.Loading)
        assertTrue((store.load() as WeatherLoadResult.Success).forecasts.isEmpty())
    }

    @Test fun consentAndSelectionRemainGuardedForGfs() {
        val store=storage()
        var granted=false
        var selected=true
        var calls=0
        val bridge=GfsRegionGatewayBridge(store,{_,check ->
            check();calls++;granted=false
            WeatherGatewayHttpResult.Ok(fixture())
        },{now})
        assertTrue(bridge.refreshRegion("RU-KIR",{granted},{selected}) is WeatherUiState.NoConsent)
        assertEquals(0,calls)
        granted=true
        assertTrue(bridge.refreshRegion("RU-KIR",{granted},{selected}) is WeatherUiState.NoConsent)
        assertEquals(1,calls)
        assertTrue((store.load() as WeatherLoadResult.Success).forecasts.isEmpty())
        granted=true
        selected=false
        assertTrue(bridge.refreshRegion("RU-KIR",{granted},{selected}) is WeatherUiState.ChangedLocationPending)
        assertEquals(1,calls)
        val changed=GfsRegionGatewayBridge(store,{_,check ->
            check();selected=false
            WeatherGatewayHttpResult.Ok(fixture())
        },{now})
        selected=true
        assertTrue(changed.refreshRegion("RU-KIR",{true},{selected}) is WeatherUiState.ChangedLocationPending)
        assertTrue((store.load() as WeatherLoadResult.Success).forecasts.isEmpty())
    }

    @Test fun metAndGfsSchemasDoNotCrossAndWrongRegionCannotPersist() {
        val store=storage()
        val met=WeatherGatewayRepositoryBridge(store,{_,check -> check();WeatherGatewayHttpResult.Ok(fixture()) },{now})
        assertTrue(met.refreshRegion("RU-KIR",{true},{true}) is WeatherUiState.InvalidSchema)
        val gfs=GfsRegionGatewayBridge(store,{_,check -> check();WeatherGatewayHttpResult.Ok(fixture()) },{now})
        assertTrue(gfs.refreshRegion("RU-PRI",{true},{true}) is WeatherUiState.InvalidSchema)
        assertTrue((store.load() as WeatherLoadResult.Success).forecasts.isEmpty())
    }
}
