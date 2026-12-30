package ru.dikora.app.datahub

import org.json.JSONArray
import org.json.JSONObject
import ru.dikora.app.data.backup.guardBackupJson
import ru.dikora.app.data.knowledge.*
import ru.dikora.app.data.profile.HomeRegionCatalog
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.time.LocalDate
import java.time.ZoneOffset

internal data class HubPacket(val manifest: ByteArray, val payload: ByteArray, val signature: ByteArray)
internal data class Edition(val id: String, val version: Int, val article: KnowledgeArticle, val freshUntil: LocalDate, val fingerprint: String, val dates: SourceDates)
internal data class SpeciesUpdate(val revision: Int, val base: Int, val changes: List<Edition>)

internal fun digest(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes)
    .joinToString("") { "%02x".format(it) }

private fun JSONObject.keysExactly(names: String) {
    require(keys().asSequence().toSet() == names.split(" ").toSet())
}

private fun JSONObject.text(key: String) = (get(key) as String).also { require(it.isNotBlank() && it.length <= 8192) }
private fun JSONObject.number(key: String) = (get(key) as Int).also { require(it >= 0) }
private fun JSONObject.url(key: String) = text(key).also { require(it.length <= 2048 && isSafeKnowledgeSource(it)) }
private fun JSONObject.day(key: String) = LocalDate.parse(text(key))
private fun ByteArray.jsonText(root: Char): String = Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(this))
    .toString().also { guardBackupJson(it, root, maxDepth = 8, maxStringLength = 8192, maxTextLength = 4194304) }

private val stableId = Regex("[a-z0-9][a-z0-9._-]{0,95}")
private val species = setOf("FISH", "BIRDS", "MAMMALS", "PLANTS", "FUNGI", "INSECTS", "AMPHIBIANS", "REPTILES", "ARACHNIDS")

/** The trust anchor is supplied by the integrator, never looked up in the incoming packet. */
internal fun HubPacket.verify(trusted: ECPublicKey, today: LocalDate): SpeciesUpdate {
    require(manifest.size in 1..2048 && payload.size in 1..4194304 && signature.size in 1..80)
    val raw = manifest.copyOf()
    val data = payload.copyOf()
    require(trusted.params.curve.field.fieldSize == 256)
    require(Signature.getInstance("SHA256withECDSA").run {
        initVerify(trusted)
        update(raw)
        verify(signature)
    })
    val m = JSONObject(raw.jsonText('{'))
    m.keysExactly("schema algorithm mode version base count issued size sha256")
    require(m.number("schema") == 1 && m.text("algorithm") == "SHA256withECDSA-P256")
    val version = m.number("version")
    val base = m.number("base")
    require(version > base && m.text("mode") == if (base == 0) "full" else "delta")
    require(m.number("size") == data.size && m.text("sha256") == digest(data))
    val issued = m.day("issued")
    require(issued <= today)
    val items = JSONArray(data.jsonText('['))
    require(items.length() in 1..2000 && items.length() == m.number("count"))
    val changes = List(items.length()) { items.getJSONObject(it).edition(version, issued, today) }
    require(changes.map { it.id }.distinct().size == changes.size)
    return SpeciesUpdate(version, base, changes)
}

private fun JSONObject.edition(revision: Int, issued: LocalDate, today: LocalDate): Edition {
    keysExactly("schema id category region scope source document version published detected checked effective ends fresh_until status review values origin")
    require(number("schema") == 1 && text("category") == "species")
    val id = text("id")
    require(stableId.matches(id) && number("version") > 0)
    val region = text("region")
    require(region == "RU" || HomeRegionCatalog.find(region) != null)
    val checked = day("checked")
    val until = day("fresh_until")
    require(day("published") <= checked && day("detected") <= checked && checked <= issued)
    require(day("effective") <= issued && today <= until && (isNull("ends") || today <= day("ends")))
    val review = getJSONObject("review")
    review.keysExactly("ticket proof point")
    require(stableId.matches(review.text("ticket")))
    review.url("proof")
    review.text("point")
    val origin = getJSONObject("origin")
    val fields = getJSONObject("values")
    fields.keysExactly("group title summary body")
    origin.keysExactly("group title summary body")
    for (name in fields.keys()) {
        val citation = origin.getJSONObject(name)
        citation.keysExactly("url point")
        citation.url("url")
        citation.text("point")
    }
    val group = fields.text("group")
    require(group in species)
    val status = text("status")
    require(status == "confirmed" || status == "cancelled")
    val retired = status == "cancelled"
    val article = KnowledgeArticle(
        id, fields.text("title"), KnowledgeCategory.valueOf(group), fields.text("summary"), fields.text("body"),
        imageAssetPath = null, regionalNotes = "$region · ${text("scope")}", seasonalNotes = "",
        sourceTitle = text("document"), sourceUrl = url("source"),
        sourceStatus = if (retired) KnowledgeSourceStatus.WITHDRAWN else KnowledgeSourceStatus.VERIFIED,
        verifiedAt = checked.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        isOfflineAvailable = true, catalogRevision = revision, isArchived = retired,
    )
    return Edition(id, number("version"), article, if (isNull("ends")) until else minOf(until, day("ends")),
        digest(toString().toByteArray()), SourceDates(article.title, text("published"), text("checked"), text("effective")))
}
