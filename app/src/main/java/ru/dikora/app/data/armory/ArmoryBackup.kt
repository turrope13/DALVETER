package ru.dikora.app.data.armory

import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Portable date-register backup, separate from the Android Keystore format. */
object ArmoryBackup {
    private const val MAGIC = 0x44564231 // DVB1
    private const val HEADER = 32
    private const val TAG = 16
    private const val ITERATIONS = 600_000
    const val MAX_BYTES = HEADER + TAG + 4 + 64 * 33
    private val domain = "DALVETER/armory/backup/v1".toByteArray(Charsets.UTF_8)
    private val random = SecureRandom()

    // ASCII passphrases keep PBKDF2 character encoding portable across providers.
    fun validPassword(password: CharArray): Boolean = password.size in 12..128 && password.all { it in ' '..'~' } && password.any { it != ' ' }
    private fun key(password: CharArray, salt: ByteArray): SecretKeySpec {
        require(validPassword(password))
        val spec = PBEKeySpec(password, salt, ITERATIONS, 256)
        try {
            val raw = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            try { return SecretKeySpec(raw, "AES") } finally { raw.fill(0) }
        } finally { spec.clearPassword() }
    }
    fun seal(records: List<ArmoryDocument>, password: CharArray): ByteArray {
        val plain = ArmoryCodec.encode(records)
        try {
            val salt = ByteArray(16).also(random::nextBytes)
            val nonce = ByteArray(12).also(random::nextBytes)
            val header = ByteBuffer.allocate(HEADER).putInt(MAGIC).put(salt).put(nonce).array()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key(password, salt), GCMParameterSpec(128, nonce))
            cipher.updateAAD(domain); cipher.updateAAD(header)
            return header + cipher.doFinal(plain)
        } finally { plain.fill(0) }
    }
    fun open(bytes: ByteArray, password: CharArray): List<ArmoryDocument> {
        require(bytes.size in (HEADER + TAG + 4)..MAX_BYTES && (bytes.size - HEADER - TAG - 4) % 33 == 0)
        require(ByteBuffer.wrap(bytes).int == MAGIC)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(password, bytes.copyOfRange(4,20)), GCMParameterSpec(128, bytes.copyOfRange(20,32)))
        cipher.updateAAD(domain); cipher.updateAAD(bytes,0,HEADER)
        val plain = cipher.doFinal(bytes,HEADER,bytes.size-HEADER)
        try { return ArmoryCodec.decode(plain) } finally { plain.fill(0) }
    }
}

data class ArmoryMerge(val records: List<ArmoryDocument>, val added: Int, val unchanged: Int)

/** Never silently overwrite conflicting IDs or remove existing records. */
fun mergeArmoryBackup(current: List<ArmoryDocument>, incoming: List<ArmoryDocument>): ArmoryMerge {
    fun validate(records: List<ArmoryDocument>) { ArmoryCodec.encode(records).fill(0) }
    validate(current); validate(incoming)
    val existing = current.associateBy { it.id }
    val additions = incoming.filter { record ->
        val old = existing[record.id]
        require(old == null || old == record) { "Конфликт записей: импорт отменён" }
        old == null
    }
    val merged = current + additions
    validate(merged)
    return ArmoryMerge(merged, additions.size, incoming.size - additions.size)
}
