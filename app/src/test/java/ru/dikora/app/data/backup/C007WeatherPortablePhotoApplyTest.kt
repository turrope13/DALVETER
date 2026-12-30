package ru.dikora.app.data.backup

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.Base64
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import ru.dikora.app.data.weather.*

/** Real backup export + isolated internal WEATHER payload apply, synthetic data only. No public restore. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class C007WeatherPortablePhotoApplyTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val jpeg = Base64.getDecoder().decode(
        "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAcFBQYFBAcGBgYIBwcICxILCwoKCxYPEA0SGhYbGhkWGRgcICgiHB4mHhgZIzAkJiorLS4tGyIyNTEsNSgsLSz/2wBDAQcICAsJCxULCxUsHRkdLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCz/wAARCAADAAMDASIAAhEBAxEB/8QAFQABAQAAAAAAAAAAAAAAAAAAAAf/xAAUEAEAAAAAAAAAAAAAAAAAAAAA/8QAFAEBAAAAAAAAAAAAAAAAAAAABf/EABQRAQAAAAAAAAAAAAAAAAAAAAD/2gAMAwEAAhEDEQA/AI+AXGP/2Q=="
    )
    private val targetJpeg = Base64.getDecoder().decode(
        "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAcFBQYFBAcGBgYIBwcICxILCwoKCxYPEA0SGhYbGhkWGRgcICgiHB4mHhgZIzAkJiorLS4tGyIyNTEsNSgsLSz/2wBDAQcICAsJCxULCxUsHRkdLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCz/wAARCAADAAMDASIAAhEBAxEB/8QAFQABAQAAAAAAAAAAAAAAAAAAAAb/xAAUEAEAAAAAAAAAAAAAAAAAAAAA/8QAFQEBAQAAAAAAAAAAAAAAAAAABAX/xAAUEQEAAAAAAAAAAAAAAAAAAAAA/9oADAMBAAIRAxEAPwCJART3/9k="
    )

    private fun observation(id: String, photo: String?) = WeatherObservation(
        id = id, observedAt = 1000L, locationName = "Synthetic weather station",
        temperatureC = 5.0, comment = "Synthetic manual observation",
        photoFileName = photo, createdAt = 1000L, updatedAt = 1000L
    )

    @Test fun metadataOnlyWeatherExportCanApplyToIndependentStore() = runBlocking {
        exercise(photo = false)
    }

    @Test fun canonicalWeatherPhotoRestoreCannotReportDanglingSuccess() = runBlocking {
        exercise(photo = true)
    }

    private suspend fun exercise(photo: Boolean) {
        val token = UUID.randomUUID().toString()
        val sourcePrefs = context.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val sourceStore = SharedPreferencesWeatherStorage(context)
        val sourcePhotoDir = File(context.filesDir, "weather/photos")
        assertTrue(sourcePhotoDir.isDirectory || sourcePhotoDir.mkdirs())
        val sourceFile = File(sourcePhotoDir, "source-$token.jpg")
        assertFalse(sourceFile.exists())
        val sourceObservation = observation("source-weather", if (photo) sourceFile.name else null)
        val root = Files.createTempDirectory(context.cacheDir.toPath(), "c007-weather-target-").toFile()
        val targetFiles = File(root, "files").apply { check(mkdir()) }
        val targetCache = File(root, "cache").apply { check(mkdir()) }
        val targetNoBackup = File(root, "no_backup").apply { check(mkdir()) }
        val targetPhotoDir = File(targetFiles, "weather/photos").apply { check(mkdirs()) }
        val existingPhoto = File(targetPhotoDir, "existing-$token.jpg")
        existingPhoto.writeBytes(targetJpeg)
        val names = linkedSetOf<String>()
        val prefix = "c007_target_${token}_"
        val targetContext = object : ContextWrapper(context) {
            override fun getApplicationContext(): Context = this
            override fun getApplicationInfo(): ApplicationInfo = ApplicationInfo(super.getApplicationInfo()).apply { dataDir = root.path }
            override fun getDataDir(): File = root
            override fun getFilesDir(): File = targetFiles
            override fun getCacheDir(): File = targetCache
            override fun getNoBackupFilesDir(): File = targetNoBackup
            override fun getDatabasePath(name: String): File = error("No target database may be opened by WEATHER subset")
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                require(name.matches(Regex("[A-Za-z0-9_.-]+")) && name != "." && name != "..")
                names.add(name)
                return super.getSharedPreferences(prefix + name, mode)
            }
        }
        try {
            assertTrue(sourcePrefs.edit().clear().commit())
            if (photo) sourceFile.writeBytes(jpeg)
            assertTrue(sourceStore.update { WeatherSnapshot(observations = listOf(sourceObservation)) } is WeatherWriteResult.Updated)
            val sourceBefore = requireNotNull(sourcePrefs.getString("weather_v1", null))
            val sourceManager = BackupArchiveManager(context)
            val plan = sourceManager.prepare()
            val photoSources = plan.sources.filter { it.module == "WEATHER" && it.mediaKind == "photo" }
            fun segment(value: String) = Base64.getUrlEncoder().withoutPadding().encodeToString(value.toByteArray())
            val expectedPath = "media/photos/weather/${segment(sourceObservation.id)}/${segment(sourceObservation.id)}.jpg"
            if (photo) {
                val entry = photoSources.single()
                assertEquals(expectedPath, entry.path)
                assertEquals(sourceObservation.id, entry.ownerRecordId)
                assertEquals(sourceObservation.id, entry.mediaId)
                assertEquals(sourceFile.name, entry.localReference)
            } else assertTrue(photoSources.isEmpty())
            val output = ByteArrayOutputStream()
            sourceManager.write(output, plan)
            val archive = output.toByteArray()
            val report = sourceManager.validate(ByteArrayInputStream(archive))
            assertTrue("Actual archive validation failed: ${report.errors}", report.status in setOf(
                BackupValidationStatus.VALID, BackupValidationStatus.VALID_WITH_WARNINGS))
            assertEquals(BackupVerificationStatus.VALID, report.sha256Integrity)
            assertEquals(BackupVerificationStatus.VALID, report.mediaValidation)
            val (entries, media) = sourceManager.extractArchiveEntries(archive)
            val weatherJson = entries.getValue("data/weather.json")
            val weatherSnapshot = JSONObject(JSONObject(weatherJson).getJSONObject("stores").getJSONObject("dikora_weather")
                .getJSONObject("weather_v1").getString("value"))
            val exported = weatherSnapshot.getJSONArray("observations").getJSONObject(0)
            assertEquals(sourceObservation.id, exported.getString("id"))
            if (photo) assertEquals(sourceFile.name, exported.getString("photoFileName"))
            else assertTrue(exported.isNull("photoFileName"))
            val weatherMedia = media.filter { it.first.startsWith("media/photos/weather/") }
            if (photo) {
                assertEquals(expectedPath, weatherMedia.single().first)
                assertArrayEquals(jpeg, weatherMedia.single().second)
            } else assertTrue(weatherMedia.isEmpty())

            val targetStore = SharedPreferencesWeatherStorage(targetContext)
            val targetObservation = observation("target-weather", existingPhoto.name)
            val targetBefore = WeatherSnapshot(observations = listOf(targetObservation))
            assertTrue(targetStore.update { targetBefore } is WeatherWriteResult.Updated)
            val targetPrefs = targetContext.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
            val targetRaw = requireNotNull(targetPrefs.getString("weather_v1", null))
            val targetPrefsBefore = targetPrefs.all.toMap()
            val targetIncomingPhoto = File(targetPhotoDir, sourceFile.name)
            assertFalse(targetIncomingPhoto.exists())
            val targetManager = BackupArchiveManager(targetContext) { error("WEATHER subset must not open Room") }
            val result = targetManager.applyPayload(mapOf("data/weather.json" to weatherJson), weatherMedia,
                BackupRestoreMode.FULL_REPLACE, "synthetic-weather-preimage")
            val loaded = targetStore.load() as WeatherLoadResult.Success
            val after = WeatherSnapshot(loaded.locations, loaded.observations, loaded.forecasts)
            val unchanged = after == targetBefore && targetRaw == targetPrefs.getString("weather_v1", null) &&
                targetPrefsBefore == targetPrefs.all.toMap() &&
                existingPhoto.isFile && existingPhoto.readBytes().contentEquals(targetJpeg) &&
                targetPhotoDir.list().orEmpty().toSet() == setOf(existingPhoto.name)
            val referenceBytes = targetIncomingPhoto.isFile && targetIncomingPhoto.readBytes().contentEquals(jpeg)
            val referencePresent = after.observations.any { it.id == sourceObservation.id && it.photoFileName == sourceFile.name }
            val success = result.status == BackupRestoreExecutionStatus.SUCCESS
            println("C007_WEATHER_PORTABLE_APPLY photo=$photo archiveMedia=${weatherMedia.size} success=$success restoredObservations=${result.weatherObservationsRestored} restoredPhotos=${result.photosRestored} referencePresent=$referencePresent referenceBytes=$referenceBytes unchanged=$unchanged")
            assertEquals(sourceBefore, sourcePrefs.getString("weather_v1", null))
            if (photo) assertArrayEquals(jpeg, sourceFile.readBytes())
            if (!photo) {
                assertEquals(BackupRestoreExecutionStatus.SUCCESS, result.status)
                assertEquals(1, result.weatherObservationsRestored)
                assertEquals(0, result.photosRestored)
                assertEquals(WeatherSnapshot(observations = listOf(sourceObservation)), after)
            } else if (success) {
                assertEquals(WeatherSnapshot(observations = listOf(sourceObservation)), after)
                assertTrue("WEATHER_CANONICAL_PHOTO_DANGLING_SUCCESS", referenceBytes)
                assertEquals(1, result.weatherObservationsRestored)
                assertEquals(1, result.photosRestored)
            } else {
                // Until safe media/reference restoration exists, refusal must precede all writes.
                assertEquals(BackupRestoreExecutionStatus.FAILED, result.status)
                assertTrue("WEATHER photo-bearing apply cannot mutate target on refusal", unchanged)
                assertEquals(0, result.weatherObservationsRestored)
                assertEquals(0, result.photosRestored)
                assertFalse(result.errorMessage.isNullOrBlank())
            }
        } finally {
            assertTrue(sourcePrefs.edit().clear().commit())
            if (sourceFile.exists()) assertTrue(sourceFile.delete())
            for (name in names) {
                val pref = context.getSharedPreferences(prefix + name, Context.MODE_PRIVATE)
                assertTrue(pref.edit().clear().commit())
                context.deleteSharedPreferences(prefix + name)
            }
            assertTrue(root.deleteRecursively())
        }
    }
}
