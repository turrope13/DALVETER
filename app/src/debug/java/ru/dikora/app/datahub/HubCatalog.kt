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
internal data class HubChange(val title: String, val url: String)
internal data class HubPreview(val version: Int, val changes: List<HubChange>)
internal data class HubStatus(val version: Int, val checked: String?, val changes: String, val dates: SourceDates? = null,
    val source: String? = null, val warning: String? = null, val details: List<HubChange> = emptyList())

/** Debug only. Run on a worker thread. Single process, three slots so staging cannot overwrite rollback. */
internal class HubCatalog(
    private val context: Context,
    private val trusted: ECPublicKey,
    private val provider: KnowledgeCatalogProvider = AssetKnowledgeCatalogProvider(context),
    private val today: () -> LocalDate = { LocalDate.now() }
) {
    private companion object { val lock = Any() }
    private val bundle by lazy { provider.load().getOrThrow().also(::validateCatalog) }
    private val pointer = File(context.noBackupFilesDir, "d001.json")
    private fun prefs(slot: Int) = context.getSharedPreferences("d001.slot.$slot", Context.MODE_PRIVATE)
    private fun hash(slot: Int) = digest((prefs(slot).all.values.single() as String).toByteArray())
    // The durable commit record wins over a missing, stale or interrupted D002 pointer.
    private val journal = File(context.noBackupFilesDir, "d003.commit")

    private fun state(): JSONObject {
        if (journal.exists()) {
            val record = JSONObject(journal.readText())
            val body = record.getString("body")
            check(digest(body.toByteArray()) == record.getString("digest"))
            return JSONObject(body).also { check(it.getInt("journal") == 1) }
        }
        if (pointer.exists()) {
            val legacy = JSONObject(pointer.readText())
            check(!legacy.has("journal") && !legacy.has("schema") && legacy.getInt("high") > 0)
            for (key in listOf("active", "previous")) legacy.optJSONObject(key)?.let { meta ->
                check(meta.getInt("slot") in 0..2 && meta.getInt("bundle") > 0)
                LocalDate.parse(meta.getString("checked"))
                LocalDate.parse(meta.getString("until"))
                meta.getString("changes")
                meta.getJSONObject("versions")
                meta.optJSONObject("first")?.let { row ->
                    row.getString("title")
                    for (field in listOf("published", "checked", "effective")) LocalDate.parse(row.getString(field))
                }
            }
            return legacy
        }
        // Never guess that an orphaned slot is committed or reset the replay barrier.
        check((0..2).all { prefs(it).all.isEmpty() })
        return JSONObject()
    }

    private fun writeAtomic(target: File, data: String) {
        val temp = File(target.parentFile, target.name + ".pending")
        FileOutputStream(temp).use { it.write(data.toByteArray()); it.fd.sync() }
        Files.move(temp.toPath(), target.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
    }

    private fun publish(next: JSONObject) {
        val body = next.put("journal", 1).toString()
        writeAtomic(journal, JSONObject().put("body", body).put("digest", digest(body.toByteArray())).toString())
        // A failed cache refresh must not turn a committed installation into a reported failure.
        try { writeAtomic(pointer, body) } catch (_: java.io.IOException) { /* journal is authoritative */ }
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
        val state = runCatching { state() }.getOrNull()
        val active = state?.optJSONObject("active")
        val warning = when {
            state == null -> "Данные обновления повреждены. Открыта встроенная база."
            active == null -> null
            active.optInt("bundle") != bundle.revision -> "База приложения изменилась. Нужен полный пакет."
            runCatching { today() > LocalDate.parse(active.getString("until")) }.getOrDefault(false) ->
                "Срок проверки истёк. Показана резервная версия."
            meta == null -> "Обновление недоступно. Открыта встроенная база."
            active.optInt("slot") != meta.optInt("slot") -> "Открыта предыдущая версия."
            else -> null
        }
        HubStatus(catalog.revision, meta?.getString("checked"), meta?.getString("changes") ?: "Встроенная база",
            meta?.optJSONObject("first")?.let {
                SourceDates(it.getString("title"), it.getString("published"), it.getString("checked"), it.getString("effective"))
            }, meta?.optString("source")?.takeIf { it.isNotBlank() }, warning,
            meta?.optJSONArray("details")?.let { rows ->
                List(rows.length()) { i ->
                    val item = rows.getJSONObject(i)
                    HubChange(item.getString("title"), item.getString("url"))
                }
            }.orEmpty())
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

    private data class Plan(val day: LocalDate, val update: SpeciesUpdate, val state: JSONObject,
        val active: JSONObject?, val migrating: Boolean, val versions: JSONObject, val catalog: KnowledgeCatalog)

    private fun prepare(packet: HubPacket): Plan {
        val day = today()
        val update = packet.verify(trusted, day)
        val s = state()
        val active = s.optJSONObject("active")
        val migrating = active != null && active.getInt("bundle") != bundle.revision
        if (migrating) require(update.base == 0 && active!!.getInt("bundle") < bundle.revision)
        val old = if (active == null || migrating) bundle else requireNotNull(read(active, allowExpired = update.base == 0))
        require(update.revision > maxOf(old.revision, s.optInt("high")))
        require(update.base == 0 || (active != null && update.base == old.revision))
        val versions = active?.getJSONObject("versions")?.let { JSONObject(it.toString()) } ?: JSONObject()
        val articles = old.articles.associateBy { it.id }.toMutableMap()
        if (update.base == 0) require(update.changes.map { it.id }.containsAll(versions.keys().asSequence().toList()))
        update.changes.forEach { change ->
            val previous = versions.optJSONObject(change.id)
            require(previous != null || (change.id !in articles && !change.article.isArchived))
            if (migrating) require(change.id !in articles)
            if (previous?.getString("fingerprint") == change.fingerprint) {
                if (migrating) articles[change.id] = change.article
                return@forEach
            }
            require(change.version > (previous?.getInt("version") ?: 0))
            versions.put(change.id, JSONObject().put("version", change.version).put("until", change.freshUntil.toString()).put("fingerprint", change.fingerprint))
            articles[change.id] = change.article
        }
        require(versions.length() <= 2000)
        val catalog = KnowledgeCatalog(update.revision, articles.values.toList())
        validateCatalog(catalog)
        return Plan(day, update, s, active, migrating, versions, catalog)
    }

    /** Preview and install both verify against the current snapshot and the external trust anchor. */
    fun preview(packet: HubPacket): HubPreview = synchronized(lock) {
        val update = prepare(packet).update
        HubPreview(update.revision, update.changes.map {
            HubChange((if (it.article.isArchived) "В архиве · " else "") + it.article.title,
                requireNotNull(it.article.sourceUrl))
        })
    }

    fun install(packet: HubPacket, beforeCommit: () -> Unit = {}) = synchronized(lock) {
        val (day, update, s, active, migrating, versions, staged) = prepare(packet)
        val slot = (0..2).first { it != active?.getInt("slot") && it != s.optJSONObject("previous")?.getInt("slot") }
        // Establish a durable empty/legacy state before the first staging write.
        if (!journal.exists()) publish(s)
        val result = SharedPreferencesKnowledgeCatalogStorage(prefs(slot)).replace(staged)
        check(result == KnowledgeWriteResult.Updated) { result.toString() }
        val first = update.changes.first().dates
        val meta = JSONObject().put("first", JSONObject().put("title", first.title)
            .put("published", first.published).put("checked", first.checked).put("effective", first.effective))
            .put("source", update.changes.first().article.sourceUrl)
            .put("details", org.json.JSONArray().apply {
                update.changes.forEach { change ->
                    put(JSONObject().put("title", change.article.title).put("url", change.article.sourceUrl))
                }
            })
            .put("slot", slot).put("hash", hash(slot)).put("versions", versions)
            .put("bundle", bundle.revision).put("checked", day.toString())
            .put("until", versions.keys().asSequence().map { versions.getJSONObject(it).getString("until") }.min())
            .put("changes", update.changes.joinToString(limit = 3) {
                (if (it.article.isArchived) "В архиве · " else "") + it.article.title
            })
        check(read(meta) == staged)
        beforeCommit()
        publish(JSONObject().put("active", meta).put("previous", active.takeUnless { migrating }).put("high", update.revision))
    }

    fun rollback() = synchronized(lock) {
        val s = state()
        val previous = s.optJSONObject("previous")
        if (previous != null) requireNotNull(read(previous))
        publish(JSONObject().put("active", previous).put("high", s.getInt("high")))
    }
}
