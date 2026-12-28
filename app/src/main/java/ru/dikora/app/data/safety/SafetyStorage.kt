package ru.dikora.app.data.safety

import android.content.Context
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier
import ru.dikora.app.data.backup.guardBackupJson
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.util.concurrent.CancellationException

/** SAFETY's own private JSON document. It does not share preferences with other modules. */
class SharedPreferencesSafetyStorage(context: Context) : SafetyStorage {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun load(): SafetyLoadResult = synchronized(LOCK) { readUnsafe() }

    /**
     * Restricted recovery read transaction, not a document transform. The caller already owns
     * the normal lease, recovery serialization and scheduler monitor. Keep the actual storage
     * monitor through the current-plan requests and final exact raw comparison.
     */
    internal fun withStableRecoveryRead(
        scope: SafetyCurrentRecoveryScope,
        verifyRequests: (SafetySnapshot, () -> Boolean) -> SafetyCurrentReconciliationOutcome
    ): SafetyCurrentReconciliationOutcome = synchronized(LOCK) {
        try {
            if (!scope.stillReady()) return@synchronized SafetyCurrentReconciliationOutcome.UNRESOLVED
            val raw = preferences.getString(SNAPSHOT_KEY, null)
            if (!scope.stillReady()) return@synchronized SafetyCurrentReconciliationOutcome.UNRESOLVED
            // Strict complete schema for any recovery effect; never rewrite unknown fields.
            val snapshot = if (raw == null) SafetySnapshot() else decode(raw, forMutation = true)
            validate(snapshot)
            fun sameRaw(): Boolean = try {
                preferences.getString(SNAPSHOT_KEY, null) == raw
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                false
            }
            if (!scope.stillReady() || !sameRaw() || !scope.stillReady())
                return@synchronized SafetyCurrentReconciliationOutcome.UNRESOLVED
            val outcome = verifyRequests(snapshot, ::sameRaw)
            if (outcome != SafetyCurrentReconciliationOutcome.CURRENT_REQUESTS_VERIFIED ||
                !scope.stillReady() || !sameRaw() || !scope.stillReady())
                SafetyCurrentReconciliationOutcome.UNRESOLVED else outcome
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            SafetyCurrentReconciliationOutcome.UNRESOLVED
        }
    }

    /** Keep the actual storage lock through private completion and durable acknowledgment. */
    internal fun withStableResolutionRead(
        scope: SafetyCurrentRecoveryScope,
        resolveRequests: (SafetySnapshot, () -> Boolean) -> SafetyCurrentResolutionOutcome
    ): SafetyCurrentResolutionOutcome = synchronized(LOCK) {
        try {
            if (!scope.stillReady()) return@synchronized SafetyCurrentResolutionOutcome.UNRESOLVED
            val raw = preferences.getString(SNAPSHOT_KEY, null)
            if (!scope.stillReady()) return@synchronized SafetyCurrentResolutionOutcome.UNRESOLVED
            val snapshot = if (raw == null) SafetySnapshot() else decode(raw, forMutation = true)
            validate(snapshot)
            fun sameRaw(): Boolean = preferences.getString(SNAPSHOT_KEY, null) == raw
            if (!scope.stillReady() || !sameRaw() || !scope.stillReady())
                return@synchronized SafetyCurrentResolutionOutcome.UNRESOLVED
            resolveRequests(snapshot, ::sameRaw)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            scope.failureOutcome()
        }
    }

