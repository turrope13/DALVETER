package ru.dikora.app.data.backup

import java.io.IOException
import java.security.MessageDigest
import java.util.UUID
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class RestoreScopedOperationMetadataTest {
    private val id = UUID.fromString("54844c41-21c8-431b-b350-bff803c5320d")
    private val refs = "01".repeat(32)
    private val baseline = "23".repeat(32)
    private val candidate = "ab".repeat(32)
    private val payload = "1|MAP_ROOM_V1|$id|1|1|$refs|$baseline|$candidate"
    private val metadata = RestoreScopedOperationMetadata(id, 1, 1, refs, baseline, candidate)

    @Test fun canonicalRecordRoundTrips() {
        val expected = signed(payload)
        val actual = RestoreScopedOperationMetadataCodec.encode(metadata)
        assertArrayEquals(expected, actual)
        assertEquals(metadata, RestoreScopedOperationMetadataCodec.decode(actual, id))
    }

    @Test fun validRecordCannotBeReboundToAnotherOperation() {
        assertThrows(IOException::class.java) {
            RestoreScopedOperationMetadataCodec.decode(signed(payload), UUID(0, 0))
        }
    }

    @Test fun rejectsUnsupportedVersionsEvenWithValidChecksum() {
        reject(signed(payload.replaceFirst("1|MAP_ROOM", "2|MAP_ROOM")))
        reject(signed(payload.replace("|1|1|", "|2|1|")))
        reject(signed(payload.replace("|1|1|", "|1|2|")))
        reject(signed(payload.replace("MAP_ROOM_V1", "GEAR_PLANNER_V1")))
    }

    @Test fun rejectsNoncanonicalFieldsEvenWithValidChecksum() {
        reject(signed(payload.replace(id.toString(), id.toString().uppercase())))
        reject(signed(payload.replace(id.toString(), "1-1-1-1-1")))
        reject(signed(payload.replace("|1|1|", "|01|1|")))
        reject(signed(payload.replace(candidate, candidate.uppercase())))
        reject(signed(payload.replace(candidate, candidate.dropLast(1))))
        reject(signed("$payload|extra"))
    }

    @Test fun rejectsTornExtendedAndCorruptRecords() {
        val canonical = signed(payload)
        for (size in 0 until canonical.size) reject(canonical.copyOf(size))
        reject(canonical + byteArrayOf(10))
        reject(canonical + byteArrayOf(0))
        reject(canonical.clone().apply { this[100] = 100 })
        reject(canonical.clone().apply { this[100] = 0xff.toByte() })
        reject(ByteArray(4096))
    }

    @Test fun encoderRefusesUnsupportedAndMalformedMetadata() {
        assertThrows(IllegalArgumentException::class.java) {
            RestoreScopedOperationMetadataCodec.encode(metadata.copy(mapSchemaVersion = 2))
        }
        assertThrows(IllegalArgumentException::class.java) {
            RestoreScopedOperationMetadataCodec.encode(metadata.copy(roomSchemaVersion = 2))
        }
        assertThrows(IllegalArgumentException::class.java) {
            RestoreScopedOperationMetadataCodec.encode(metadata.copy(preparationReferenceSha256 = refs + "0"))
        }
        assertThrows(IllegalArgumentException::class.java) {
            RestoreScopedOperationMetadataCodec.encode(metadata.copy(candidateManifestSha256 = candidate.uppercase()))
        }
    }

    private fun reject(bytes: ByteArray) {
        assertThrows(IOException::class.java) { RestoreScopedOperationMetadataCodec.decode(bytes, id) }
    }

    private fun signed(body: String): ByteArray {
        val checksum = MessageDigest.getInstance("SHA-256").digest(body.toByteArray(Charsets.US_ASCII))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
        return "$body|$checksum".toByteArray(Charsets.US_ASCII)
    }
}
