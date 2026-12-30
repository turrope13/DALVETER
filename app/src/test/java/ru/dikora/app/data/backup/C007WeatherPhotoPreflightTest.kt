package ru.dikora.app.data.backup

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import java.io.File
import java.nio.file.Files
import java.util.Base64
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import ru.dikora.app.data.weather.*

/** Internal preflight only. Real test-owned preferences/media; public restore remains untouched. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class C007WeatherPhotoPreflightTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val jpeg = Base64.getDecoder().decode(
        "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAcFBQYFBAcGBgYIBwcICxILCwoKCxYPEA0SGhYbGhkWGRgcICgiHB4mHhgZIzAkJiorLS4tGyIyNTEsNSgsLSz/2wBDAQcICAsJCxULCxUsHRkdLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCz/wAARCAADAAMDASIAAhEBAxEB/8QAFQABAQAAAAAAAAAAAAAAAAAAAAf/xAAUEAEAAAAAAAAAAAAAAAAAAAAA/8QAFAEBAAAAAAAAAAAAAAAAAAAABf/EABQRAQAAAAAAAAAAAAAAAAAAAAD/2gAMAwEAAhEDEQA/AI+AXGP/2Q=="
    )
    private val otherJpeg = Base64.getDecoder().decode(
        "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAcFBQYFBAcGBgYIBwcICxILCwoKCxYPEA0SGhYbGhkWGRgcICgiHB4mHhgZIzAkJiorLS4tGyIyNTEsNSgsLSz/2wBDAQcICAsJCxULCxUsHRkdLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCz/wAARCAADAAMDASIAAhEBAxEB/8QAFQABAQAAAAAAAAAAAAAAAAAAAAb/xAAUEAEAAAAAAAAAAAAAAAAAAAAA/8QAFQEBAQAAAAAAAAAAAAAAAAAABAX/xAAUEQEAAAAAAAAAAAAAAAAAAAAA/9oADAMBAAIRAxEAPwCJART3/9k="
    )

    private inner class Fixture(private val initialBytes: ByteArray = jpeg) {
        val token = UUID.randomUUID().toString()
        val root = Files.createTempDirectory(context.cacheDir.toPath(), "c007-preflight-").toFile()
        val files = File(root, "files").apply { check(mkdir()) }
        val cache = File(root, "cache").apply { check(mkdir()) }
        val noBackup = File(root, "no_backup").apply { check(mkdir()) }
        val photos = File(files, "weather/photos").apply { check(mkdirs()) }
        val ownedPhoto = File(photos, "owned-$token.jpg").apply { writeBytes(initialBytes) }
        val prefix = "c007_preflight_${token}_"
        val names = linkedSetOf<String>()
        var armed = false
        var prefAccesses = 0
        var fileAccesses = 0
        var edits = 0
        fun prefs(name: String): SharedPreferences = context.getSharedPreferences(prefix + name, Context.MODE_PRIVATE)
        val sandbox = object : ContextWrapper(context) {
            override fun getApplicationContext(): Context = this
            override fun getApplicationInfo(): ApplicationInfo = ApplicationInfo(super.getApplicationInfo()).apply { dataDir = root.path }
            override fun getDataDir(): File = root
            override fun getFilesDir(): File {
                if (armed) fileAccesses++
                return files
            }
            override fun getCacheDir(): File = cache
            override fun getNoBackupFilesDir(): File = noBackup
            override fun getDatabasePath(name: String): File = error("No database admitted by WEATHER subset")
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                require(name.matches(Regex("[A-Za-z0-9_.-]+")) && name != "." && name != "..")
                names.add(name)
                val pref = prefs(name)
                if (!armed) return pref
                prefAccesses++
                return object : SharedPreferences by pref {
                    override fun edit(): SharedPreferences.Editor {
                        edits++
                        return pref.edit()
                    }
                }
            }
        }
        val originalObservation = WeatherObservation(id = "owned", observedAt = 1000L,
            locationName = "Original synthetic weather station", temperatureC = 5.0,
            photoFileName = ownedPhoto.name, createdAt = 1000L, updatedAt = 1000L)
        val originalSnapshot = WeatherSnapshot(observations = listOf(originalObservation))
        val store = SharedPreferencesWeatherStorage(sandbox)
        val manager = BackupArchiveManager(sandbox) { error("WEATHER subset must not open Room") }
        val originalPrefs: Map<String, Map<String, *>>

        init {
            assertTrue(store.update { originalSnapshot } is WeatherWriteResult.Updated)
            originalPrefs = names.associateWith { prefs(it).all.toMap() }
        }

        fun arm() {
            prefAccesses = 0; fileAccesses = 0; edits = 0; armed = true
        }

        fun assertUntouched() {
            assertFalse(armed)
            val loaded = store.load() as WeatherLoadResult.Success
            assertEquals(originalSnapshot, WeatherSnapshot(loaded.locations, loaded.observations, loaded.forecasts))
            for ((name, value) in originalPrefs) assertEquals(value, prefs(name).all.toMap())
            assertTrue(names.filterNot { it in originalPrefs }.all { prefs(it).all.isEmpty() })
            assertArrayEquals(initialBytes, ownedPhoto.readBytes())
            assertEquals(setOf(ownedPhoto.name), photos.list().orEmpty().toSet())
            assertFalse(File(files, "journal_photos").exists())
        }

        fun close() {
            armed = false
            for (name in names) {
                assertTrue(prefs(name).edit().clear().commit())
                context.deleteSharedPreferences(prefix + name)
            }
            assertTrue(root.deleteRecursively())
        }
    }

    private fun payload(id: String, photo: String?): Map<String, String> {
        val row = JSONObject().put("id", id).put("locationName", "Incoming synthetic weather station")
            .put("temperatureC", 6.0).put("kind", "MANUAL").put("observedAt", 1000L)
            .put("createdAt", 1000L).put("updatedAt", 2000L)
            .put("photoFileName", photo ?: JSONObject.NULL)
        val snapshot = JSONObject().put("observations", JSONArray().put(row))
            .put("locations", JSONArray()).put("forecasts", JSONArray())
        val wrapper = JSONObject().put("type", "string").put("value", snapshot.toString())
        return mapOf("data/weather.json" to JSONObject().put("schemaVersion", 1)
            .put("stores", JSONObject().put("dikora_weather", JSONObject().put("weather_v1", wrapper))).toString())
    }

    @Test fun canonicalWeatherMediaMergeRejectedBeforeAccess() = runBlocking {
        rejectCanonical(BackupRestoreMode.MERGE_ADD_NEW)
    }
    @Test fun canonicalWeatherMediaReplaceRejectedBeforeAccess() = runBlocking {
        rejectCanonical(BackupRestoreMode.FULL_REPLACE)
    }
    @Test fun danglingWeatherReferenceMergeRejectedWithoutWrites() = runBlocking {
        rejectDangling(BackupRestoreMode.MERGE_ADD_NEW)
    }
    @Test fun danglingWeatherReferenceReplaceRejectedWithoutWrites() = runBlocking {
        rejectDangling(BackupRestoreMode.FULL_REPLACE)
    }

    private suspend fun rejectCanonical(mode: BackupRestoreMode) {
        val f = Fixture()
        try {
            fun segment(s: String) = Base64.getUrlEncoder().withoutPadding().encodeToString(s.toByteArray())
            val paths = mapOf(
                "canonical" to "media/photos/weather/${segment("incoming")}/${segment("incoming")}.jpg",
                "mixedCase" to "media/photos/WeAtHeR/would-write.jpg",
                "nestedUpper" to "media/photos/WEATHER/owner/would-write.jpg",
                "legacyFlat" to "media/photos/WEATHER/would-write.jpg"
            )
            for ((case, path) in paths) {
                // Add an unrelated legacy write ahead of WEATHER to verify preflight ordering.
                rejected(f, mode, case, payload("incoming", null),
                    listOf("media/photos/JOURNAL/unrelated.jpg" to otherJpeg, path to otherJpeg), 0)
            }
        } finally { f.close() }
    }

    private suspend fun rejectDangling(mode: BackupRestoreMode) {
        val f = Fixture()
        try {
            // Same ID but a missing different reference cannot replace local metadata.
            rejected(f, mode, "missing", payload("owned", "missing.jpg"), emptyList(), 1)
            // Mere existence of another owner's filename cannot attach it to a new ID.
            rejected(f, mode, "foreignOwner", payload("incoming", f.ownedPhoto.name), emptyList(), 1)
        } finally { f.close() }
    }

    @Test fun sameIdAndExistingVerifiedReferenceCanRestoreMetadataWithoutMediaWrite() = runBlocking {
        val f = Fixture()
        try {
            f.arm()
            val outcome = f.manager.applyPayload(payload("owned", f.ownedPhoto.name), emptyList(),
                BackupRestoreMode.FULL_REPLACE, null)
            f.armed = false
            assertEquals(BackupRestoreExecutionStatus.SUCCESS, outcome.status)
            assertEquals(1, outcome.weatherObservationsRestored)
            assertEquals(0, outcome.photosRestored)
            val row = (f.store.load() as WeatherLoadResult.Success).observations.single()
            assertEquals("owned", row.id)
            assertEquals("Incoming synthetic weather station", row.locationName)
            assertEquals(6.0, requireNotNull(row.temperatureC), 0.0)
            assertEquals(f.ownedPhoto.name, row.photoFileName)
            assertArrayEquals(jpeg, f.ownedPhoto.readBytes())
            assertEquals(setOf(f.ownedPhoto.name), f.photos.list().orEmpty().toSet())
            println("C007_WEATHER_RETAINED sameOwner=1 bytesSame=1 photosRestored=0")
        } finally { f.close() }
    }

    @Test fun sameOwnerWithTruncatedJpegCannotRestoreMetadata() = runBlocking {
        // Full header/dimensions remain intact but EOI is missing.
        val f = Fixture(jpeg.copyOf(jpeg.size - 2))
        try {
            rejected(f, BackupRestoreMode.FULL_REPLACE, "truncatedLocal", payload("owned", f.ownedPhoto.name),
                emptyList(), 1)
        } finally { f.close() }
    }

    private suspend fun rejected(f: Fixture, mode: BackupRestoreMode, case: String,
        json: Map<String, String>, media: List<Pair<String, ByteArray>>, expectedReads: Int) {
        f.arm()
        val result = f.manager.applyPayload(json, media, mode, "synthetic-weather-preimage")
        f.armed = false
        assertEquals(BackupRestoreExecutionStatus.FAILED, result.status)
        assertEquals(mode, result.mode)
        assertEquals("synthetic-weather-preimage", result.preRestoreBackupPath)
        assertEquals("WEATHER_PHOTO_RESTORE_UNSUPPORTED: Восстановление фотографий погоды пока не подтверждено. Данные не изменены.", result.errorMessage)
        assertTrue(result.warnings.isEmpty())
        assertEquals(0, result.weatherObservationsRestored)
        assertEquals(0, result.weatherLocationsRestored)
        assertEquals(0, result.photosRestored)
        assertEquals(expectedReads, f.prefAccesses)
        assertEquals(expectedReads, f.fileAccesses)
        assertEquals(0, f.edits)
        f.assertUntouched()
        println("C007_WEATHER_PREFLIGHT mode=$mode case=$case failed=1 prefAccesses=$expectedReads fileAccesses=$expectedReads edits=0 unchanged=1")
    }
}
