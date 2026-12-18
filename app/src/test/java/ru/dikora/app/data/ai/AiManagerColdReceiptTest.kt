package ru.dikora.app.data.ai

import android.content.Context
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AiManagerColdReceiptTest {
    private val context = RuntimeEnvironment.getApplication()
    // Synthetic header only; no model weights, loading, downloads or network.
    private val fixture = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
        .put(byteArrayOf(71, 71, 85, 70)).putInt(3).putLong(1L).putLong(0L).array()
    private val fixtureHash = MessageDigest.getInstance("SHA-256").digest(fixture)
        .joinToString("") { "%02x".format(it.toInt() and 0xff) }

    private fun metadata(hash: String) = AiModelRegistry.QWEN_2_5_0_5B.copy(
        id = "synthetic-test-only", downloadSizeBytes = fixture.size.toLong(),
        sha256Checksum = hash, downloadUrl = "")

    @Test fun coldManagerDoesNotTrustLegacyReceipt() {
        val record = metadata("0".repeat(64))
        val initial = AiModelManager(context)
        val owned = initial.getModelFile(record).apply { writeBytes(fixture) }
        assertTrue(initial.isModelInstalled(record))
        val prefs = context.getSharedPreferences("dikora_ai_model_meta", Context.MODE_PRIVATE)
        assertTrue(prefs.edit()
            .putString("verified_sha256_${record.id}", record.sha256Checksum)
            .putLong("verified_timestamp_${record.id}", owned.lastModified())
            .putLong("verified_length_${record.id}", owned.length()).commit())
        assertFalse("cold manager must digest actual bytes", AiModelManager(context).verifyIntegrityQuick(record))
    }

    @Test fun exactDigestWorksAndDeletionDoesNotReportAnInstalledModel() {
        val record = metadata(fixtureHash)
        val manager = AiModelManager(context)
        manager.getModelFile(record).writeBytes(fixture)
        assertTrue(manager.verifyIntegrityQuick(record))
        assertTrue(manager.verifyIntegrityQuick(record, forceFresh = true))
        assertTrue(manager.deleteModel(record))
        assertFalse(manager.verifyIntegrityQuick(record))
        assertFalse(AiModelManager(context).verifyIntegrityQuick(record))
    }
}
