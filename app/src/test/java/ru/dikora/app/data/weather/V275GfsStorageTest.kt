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
class V275GfsStorageTest {
    @Test fun roundTripPreservesGfsMetadataAndExistingMetCacheWithoutCoordinateSubstitution() {
        val ctx=ApplicationProvider.getApplicationContext<Context>()
        assertTrue(ctx.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME,Context.MODE_PRIVATE).edit().clear().commit())
        val gfsRaw=requireNotNull(javaClass.getResourceAsStream("/v273/gfs-kirov-horizon-envelope-v3.json")).bufferedReader(Charsets.UTF_8).use { it.readText() }
        val metRaw=requireNotNull(javaClass.getResourceAsStream("/v148/gateway-kolomna-envelope.json")).bufferedReader(Charsets.UTF_8).use { it.readText() }
        val gfs=GfsGatewayDecoder.decode("RU-KIR",gfsRaw,1798766465771L)
        val met=WeatherGatewayDecoder.decode("RU-MOS",metRaw,1798710120000L).forecast
        val kir=MetRegionCenters.find("RU-KIR")!!.location()
        val mos=MetRegionCenters.find("RU-MOS")!!.location()
        val storage=SharedPreferencesWeatherStorage(ctx)
        val written=storage.update { WeatherSnapshot(locations=listOf(kir,mos),forecasts=listOf(gfs,met)) }
        assertTrue("GFS and existing MET write: $written",written is WeatherWriteResult.Updated)
        val before=SharedPreferencesWeatherStorage(ctx).load() as WeatherLoadResult.Success
        assertEquals(gfs,before.forecasts.first { it.locationId==kir.id })
        assertEquals(met,before.forecasts.first { it.locationId==mos.id })
        assertTrue(storage.update { it.copy(forecasts=listOf(gfs.copy(gfsCache=null),met)) } is WeatherWriteResult.Failure)
        assertTrue(storage.update { it.copy(locations=listOf(kir.copy(latitude=kir.latitude!!+0.25),mos)) } is WeatherWriteResult.Failure)
        assertEquals(before,SharedPreferencesWeatherStorage(ctx).load())
    }
}
