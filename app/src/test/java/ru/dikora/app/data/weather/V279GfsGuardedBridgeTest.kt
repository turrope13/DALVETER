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
class V279GfsGuardedBridgeTest {
    private val now=1798766465771L
    private fun fixture()=requireNotNull(javaClass.getResourceAsStream("/v273/gfs-kirov-horizon-envelope-v3.json")).bufferedReader(Charsets.UTF_8).use { it.readText() }
    private fun storage(): SharedPreferencesWeatherStorage {
        val ctx=ApplicationProvider.getApplicationContext<Context>()
        assertTrue(ctx.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME,Context.MODE_PRIVATE).edit().clear().commit())
        return SharedPreferencesWeatherStorage(ctx)
    }

    @Test fun explicitGfsBridgeCommitsActualPublicRegionWithoutMetImpersonation() {
        val store=storage()
        var calls=0
        val bridge=GfsRegionGatewayBridge(store,{ region,check ->
            assertEquals("RU-KIR",region);check();calls++
            WeatherGatewayHttpResult.Ok(fixture())
        },{now})
        val result=bridge.refreshRegion("RU-KIR",{true},{true})
        assertTrue("V279_GFS_GUARDED_BRIDGE",result is WeatherUiState.FreshOnline)
        assertEquals(1,calls)
        val f=(result as WeatherUiState.FreshOnline).forecast
        assertEquals(GFS_SOURCE_NAME,f.sourceName)
        assertNotNull(f.gfsCache)
        assertNull(f.metCache)
        val snapshot=store.load() as WeatherLoadResult.Success
        assertEquals(f,snapshot.forecasts.single())
        assertTrue(readOfflineWeatherRegion(store,"RU-KIR",now) is WeatherUiState.ValidCache)
        assertTrue(bridge.refreshRegion("RU-KIR",{true},{true}) is WeatherUiState.ValidCache)
        assertEquals(1,calls)
    }
}
