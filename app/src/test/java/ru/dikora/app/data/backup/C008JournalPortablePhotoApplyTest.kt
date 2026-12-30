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
import ru.dikora.app.data.journal.*

/** Real backup export + isolated internal JOURNAL payload apply, synthetic data only. No public restore. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class C008JournalPortablePhotoApplyTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val jpeg = Base64.getDecoder().decode(
        "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAcFBQYFBAcGBgYIBwcICxILCwoKCxYPEA0SGhYbGhkWGRgcICgiHB4mHhgZIzAkJiorLS4tGyIyNTEsNSgsLSz/2wBDAQcICAsJCxULCxUsHRkdLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCz/wAARCAADAAMDASIAAhEBAxEB/8QAFQABAQAAAAAAAAAAAAAAAAAAAAf/xAAUEAEAAAAAAAAAAAAAAAAAAAAA/8QAFAEBAAAAAAAAAAAAAAAAAAAABf/EABQRAQAAAAAAAAAAAAAAAAAAAAD/2gAMAwEAAhEDEQA/AI+AXGP/2Q=="
    )
    private val targetJpeg = Base64.getDecoder().decode(
        "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAcFBQYFBAcGBgYIBwcICxILCwoKCxYPEA0SGhYbGhkWGRgcICgiHB4mHhgZIzAkJiorLS4tGyIyNTEsNSgsLSz/2wBDAQcICAsJCxULCxUsHRkdLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCz/wAARCAADAAMDASIAAhEBAxEB/8QAFQABAQAAAAAAAAAAAAAAAAAAAAb/xAAUEAEAAAAAAAAAAAAAAAAAAAAA/8QAFQEBAQAAAAAAAAAAAAAAAAAABAX/xAAUEQEAAAAAAAAAAAAAAAAAAAAA/9oADAMBAAIRAxEAPwCJART3/9k="
    )

    private fun outing(id: String) = OutingEntity(
        id = id, kind = OutingKind.FISHING, title = "Synthetic completed outing",
        startedAt = 1000L, status = OutingStatus.COMPLETED, completedAt = 2000L,
        updatedAt = 2000L, openSlot = null
    )

    private fun event(id: String, outingId: String) = JournalEventEntity(
        id = id, outingId = outingId, type = JournalEventType.NOTE,
        title = "Synthetic observation", occurredAt = 1500L
    )

    @Test fun metadataOnlyJournalExportCanApplyToIndependentStore() = runBlocking {
        exercise(photo = false)
    }

    @Test fun canonicalJournalPhotoRestoreCannotReportDanglingSuccess() = runBlocking {
        exercise(photo = true)
    }

    private suspend fun exercise(photo: Boolean) {
        val token = UUID.randomUUID().toString()
        val sourceName = "dikora_journal.db"
        val targetName = "c008-target-$token.db"
        val sourceDbPath = context.getDatabasePath(sourceName)
        val targetDbPath = context.getDatabasePath(targetName)
        assertFalse("Fresh synthetic source DB required", sourceDbPath.exists())
        assertFalse(targetDbPath.exists())
        val sourcePhotos = File(context.filesDir, "journal_photos")
        assertTrue(sourcePhotos.isDirectory || sourcePhotos.mkdirs())
        val sourceFile = File(sourcePhotos, "source-$token.jpg")
        assertFalse(sourceFile.exists())
        val sourceOuting = outing("source-outing")
        val sourceEvent = event("source-event", sourceOuting.id)
        val sourcePhoto = JournalPhotoEntity("source-photo", sourceOuting.id, sourceEvent.id,
            sourceFile.name, "image/jpeg", 1500L)
        val root = Files.createTempDirectory(context.cacheDir.toPath(), "c008-journal-target-").toFile()
        val targetFiles = File(root, "files").apply { check(mkdir()) }
        val targetCache = File(root, "cache").apply { check(mkdir()) }
        val targetNoBackup = File(root, "no_backup").apply { check(mkdir()) }
        val targetPhotos = File(targetFiles, "journal_photos").apply { check(mkdir()) }
        val existingPhoto = File(targetPhotos, "existing-$token.jpg").apply { writeBytes(targetJpeg) }
        val prefix = "c008_target_${token}_"
        val names = linkedSetOf<String>()
        val targetContext = object : ContextWrapper(context) {
            override fun getApplicationContext(): Context = this
            override fun getApplicationInfo(): ApplicationInfo = ApplicationInfo(super.getApplicationInfo()).apply { dataDir = root.path }
            override fun getDataDir(): File = root
            override fun getFilesDir(): File = targetFiles
            override fun getCacheDir(): File = targetCache
            override fun getNoBackupFilesDir(): File = targetNoBackup
            override fun getDatabasePath(name: String): File {
                require(name == targetName) { "Unexpected target database" }
                return targetDbPath
            }
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                require(name.matches(Regex("[A-Za-z0-9_.-]+")) && name != "." && name != "..")
                names.add(name)
                return super.getSharedPreferences(prefix + name, mode)
            }
        }
        val sourceDb = JournalDatabase.create(context, sourceName)
        val targetDb = JournalDatabase.create(targetContext, targetName)
        try {
            val sourceDao = sourceDb.journalDao()
            sourceDao.insertOuting(sourceOuting)
            sourceDao.insertEvent(sourceEvent)
            if (photo) {
                sourceFile.writeBytes(jpeg)
                sourceDao.insertPhotos(listOf(sourcePhoto))
            }
            assertTrue(sourceDbPath.isFile)
            assertEquals(sourceDbPath.canonicalPath, File(requireNotNull(sourceDb.openHelper.writableDatabase.path)).canonicalPath)
            val sourceRows = Triple(sourceDao.getAllOutingsForBackup(), sourceDao.getAllEventsForBackup(), sourceDao.getAllPhotosForBackup())
            assertEquals(Triple(listOf(sourceOuting), listOf(sourceEvent), if (photo) listOf(sourcePhoto) else emptyList()), sourceRows)
            val sourceManager = BackupArchiveManager(context) { sourceDb }
            val plan = sourceManager.prepare()
            val photoSources = plan.sources.filter { it.module == "JOURNAL" && it.mediaKind == "photo" }
            fun segment(s: String) = Base64.getUrlEncoder().withoutPadding().encodeToString(s.toByteArray())
            val expectedPath = "media/photos/journal/${segment(sourceOuting.id)}/${segment(sourcePhoto.id)}.jpg"
            val restoredName = expectedPath.substringAfterLast('/')
            assertNotEquals(sourceFile.name, restoredName)
            if (photo) {
                val entry = photoSources.single()
                assertEquals(expectedPath, entry.path)
                assertEquals(sourceOuting.id, entry.ownerRecordId)
                assertEquals(sourcePhoto.id, entry.mediaId)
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
            val journalJson = entries.getValue("data/journal.json")
            val exported = JSONObject(journalJson)
            assertEquals(sourceOuting.id, exported.getJSONArray("outings").getJSONObject(0).getString("id"))
            assertEquals(sourceEvent.id, exported.getJSONArray("events").getJSONObject(0).getString("id"))
            val journalMedia = media.filter { it.first.startsWith("media/photos/journal/") }
            if (photo) {
                val row = exported.getJSONArray("photos").getJSONObject(0)
                assertEquals(sourcePhoto.id, row.getString("id"))
                assertEquals(sourceOuting.id, row.getString("outingId"))
                assertEquals(sourceEvent.id, row.getString("eventId"))
                assertEquals(expectedPath, row.getString("archivePath"))
                assertEquals(expectedPath, journalMedia.single().first)
                assertArrayEquals(jpeg, journalMedia.single().second)
            } else {
                assertEquals(0, exported.getJSONArray("photos").length())
                assertTrue(journalMedia.isEmpty())
            }

            val targetDao = targetDb.journalDao()
            val targetOuting = outing("target-outing")
            val targetEvent = event("target-event", targetOuting.id)
            val targetPhoto = JournalPhotoEntity("target-photo", targetOuting.id, targetEvent.id,
                existingPhoto.name, "image/jpeg", 1500L)
            targetDao.insertOuting(targetOuting)
            targetDao.insertEvent(targetEvent)
            targetDao.insertPhotos(listOf(targetPhoto))
            assertTrue(targetDbPath.isFile)
            assertEquals(targetDbPath.canonicalPath, File(requireNotNull(targetDb.openHelper.writableDatabase.path)).canonicalPath)
            assertNotEquals(sourceDbPath.canonicalPath, targetDbPath.canonicalPath)
            val targetBefore = Triple(listOf(targetOuting), listOf(targetEvent), listOf(targetPhoto))
            val favorites = targetContext.getSharedPreferences("dikora_journal_preferences", Context.MODE_PRIVATE)
            assertTrue(favorites.edit().putString("favorite_outing_ids_v1", "[\"target-outing\"]").commit())
            val preimage = names.associateWith { context.getSharedPreferences(prefix + it, Context.MODE_PRIVATE).all.toMap() }
            val receivingFile = File(targetPhotos, restoredName)
            assertFalse(receivingFile.exists())
            assertFalse(File(targetPhotos, sourceFile.name).exists())
            val targetManager = BackupArchiveManager(targetContext) { targetDb }
            val result = targetManager.applyPayload(mapOf("data/journal.json" to journalJson), journalMedia,
                BackupRestoreMode.FULL_REPLACE, "synthetic-journal-preimage")
            val after = Triple(targetDao.getAllOutingsForBackup(), targetDao.getAllEventsForBackup(), targetDao.getAllPhotosForBackup())
            val unchanged = after == targetBefore &&
                preimage.all { (name, value) -> context.getSharedPreferences(prefix + name, Context.MODE_PRIVATE).all.toMap() == value } &&
                names.filterNot { it in preimage }.all { context.getSharedPreferences(prefix + it, Context.MODE_PRIVATE).all.isEmpty() } &&
                existingPhoto.isFile && existingPhoto.readBytes().contentEquals(targetJpeg) &&
                targetPhotos.list().orEmpty().toSet() == setOf(existingPhoto.name)
            val expectedRow = sourcePhoto.copy(localFileName = restoredName)
            val referencePresent = expectedRow in after.third
            val referenceBytes = receivingFile.isFile && receivingFile.readBytes().contentEquals(jpeg)
            val success = result.status == BackupRestoreExecutionStatus.SUCCESS
            println("C008_JOURNAL_PORTABLE_APPLY photo=$photo archiveMedia=${journalMedia.size} success=$success restoredOutings=${result.journalOutingsRestored} restoredEvents=${result.journalEventsRestored} restoredPhotos=${result.photosRestored} referencePresent=$referencePresent referenceBytes=$referenceBytes unchanged=$unchanged")
            assertEquals(sourceRows, Triple(sourceDao.getAllOutingsForBackup(), sourceDao.getAllEventsForBackup(), sourceDao.getAllPhotosForBackup()))
            if (photo) assertArrayEquals(jpeg, sourceFile.readBytes())
            if (!photo) {
                assertEquals(BackupRestoreExecutionStatus.SUCCESS, result.status)
                assertEquals(1, result.journalOutingsRestored)
                assertEquals(1, result.journalEventsRestored)
                assertEquals(0, result.photosRestored)
                assertEquals(Triple(listOf(sourceOuting), listOf(sourceEvent), emptyList<JournalPhotoEntity>()), after)
            } else if (success) {
                assertEquals(listOf(sourceOuting), after.first)
                assertEquals(listOf(sourceEvent), after.second)
                assertEquals(listOf(expectedRow), after.third)
                assertTrue("JOURNAL_CANONICAL_PHOTO_DANGLING_SUCCESS", referenceBytes)
                assertEquals(1, result.journalOutingsRestored)
                assertEquals(1, result.journalEventsRestored)
                assertEquals(1, result.photosRestored)
            } else {
                assertEquals(BackupRestoreExecutionStatus.FAILED, result.status)
                assertTrue("JOURNAL photo-bearing apply cannot mutate target on refusal", unchanged)
                assertEquals(0, result.journalOutingsRestored)
                assertEquals(0, result.journalEventsRestored)
                assertEquals(0, result.photosRestored)
                assertFalse(result.errorMessage.isNullOrBlank())
            }
        } finally {
            sourceDb.close()
            targetDb.close()
            if (sourceFile.exists()) assertTrue(sourceFile.delete())
            assertTrue(context.deleteDatabase(sourceName))
            assertTrue(context.deleteDatabase(targetName))
            for (name in names) {
                val pref = context.getSharedPreferences(prefix + name, Context.MODE_PRIVATE)
                assertTrue(pref.edit().clear().commit())
                context.deleteSharedPreferences(prefix + name)
            }
            assertTrue(root.deleteRecursively())
        }
    }
}
