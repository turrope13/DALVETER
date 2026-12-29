package ru.dikora.app.data.gear

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import ru.dikora.app.data.backup.guardBackupJson
import ru.dikora.app.data.backup.withRestoreDocumentWrite
import java.util.UUID

data class ReleaseV1PreparationItem(val id: String, val title: String, val taken: Boolean = false)

/** Standalone local checklist. Does not read or modify the legacy gear catalog or individual plans. */
class ReleaseV1PreparationStore internal constructor(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE))

    fun load(): Result<List<ReleaseV1PreparationItem>> = synchronized(LOCK) {
        runCatching { loadUnsafe() }
    }

    fun add(title: String): Result<List<ReleaseV1PreparationItem>> = update { items ->
        val clean = title.trim()
        require(validTitle(clean)) { "Введите название до $MAX_TITLE символов." }
        require(items.size < MAX_ITEMS) { "В списке уже $MAX_ITEMS вещей." }
        items + ReleaseV1PreparationItem(UUID.randomUUID().toString(), clean)
    }

    fun setTaken(id: String, taken: Boolean): Result<List<ReleaseV1PreparationItem>> = update { items ->
        require(items.any { it.id == id }) { "Вещь не найдена. Обновите список." }
        items.map { if (it.id == id) it.copy(taken = taken) else it }
    }

    fun delete(id: String): Result<List<ReleaseV1PreparationItem>> = update { items ->
        require(items.any { it.id == id }) { "Вещь не найдена. Обновите список." }
        items.filterNot { it.id == id }
    }

    private fun update(transform: (List<ReleaseV1PreparationItem>) -> List<ReleaseV1PreparationItem>): Result<List<ReleaseV1PreparationItem>> =
        withRestoreDocumentWrite({ Result.failure(IllegalStateException("Запись временно заблокирована.")) }) {
            synchronized(LOCK) {
                runCatching {
                    val candidate = transform(loadUnsafe())
                    val encoded = JSONArray().apply {
                        candidate.forEach { item -> put(JSONObject().put("id", item.id).put("title", item.title).put("taken", item.taken)) }
                    }.toString()
                    require(decode(encoded) == candidate) { "Не удалось подготовить запись списка." }
                    check(preferences.edit().putString(KEY, encoded).commit()) { "Сохранение списка на диск не подтверждено." }
                    check(loadUnsafe() == candidate) { "Сохранение списка не подтверждено повторным чтением." }
                    candidate
                }
            }
        }

    private fun loadUnsafe(): List<ReleaseV1PreparationItem> =
        preferences.getString(KEY, null)?.let(::decode) ?: emptyList()

    private fun decode(raw: String): List<ReleaseV1PreparationItem> {
        guardBackupJson(raw, '[', maxDepth = 2, maxStringLength = MAX_TITLE, maxKeyLength = 16,
            maxObjectKeys = 3, maxTextLength = 120_000, maxValues = MAX_ITEMS * 4 + 1)
        val rows = JSONArray(raw)
        require(rows.length() <= MAX_ITEMS)
        val ids = HashSet<String>()
        return List(rows.length()) { index ->
            val row = rows.getJSONObject(index)
            require(row.keys().asSequence().toSet() == FIELDS)
            val id = row.get("id") as? String ?: error("Неверный ID вещи.")
            val title = row.get("title") as? String ?: error("Неверное название вещи.")
            val taken = row.get("taken") as? Boolean ?: error("Неверная отметка вещи.")
            require(ID.matches(id) && ids.add(id) && validTitle(title))
            ReleaseV1PreparationItem(id, title, taken)
        }
    }

    private fun validTitle(title: String): Boolean = title.length in 1..MAX_TITLE && title == title.trim() && title.none { it.isISOControl() }

    companion object {
        const val MAX_ITEMS = 100
        const val MAX_TITLE = 100
        private const val PREFS = "dikora_v1_preparation"
        private const val KEY = "items_v1"
        private val LOCK = Any()
        private val ID = Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")
        private val FIELDS = setOf("id", "title", "taken")
    }
}
