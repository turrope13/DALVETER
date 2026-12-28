package ru.dikora.app.data.backup

import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Base64

/** Read-only intent; not a transaction, and no authority to open any target path. */
internal data class MapPhotoRestoreIntent(
    val archivePath: String, val ownerId: String, val position: Int, val localName: String,
    val sha256: String, val byteCount: Int, val targetAlreadyMatches: Boolean
)

/**
 * Narrow v2 MAP-only preflight on bytes from ONE already validated archive snapshot.
 * The caller must provide a complete target filename-to-digest inventory and recheck it
 * and these byte digests under a future restore transaction. No files are read or written here.
 * Unsupported/deduplicated media and collisions fail closed, not silently skipped.
 */
internal object MapPhotoRestorePlan {
    private const val MAX_PHOTOS = 64
    private const val MAX_BYTES = 64L * 1024 * 1024
    private val digestPattern = Regex("[0-9a-f]{64}")
    private val namePattern = Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,119}\\.(?:jpg|jpeg|png|webp)")
    private val mimeByExtension = mapOf("jpg" to "image/jpeg", "jpeg" to "image/jpeg", "png" to "image/png", "webp" to "image/webp")

    fun prepare(
        manifestBytes: ByteArray, mapBytes: ByteArray, contractBytes: ByteArray,
        media: List<Pair<String, ByteArray>>, targetDigests: Map<String, String>
    ): List<MapPhotoRestoreIntent> {
        require(manifestBytes.size in 1..1_048_576 && mapBytes.size in 1..8_388_608 && contractBytes.size in 1..16_777_216)
        require(media.size in 1..MAX_PHOTOS && media.all { it.second.isNotEmpty() && it.second.size <= 8_388_608 })
        require(media.sumOf { it.second.size.toLong() } <= MAX_BYTES)
        require(targetDigests.size <= 4096 && targetDigests.values.all(digestPattern::matches))
        val manifest = JSONObject(manifestBytes.toString(Charsets.UTF_8))
        val map = JSONObject(mapBytes.toString(Charsets.UTF_8))
        val contract = JSONObject(contractBytes.toString(Charsets.UTF_8))
        require(manifest.getString("format") == "DIKORA_BACKUP" && manifest.getInt("formatVersion") == 2)
        require(manifest.getString("portableContractPath") == "contract/portable-data.json")
        require(map.getInt("schemaVersion") == 1 && map.getJSONArray("offlineMaps").length() == 0 && contract.getInt("schemaVersion") == 1)
        val declarations = rows(manifest.getJSONArray("files"), 8192).associateByUnique { it.getString("path") }
        fun bind(path: String, bytes: ByteArray, module: String): JSONObject {
            val item = requireNotNull(declarations[path])
            require(item.getString("module") == module && item.getLong("size") == bytes.size.toLong())
            require(item.getString("sha256") == sha(bytes))
            return item
        }
        bind("data/map.json", mapBytes, "MAP")
        bind("contract/portable-data.json", contractBytes, "CONTRACT")
        val mediaByPath = media.associateUnique()
        require(declarations.keys.filter { it.startsWith("media/") }.toSet() == mediaByPath.keys)
        require(mediaByPath.keys.all { it.startsWith("media/photos/map/") })
        val rawRows = JSONArray(map.getJSONObject("stores").getJSONObject("dikora_local").getJSONObject("saved_places").getString("value"))
        val places = rows(rawRows, 4096).associateByUnique { it.getString("id") }
        val records = rows(contract.getJSONArray("records"), 8192).filter { it.getString("entityType") == "MAP_PLACE" }
            .associateByUnique { it.getString("stableId") }
        require(records.keys == places.keys && records.values.all { it.getString("module") == "MAP" })
        val mediaManifest = rows(contract.getJSONArray("mediaManifest"), MAX_PHOTOS).associateByUnique { it.getString("mediaId") }
        require(mediaManifest.size == mediaByPath.size)
        val usedPaths = mutableSetOf<String>()
        val usedMediaIds = mutableSetOf<String>()
        val usedNames = mutableSetOf<String>()
        val intents = mutableListOf<MapPhotoRestoreIntent>()
        for ((id, place) in places) {
            require(id.length in 1..256)
            val rawNames = place.getJSONArray("photoFileNames")
            require(rawNames.length() <= MAX_PHOTOS)
            val record = requireNotNull(records[id])
            // Portable payload deliberately omits local photo filenames. Bind by stable ID and media position.
            require(record.getJSONObject("payload").getString("id") == id)
            val refs = rows(record.getJSONArray("mediaReferences"), MAX_PHOTOS)
            require(refs.size == rawNames.length())
            for (position in 0 until rawNames.length()) {
                val name = rawNames.getString(position)
                require(namePattern.matches(name) && !name.contains("..") && usedNames.add(name.lowercase(java.util.Locale.ROOT)))
                val ref = refs.single { it.getInt("position") == position }
                val portableId = ref.getString("mediaId")
                require(usedMediaIds.add(portableId))
                val p = requireNotNull(mediaManifest[portableId])
                val owner = p.getJSONObject("owner")
                require(owner.getString("module") == "MAP" && owner.getString("entityType") == "MAP_PLACE" && owner.getString("stableId") == id)
                require(p.getJSONArray("additionalOwners").length() == 0 && p.getJSONArray("duplicatePaths").length() == 0)
                val path = p.getString("archivePath")
                require(usedPaths.add(path))
                val bytes = requireNotNull(mediaByPath[path])
                val d = bind(path, bytes, "MAP")
                val sourceMediaId = "$id#photo-$position"
                val mime = requireNotNull(mimeByExtension[name.substringAfterLast('.')])
                val archiveExtension = if (mime == "image/jpeg") "jpg" else name.substringAfterLast('.')
                require(path == "media/photos/map/${segment(id)}/${segment(sourceMediaId)}.$archiveExtension")
                require(d.getString("ownerRecordId") == id && d.getString("mediaId") == sourceMediaId && d.getString("mediaKind") == "photo")
                require(d.getString("mimeType") == mime && p.getString("mimeType") == mime)
                require(p.getString("verificationStatus") == "VERIFIED" && p.getLong("byteSize") == bytes.size.toLong())
                val hash = sha(bytes)
                require(p.getString("sha256") == hash && portableId == "sha256:$hash")
                require(targetDigests.keys.none { it != name && it.equals(name, ignoreCase = true) }) { "MAP_PHOTO_TARGET_COLLISION" }
                val existing = targetDigests[name]
                require(existing == null || existing == hash) { "MAP_PHOTO_TARGET_COLLISION" }
                intents += MapPhotoRestoreIntent(path, id, position, name, hash, bytes.size, existing == hash)
            }
        }
        require(usedPaths == mediaByPath.keys && usedMediaIds == mediaManifest.keys && intents.size in 1..MAX_PHOTOS)
        return intents.toList()
    }

    private fun rows(array: JSONArray, max: Int): List<JSONObject> {
        require(array.length() <= max)
        return (0 until array.length()).map(array::getJSONObject)
    }
    private fun List<JSONObject>.associateByUnique(key: (JSONObject) -> String): Map<String, JSONObject> =
        associateBy(key).also { require(it.size == size) }
    private fun List<Pair<String, ByteArray>>.associateUnique(): Map<String, ByteArray> =
        toMap().also { require(it.size == size) }
    private fun segment(value: String): String = Base64.getUrlEncoder().withoutPadding().encodeToString(value.toByteArray(Charsets.UTF_8))
    private fun sha(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) }
}
