package ru.dikora.app.data.backup

import android.content.Context
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import ru.dikora.app.data.community.CommunityDraft
import ru.dikora.app.data.community.CommunityProfile
import ru.dikora.app.data.community.CommunitySnapshot
import ru.dikora.app.data.community.CommunityWriteResult
import ru.dikora.app.data.community.SharedPreferencesCommunityStorage
import ru.dikora.app.data.weather.SharedPreferencesWeatherStorage
import ru.dikora.app.data.weather.WeatherObservation
import ru.dikora.app.data.weather.WeatherSnapshot
import ru.dikora.app.data.weather.WeatherWriteResult
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Base64

/** Exercises the public backup writer with test-owned local stores. No restore path is called. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupOptionalMediaNullBoundaryTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val weatherPrefs get() = context.getSharedPreferences(
        SharedPreferencesWeatherStorage.PREFERENCES_NAME, Context.MODE_PRIVATE
    )
    private val communityPrefs get() = context.getSharedPreferences(
        SharedPreferencesCommunityStorage.PREFERENCES_NAME, Context.MODE_PRIVATE
    )
    private val weatherStore get() = SharedPreferencesWeatherStorage(context)
    private val communityStore get() = SharedPreferencesCommunityStorage(context)

    @Before fun setUp() {
        assertTrue(weatherPrefs.edit().clear().commit())
        assertTrue(communityPrefs.edit().clear().commit())
    }

    @After fun tearDown() {
        weatherPrefs.edit().clear().commit()
        communityPrefs.edit().clear().commit()
    }

    @Test fun weatherExportKeepsObservationsWithoutPhotoAndIncludesTheActualPhoto() = runBlocking {
        val noPhoto = WeatherObservation(id = "weather-none", temperatureC = 12.5,
            comment = "Synthetic weather with no attachment", photoFileName = null)
        val directory = File(context.filesDir, "weather/photos")
        assertTrue(directory.isDirectory || directory.mkdirs())
        assertFalse(File(directory, "null").exists())
        val file = File(directory, "weather-export-fixture.jpg")
        val jpeg = Base64.getDecoder().decode(
            "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAYEBQYFBAYGBQYHBwYIChAKCgkJChQODwwQFxQYGBcUFhYaHSUfGhsjHBYWICwgIyYnKSopGR8tMC0oMCUoKSj/2wBDAQcHBwoIChMKChMoGhYaKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCj/wAARCAABAAEDASIAAhEBAxEB/8QAFQABAQAAAAAAAAAAAAAAAAAAAAb/xAAUEAEAAAAAAAAAAAAAAAAAAAAA/8QAFAEBAAAAAAAAAAAAAAAAAAAABv/EABQRAQAAAAAAAAAAAAAAAAAAAAD/2gAMAwEAAhEDEQA/AIMAiGH/2Q=="
        )
        val withPhoto = WeatherObservation(id = "weather-photo", photoFileName = file.name, temperatureC = 8.0)
        try {
            file.writeBytes(jpeg)
            assertTrue(weatherStore.update {
                WeatherSnapshot(observations = listOf(noPhoto, withPhoto))
            } is WeatherWriteResult.Updated)
            val before = requireNotNull(weatherPrefs.getString("weather_v1", null))
            val localRows = JSONObject(before).getJSONArray("observations")
            val local = (0 until localRows.length()).map(localRows::getJSONObject).single { it.getString("id") == noPhoto.id }
            assertTrue(local.has("photoFileName") && local.isNull("photoFileName"))

            val entries = exportSinglePhoto("WEATHER", withPhoto.id, file.name, jpeg)
            val snapshot = exportedSnapshot(entries, "weather", "dikora_weather", "weather_v1")
            val rows = snapshot.getJSONArray("observations")
            assertEquals(2, rows.length())
            val exportedNoPhoto = (0 until rows.length()).map(rows::getJSONObject).single { it.getString("id") == noPhoto.id }
            assertEquals(noPhoto.comment, exportedNoPhoto.getString("comment"))
            assertTrue(exportedNoPhoto.has("photoFileName") && exportedNoPhoto.isNull("photoFileName"))
            val exportedWithPhoto = (0 until rows.length()).map(rows::getJSONObject).single { it.getString("id") == withPhoto.id }
            assertEquals(file.name, exportedWithPhoto.getString("photoFileName"))
            assertEquals(before, weatherPrefs.getString("weather_v1", null))
        } finally {
            file.delete()
        }
    }

    @Test fun communityExportKeepsProfileWithoutAvatarAndIncludesDraftPhoto() = runBlocking {
        val profile = CommunityProfile(displayName = "Synthetic guest", avatarFileName = null)
        val directory = File(context.filesDir, "community_media")
        assertTrue(directory.isDirectory || directory.mkdirs())
        assertFalse(File(directory, "null").exists())
        val file = File(directory, "14e06bd0-665c-411b-9c52-8621a3e6e004.img")
        val png = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAIAAACQd1PeAAAADElEQVR4nGNQTuwEAAG4AQ4doQayAAAAAElFTkSuQmCC"
        )
        val draft = CommunityDraft(id = "community-photo", title = "Synthetic local note",
            body = "Fixture", photoFileNames = listOf(file.name))
        try {
            file.writeBytes(png)
            assertTrue(communityStore.update {
                CommunitySnapshot(profile = profile, drafts = listOf(draft))
            } is CommunityWriteResult.Saved)
            val before = requireNotNull(communityPrefs.getString(SharedPreferencesCommunityStorage.SNAPSHOT_KEY, null))
            val local = JSONObject(before).getJSONObject("profile")
            assertTrue(local.has("avatarFileName") && local.isNull("avatarFileName"))

            val entries = exportSinglePhoto("COMMUNITY", draft.id, file.name, png)
            val snapshot = exportedSnapshot(entries, "community", "dikora_community", SharedPreferencesCommunityStorage.SNAPSHOT_KEY)
            val exportedProfile = snapshot.getJSONObject("profile")
            assertEquals(profile.displayName, exportedProfile.getString("displayName"))
            assertTrue(exportedProfile.has("avatarFileName") && exportedProfile.isNull("avatarFileName"))
            assertEquals(file.name, snapshot.getJSONArray("drafts").getJSONObject(0).getJSONArray("photoFileNames").getString(0))
            assertEquals(before, communityPrefs.getString(SharedPreferencesCommunityStorage.SNAPSHOT_KEY, null))
        } finally {
            file.delete()
        }
    }

    @Test fun weatherMissingRealPhotoStillBlocksExport() = runBlocking {
        val name = "missing-weather-reference.jpg"
        assertFalse(File(context.filesDir, "weather/photos/$name").exists())
        assertTrue(weatherStore.update {
            WeatherSnapshot(observations = listOf(WeatherObservation(id = "weather-missing", photoFileName = name)))
        } is WeatherWriteResult.Updated)
        val error = runCatching { BackupArchiveManager(context).prepare() }.exceptionOrNull()
        assertTrue("A real missing weather photo may not be omitted",
            error is IllegalArgumentException && error.message.orEmpty().contains("WEATHER photo is missing or unreadable") &&
                error.message.orEmpty().contains(name))
    }

    @Test fun communityMissingRealAvatarStillBlocksExport() = runBlocking {
        val name = "45574e08-c515-4ced-ba23-3f253754d4d7.img"
        assertFalse(File(context.filesDir, "community_media/$name").exists())
        assertTrue(communityStore.update {
            CommunitySnapshot(profile = CommunityProfile(avatarFileName = name))
        } is CommunityWriteResult.Saved)
        val error = runCatching { BackupArchiveManager(context).prepare() }.exceptionOrNull()
        assertTrue("A real missing community avatar may not be omitted",
            error is IllegalArgumentException && error.message.orEmpty().contains("COMMUNITY photo is missing or unreadable") &&
                error.message.orEmpty().contains(name))
    }

    private suspend fun exportSinglePhoto(
        module: String, ownerId: String, localName: String, expectedBytes: ByteArray
    ): Map<String, String> {
        val manager = BackupArchiveManager(context)
        val plan = manager.prepare()
        val source = plan.sources.filter { it.mediaKind == "photo" }.single()
        assertEquals(module, source.module)
        assertEquals(ownerId, source.ownerRecordId)
        assertEquals(localName, source.localReference)
        val output = ByteArrayOutputStream()
        manager.write(output, plan)
        val archive = output.toByteArray()
        val report = manager.validate(ByteArrayInputStream(archive))
        assertTrue("Backup verification failed: ${report.errors}", report.status in setOf(
            BackupValidationStatus.VALID, BackupValidationStatus.VALID_WITH_WARNINGS
        ))
        assertEquals(BackupVerificationStatus.VALID, report.sha256Integrity)
        assertEquals(BackupVerificationStatus.VALID, report.mediaValidation)
        assertEquals(1, report.photoCount)
        val (entries, media) = manager.extractArchiveEntries(archive)
        assertEquals(1, media.size)
        assertEquals(source.path, media.single().first)
        assertArrayEquals(expectedBytes, media.single().second)
        return entries
    }

    private fun exportedSnapshot(entries: Map<String, String>, module: String, store: String, key: String) =
        JSONObject(JSONObject(entries.getValue("data/$module.json"))
            .getJSONObject("stores").getJSONObject(store).getJSONObject(key).getString("value"))
}
