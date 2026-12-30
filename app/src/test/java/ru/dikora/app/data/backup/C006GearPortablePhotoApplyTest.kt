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
import ru.dikora.app.data.gear.*

/** Real backup export + isolated internal GEAR payload apply, synthetic data only. No public restore. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class C006GearPortablePhotoApplyTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val png = Base64.getDecoder().decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII="
    )
    private val targetPng = Base64.getDecoder().decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAIAAACQd1PeAAAADElEQVR4nGNQTuwEAAG4AQ4doQayAAAAAElFTkSuQmCC"
    )

    private fun item(id: String, photo: String?) = GearItem(
        id = id, name = "Synthetic camping item", category = GearCategory.CAMPING,
        direction = GearDirection.UNIVERSAL, photoFileName = photo, brand = null, model = null,
        purchasedAt = null, condition = GearCondition.GOOD, cost = null, quantity = 1,
        description = "", notes = "", createdAt = 1000L, updatedAt = 1000L
    )

    @Test fun metadataOnlyGearExportCanApplyToIndependentStore() = runBlocking {
        exercise(photo = false)
    }

    @Test fun canonicalGearPhotoRestoreCannotReportDanglingSuccess() = runBlocking {
        exercise(photo = true)
    }

    private suspend fun exercise(photo: Boolean) {
        val token = UUID.randomUUID().toString()
        val sourcePrefs = context.getSharedPreferences(SharedPreferencesGearStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val sourceStore = SharedPreferencesGearStorage(context)
        val sourcePhotoDir = File(context.filesDir, "gear_photos")
        assertTrue(sourcePhotoDir.isDirectory || sourcePhotoDir.mkdirs())
        val sourceFile = File(sourcePhotoDir, "source-$token.png")
        assertFalse(sourceFile.exists())
        val sourceItem = item("source-gear", if (photo) sourceFile.name else null)
        val root = Files.createTempDirectory(context.cacheDir.toPath(), "c006-gear-target-").toFile()
        val targetFiles = File(root, "files").apply { check(mkdir()) }
        val targetCache = File(root, "cache").apply { check(mkdir()) }
        val targetNoBackup = File(root, "no_backup").apply { check(mkdir()) }
        val targetPhotoDir = File(targetFiles, "gear_photos").apply { check(mkdir()) }
        val existingPhoto = File(targetPhotoDir, "existing-$token.png")
        existingPhoto.writeBytes(targetPng)
        val names = linkedSetOf<String>()
        val prefix = "c006_target_${token}_"
        val targetContext = object : ContextWrapper(context) {
            override fun getApplicationContext(): Context = this
            override fun getApplicationInfo(): ApplicationInfo = ApplicationInfo(super.getApplicationInfo()).apply { dataDir = root.path }
            override fun getDataDir(): File = root
            override fun getFilesDir(): File = targetFiles
            override fun getCacheDir(): File = targetCache
            override fun getNoBackupFilesDir(): File = targetNoBackup
            override fun getDatabasePath(name: String): File = error("No target database may be opened by GEAR subset")
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                require(name.matches(Regex("[A-Za-z0-9_.-]+")) && name != "." && name != "..")
                names.add(name)
                return super.getSharedPreferences(prefix + name, mode)
            }
        }
        try {
            assertTrue(sourcePrefs.edit().clear().commit())
            if (photo) sourceFile.writeBytes(png)
            assertTrue(sourceStore.update { GearSnapshot(items = listOf(sourceItem), kits = emptyList()) } is GearUpdateResult.Updated)
            val sourceBefore = requireNotNull(sourcePrefs.getString("snapshot_v1", null))
            val sourceManager = BackupArchiveManager(context)
            val plan = sourceManager.prepare()
            val photoSources = plan.sources.filter { it.module == "GEAR" && it.mediaKind == "photo" }
            fun segment(value: String) = Base64.getUrlEncoder().withoutPadding().encodeToString(value.toByteArray())
            val expectedPath = "media/photos/gear/${segment(sourceItem.id)}/${segment(sourceItem.id)}.png"
            if (photo) {
                val entry = photoSources.single()
                assertEquals(expectedPath, entry.path)
                assertEquals(sourceItem.id, entry.ownerRecordId)
                assertEquals(sourceItem.id, entry.mediaId)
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
            val gearJson = entries.getValue("data/gear.json")
            val gearSnapshot = JSONObject(JSONObject(gearJson).getJSONObject("stores").getJSONObject("dikora_gear")
                .getJSONObject("snapshot_v1").getString("value"))
            val exported = gearSnapshot.getJSONArray("items").getJSONObject(0)
            assertEquals(sourceItem.id, exported.getString("id"))
            if (photo) assertEquals(sourceFile.name, exported.getString("photoFileName"))
            else assertTrue(exported.isNull("photoFileName"))
            val gearMedia = media.filter { it.first.startsWith("media/photos/gear/") }
            if (photo) {
                assertEquals(expectedPath, gearMedia.single().first)
                assertArrayEquals(png, gearMedia.single().second)
            } else assertTrue(gearMedia.isEmpty())

            val targetStore = SharedPreferencesGearStorage(targetContext)
            val targetItem = item("target-gear", existingPhoto.name)
            val targetBefore = GearSnapshot(items = listOf(targetItem), kits = emptyList())
            assertTrue(targetStore.update { targetBefore } is GearUpdateResult.Updated)
            val targetPrefs = targetContext.getSharedPreferences(SharedPreferencesGearStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
            assertTrue(targetPrefs.edit().putString("favorite_item_ids_v1", "[\"target-gear\"]").commit())
            val targetMaintenance = targetContext.getSharedPreferences("dikora_gear_maintenance", Context.MODE_PRIVATE)
            assertTrue(targetMaintenance.edit().putString("events_v1", "[]").commit())
            val targetRaw = requireNotNull(targetPrefs.getString("snapshot_v1", null))
            val targetPrefsBefore = targetPrefs.all.toMap()
            val targetMaintenanceBefore = targetMaintenance.all.toMap()
            val targetIncomingPhoto = File(targetPhotoDir, sourceFile.name)
            assertFalse(targetIncomingPhoto.exists())
            val targetManager = BackupArchiveManager(targetContext) { error("GEAR subset must not open Room") }
            val result = targetManager.applyPayload(mapOf("data/gear.json" to gearJson), gearMedia,
                BackupRestoreMode.FULL_REPLACE, "synthetic-gear-preimage")
            val after = (targetStore.load() as GearLoadResult.Success).snapshot
            val unchanged = after == targetBefore && targetRaw == targetPrefs.getString("snapshot_v1", null) &&
                targetPrefsBefore == targetPrefs.all.toMap() && targetMaintenanceBefore == targetMaintenance.all.toMap() &&
                existingPhoto.isFile && existingPhoto.readBytes().contentEquals(targetPng) &&
                targetPhotoDir.list().orEmpty().toSet() == setOf(existingPhoto.name)
            val referenceBytes = targetIncomingPhoto.isFile && targetIncomingPhoto.readBytes().contentEquals(png)
            val success = result.status == BackupRestoreExecutionStatus.SUCCESS
            println("C006_GEAR_PORTABLE_APPLY photo=$photo archiveMedia=${gearMedia.size} success=$success restoredItems=${result.gearItemsRestored} restoredPhotos=${result.photosRestored} referenceBytes=$referenceBytes unchanged=$unchanged")
            assertEquals(sourceBefore, sourcePrefs.getString("snapshot_v1", null))
            if (photo) assertArrayEquals(png, sourceFile.readBytes())
            if (!photo) {
                assertEquals(BackupRestoreExecutionStatus.SUCCESS, result.status)
                assertEquals(1, result.gearItemsRestored)
                assertEquals(0, result.photosRestored)
                assertEquals(GearSnapshot(items = listOf(sourceItem), kits = emptyList()), after)
            } else if (success) {
                assertTrue("GEAR_CANONICAL_PHOTO_DANGLING_SUCCESS", referenceBytes)
                assertEquals(1, result.gearItemsRestored)
                assertEquals(1, result.photosRestored)
                assertEquals(GearSnapshot(items = listOf(sourceItem), kits = emptyList()), after)
            } else {
                // Until safe media/reference restoration exists, refusal must precede all writes.
                assertEquals(BackupRestoreExecutionStatus.FAILED, result.status)
                assertTrue("GEAR photo-bearing apply cannot mutate target on refusal", unchanged)
                assertEquals(0, result.gearItemsRestored)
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
