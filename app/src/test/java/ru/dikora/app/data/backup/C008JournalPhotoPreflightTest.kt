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

/** Isolated internal JOURNAL preflight; actual Room rows and local file preimages. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class C008JournalPhotoPreflightTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val jpeg = Base64.getDecoder().decode(
        "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAcFBQYFBAcGBgYIBwcICxILCwoKCxYPEA0SGhYbGhkWGRgcICgiHB4mHhgZIzAkJiorLS4tGyIyNTEsNSgsLSz/2wBDAQcICAsJCxULCxUsHRkdLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCz/wAARCAADAAMDASIAAhEBAxEB/8QAFQABAQAAAAAAAAAAAAAAAAAAAAf/xAAUEAEAAAAAAAAAAAAAAAAAAAAA/8QAFAEBAAAAAAAAAAAAAAAAAAAABf/EABQRAQAAAAAAAAAAAAAAAAAAAAD/2gAMAwEAAhEDEQA/AI+AXGP/2Q=="
    )
    private val targetJpeg = Base64.getDecoder().decode(
        "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAcFBQYFBAcGBgYIBwcICxILCwoKCxYPEA0SGhYbGhkWGRgcICgiHB4mHhgZIzAkJiorLS4tGyIyNTEsNSgsLSz/2wBDAQcICAsJCxULCxUsHRkdLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCz/wAARCAADAAMDASIAAhEBAxEB/8QAFQABAQAAAAAAAAAAAAAAAAAAAAb/xAAUEAEAAAAAAAAAAAAAAAAAAAAA/8QAFQEBAQAAAAAAAAAAAAAAAAAABAX/xAAUEQEAAAAAAAAAAAAAAAAAAAAA/9oADAMBAAIRAxEAPwCJART3/9k="
    )

    private fun outing(id: String) = OutingEntity(id = id, kind = OutingKind.FISHING,
        title = "Synthetic completed outing", startedAt = 1000L, status = OutingStatus.COMPLETED,
        completedAt = 2000L, updatedAt = 2000L, openSlot = null)

    private inner class Fixture {
        val token = UUID.randomUUID().toString()
        val root = Files.createTempDirectory(context.cacheDir.toPath(), "c008-photo-preflight-").toFile()
        val files = File(root, "files").apply { check(mkdir()) }
        val cache = File(root, "cache").apply { check(mkdir()) }
        val noBackup = File(root, "no_backup").apply { check(mkdir()) }
        val photos = File(files, "journal_photos").apply { check(mkdir()) }
        val ownedFile = File(photos, "owned-$token.jpg").apply { writeBytes(jpeg) }
        val prefix = "c008_preflight_${token}_"
        val names = linkedSetOf<String>()
        val name = "c008-preflight-$token.db"
        val db = JournalDatabase.create(context, name)
        val dao = db.journalDao()
        val ownedOuting = outing("owned-outing")
        val ownedEvent = JournalEventEntity("owned-event", ownedOuting.id, JournalEventType.NOTE,
            "Synthetic existing event", 1500L)
        val ownedPhoto = JournalPhotoEntity("owned-photo", ownedOuting.id, ownedEvent.id,
            ownedFile.name, "image/jpeg", 1500L)
        var armed = false
        var prefAccesses = 0
        var fileAccesses = 0
        var dbAccesses = 0
        fun prefs(name: String): SharedPreferences = context.getSharedPreferences(prefix + name, Context.MODE_PRIVATE)
        val sandbox = object : ContextWrapper(context) {
            override fun getApplicationContext(): Context = this
            override fun getApplicationInfo(): ApplicationInfo = ApplicationInfo(super.getApplicationInfo()).apply { dataDir = root.path }
            override fun getDataDir(): File = root
            override fun getFilesDir(): File { if (armed) fileAccesses++; return files }
            override fun getCacheDir(): File { if (armed) fileAccesses++; return cache }
            override fun getNoBackupFilesDir(): File { if (armed) fileAccesses++; return noBackup }
            override fun getDatabasePath(name: String): File = error("Use only the injected synthetic Room DB")
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                require(name.matches(Regex("[A-Za-z0-9_.-]+")) && name != "." && name != "..")
                if (armed) prefAccesses++
                names.add(name)
                return prefs(name)
            }
        }
        val manager = BackupArchiveManager(sandbox) { if (armed) dbAccesses++; db }
        lateinit var before: Map<String, Map<String, *>>

        suspend fun seed() {
            dao.insertOuting(ownedOuting)
            dao.insertEvent(ownedEvent)
            dao.insertPhotos(listOf(ownedPhoto))
            val favorites = sandbox.getSharedPreferences("dikora_journal_preferences", Context.MODE_PRIVATE)
            assertTrue(favorites.edit().putString("favorite_outing_ids_v1", "[\"owned-outing\"]").commit())
            val independent = sandbox.getSharedPreferences("dikora_local", Context.MODE_PRIVATE)
            assertTrue(independent.edit().putString("synthetic_preimage", "retained").commit())
            before = names.associateWith { prefs(it).all.toMap() }
        }

        suspend fun assertUntouched() {
            assertEquals(listOf(ownedOuting), dao.getAllOutingsForBackup())
            assertEquals(listOf(ownedEvent), dao.getAllEventsForBackup())
            assertEquals(listOf(ownedPhoto), dao.getAllPhotosForBackup())
            assertEquals(before, names.associateWith { prefs(it).all.toMap() })
            assertArrayEquals(jpeg, ownedFile.readBytes())
            assertEquals(setOf(ownedFile.name), photos.list().orEmpty().toSet())
            assertEquals(setOf("journal_photos"), files.list().orEmpty().toSet())
        }

        fun close() {
            armed = false
            db.close()
            assertTrue(context.deleteDatabase(name))
            for (name in names) {
                assertTrue(prefs(name).edit().clear().commit())
                context.deleteSharedPreferences(prefix + name)
            }
            assertTrue(root.deleteRecursively())
        }
    }

    private fun payload(photos: Any = org.json.JSONArray(), ownerId: String = "incoming-outing", eventId: String? = null): Map<String, String> {
        val outing = JSONObject().put("id", ownerId).put("kind", "FISHING")
            .put("title", "Synthetic incoming outing").put("startedAt", 1000L)
            .put("status", "COMPLETED").put("completedAt", 2000L).put("updatedAt", 2000L)
        val events = org.json.JSONArray()
        if (eventId != null) events.put(JSONObject().put("id", eventId).put("outingId", ownerId)
            .put("type", "NOTE").put("title", "Synthetic incoming event").put("occurredAt", 1500L))
        return mapOf("data/journal.json" to JSONObject().put("schemaVersion", 1)
            .put("outings", org.json.JSONArray().put(outing)).put("events", events)
            .put("photos", photos).toString())
    }

    private fun photoRow(id: String, owner: String, event: String?, path: String) =
        org.json.JSONArray().put(JSONObject().put("id", id).put("outingId", owner)
            .put("eventId", event ?: JSONObject.NULL).put("archivePath", path)
            .put("mimeType", "image/jpeg").put("addedAt", 1500L))

    @Test fun canonicalJournalMediaMergeRejectedBeforeAccess() = runBlocking {
        rejectMedia(BackupRestoreMode.MERGE_ADD_NEW)
    }
    @Test fun canonicalJournalMediaReplaceRejectedBeforeAccess() = runBlocking {
        rejectMedia(BackupRestoreMode.FULL_REPLACE)
    }
    @Test fun journalPhotoRowsMergeRejectedBeforeAccess() = runBlocking {
        rejectRows(BackupRestoreMode.MERGE_ADD_NEW)
    }
    @Test fun journalPhotoRowsReplaceRejectedBeforeAccess() = runBlocking {
        rejectRows(BackupRestoreMode.FULL_REPLACE)
    }

    private suspend fun rejectMedia(mode: BackupRestoreMode) {
        val f = Fixture()
        try {
            f.seed()
            val paths = mapOf(
                "canonical" to "media/photos/journal/b3duZXI/cGhvdG8.jpg",
                "mixedCase" to "media/photos/JoUrNaL/would-write.jpg",
                "nestedUpper" to "media/photos/JOURNAL/owner/would-write.jpg",
                "legacyFlat" to "media/photos/JOURNAL/${f.ownedFile.name}"
            )
            for ((case, path) in paths) {
                rejected(f, mode, case, payload(), listOf("media/photos/COMMUNITY/unrelated.jpg" to targetJpeg,
                    path to targetJpeg))
            }
        } finally { f.close() }
    }

    private suspend fun rejectRows(mode: BackupRestoreMode) {
        val f = Fixture()
        try {
            f.seed()
            val oldPath = "media/photos/JOURNAL/${f.ownedFile.name}"
            rejected(f, mode, "dangling", payload(photoRow("incoming-photo", "incoming-outing", null,
                "media/photos/journal/b3duZXI/cGhvdG8.jpg")), emptyList())
            // Even the exact local ID+owner+event+basename is insufficient: no
            // archive bytes/ownership transaction was admitted by this preflight.
            rejected(f, mode, "sameLocalIdentity", payload(photoRow(f.ownedPhoto.id, f.ownedOuting.id,
                f.ownedEvent.id, oldPath), f.ownedOuting.id, f.ownedEvent.id), emptyList())
            rejected(f, mode, "foreignOwner", payload(photoRow("incoming-photo", "incoming-outing",
                f.ownedEvent.id, oldPath)), emptyList())
            rejected(f, mode, "malformedRows", payload(JSONObject().put("photo", "invalid")), emptyList())
            rejected(f, mode, "explicitNullRows", payload(JSONObject.NULL), emptyList())
        } finally { f.close() }
    }

    @Test fun metadataOnlyMergeRetainsExistingJournalPhoto() = runBlocking {
        val f = Fixture()
        try {
            f.seed()
            val legacy = payload().mapValues { (_, raw) -> JSONObject(raw).apply { remove("photos") }.toString() }
            val outcome = f.manager.applyPayload(legacy, emptyList(), BackupRestoreMode.MERGE_ADD_NEW, null)
            assertEquals(BackupRestoreExecutionStatus.SUCCESS, outcome.status)
            assertEquals(1, outcome.journalOutingsRestored)
            assertEquals(0, outcome.journalEventsRestored)
            assertEquals(0, outcome.photosRestored)
            assertEquals(setOf(f.ownedOuting.id, "incoming-outing"), f.dao.getAllOutingsForBackup().map { it.id }.toSet())
            assertEquals(listOf(f.ownedEvent), f.dao.getAllEventsForBackup())
            assertEquals(listOf(f.ownedPhoto), f.dao.getAllPhotosForBackup())
            assertArrayEquals(jpeg, f.ownedFile.readBytes())
            assertEquals(setOf(f.ownedFile.name), f.photos.list().orEmpty().toSet())
            println("C008_JOURNAL_METADATA_MERGE existingPhotoRetained=1 bytesSame=1 photosRestored=0")
        } finally { f.close() }
    }

    private suspend fun rejected(f: Fixture, mode: BackupRestoreMode, case: String,
        json: Map<String, String>, media: List<Pair<String, ByteArray>>) {
        f.prefAccesses = 0; f.fileAccesses = 0; f.dbAccesses = 0; f.armed = true
        val result = f.manager.applyPayload(json, media, mode, "c008-preimage")
        f.armed = false
        assertEquals(BackupRestoreExecutionStatus.FAILED, result.status)
        assertEquals(mode, result.mode)
        assertEquals("c008-preimage", result.preRestoreBackupPath)
        assertEquals("JOURNAL_PHOTO_RESTORE_UNSUPPORTED: Восстановление фотографий дневника пока не подтверждено. Данные не изменены.", result.errorMessage)
        assertTrue(result.warnings.isEmpty())
        assertEquals(0, result.journalOutingsRestored)
        assertEquals(0, result.journalEventsRestored)
        assertEquals(0, result.photosRestored)
        assertEquals(0, f.prefAccesses)
        assertEquals(0, f.fileAccesses)
        assertEquals(0, f.dbAccesses)
        f.assertUntouched()
        println("C008_JOURNAL_PREFLIGHT mode=$mode case=$case failed=1 prefAccesses=0 fileAccesses=0 dbAccesses=0 unchanged=1")
    }
}
