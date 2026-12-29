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
import ru.dikora.app.data.gear.*

/** Internal preflight only. Real test-owned preferences/media; public restore remains untouched. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class C006GearPhotoPreflightTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val png = Base64.getDecoder().decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII="
    )
    private val otherPng = Base64.getDecoder().decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAIAAACQd1PeAAAADElEQVR4nGNQTuwEAAG4AQ4doQayAAAAAElFTkSuQmCC"
    )

    private inner class Fixture {
        val token = UUID.randomUUID().toString()
        val root = Files.createTempDirectory(context.cacheDir.toPath(), "c006-preflight-").toFile()
        val files = File(root, "files").apply { check(mkdir()) }
        val cache = File(root, "cache").apply { check(mkdir()) }
        val noBackup = File(root, "no_backup").apply { check(mkdir()) }
        val photos = File(files, "gear_photos").apply { check(mkdir()) }
        val ownedPhoto = File(photos, "owned-$token.png").apply { writeBytes(png) }
        val prefix = "c006_preflight_${token}_"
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
            override fun getDatabasePath(name: String): File = error("No database admitted by GEAR subset")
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
        val originalItem = GearItem("owned", "Original synthetic item", GearCategory.CAMPING,
            GearDirection.UNIVERSAL, ownedPhoto.name, null, null, null, GearCondition.GOOD,
            null, 1, "", "", 1000L, 1000L)
        val originalSnapshot = GearSnapshot(items = listOf(originalItem), kits = emptyList())
        val store = SharedPreferencesGearStorage(sandbox)
        val manager = BackupArchiveManager(sandbox) { error("GEAR subset must not open Room") }
        val originalPrefs: Map<String, Map<String, *>>

        init {
            assertTrue(store.update { originalSnapshot } is GearUpdateResult.Updated)
            val gearPrefs = sandbox.getSharedPreferences(SharedPreferencesGearStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
            assertTrue(gearPrefs.edit().putString("favorite_item_ids_v1", "[\"owned\"]").commit())
            val maintenance = sandbox.getSharedPreferences("dikora_gear_maintenance", Context.MODE_PRIVATE)
            assertTrue(maintenance.edit().putString("events_v1", "[]").commit())
            originalPrefs = names.associateWith { prefs(it).all.toMap() }
        }

        fun arm() {
            prefAccesses = 0; fileAccesses = 0; edits = 0; armed = true
        }

        fun assertUntouched() {
            assertFalse(armed)
            assertEquals(originalSnapshot, (store.load() as GearLoadResult.Success).snapshot)
            for ((name, value) in originalPrefs) assertEquals(value, prefs(name).all.toMap())
            assertTrue(names.filterNot { it in originalPrefs }.all { prefs(it).all.isEmpty() })
            assertArrayEquals(png, ownedPhoto.readBytes())
            assertEquals(setOf(ownedPhoto.name), photos.list().orEmpty().toSet())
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
        val item = JSONObject().put("id", id).put("name", "Incoming synthetic item")
            .put("category", "CAMPING").put("direction", "UNIVERSAL").put("condition", "GOOD")
            .put("quantity", 2).put("createdAt", 1000L).put("updatedAt", 2000L)
            .put("photoFileName", photo ?: JSONObject.NULL)
        val snapshot = JSONObject().put("items", JSONArray().put(item)).put("kits", JSONArray())
        val wrapper = JSONObject().put("type", "string").put("value", snapshot.toString())
        return mapOf("data/gear.json" to JSONObject().put("schemaVersion", 1)
            .put("stores", JSONObject().put("dikora_gear", JSONObject().put("snapshot_v1", wrapper))).toString())
    }

    @Test fun canonicalGearMediaMergeRejectedBeforeAccess() = runBlocking {
        rejectCanonical(BackupRestoreMode.MERGE_ADD_NEW)
    }
    @Test fun canonicalGearMediaReplaceRejectedBeforeAccess() = runBlocking {
        rejectCanonical(BackupRestoreMode.FULL_REPLACE)
    }
    @Test fun danglingGearReferenceMergeRejectedWithoutWrites() = runBlocking {
        rejectDangling(BackupRestoreMode.MERGE_ADD_NEW)
    }
    @Test fun danglingGearReferenceReplaceRejectedWithoutWrites() = runBlocking {
        rejectDangling(BackupRestoreMode.FULL_REPLACE)
    }

    private suspend fun rejectCanonical(mode: BackupRestoreMode) {
        val f = Fixture()
        try {
            fun segment(s: String) = Base64.getUrlEncoder().withoutPadding().encodeToString(s.toByteArray())
            val media = listOf(
                "media/photos/gear/${segment("incoming")}/${segment("incoming")}.png" to otherPng,
                "media/photos/GEAR/would-write.png" to otherPng
            )
            rejected(f, mode, "canonical", payload("incoming", null), media, 0)
        } finally { f.close() }
    }

    private suspend fun rejectDangling(mode: BackupRestoreMode) {
        val f = Fixture()
        try {
            // Same ID but a missing different reference cannot replace local metadata.
            rejected(f, mode, "missing", payload("owned", "missing.png"), emptyList(), 1)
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
            assertEquals(1, outcome.gearItemsRestored)
            assertEquals(0, outcome.photosRestored)
            val item = (f.store.load() as GearLoadResult.Success).snapshot.items.single()
            assertEquals("owned", item.id)
            assertEquals("Incoming synthetic item", item.name)
            assertEquals(2, item.quantity)
            assertEquals(f.ownedPhoto.name, item.photoFileName)
            assertArrayEquals(png, f.ownedPhoto.readBytes())
            assertEquals(setOf(f.ownedPhoto.name), f.photos.list().orEmpty().toSet())
            println("C006_GEAR_RETAINED sameOwner=1 bytesSame=1 photosRestored=0")
        } finally { f.close() }
    }

    @Test fun legacyUppercaseMediaCannotOverwriteReferencedLocalFile() = runBlocking {
        val f = Fixture()
        try {
            rejected(f, BackupRestoreMode.FULL_REPLACE, "legacyCollision", emptyMap(),
                listOf("media/photos/GEAR/${f.ownedPhoto.name}" to otherPng), 1)
        } finally { f.close() }
    }

    private suspend fun rejected(f: Fixture, mode: BackupRestoreMode, case: String,
        json: Map<String, String>, media: List<Pair<String, ByteArray>>, expectedReads: Int) {
        f.arm()
        val result = f.manager.applyPayload(json, media, mode, "synthetic-gear-preimage")
        f.armed = false
        assertEquals(BackupRestoreExecutionStatus.FAILED, result.status)
        assertEquals(mode, result.mode)
        assertEquals("synthetic-gear-preimage", result.preRestoreBackupPath)
        assertEquals("GEAR_PHOTO_RESTORE_UNSUPPORTED: Восстановление фотографий снаряжения пока не подтверждено. Данные не изменены.", result.errorMessage)
        assertTrue(result.warnings.isEmpty())
        assertEquals(0, result.gearItemsRestored)
        assertEquals(0, result.gearKitsRestored)
        assertEquals(0, result.photosRestored)
        assertEquals(expectedReads, f.prefAccesses)
        assertEquals(expectedReads, f.fileAccesses)
        assertEquals(0, f.edits)
        f.assertUntouched()
        println("C006_GEAR_PREFLIGHT mode=$mode case=$case failed=1 prefAccesses=$expectedReads fileAccesses=$expectedReads edits=0 unchanged=1")
    }
}
