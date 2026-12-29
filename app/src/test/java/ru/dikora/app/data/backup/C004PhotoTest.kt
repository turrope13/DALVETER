package ru.dikora.app.data.backup

import java.io.ByteArrayOutputStream
import java.util.Base64
import kotlinx.coroutines.runBlocking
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
class C004PhotoTest {
    private val manager = BackupArchiveManager(RuntimeEnvironment.getApplication())

    private fun archive(position: Int?): ByteArray {
        val modules = PortableDataContractBuilder.requiredModules + listOf("RELATIONSHIPS", "SETTINGS")
        val sources = modules.map { module ->
            val payload = JSONObject().put("schemaVersion", 1)
            if (module == "MAP") {
                val place = JSONObject().put("id", "p").put("photoFileNames", JSONArray().put("sample.png"))
                val places = JSONObject().put("type", "string").put("value", JSONArray().put(place).toString())
                payload.put("stores", JSONObject().put("dikora_local", JSONObject().put("saved_places", places)))
            }
            val bytes = payload.toString().toByteArray()
            BackupSource("data/${module.lowercase()}.json", module, bytes.size.toLong(), bytes)
        }.toMutableList()
        if (position != null) {
            val png = Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII="
            )
            val id = "p#photo-$position"
            fun segment(value: String) = Base64.getUrlEncoder().withoutPadding().encodeToString(value.toByteArray())
            sources += BackupSource("media/photos/map/${segment("p")}/${segment(id)}.png", "MAP",
                png.size.toLong(), png, expectedMime = "image/png", ownerRecordId = "p", mediaId = id,
                mediaKind = "photo", localReference = "sample.png")
        }
        val summaries = modules.map { BackupModuleSummary(it, if (it == "MAP") 1 else 0) }
        val plan = BackupPlan("test-map", "2026-01-01T00:00:00Z", sources, summaries, emptyList())
        return ByteArrayOutputStream().also { manager.write(it, plan) }.toByteArray()
    }

    // Check source slots independently of media rows generated only for files that exist.
    private fun mapSlotsMatch(bytes: ByteArray): Boolean {
        val report = manager.validate(bytes.inputStream())
        println("C004 MAP validator status=${report.status}, photos=${report.photoCount}")
        if (report.status !in setOf(BackupValidationStatus.VALID, BackupValidationStatus.VALID_WITH_WARNINGS)) return false
        val audit = ZipSecurityAuditor.audit(bytes.inputStream())
        if (!audit.success) return false
        val map = parseBackupObject(decodeBackupUtf8(requireNotNull(audit.entries.getValue("data/map.json").jsonBytes)))
        val raw = map.getJSONObject("stores").getJSONObject("dikora_local").getJSONObject("saved_places").get("value")
        val places = parseBackupArray(raw as String)
        val expected = mutableSetOf<Pair<String, String>>()
        for (index in 0 until places.length()) {
            val place = places.getJSONObject(index)
            val owner = place.get("id") as String
            val names = place.getJSONArray("photoFileNames")
            for (n in 0 until names.length()) {
                if ((names.get(n) as? String).isNullOrBlank() || !expected.add(owner to "$owner#photo-$n")) return false
            }
        }
        val files = requireNotNull(audit.manifestJson).getJSONArray("files")
        val observed = mutableSetOf<Pair<String, String>>()
        for (i in 0 until files.length()) {
            val file = files.getJSONObject(i)
            if (file.getString("module") != "MAP" || file.optString("mediaKind") != "photo") continue
            val entry = audit.entries[file.getString("path")] ?: return false
            if (entry.sha256 != file.getString("sha256") || entry.uncompressedSize <= 0) return false
            if (!observed.add(file.getString("ownerRecordId") to file.getString("mediaId"))) return false
        }
        return observed == expected
    }

    @Test fun missingPhotoAndWrongSlotAreDetectedEvenWhenWriterRebuildsManifest() {
        assertTrue(mapSlotsMatch(archive(0)))
        assertFalse(mapSlotsMatch(archive(null)))
        assertFalse(mapSlotsMatch(archive(1)))
    }

    @Test fun secondPublicImportIsStillBlockedForEachMode() = runBlocking {
        val bytes = archive(0)
        for (mode in BackupRestoreMode.entries) {
            repeat(2) {
                val error = manager.restore(bytes.inputStream(), mode).exceptionOrNull()
                assertTrue(error is IllegalStateException && error.message.orEmpty().contains("шлюзом безопасности"))
            }
        }
    }
}
