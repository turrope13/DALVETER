package ru.dikora.app.data.armory

import java.io.*
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.StandardCopyOption.*
import java.nio.file.StandardOpenOption.*
import java.security.MessageDigest
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class ArmoryDocumentKind(val code: Int, val label: String) {
    LICENSE(1, "Лицензия"), PERMIT(2, "Разрешение"), HUNTING_TICKET(3, "Охотничий билет"),
    OTHER(4, "Другой документ")
}
data class ArmoryDocument(val id: UUID, val kind: ArmoryDocumentKind, val endDate: LocalDate?, val reviewedOn: LocalDate?)
enum class ArmoryDeadline { UNKNOWN, PASSED, TODAY, SOON, LATER }
data class ArmoryDocumentStatus(val deadline: ArmoryDeadline, val days: Long?, val reviewToday: Boolean)

fun parseArmoryDate(raw: String): LocalDate? {
    if (!raw.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}"))) return null
    return runCatching { LocalDate.parse(raw) }.getOrNull()?.takeIf { it.year in 1900..2100 }
}

fun armoryDocumentStatus(doc: ArmoryDocument, today: LocalDate): ArmoryDocumentStatus {
    val days = doc.endDate?.let { ChronoUnit.DAYS.between(today, it) }
    return ArmoryDocumentStatus(when {
        days == null -> ArmoryDeadline.UNKNOWN
        days < 0 -> ArmoryDeadline.PASSED
        days == 0L -> ArmoryDeadline.TODAY
        days <= 30 -> ArmoryDeadline.SOON
        else -> ArmoryDeadline.LATER
    }, days, doc.reviewedOn == today)
}

data class ArmorySnapshot(val records: List<ArmoryDocument>, val revision: String?)
internal object ArmoryCodec {
    const val LIMIT = 64
    const val MAX_BYTES = 4096
    private const val MAGIC = 0x44564131
    private const val NULL_DATE = Long.MIN_VALUE
    private val aad = "DALVETER/armory/documents/v1".toByteArray(Charsets.UTF_8)
    private fun validDate(date: LocalDate?) = date == null || date.year in 1900..2100
    fun encode(records: List<ArmoryDocument>): ByteArray {
        require(records.size <= LIMIT && records.map { it.id }.distinct().size == records.size)
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).use { out ->
            out.writeInt(records.size)
            for (record in records) {
                require(validDate(record.endDate) && validDate(record.reviewedOn))
                out.writeLong(record.id.mostSignificantBits); out.writeLong(record.id.leastSignificantBits)
                out.writeByte(record.kind.code)
                out.writeLong(record.endDate?.toEpochDay() ?: NULL_DATE)
                out.writeLong(record.reviewedOn?.toEpochDay() ?: NULL_DATE)
            }
        }
        return buffer.toByteArray()
    }
    fun decode(bytes: ByteArray): List<ArmoryDocument> = DataInputStream(ByteArrayInputStream(bytes)).use { input ->
        val n = input.readInt()
        require(n in 0..LIMIT && bytes.size == 4 + n * 33)
        fun date(): LocalDate? {
            val value = input.readLong()
            return if (value == NULL_DATE) null else LocalDate.ofEpochDay(value).also { require(validDate(it)) }
        }
        val records = List(n) {
            val id = UUID(input.readLong(), input.readLong())
            val code = input.readUnsignedByte()
            val kind = ArmoryDocumentKind.entries.single { it.code == code }
            ArmoryDocument(id, kind, date(), date())
        }
        require(records.map { it.id }.distinct().size == n && input.read() == -1)
        records
    }
    fun seal(records: List<ArmoryDocument>, key: SecretKey): ByteArray {
        val plain = encode(records)
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            require(cipher.iv.size == 12)
            cipher.updateAAD(aad)
            return ByteBuffer.allocate(16 + plain.size + 16).putInt(MAGIC).put(cipher.iv).put(cipher.doFinal(plain)).array()
        } finally { plain.fill(0) }
    }
    fun open(bytes: ByteArray, key: SecretKey): List<ArmoryDocument> {
        require(bytes.size in 36..MAX_BYTES && ByteBuffer.wrap(bytes).int == MAGIC)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, bytes.copyOfRange(4,16)))
        cipher.updateAAD(aad)
        val plain = cipher.doFinal(bytes,16,bytes.size-16)
        try { return decode(plain) } finally { plain.fill(0) }
    }
}

/** App-private, no-backup directory; caller uses IO thread. Key must be platform-owned. */
class ArmoryDocumentStore(directory: File, private val key: (create: Boolean) -> SecretKey) {
    private val root = directory.canonicalFile.toPath()
    private val target = root.resolve("documents.dva")
    private fun <T> locked(block: () -> T): T = synchronized(processLock) {
        Files.createDirectories(root)
        FileChannel.open(root.resolve(".documents.lock"), CREATE, WRITE, NOFOLLOW_LINKS).use { channel ->
            channel.lock().use { block() }
        }
    }
    private fun revision(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) }
    private fun read(): ArmorySnapshot {
        if (Files.notExists(target, NOFOLLOW_LINKS)) return ArmorySnapshot(emptyList(), null)
        require(Files.isRegularFile(target, NOFOLLOW_LINKS))
        val size = Files.size(target)
        require(size in 36L..ArmoryCodec.MAX_BYTES.toLong())
        val bytes = ByteArray(size.toInt())
        DataInputStream(Files.newInputStream(target, READ, NOFOLLOW_LINKS)).use { it.readFully(bytes); require(it.read() == -1) }
        return ArmorySnapshot(ArmoryCodec.open(bytes,key(false)), revision(bytes))
    }
    fun load(): ArmorySnapshot = locked { read() }
    fun save(records: List<ArmoryDocument>, expectedRevision: String?): ArmorySnapshot = locked {
        val current = read()
        check(current.revision == expectedRevision) { "Данные изменились; обновите список" }
        val bytes = ArmoryCodec.seal(records,key(current.revision == null))
        val temp = Files.createTempFile(root, ".armory-", ".tmp")
        try {
            FileOutputStream(temp.toFile()).use { it.write(bytes); it.fd.sync() }
            Files.move(temp,target,ATOMIC_MOVE,REPLACE_EXISTING)
            val actual = read()
            check(actual.revision == revision(bytes) && actual.records == records)
            actual
        } finally { Files.deleteIfExists(temp) }
    }
    private companion object { val processLock = Any() }
}
