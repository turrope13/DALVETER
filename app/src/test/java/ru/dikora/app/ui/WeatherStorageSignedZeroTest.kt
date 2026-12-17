package ru.dikora.app.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.weather.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WeatherStorageSignedZeroTest {
    @Test fun observationZeroWriteIsConfirmed() {
        val store = SharedPreferencesWeatherStorage(ApplicationProvider.getApplicationContext<Context>())
        val row = WeatherObservation(id = "zero-fixture", temperatureC = -0.0, feelsLikeC = -0.5)
        val write = store.update { it.copy(observations = listOf(row)) }
        val reloaded = (store.load() as WeatherLoadResult.Success).observations.single()
        assertEquals(0.0, reloaded.temperatureC)
        assertEquals(-0.5, reloaded.feelsLikeC)
        assertTrue("A successfully persisted zero must produce a confirmed receipt: $write", write is WeatherWriteResult.Updated)
        assertEquals(reloaded, (write as WeatherWriteResult.Updated).snapshot.observations.single())
    }

    @Test fun unchangedPositiveZeroIsConfirmed() {
        val store = SharedPreferencesWeatherStorage(ApplicationProvider.getApplicationContext<Context>())
        val row = WeatherObservation(id = "positive-zero", temperatureC = 0.0)
        assertTrue(store.update { it.copy(observations = listOf(row)) } is WeatherWriteResult.Updated)
        assertEquals(row, (store.load() as WeatherLoadResult.Success).observations.single())
    }
}
