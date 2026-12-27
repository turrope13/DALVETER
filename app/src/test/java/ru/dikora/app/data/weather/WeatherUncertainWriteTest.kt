package ru.dikora.app.data.weather

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WeatherUncertainWriteTest {
    @Test fun failedCommitCannotAuthorizePhotoDeletionOrAnotherWriter() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val backing = app.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        assertTrue(backing.edit().clear().commit())
        val photos = WeatherPhotoStore(app)
        val good = WeatherRepository(SharedPreferencesWeatherStorage(app), photos)
        val file = photos.file("uncertain.jpg")
        file.parentFile!!.mkdirs()
        file.writeBytes(byteArrayOf(1))
        try {
            val row = WeatherObservation(locationName = "А", temperatureC = 1.0, photoFileName = file.name)
            assertTrue(good.saveObservation(row) is WeatherWriteResult.Updated)
            val bad = object : SharedPreferences by backing {
                override fun edit(): SharedPreferences.Editor {
                    val editor = backing.edit()
                    return object : SharedPreferences.Editor by editor {
                        override fun putString(key: String?, value: String?): SharedPreferences.Editor {
                            editor.putString(key, value)
                            return this
                        }
                        override fun commit(): Boolean {
                            editor.commit() // Simulate visible new memory state despite ambiguous disk result.
                            return false
                        }
                    }
                }
            }
            val failing = object : ContextWrapper(app) {
                override fun getApplicationContext(): Context = this
                override fun getSharedPreferences(name: String, mode: Int) = bad
            }
            val writer = WeatherRepository(SharedPreferencesWeatherStorage(failing), photos)
            val result = writer.deleteObservation(row.id) as WeatherWriteResult.Failure
            assertTrue(result.uncertain)
            assertFalse(good.discardPhoto(file.name))
            assertTrue(file.isFile)
            assertTrue(good.saveNamedPlace("Б") is WeatherWriteResult.Failure)
        } finally {
            file.delete()
        }
    }
}
