package ru.dikora.app.datahub

import android.content.Context
import org.json.JSONObject
import ru.dikora.app.data.knowledge.*
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption.*
import java.security.interfaces.ECPublicKey
import java.time.LocalDate

internal data class SourceDates(val title: String, val published: String, val checked: String, val effective: String)
internal data class HubStatus(val version: Int, val checked: String?, val changes: String, val dates: SourceDates? = null)

/** Debug only. Run on a worker thread. Single process, three slots so staging cannot overwrite rollback. */
internal class HubCatalog(
    private val context: Context,
    private val trusted: ECPublicKey,
    private val today: () -> LocalDate = { LocalDate.now() }
) {
    private companion object { val lock = Any() }
    private val bundle by lazy { AssetKnowledgeCatalogProvider(context).load().getOrThrow() }
    private val pointer = File(context.noBackupFilesDir, "d001.json")
    private fun prefs(slot: Int) = context.getSharedPreferences("d001.slot.$slot", Context.MODE_PRIVATE)
    private fun hash(slot: Int) = digest((prefs(slot).all.values.single() as String).toByteArray())
    private fun state() = if (pointer.exists()) JSONObject(pointer.readText()) else JSONObject()
    private fun publish(next: JSONObject) {
        val temp = File(pointer.parentFile, "d001.pending")
        FileOutputStream(temp).use { it.write(next.toString().toByteArray()); it.fd.sync() }
        Files.move(temp.toPath(), pointer.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
    }

    private fun read(meta: JSONObject?, allowExpired: Boolean = false): KnowledgeCatalog? = runCatching {
        requireNotNull(meta)
        val slot = meta.getInt("slot")
        require(slot in 0..2 && meta.getString("hash") == hash(slot))
        require(meta.getInt("bundle") == bundle.revision && (allowExpired || today() <= LocalDate.parse(meta.getString("until"))))
        val stored = SharedPreferencesKnowledgeCatalogStorage(prefs(slot)).load()
        requireNotNull((stored as KnowledgeCatalogLoadResult.Success).catalog)
    }.getOrNull()

    private fun current(): Pair<KnowledgeCatalog, JSONObject?> {
        val s = runCatching { state() }.getOrNull()
        for (key in listOf("active", "previous")) {
            val meta = s?.optJSONObject(key)
            read(meta)?.let { return it to meta }
        }
        return bundle to null
    }

    fun status() = synchronized(lock) {
        val (catalog, meta) = current()
        HubStatus(catalog.revision, meta?.getString("checked"), meta?.getString("changes") ?: "Встроенная база",
            meta?.optJSONObject("first")?.let {
                SourceDates(it.getString("title"), it.getString("published"), it.getString("checked"), it.getString("effective"))
            })
    }

    fun load(): KnowledgeLoadResult = synchronized(lock) {
        val catalog = current().first
        val snapshot = object : KnowledgeCatalogStorage {
            override fun load() = KnowledgeCatalogLoadResult.Success(catalog)
            override fun replace(catalog: KnowledgeCatalog): KnowledgeWriteResult = error("Read only")
        }
        KnowledgeRepository(snapshot, SharedPreferencesKnowledgePersonalStorage(context),
            KnowledgeCatalogProvider { Result.success(bundle) }).load()
    }

    fun install(packet: HubPacket, beforeCommit: () -> Unit = {}) = synchronized(lock) {
        val day = today()
        val update = packet.verify(trusted, day)
        val s = state()
        val active = s.optJSONObject("active")
        val old = if (active == null) bundle else requireNotNull(read(active, allowExpired = update.base == 0))
        require(update.revision > maxOf(old.revision, s.optInt("high")))
        require(update.base == 0 || (active != null && update.base == old.revision))
        val versions = active?.getJSONObject("versions")?.let { JSONObject(it.toString()) } ?: JSONObject()
        val articles = old.articles.associateBy { it.id }.toMutableMap()
        if (update.base == 0) require(update.changes.map { it.id }.containsAll(versions.keys().asSequence().toList()))
        update.changes.forEach { change ->
            val previous = versions.optJSONObject(change.id)
            require(previous != null || (change.id !in articles && !change.article.isArchived))
            if (previous?.getString("fingerprint") == change.fingerprint) return@forEach
            require(change.version > (previous?.getInt("version") ?: 0))
            versions.put(change.id, JSONObject().put("version", change.version).put("until", change.freshUntil.toString()).put("fingerprint", change.fingerprint))
            articles[change.id] = change.article
        }
        require(versions.length() <= 2000)
        val slot = (0..2).first { it != active?.getInt("slot") && it != s.optJSONObject("previous")?.getInt("slot") }
        val staged = KnowledgeCatalog(update.revision, articles.values.toList())
        val result = SharedPreferencesKnowledgeCatalogStorage(prefs(slot)).replace(staged)
        check(result == KnowledgeWriteResult.Updated) { result.toString() }
        val first = update.changes.first().dates
        val meta = JSONObject().put("first", JSONObject().put("title", first.title)
            .put("published", first.published).put("checked", first.checked).put("effective", first.effective))
            .put("slot", slot).put("hash", hash(slot)).put("versions", versions)
            .put("bundle", bundle.revision).put("checked", day.toString())
            .put("until", versions.keys().asSequence().map { versions.getJSONObject(it).getString("until") }.min())
            .put("changes", update.changes.joinToString(limit = 3) {
                (if (it.article.isArchived) "В архиве · " else "") + it.article.title
            })
        check(read(meta) == staged)
        beforeCommit()
        publish(JSONObject().put("active", meta).put("previous", active).put("high", update.revision))
    }

    fun rollback() = synchronized(lock) {
        val s = state()
        val previous = s.optJSONObject("previous")
        if (previous != null) requireNotNull(read(previous))
        publish(JSONObject().put("active", previous).put("high", s.getInt("high")))
    }
}