    override fun update(transform: (SafetySnapshot) -> SafetySnapshot): SafetyWriteResult {
        val lease = LocalRestoreWriteBarrier.instance.tryWriter()
            ?: return SafetyWriteResult.Failure("Запись временно заблокирована операцией восстановления.")
        return lease.use {
            synchronized(LOCK) {
                val before = when (val loaded = readUnsafe(forMutation = true)) {
                    is SafetyLoadResult.Success -> loaded.snapshot
                    is SafetyLoadResult.Failure -> return@synchronized SafetyWriteResult.Failure(loaded.message)
                }
                val changed = try {
                    transform(before).also(::validate)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    return@synchronized SafetyWriteResult.Failure(error.message ?: "Изменение SAFETY отклонено.")
                }
                try {
                    val encoded = changed.toJson().toString()
                    require(decode(encoded, forMutation = true) == changed) {
                        "Новые данные SAFETY не проходят проверку формата."
                    }
                    val committed = preferences.edit().putString(SNAPSHOT_KEY, encoded).commit()
                    val observed = readUnsafe(forMutation = true)
                    when {
                        committed && observed is SafetyLoadResult.Success && observed.snapshot == changed ->
                            SafetyWriteResult.Success(changed)
                        committed -> SafetyWriteResult.Failure(
                            "Сохранение SAFETY не подтверждено повторным чтением. Проверь данные перед повтором."
                        )
                        else -> SafetyWriteResult.Failure(
                            "Запись SAFETY на диск не подтверждена. Проверь данные перед повтором."
                        )
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    SafetyWriteResult.Failure(error.message ?: "Не удалось сохранить данные SAFETY.")
                }
            }
        }
    }

    private fun readUnsafe(forMutation: Boolean = false): SafetyLoadResult = try {
        val raw = preferences.getString(SNAPSHOT_KEY, null)
        val snapshot = if (raw == null) SafetySnapshot() else decode(raw, forMutation)
        validate(snapshot)
        SafetyLoadResult.Success(snapshot)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        SafetyLoadResult.Failure("Не удалось прочитать локальные данные SAFETY. Исходные данные не изменены. ${error.message ?: "Хранилище повреждено."}")
    }

    private fun decode(raw: String, forMutation: Boolean): SafetySnapshot {
        guardBackupJson(raw, '{')
        val document = JSONObject(raw)
        if (forMutation) document.requireKnownFieldsRecursively()
        return document.toSnapshot().also(::validate)
    }

    /** Unknown schema is readable when possible, but must never be silently discarded by a rewrite. */
    private fun JSONObject.requireKnownFieldsRecursively() {
        requireKnownFields(SNAPSHOT_FIELDS)
        requiredArray("plans").requireObjectFields(PLAN_FIELDS)
        requiredArray("contacts").requireObjectFields(CONTACT_FIELDS)
        val groups = requiredArray("checklists")
        groups.requireObjectFields(GROUP_FIELDS)
        for (index in 0 until groups.length()) {
            groups.getJSONObject(index).requiredArray("items").requireObjectFields(ITEM_FIELDS)
        }
    }

    private fun JSONArray.requireObjectFields(allowed: Set<String>) {
        for (index in 0 until length()) getJSONObject(index).requireKnownFields(allowed)
    }

    private fun JSONObject.requireKnownFields(allowed: Set<String>) {
        require(keys().asSequence().all { it in allowed }) {
            "SAFETY содержит неизвестные поля. Изменение заблокировано для сохранности данных."
        }
    }

    private fun JSONObject.toSnapshot(): SafetySnapshot {
        val planArray = requiredArray("plans")
        val contactArray = requiredArray("contacts")
        val checklistArray = requiredArray("checklists")
        return SafetySnapshot(
            plans = buildList { for (i in 0 until planArray.length()) add(planArray.optJSONObject(i)?.toPlan() ?: throw JSONException("План имеет неверный формат.")) },
            contacts = buildList { for (i in 0 until contactArray.length()) add(contactArray.optJSONObject(i)?.toContact() ?: throw JSONException("Контакт имеет неверный формат.")) },
            checklists = buildList { for (i in 0 until checklistArray.length()) add(checklistArray.optJSONObject(i)?.toGroup() ?: throw JSONException("Чек-лист имеет неверный формат.")) }
        )
    }

    private fun JSONObject.toPlan() = SafetyPlan(
        id = requiredString("id"), title = requiredString("title"), type = requiredEnum("type"),
        place = optionalString("place"), returnAt = optionalLong("returnAt"),
        participants = optionalString("participants"), trustedContact = optionalString("trustedContact"),
        notes = optionalString("notes"), status = requiredEnum("status"),
        createdAt = requiredLong("createdAt"), updatedAt = requiredLong("updatedAt")
    )

    private fun JSONObject.toContact() = SafetyContact(
        id = requiredString("id"), name = requiredString("name"), phone = requiredString("phone"),
        relationship = optionalString("relationship")
    )

    private fun JSONObject.toGroup(): SafetyChecklistGroup {
        val kind = requiredEnum<SafetyChecklistKind>("kind")
        val array = requiredArray("items")
        val items = buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: throw JSONException("Пункт чек-листа имеет неверный формат.")
                val checked = item.opt("checked") as? Boolean ?: throw JSONException("Состояние пункта чек-листа имеет неверный формат.")
                add(SafetyChecklistItem(item.requiredString("id"), item.requiredString("title"), checked))
            }
        }
        return SafetyChecklistGroup(kind, items)
    }

    private fun JSONObject.requiredArray(key: String) = optJSONArray(key) ?: throw JSONException("Отсутствует список $key.")
    private fun JSONObject.requiredString(key: String): String = (opt(key) as? String)?.takeIf(String::isNotBlank)
        ?: throw JSONException("Поле $key отсутствует или пустое.")
    private fun JSONObject.optionalString(key: String): String = when (val value = opt(key)) {
        null, JSONObject.NULL -> ""
        is String -> value
        else -> throw JSONException("Поле $key имеет неверный формат.")
    }
    private fun JSONObject.requiredLong(key: String): Long = ru.dikora.app.data.core.StoredNumbers.exactLong(opt(key)) ?: throw JSONException("Поле $key имеет неверный формат.")
    private fun JSONObject.optionalLong(key: String): Long? = when (val value = opt(key)) {
        null, JSONObject.NULL -> null
        is Number -> ru.dikora.app.data.core.StoredNumbers.exactLong(value) ?: throw JSONException("Поле $key имеет неверный формат.")
        else -> throw JSONException("Поле $key имеет неверный формат.")
    }
    private inline fun <reified T : Enum<T>> JSONObject.requiredEnum(key: String): T {
        val stored = requiredString(key)
        return enumValues<T>().firstOrNull { it.name == stored }
            ?: throw JSONException("Поле $key содержит неизвестное значение.")
    }

    private fun SafetySnapshot.toJson() = JSONObject()
        .put("plans", JSONArray().apply { plans.forEach { plan -> put(JSONObject()
            .put("id", plan.id).put("title", plan.title).put("type", plan.type.name).put("place", plan.place)
            .put("returnAt", plan.returnAt ?: JSONObject.NULL).put("participants", plan.participants)
            .put("trustedContact", plan.trustedContact).put("notes", plan.notes).put("status", plan.status.name)
            .put("createdAt", plan.createdAt).put("updatedAt", plan.updatedAt)) } })
        .put("contacts", JSONArray().apply { contacts.forEach { contact -> put(JSONObject()
            .put("id", contact.id).put("name", contact.name).put("phone", contact.phone).put("relationship", contact.relationship)) } })
        .put("checklists", JSONArray().apply { checklists.forEach { group -> put(JSONObject()
            .put("kind", group.kind.name).put("items", JSONArray().apply { group.items.forEach { item -> put(JSONObject()
                .put("id", item.id).put("title", item.title).put("checked", item.checked)) } })) } })

    private fun validate(snapshot: SafetySnapshot) {
        require(snapshot.plans.map { it.id }.distinct().size == snapshot.plans.size) { "У планов повторяется ID." }
        snapshot.plans.forEach { plan ->
            require(plan.id.isNotBlank() && plan.title.isNotBlank()) { "План должен иметь ID и название." }
            require(plan.createdAt > 0L && plan.updatedAt >= plan.createdAt) { "Временные отметки плана повреждены." }
            require(plan.returnAt == null || plan.returnAt > 0L) { "Контрольное время указано неверно." }
        }
        require(snapshot.contacts.map { it.id }.distinct().size == snapshot.contacts.size) { "У контактов повторяется ID." }
        snapshot.contacts.forEach { require(it.id.isNotBlank() && it.name.isNotBlank() && it.phone.isNotBlank()) { "Контакт должен иметь имя, телефон и ID." } }
        require(snapshot.checklists.size == SafetyChecklistKind.entries.size &&
            snapshot.checklists.map { it.kind }.toSet() == SafetyChecklistKind.entries.toSet()) { "Список чек-листов неполный или содержит дубликаты." }
        snapshot.checklists.forEach { group ->
            require(group.items.map { it.id }.distinct().size == group.items.size) { "В чек-листе повторяется ID пункта." }
            require(group.items.all { it.id.isNotBlank() && it.title.isNotBlank() }) { "Пункт чек-листа должен иметь ID и название." }
        }
    }

    companion object {
        const val PREFERENCES_NAME = "dikora_safety"
        private const val SNAPSHOT_KEY = "safety_v1"
        private val SNAPSHOT_FIELDS = setOf("plans", "contacts", "checklists")
        private val PLAN_FIELDS = setOf("id", "title", "type", "place", "returnAt", "participants",
            "trustedContact", "notes", "status", "createdAt", "updatedAt")
        private val CONTACT_FIELDS = setOf("id", "name", "phone", "relationship")
        private val GROUP_FIELDS = setOf("kind", "items")
        private val ITEM_FIELDS = setOf("id", "title", "checked")
        private val LOCK = Any()
    }
}
