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
import org.robolectric.annotation.Config
import ru.dikora.app.data.gear.GearCategory
import ru.dikora.app.data.gear.GearCondition
import ru.dikora.app.data.gear.GearDirection
import ru.dikora.app.data.gear.GearItem
import ru.dikora.app.data.gear.GearLoadResult
import ru.dikora.app.data.gear.GearSnapshot
import ru.dikora.app.data.gear.GearUpdateResult
import ru.dikora.app.data.gear.SharedPreferencesGearStorage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Base64

/** Synthetic local preferences and media only; the public restore gate is never bypassed. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupGearNullBoundaryTest {
    private val context: Context get() = org.robolectric.RuntimeEnvironment.getApplication()
    private val prefs get() = context.getSharedPreferences(
        SharedPreferencesGearStorage.PREFERENCES_NAME, Context.MODE_PRIVATE
    )

    @Before fun setUp() {
        assertTrue(prefs.edit().clear().commit())
    }

    @After fun tearDown() {
        prefs.edit().clear().commit()
    }

    @Test fun exportOmitsOnlyAbsentGearPhotos() = runBlocking {
        val noPhoto = item("gear-none")
        val photoDir = File(context.filesDir, "gear_photos")
        assertTrue(photoDir.isDirectory || photoDir.mkdirs())
        assertFalse(File(photoDir, "null").exists())
        val syntheticPng = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAIAAACQd1PeAAAADElEQVR4nGNQTuwEAAG4AQ4doQayAAAAAElFTkSuQmCC"
        )
        val photoFile = File(photoDir, "gear-null-boundary-fixture.png")
        val withPhoto = item("gear-one", photo = photoFile.name, brand = "Example brand", model = "Example model")
        val expected = GearSnapshot(items = listOf(noPhoto, withPhoto), kits = emptyList())
        val storage = SharedPreferencesGearStorage(context)
        try {
            photoFile.writeBytes(syntheticPng)
            assertTrue(storage.update { expected } is GearUpdateResult.Updated)
            val rawBefore = requireNotNull(prefs.getString("snapshot_v1", null))
            val fixtureRow = JSONObject(rawBefore).getJSONArray("items").getJSONObject(0)
            for (key in listOf("photoFileName", "brand", "model")) {
                assertTrue("A real local write must encode explicit JSON null: $key", fixtureRow.has(key) && fixtureRow.isNull(key))
            }

            val manager = BackupArchiveManager(context)
            val plan = manager.prepare()
            val photoSource = plan.sources.filter { it.module == "GEAR" && it.mediaKind == "photo" }.single()
            assertEquals(withPhoto.id, photoSource.ownerRecordId)
            assertEquals(photoFile.name, photoSource.localReference)
            assertEquals(syntheticPng.size.toLong(), photoSource.expectedBytes)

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
            val (jsonEntries, mediaFiles) = manager.extractArchiveEntries(archive)
            val exported = JSONObject(jsonEntries.getValue("data/gear.json")).getJSONObject("stores")
                .getJSONObject("dikora_gear").getJSONObject("snapshot_v1").getString("value")
            val exportedRows = JSONObject(exported).getJSONArray("items")
            val exportedWithoutPhoto = (0 until exportedRows.length()).map(exportedRows::getJSONObject)
                .single { it.getString("id") == noPhoto.id }
            for (key in listOf("photoFileName", "brand", "model")) {
                assertTrue("Export must retain the actual null field: $key", exportedWithoutPhoto.has(key) && exportedWithoutPhoto.isNull(key))
            }
            assertEquals(1, mediaFiles.size)
            assertEquals(photoSource.path, mediaFiles.single().first)
            assertArrayEquals(syntheticPng, mediaFiles.single().second)
            assertEquals(rawBefore, prefs.getString("snapshot_v1", null))
        } finally {
            photoFile.delete()
        }
    }

    @Test fun internalRestorePreservesAbsentFieldsAndLiteralNullText() = runBlocking {
        val noPhoto = item("gear-none")
        val literalText = item("gear-text", brand = "null", model = "null")
        val expected = GearSnapshot(items = listOf(noPhoto, literalText), kits = emptyList())
        val storage = SharedPreferencesGearStorage(context)
        assertTrue(storage.update { expected } is GearUpdateResult.Updated)
        val canonicalSnapshot = requireNotNull(prefs.getString("snapshot_v1", null))
        val fixtureRow = JSONObject(canonicalSnapshot).getJSONArray("items").getJSONObject(0)
        for (key in listOf("photoFileName", "brand", "model")) {
            assertTrue(fixtureRow.has(key) && fixtureRow.isNull(key))
        }
        assertTrue(storage.update { GearSnapshot(items = listOf(item("replacement")), kits = emptyList()) } is GearUpdateResult.Updated)

        val wrapper = JSONObject().put("type", "string").put("value", canonicalSnapshot)
        val payload = JSONObject().put("schemaVersion", 1).put(
            "stores", JSONObject().put("dikora_gear", JSONObject().put("snapshot_v1", wrapper))
        )
        val result = BackupArchiveManager(context).applyPayload(
            mapOf("data/gear.json" to payload.toString()), emptyList(), BackupRestoreMode.FULL_REPLACE, null
        )
        assertEquals(BackupRestoreExecutionStatus.SUCCESS, result.status)
        assertEquals(2, result.gearItemsRestored)
        val observed = (storage.load() as GearLoadResult.Success).snapshot
        val restoredWithoutPhoto = observed.items.single { it.id == noPhoto.id }
        assertNull(restoredWithoutPhoto.photoFileName)
        assertNull(restoredWithoutPhoto.brand)
        assertNull(restoredWithoutPhoto.model)
        assertEquals(literalText, observed.items.single { it.id == literalText.id })
        assertEquals(expected, observed)
    }

    @Test fun missingLiteralNullFilenameStillBlocksExport() = runBlocking {
        val photoDir = File(context.filesDir, "gear_photos")
        assertFalse(File(photoDir, "null").exists())
        val storage = SharedPreferencesGearStorage(context)
        assertTrue(storage.update {
            GearSnapshot(items = listOf(item("gear-claimed-photo", photo = "null")), kits = emptyList())
        } is GearUpdateResult.Updated)
        val error = runCatching { BackupArchiveManager(context).prepare() }.exceptionOrNull()
        assertTrue("A stored non-null photo reference may not silently disappear",
            error is IllegalArgumentException && error.message.orEmpty().contains("GEAR photo is missing or unreadable"))
    }

    private fun item(id: String, photo: String? = null, brand: String? = null, model: String? = null) =
        GearItem(
            id = id, name = "Synthetic gear $id", category = GearCategory.CAMPING,
            direction = GearDirection.UNIVERSAL, photoFileName = photo, brand = brand, model = model,
            purchasedAt = null, condition = GearCondition.GOOD, cost = null, quantity = 1,
            description = "", notes = "", createdAt = 1000L, updatedAt = 1000L
        )
}
