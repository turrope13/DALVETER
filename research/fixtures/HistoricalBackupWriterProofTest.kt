package ru.dikora.app.data.backup

import android.content.Context
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.RuntimeEnvironment
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.journal.*
import ru.dikora.app.data.planner.*
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile

/** Copied only into disposable CI checkouts; runs against the unmodified writer/reader. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HistoricalBackupWriterProofTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val archive get() = File(requireNotNull(System.getenv("DALVETER_HISTORY_ZIP")))
    private val timestamp = 1_760_000_000_000L

    private data class Seed(val outing: OutingEntity, val photo: JournalPhotoEntity, val file: File, val placeJson: String)

    private suspend fun seed(prefix: String): Seed {
        LocalStore(context).updatePlaces {
            listOf(PlaceEntry("$prefix-place", "$prefix synthetic place", "No real coordinates", timestamp))
        }
        val planner = SharedPreferencesPlannerStorage(context)
        planner.update {
            listOf(PlannerPlan("$prefix-plan", "$prefix synthetic plan", PlannerTripType.FISHING,
                timestamp, 60, null, "", "", PlannerStatus.PLANNED, emptyList(), emptyList(),
                emptyList(), timestamp, timestamp))
        }
        val dao = JournalDatabase.get(context).journalDao()
        val outing = OutingEntity(
            id = "$prefix-outing", kind = OutingKind.FISHING, title = "$prefix synthetic outing",
            startedAt = timestamp, status = OutingStatus.COMPLETED, completedAt = timestamp,
            updatedAt = timestamp, openSlot = null,
        )
        dao.insertOuting(outing)
        val media = File(context.filesDir, "journal_photos")
        assertTrue(media.isDirectory || media.mkdirs())
        val file = File(media, "$prefix-photo.png").apply {
            writeBytes(java.util.Base64.getDecoder().decode(
                if (prefix == "historical") "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAAEElEQVR4AQEFAPr/ACZKOv8C7gGqgz6LcgAAAABJRU5ErkJggg=="
                else "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAAEElEQVR4AQEFAPr/AJQNXP8EMwH9HdnA8AAAAABJRU5ErkJggg=="
            ))
        }
        val photo = JournalPhotoEntity("$prefix-photo", outing.id, null, file.name, "image/png", timestamp)
        dao.insertPhotos(listOf(photo))
        val raw = requireNotNull(context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE)
            .getString("saved_places", null))
        return Seed(outing, photo, file, raw)
    }

    private fun sha(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
        .digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) }

    @Test fun exportWithHistoricalWriter() = runBlocking {
        val seed = seed("historical")
        val manager = BackupArchiveManager(context)
        val plan = manager.prepare()
        archive.outputStream().use { manager.write(it, plan) }
        val report = archive.inputStream().use { manager.validate(it) }
        assertTrue(report.errors.joinToString(), report.status in setOf(
            BackupValidationStatus.VALID, BackupValidationStatus.VALID_WITH_WARNINGS))
        assertEquals(plan.backupId, report.backupId)
        assertEquals(1, report.photoCount)
        File(archive.parentFile, "expected.tsv").writeText(
            listOf(plan.backupId, plan.createdAt, sha(archive.readBytes()), sha(seed.file.readBytes())).joinToString("\t")
        )
    }

    @Test fun consumeRealHistoricalArchiveWithoutWritingLiveStores() = runBlocking {
        val before = seed("candidate")
        val manager = BackupArchiveManager(context)
        val expected = File(archive.parentFile, "expected.tsv").readText().split('\t')
        assertEquals(4, expected.size)
        assertEquals(expected[2], sha(archive.readBytes()))
        val report = archive.inputStream().use { manager.validate(it) }
        assertTrue(report.errors.joinToString(), report.status in setOf(
            BackupValidationStatus.VALID, BackupValidationStatus.VALID_WITH_WARNINGS))
        assertEquals(expected[0], report.backupId)
        assertEquals(expected[1], report.createdAt)
        assertEquals(1, report.photoCount)
        val counts = report.modules.associate { it.id to it.recordCount }
        assertEquals(1, counts["MAP"])
        assertEquals(1, counts["PLANNER"])
        assertEquals(2, counts["JOURNAL"])
        ZipFile(archive).use { zip ->
            fun entry(path: String) = zip.getInputStream(requireNotNull(zip.getEntry(path))).use { it.readBytes() }
            val manifest = org.json.JSONObject(entry("manifest.json").toString(Charsets.UTF_8))
            assertEquals(2, manifest.getInt("formatVersion"))
            assertTrue(entry("data/map.json").toString(Charsets.UTF_8).contains("historical-place"))
            assertTrue(entry("data/planner.json").toString(Charsets.UTF_8).contains("historical-plan"))
            val journal = org.json.JSONObject(entry("data/journal.json").toString(Charsets.UTF_8))
            assertEquals("historical-outing", journal.getJSONArray("outings").getJSONObject(0).getString("id"))
            val photo = journal.getJSONArray("photos").getJSONObject(0)
            assertEquals("historical-photo", photo.getString("id"))
            assertEquals(expected[3], sha(entry(photo.getString("archivePath"))))
        }

        val dao = JournalDatabase.get(context).journalDao()
        val planner = PlannerRepository(SharedPreferencesPlannerStorage(context))
        val plansBefore = (planner.load() as PlannerLoadResult.Success).plans
        assertEquals(listOf("candidate-plan"), plansBefore.map { it.id })
        val photoSha = sha(before.file.readBytes())
        assertNotEquals(expected[3], photoSha)
        fun staging() = context.cacheDir.list().orEmpty().filter { it.startsWith("restore-staging-") }.toSet()
        val stagingBefore = staging()
        for (mode in listOf(BackupRestoreMode.MERGE_ADD_NEW, BackupRestoreMode.FULL_REPLACE)) {
            val failure = archive.inputStream().use { manager.restore(it, mode) }.exceptionOrNull()
            assertTrue(failure?.message, failure is IllegalStateException)
            assertTrue(failure?.message, failure?.message?.contains("шлюзом безопасности") == true)
            assertEquals(before.placeJson, context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE)
                .getString("saved_places", null))
            assertEquals(plansBefore, (planner.load() as PlannerLoadResult.Success).plans)
            assertEquals(listOf(before.outing), dao.getAllOutingsForBackup())
            assertEquals(listOf(before.photo), dao.getAllPhotosForBackup())
            assertEquals(listOf(before.file.name), before.file.parentFile?.list()?.toList())
            assertEquals(photoSha, sha(before.file.readBytes()))
            assertEquals(expected[2], sha(archive.readBytes()))
            assertEquals(stagingBefore, staging())
        }
    }
}
