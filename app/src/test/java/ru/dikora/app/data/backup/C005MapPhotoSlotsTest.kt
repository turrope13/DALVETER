package ru.dikora.app.data.backup

import java.io.ByteArrayOutputStream
import java.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class C005MapPhotoSlotsTest {
    private val manager = BackupArchiveManager(RuntimeEnvironment.getApplication())

    private fun archive(position: Int?, names: Any? = JSONArray().put("sample.png"), second: Boolean = false): ByteArray {
        val modules = PortableDataContractBuilder.requiredModules + listOf("RELATIONSHIPS", "SETTINGS")
        val sources = modules.map { module ->
            val payload = JSONObject().put("schemaVersion", 1)
            if (module == "MAP") {
                val place = JSONObject().put("id", "p").put("photoFileNames", names)
                val places = JSONObject().put("type", "string").put("value", JSONArray().put(place).toString())
                payload.put("stores", JSONObject().put("dikora_local", JSONObject().put("saved_places", places)))
            }
            val bytes = payload.toString().toByteArray()
            BackupSource("data/${module.lowercase()}.json", module, bytes.size.toLong(), bytes)
        }.toMutableList()
        for (slot in listOfNotNull(position, if (second) 1 else null)) {
            val png = Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII="
            )
            val id = "p#photo-$slot"
            fun segment(value: String) = Base64.getUrlEncoder().withoutPadding().encodeToString(value.toByteArray())
            sources += BackupSource("media/photos/map/${segment("p")}/${segment(id)}.png", "MAP",
                png.size.toLong(), png, expectedMime = "image/png", ownerRecordId = "p", mediaId = id,
                mediaKind = "photo", localReference = "sample.png")
        }
        val summaries = modules.map { BackupModuleSummary(it, if (it == "MAP") 1 else 0) }
        val plan = BackupPlan("test-map", "2026-01-01T00:00:00Z", sources, summaries, emptyList())
        return ByteArrayOutputStream().also { manager.write(it, plan) }.toByteArray()
    }

    private fun validate(bytes: ByteArray) = manager.validate(bytes.inputStream())

    private fun assertRejected(bytes: ByteArray) {
        val report = validate(bytes)
        assertEquals(BackupValidationStatus.INVALID, report.status)
        assertEquals(BackupVerificationStatus.INVALID, report.mediaValidation)
        assertEquals(BackupVerificationStatus.INVALID, report.mapPhotoSlots)
        assertEquals(BackupRestoreReadiness.BLOCKED, report.restoreReadiness)
        assertTrue(report.errors.any { it.contains("MAP") })
    }

    @Test fun matchingSlotIsReadableButRestoreRemainsClosed() {
        val report = validate(archive(0))
        assertEquals(BackupValidationStatus.VALID_WITH_WARNINGS, report.status)
        assertEquals(BackupVerificationStatus.VALID, report.mediaValidation)
        assertEquals(BackupVerificationStatus.VALID, report.mapPhotoSlots)
        assertEquals(BackupRestoreReadiness.BLOCKED, report.restoreReadiness)
    }

    @Test fun twoDistinctSlotsMayShareContent() {
        val bytes = archive(0, JSONArray().put("sample.png").put("copy.png"), second = true)
        val report = validate(bytes)
        assertEquals(BackupValidationStatus.VALID_WITH_WARNINGS, report.status)
        assertEquals(2, report.photoCount)
        assertEquals(BackupVerificationStatus.VALID, report.mediaValidation)
        assertEquals(BackupVerificationStatus.VALID, report.mapPhotoSlots)
    }

    @Test fun secondFileMissingIsInvalid() =
        assertRejected(archive(0, JSONArray().put("sample.png").put("copy.png")))

    @Test fun missingFileIsInvalid() = assertRejected(archive(null))

    @Test fun wrongSlotWithMatchingOwnerAndCountIsInvalid() = assertRejected(archive(1))

    @Test fun photoBeyondExplicitEmptyListIsInvalid() = assertRejected(archive(0, JSONArray()))

    @Test fun blankFilenameIsInvalid() = assertRejected(archive(0, JSONArray().put(" ")))

    @Test fun nonStringFilenameIsInvalid() = assertRejected(archive(0, JSONArray().put(42)))

    @Test fun nonLocalFilenameIsInvalid() = assertRejected(archive(0, JSONArray().put("../sample.png")))

    @Test fun nullableLegacyPhotoListIsReadableWithoutConfirmingSlots() {
        val report = validate(archive(null, JSONObject.NULL))
        assertEquals(BackupValidationStatus.VALID_WITH_WARNINGS, report.status)
        assertEquals(BackupVerificationStatus.NOT_VERIFIED, report.mediaValidation)
        assertEquals(BackupVerificationStatus.NOT_VERIFIED, report.mapPhotoSlots)
    }

    @Test fun malformedListIsInvalid() = assertRejected(archive(0, "sample.png"))

    @Test fun absentSlotMetadataDoesNotProveMediaIntegrity() {
        val report = validate(archive(0, null))
        assertEquals(BackupValidationStatus.VALID_WITH_WARNINGS, report.status)
        assertEquals(BackupVerificationStatus.NOT_VERIFIED, report.mediaValidation)
        assertEquals(BackupVerificationStatus.NOT_VERIFIED, report.mapPhotoSlots)
        assertEquals(BackupVerificationStatus.PARTIAL, report.overallVerification)
    }
}
