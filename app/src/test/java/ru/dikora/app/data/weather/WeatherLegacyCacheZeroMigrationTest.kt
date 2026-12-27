package ru.dikora.app.data.weather

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A schema-v1 fixture independent of the current writer; all data is synthetic. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WeatherLegacyCacheZeroMigrationTest {
    private val now = 1_700_000_000_000L

    @Test fun signedZeroLegacyCacheAllowsUnrelatedFavoriteWriteWithoutLoss() = exercise("-0.0", "signed")
    @Test fun positiveZeroLegacyCacheKeepsOrdinaryFieldsAndFavoriteWrite() = exercise("0.0", "positive")

    private fun exercise(zeroLiteral: String, kind: String) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val raw = """
            {
              "schemaVersion":1,
              "locations":[{"id":"legacy-zero","name":"Синтетическое место","latitude":$zeroLiteral,"longitude":1.25,
                            "isFavorite":false,"lastUsedAt":$now}],
              "observations":[{"id":"legacy-observation","observedAt":$now,"locationName":"Синтетическое место",
                               "temperatureC":3.5,"comment":"Синтетическая старая запись","isFavorite":false,
                               "createdAt":$now,"updatedAt":$now}],
              "forecasts":[{"locationId":"legacy-zero","fetchedAt":${now-1000},"validUntil":${now+60_000},
                            "sourceName":"Синтетический старый кэш","attribution":"Без сети",
                            "hourly":[{"time":$now,"temperatureC":$zeroLiteral,"precipitationMm":$zeroLiteral,"windSpeedMps":2.5}],
                            "daily":[]}]
            }
        """.trimIndent()
        assertTrue(prefs.edit().clear().putString("weather_v1",raw).commit())
        val store = SharedPreferencesWeatherStorage(context)
        val repository = WeatherRepository(store,WeatherPhotoStore(context),forecastClock={now})
        val before = store.load() as WeatherLoadResult.Success
        val place = before.locations.single()
        val point = before.forecasts.single().hourly.single()
        assertFalse(place.isFavorite)
        assertTrue(isZero(place.latitude)&&isZero(point.temperatureC)&&isZero(point.precipitationMm))
        assertEquals(1.25,place.longitude)
        assertEquals(2.5,point.windSpeedMps)
        assertNull(point.precipitationNext6hMm)
        assertEquals(3.5,before.observations.single().temperatureC)
        assertTrue(repository.forecastProvider is NotConfiguredWeatherProvider)
        val cached = repository.readStoredForecast(place) as WeatherForecastResult.Available
        assertTrue(cached.fromCache)
        assertEquals(before.forecasts.single(),cached.forecast)
        val signedCount = listOf(place.latitude,point.temperatureC,point.precipitationMm).count {
            it!=null && java.lang.Double.doubleToRawLongBits(it)==Long.MIN_VALUE
        }
        val write = repository.setLocationFavorite(place.id,true,expected=place)
        val after = store.load() as WeatherLoadResult.Success
        val afterPlace = after.locations.single()
        val afterPoint = after.forecasts.single().hourly.single()
        val logicalPreserved = isZero(afterPlace.latitude)&&isZero(afterPoint.temperatureC)&&isZero(afterPoint.precipitationMm)&&
            afterPlace.copy(latitude=0.0,isFavorite=false)==place.copy(latitude=0.0)&&
            after.forecasts.single().copy(hourly=listOf(afterPoint.copy(temperatureC=0.0,precipitationMm=0.0)))==
                before.forecasts.single().copy(hourly=listOf(point.copy(temperatureC=0.0,precipitationMm=0.0)))&&
            after.observations==before.observations && afterPoint.precipitationNext6hMm==null
        val confirmed = write is WeatherWriteResult.Updated
        val favoritePersisted = afterPlace.isFavorite
        val rawUnchanged = prefs.getString("weather_v1",null)==raw
        val preflightDenied = write is WeatherWriteResult.Failure && !write.uncertain &&
            write.message=="Не удалось проверить данные WEATHER до записи. Исходные данные сохранены."
        if (!confirmed) assertTrue("An unconfirmed write must preserve the old bytes",rawUnchanged)
        if (confirmed) {
            assertEquals(after.locations,(write as WeatherWriteResult.Updated).snapshot.locations)
            assertFalse(rawUnchanged)
        }
        println("WEATHER_LEGACY_ZERO_MIGRATION case=$kind signedCount=$signedCount confirmed=$confirmed favorite=$favoritePersisted logicalPreserved=$logicalPreserved rawUnchanged=$rawUnchanged preflightDenied=$preflightDenied")
        assertTrue("WEATHER_LEGACY_ZERO_WRITE_REQUIRED case=$kind confirmed=$confirmed favorite=$favoritePersisted logicalPreserved=$logicalPreserved rawUnchanged=$rawUnchanged preflightDenied=$preflightDenied",
            confirmed&&favoritePersisted&&logicalPreserved)
    }

    private fun isZero(value: Double?): Boolean = value!=null && value==0.0
}
