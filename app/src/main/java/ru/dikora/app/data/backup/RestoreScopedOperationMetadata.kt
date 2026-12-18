package ru.dikora.app.data.backup

import java.io.IOException
import java.security.MessageDigest
import java.util.UUID

/**
 * Experimental MAP_ROOM_V1 metadata, separate from the legacy phase journal.
 * These are operation-time references, not a predicate over ordinary later edits.
 */
internal data class RestoreScopedOperationMetadata(
    val operationId: UUID,
    val mapSchemaVersion: Int,
    val roomSchemaVersion: Int,
    val preparationReferenceSha256: String,
    val baselineManifestSha256: String,
    val candidateManifestSha256: String
)

/**
 * Canonical, fixed-size ASCII encoding. The checksum detects corruption, not
 * tampering. Callers must still verify the independently pinned references and
 * actual snapshots; successful decoding neither admits nor performs a restore.
 */
internal object RestoreScopedOperationMetadataCodec {
    private const val VERSION = "1"
    private const val SCOPE = "MAP_ROOM_V1"
    private const val MAP_SCHEMA = 1
    private const val ROOM_SCHEMA = 1
    private const val UUID_LENGTH = 36
    private const val HASH_LENGTH = 64
    private const val FIELD_COUNT = 9
    private const val RECORD_BYTES = VERSION.length + SCOPE.length + UUID_LENGTH +
        2 + 4 * HASH_LENGTH + FIELD_COUNT - 1
    private const val HEX = "0123456789abcdef"
    private val canonicalHash = Regex("[0-9a-f]{64}")

    fun encode(metadata: RestoreScopedOperationMetadata): ByteArray {
        require(metadata.mapSchemaVersion == MAP_SCHEMA && metadata.roomSchemaVersion == ROOM_SCHEMA) {
            "Unsupported scoped restore schema"
        }
        require(canonicalHash.matches(metadata.preparationReferenceSha256) &&
            canonicalHash.matches(metadata.baselineManifestSha256) &&
            canonicalHash.matches(metadata.candidateManifestSha256)
        ) { "Invalid scoped restore digest" }
        val payload = listOf(
            VERSION, SCOPE, metadata.operationId, metadata.mapSchemaVersion, metadata.roomSchemaVersion,
            metadata.preparationReferenceSha256, metadata.baselineManifestSha256, metadata.candidateManifestSha256
        ).joinToString("|")
        return "$payload|${checksum(payload)}".toByteArray(Charsets.US_ASCII)
    }

    /** Throws without returning metadata when the record cannot be verified. */
    fun decode(bytes: ByteArray, expectedOperationId: UUID): RestoreScopedOperationMetadata {
        if (bytes.size != RECORD_BYTES || bytes.any { it.toInt() !in 0x21..0x7e })
            throw IOException("Invalid scoped restore metadata size or encoding")
        val fields = bytes.toString(Charsets.US_ASCII).split('|')
        if (fields.size != FIELD_COUNT || fields[0] != VERSION || fields[1] != SCOPE ||
            fields[2] != expectedOperationId.toString() ||
            fields[3] != MAP_SCHEMA.toString() || fields[4] != ROOM_SCHEMA.toString() ||
            (5..8).any { !canonicalHash.matches(fields[it]) }
        ) throw IOException("Invalid scoped restore metadata identity or fields")
        val result = RestoreScopedOperationMetadata(
            expectedOperationId, MAP_SCHEMA, ROOM_SCHEMA, fields[5], fields[6], fields[7]
        )
        if (!bytes.contentEquals(encode(result))) throw IOException("Invalid scoped restore metadata checksum")
        return result
    }

    private fun checksum(payload: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.US_ASCII))
        return buildString(HASH_LENGTH) {
            for (byte in digest) {
                val value = byte.toInt() and 0xff
                append(HEX[value ushr 4])
                append(HEX[value and 0xf])
            }
        }
    }
}
