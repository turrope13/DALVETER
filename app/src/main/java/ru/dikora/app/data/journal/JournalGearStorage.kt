package ru.dikora.app.data.journal

import android.content.Context
import ru.dikora.app.data.backup.guardBackupJson
import ru.dikora.app.data.backup.requireSameObjectShape
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import ru.dikora.app.data.backup.withRestoreDocumentWrite

/** Local sidecar store keyed by stable JOURNAL outing IDs; it deliberately does not alter Room. */
class SharedPreferencesJournalGearStorage(context: Context) : JournalGearStorage {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun load(): JournalGearListResult = synchronized(STORAGE_LOCK) { loadUnsafe() }

    override fun update(
        transform: (Map<String, JournalGearSelection>) -> Map<String, JournalGearSelection>
    ): JournalGearUpdateResult = withRestoreDocumentWrite({ JournalGearUpdateResult.Rejected("Запись временно заблокирована.") }) {
        synchronized(STORAGE_LOCK) {
            val before = when (val loaded = loadUnsafe(forMutation = true)) {
                is JournalGearListResult.Success -> loaded.records
                is JournalGearListResult.Failure -> return@synchronized JournalGearUpdateResult.Rejected(loaded.message)
            }
            val updated = try {
                transform(before).also(::validateJournalGearRecords)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                return@synchronized JournalGearUpdateResult.Rejected(error.message ?: "Изменение истории снаряжения отклонено.")
            }
            try {
                val encoded = updated.toJson().toString()
                require(decode(encoded, forMutation = true) == updated) {
                    "Новая история снаряжения не проходит проверку формата."
                }
                val committed = preferences.edit().putString(SNAPSHOT_KEY, encoded).commit()
                val observed = loadUnsafe(forMutation = true)
                if (committed && observed == JournalGearListResult.Success(updated)) {
                    JournalGearUpdateResult.Updated(updated)
                } else {
                    JournalGearUpdateResult.WriteFailed("Сохранение на диск не подтверждено. Перечитай историю перед повтором.")
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                JournalGearUpdateResult.WriteFailed(error.message ?: "Не удалось сохранить историю снаряжения.")
            }
        }
    }

    private fun loadUnsafe(forMutation: Boolean = false): JournalGearListResult {
        return try {
            val raw = preferences.getString(SNAPSHOT_KEY, null)
                ?: return JournalGearListResult.Success(emptyMap())
            JournalGearListResult.Success(decode(raw, forMutation))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            JournalGearListResult.Failure(
                "Не удалось прочитать историю снаряжения. Исходные данные не изменены. " +
                    (error.message ?: "Проверь локальное хранилище.")
            )
        }
    }

    private fun decode(raw: String, forMutation: Boolean): Map<String, JournalGearSelection> {
        guardBackupJson(raw, '{')
        val root = JSONObject(raw)
        if (ru.dikora.app.data.core.StoredNumbers.exactInt(root.opt("version")) != FORMAT_VERSION) throw JSONException("Неизвестная версия истории снаряжения.")
        val outings = root.optJSONArray("outings") ?: throw JSONException("Список связей с выездами отсутствует.")
        val records = linkedMapOf<String, JournalGearSelection>()
        for (index in 0 until outings.length()) {
            val value = outings.optJSONObject(index) ?: throw JSONException("Запись связи №${index + 1} имеет неверный формат.")
            val record = value.toSelection()
            if (records.put(record.outingId, record) != null) throw JSONException("Для выезда повторяется запись снаряжения.")
        }
        validateJournalGearRecords(records)
        if (forMutation) {
            require(root.keys().asSequence().all { it in setOf("version", "outings") })
            for (index in 0 until outings.length()) {
                val row = outings.getJSONObject(index)
                val record = records.getValue(row.getString("outingId"))
                val canonical = mapOf(record.outingId to record).toJson()
                    .getJSONArray("outings").getJSONObject(0)
                requireSameObjectShape(row, canonical)
            }
        }
        return records
    }

    private fun Map<String, JournalGearSelection>.toJson(): JSONObject = JSONObject()
        .put("version", FORMAT_VERSION)
        .put("outings", JSONArray().apply {
            values.sortedBy(JournalGearSelection::outingId).forEach { record ->
                put(JSONObject()
                    .put("outingId", record.outingId)
                    .put("items", JSONArray().apply { record.items.forEach { put(it.toJson()) } })
                    .put("kit", record.kit?.toJson() ?: JSONObject.NULL))
            }
        })

    private fun JSONObject.toSelection(): JournalGearSelection {
        val outingId = requiredString("outingId")
        val itemsArray = optJSONArray("items") ?: throw JSONException("В записи выезда отсутствует список предметов.")
        val kitValue = opt("kit")
        val kit = when (kitValue) {
            JSONObject.NULL -> null
            is JSONObject -> kitValue.toKitSnapshot()
            else -> throw JSONException("Снимок комплекта имеет неверный формат.")
        }
        return JournalGearSelection(
            outingId = outingId,
            items = itemsArray.toItemSnapshots("предмета"),
            kit = kit
        )
    }

    private fun JSONObject.toKitSnapshot(): JournalGearKitSnapshot {
        val itemsArray = optJSONArray("items") ?: throw JSONException("В снимке комплекта отсутствует список предметов.")
        return JournalGearKitSnapshot(
            id = requiredString("id"),
            name = requiredString("name"),
            items = itemsArray.toItemSnapshots("предмета комплекта")
        )
    }

    private fun JSONArray.toItemSnapshots(label: String): List<JournalGearItemSnapshot> = buildList {
        for (index in 0 until length()) {
            val item = optJSONObject(index) ?: throw JSONException("Снимок $label №${index + 1} имеет неверный формат.")
            add(item.toItemSnapshot())
        }
    }

    private fun JSONObject.toItemSnapshot() = JournalGearItemSnapshot(
        id = requiredString("id"),
        name = requiredString("name"),
        category = requiredString("category"),
        brand = optionalString("brand"),
        model = optionalString("model")
    )

    private fun JournalGearItemSnapshot.toJson() = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("category", category)
        .put("brand", brand ?: JSONObject.NULL)
        .put("model", model ?: JSONObject.NULL)

    private fun JournalGearKitSnapshot.toJson() = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("items", JSONArray().apply { items.forEach { put(it.toJson()) } })

    private fun JSONObject.requiredString(key: String): String {
        val value = opt(key) as? String ?: throw JSONException("Поле $key имеет неверный формат.")
        if (value.isBlank()) throw JSONException("Поле $key не может быть пустым.")
        return value
    }

    private fun JSONObject.optionalString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return (opt(key) as? String)?.takeIf(String::isNotBlank)
            ?: throw JSONException("Поле $key имеет неверный формат.")
    }

    companion object {
        const val PREFERENCES_NAME = "dikora_journal_gear"
        private const val SNAPSHOT_KEY = "outing_gear_v1"
        private const val FORMAT_VERSION = 1
        private val STORAGE_LOCK = Any()
    }
}

