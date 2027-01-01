package ru.dikora.app.data.backup

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Synthetic local preferences prove the exporter never accesses disposable GPS forecast stores. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class V378BackupGpsCacheExclusionTest {
    @Test fun archiveDoesNotReadOrContainEitherGpsForecastCache() = runBlocking {
        val ctx=ApplicationProvider.getApplicationContext<Context>()
        val metName="dikora_weather_gps_forecast"
        val gfsName="dikora_weather_gfs_gps_forecast"
        val markers=mapOf(metName to "SYNTHETIC_MET_GPS_NEVER_EXPORT", gfsName to "SYNTHETIC_GFS_GPS_NEVER_EXPORT")
        markers.forEach { (name,value) -> assertTrue(ctx.getSharedPreferences(name,Context.MODE_PRIVATE).edit().putString("weather_v1",value).commit()) }
        val safe=object:ContextWrapper(ctx) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name:String,mode:Int):SharedPreferences {
                check(name !in markers) { "Disposable GPS cache must not be read by archive export" }
                return super.getSharedPreferences(name,mode)
            }
        }
        try {
            val manager=BackupArchiveManager(safe)
            val plan=manager.prepare()
            val out=ByteArrayOutputStream()
            manager.write(out,plan)
            assertTrue(out.size()>0)
            ZipInputStream(ByteArrayInputStream(out.toByteArray())).use { zip ->
                while(true) {
                    val entry=zip.nextEntry ?: break
                    if(entry.name.endsWith(".json")) {
                        val json=zip.readBytes().toString(Charsets.UTF_8)
                        markers.forEach { (name,value) ->
                            assertFalse(json.contains(name)); assertFalse(json.contains(value))
                        }
                    }
                    zip.closeEntry()
                }
            }
            markers.forEach { (name,value) ->
                assertEquals(value,ctx.getSharedPreferences(name,Context.MODE_PRIVATE).getString("weather_v1",null))
            }
        } finally {
            markers.keys.forEach { ctx.getSharedPreferences(it,Context.MODE_PRIVATE).edit().remove("weather_v1").commit() }
        }
    }
}
