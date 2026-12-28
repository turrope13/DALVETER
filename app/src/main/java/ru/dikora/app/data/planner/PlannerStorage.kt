package ru.dikora.app.data.planner

import android.content.Context
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier
import ru.dikora.app.data.backup.withOrdinaryPrimaryWriterAdmission
import ru.dikora.app.data.backup.guardBackupJson
import ru.dikora.app.data.backup.readConfirmedRestorePrimaryDocument
import java.util.concurrent.CancellationException
import java.lang.ref.WeakReference
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

interface PlannerStorage {
    fun load(): PlannerLoadResult
    fun update(transform: (List<PlannerPlan>) -> List<PlannerPlan>): PlannerUpdateResult
}

/** Isolated offline document. It has no reads or writes to MAP, JOURNAL, GEAR, or Room. */
class SharedPreferencesPlannerStorage(context: Context) : PlannerStorage {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    // Bound to the current store instance without retaining an entire planning snapshot.
    private var restoreReceipt: WeakReference<PlannerUpdateResult.Updated>? = null

    override fun load(): PlannerLoadResult = synchronized(STORAGE_LOCK) { loadUnsafe() }

    /** Read-only cross-store guard. Callers must acquire the restore writer lease first.
     * Lock order: planner, then route store. No suspension or planner mutation in block. */
    internal fun <T> withStablePlans(block: (List<PlannerPlan>) -> T): T = synchronized(STORAGE_LOCK) {
        when (val loaded = loadUnsafe()) {
            is PlannerLoadResult.Success -> block(loaded.plans)
            is PlannerLoadResult.Failure -> error("Планы не прочитаны. Исправление связей отменено.")
        }
    }


    override fun update(transform: (List<PlannerPlan>) -> List<PlannerPlan>): PlannerUpdateResult {
        val lease = LocalRestoreWriteBarrier.instance.tryWriter()
            ?: return PlannerUpdateResult.Rejected("Локальная запись временно заблокирована операцией восстановления.")
        return lease.use {
            withOrdinaryPrimaryWriterAdmission<PlannerUpdateResult>(appContext,
                { PlannerUpdateResult.Rejected("Локальная запись заблокирована незавершённым состоянием восстановления.") }) {
                synchronized(STORAGE_LOCK) {
                    restoreReceipt = null
                    val before = when (val loaded = loadUnsafe(forMutation = true)) {
                        is PlannerLoadResult.Success -> loaded.plans
                        is PlannerLoadResult.Failure -> return@synchronized PlannerUpdateResult.Rejected(loaded.message)
                    }
                    val updated = try {
                        transform(before).also(::validate)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        return@synchronized PlannerUpdateResult.Rejected(error.message ?: "Изменение плана отклонено.")
                    }
                    try {
                        val json = encodePlans(updated)
                        require(decode(json, forMutation = true) == updated) {
                            "Новые данные PLANNER не проходят проверку формата."
                        }
                        val committed = preferences.edit().putString(SNAPSHOT_KEY, json).commit()
                        val observed = loadUnsafe(forMutation = true)
                        when {
                            !committed -> PlannerUpdateResult.WriteFailed(
                                "Запись на диск не подтверждена. Проверь данные перед повтором.",
                            )
                            observed is PlannerLoadResult.Success && observed.plans == updated ->
                                PlannerUpdateResult.Updated(updated).also { restoreReceipt = WeakReference(it) }
                            else -> PlannerUpdateResult.WriteFailed(
                                "Сохранение PLANNER не подтверждено повторным чтением. Проверь данные перед повтором.",
                            )
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        PlannerUpdateResult.WriteFailed(error.message ?: "Не удалось сохранить планы.")
                    }
                }
            }
        }
    }

    private fun encodePlans(plans: List<PlannerPlan>): String =
        JSONArray().apply { plans.forEach { put(it.toJson()) } }.toString()

    internal fun readRestorePrimaryDocument(
        receipt: PlannerUpdateResult.Updated,
        expected: List<PlannerPlan>,
        checkCancellation: () -> Unit
    ) = synchronized(STORAGE_LOCK) {
        checkCancellation()
        if (restoreReceipt?.get() !== receipt) throw java.io.IOException("PLANNER write receipt not held by this store")
        readConfirmedRestorePrimaryDocument(
            "PLANNER", expected, { preferences.getString(SNAPSHOT_KEY, null) },
            { decode(it, forMutation = true) }, ::encodePlans, checkCancellation
        )
    }

    private fun decode(raw: String, forMutation: Boolean): List<PlannerPlan> {
        guardBackupJson(raw, '[')
        val array = JSONArray(raw)
        val plans = buildList {
            for (index in 0 until array.length()) {
                val row = array.optJSONObject(index)
                    ?: throw JSONException("План №${index + 1} имеет неверный формат.")
                if (forMutation) row.requireKnownPlanFields()
                add(row.toPlan())
            }
        }
        validate(plans)
        return plans
    }

    private fun JSONObject.requireKnownFields(allowed: Set<String>) {
        require(keys().asSequence().all { it in allowed }) {
            "PLANNER содержит неизвестные поля. Изменение заблокировано для сохранности данных."
        }
    }

    private fun JSONObject.requireKnownPlanFields() {
        requireKnownFields(PLAN_FIELDS)
        val checklist = optJSONArray("checklist") ?: throw JSONException("В плане отсутствует чек-лист.")
        for (index in 0 until checklist.length()) {
            val row = checklist.optJSONObject(index)
                ?: throw JSONException("Пункт чек-листа имеет неверный формат.")
            row.requireKnownFields(CHECKLIST_FIELDS)
        }
        if (has("resourceProfile") && !isNull("resourceProfile")) {
            val profile = optJSONObject("resourceProfile")
                ?: throw JSONException("Неверный формат ресурсов поездки.")
            profile.requireKnownFields(RESOURCE_FIELDS)
        }
    }

    private fun loadUnsafe(forMutation: Boolean = false): PlannerLoadResult = try {
        val raw = preferences.getString(SNAPSHOT_KEY, null)
        val plans = if (raw == null) emptyList() else decode(raw, forMutation)
        PlannerLoadResult.Success(plans)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        PlannerLoadResult.Failure("Не удалось прочитать локальные планы. Исходные данные не изменены. ${error.message ?: "Проверь хранилище Planner."}")
    }

    private fun JSONObject.toPlan(): PlannerPlan {
        val checklistArray = optJSONArray("checklist") ?: throw JSONException("В плане отсутствует чек-лист.")
        val kits = optJSONArray("gearKitIds") ?: throw JSONException("В плане отсутствует список комплектов.")
        val outings = optJSONArray("linkedOutingIds") ?: throw JSONException("В плане отсутствует список связей с выездами.")
        return PlannerPlan(
            id = requiredString("id"),
            title = requiredString("title"),
            type = enumValue("type"),
            startsAt = requiredLong("startsAt"),
            durationMinutes = requiredInt("durationMinutes"),
            placeId = optionalString("placeId"),
            notes = requiredString("notes", allowBlank = true),
            goals = requiredString("goals", allowBlank = true),
            status = enumValue("status"),
            gearKitIds = stringList(kits, "ID комплекта"),
            checklist = List(checklistArray.length()) { index ->
                val item = checklistArray.optJSONObject(index)
                    ?: throw JSONException("Пункт чек-листа имеет неверный формат.")
                item.toChecklistEntry()
            },
            linkedOutingIds = stringList(outings, "ID выезда"),
            createdAt = requiredLong("createdAt"),
            updatedAt = requiredLong("updatedAt"),
            resourceProfile = readResourceProfile()
        )
    }

    private fun JSONObject.toChecklistEntry(): PlannerChecklistEntry {
        val completed = opt("isCompleted") as? Boolean
            ?: throw JSONException("Статус пункта чек-листа повреждён.")
        return PlannerChecklistEntry(
            id = requiredString("id"),
            title = requiredString("title"),
            kind = enumValue("kind"),
            isCompleted = completed,
        )
    }

    private inline fun <reified T : Enum<T>> JSONObject.enumValue(key: String): T = try {
        enumValueOf(requiredString(key))
    } catch (error: IllegalArgumentException) {
        throw JSONException("Неизвестное значение поля $key.")
    }

    private fun JSONObject.requiredString(key: String, allowBlank: Boolean = false): String {
        val value = opt(key) as? String ?: throw JSONException("Поле $key имеет неверный формат.")
        if (!allowBlank && value.isBlank()) throw JSONException("Поле $key не может быть пустым.")
        return value
    }

    private fun JSONObject.requiredLong(key: String): Long = ru.dikora.app.data.core.StoredNumbers.exactLong(opt(key))
        ?: throw JSONException("Поле $key имеет неверный формат.")

    private fun JSONObject.requiredInt(key: String): Int {
        val value = requiredLong(key)
        if (value !in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) throw JSONException("Число вне допустимого диапазона.")
        return value.toInt()
    }

    private fun JSONObject.optionalString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return (opt(key) as? String)?.takeIf(String::isNotBlank) ?: throw JSONException("Поле $key имеет неверный формат.")
    }

    private fun JSONObject.stringList(array: JSONArray, label: String): List<String> = buildList {
        for (index in 0 until array.length()) add(array.opt(index) as? String ?: throw JSONException("$label имеет неверный формат."))
    }

    private fun PlannerPlan.toJson() = JSONObject()
        .put("id", id).put("title", title).put("type", type.name).put("startsAt", startsAt)
        .put("durationMinutes", durationMinutes).put("placeId", placeId ?: JSONObject.NULL)
        .put("notes", notes).put("goals", goals).put("status", status.name)
        .put("gearKitIds", JSONArray(gearKitIds))
        .put("checklist", JSONArray().apply { checklist.forEach { item ->
            put(JSONObject().put("id", item.id).put("title", item.title).put("kind", item.kind.name).put("isCompleted", item.isCompleted))
        } })
        .put("linkedOutingIds", JSONArray(linkedOutingIds))
        .put("createdAt", createdAt).put("updatedAt", updatedAt)
        .put("resourceProfile", resourceProfile?.toResourceJson() ?: JSONObject.NULL)

    private fun validate(plans: List<PlannerPlan>) {
        require(plans.map { it.id }.distinct().size == plans.size) { "У планов повторяется ID." }
        plans.forEach { plan ->
            require(plan.resourceProfile?.isValid() != false) { "Ресурсы поездки указаны неверно." }
            require(plan.id.isNotBlank() && plan.title.isNotBlank()) { "У плана должны быть ID и название." }
            require(plan.startsAt > 0L && plan.durationMinutes in 1..MAX_PLAN_DURATION_MINUTES) { "Дата или длительность плана указана неверно." }
            require(plan.startsAt <= Long.MAX_VALUE - plan.durationMinutes * MILLIS_PER_MINUTE) { "Дата окончания выезда выходит за допустимый диапазон." }
            require(plan.placeId == null || plan.placeId.isNotBlank()) { "ID места указан неверно." }
            require(plan.createdAt > 0L && plan.updatedAt >= plan.createdAt) { "Временные метки плана указаны неверно." }
            require(plan.gearKitIds.none(String::isBlank) && plan.gearKitIds.distinct().size == plan.gearKitIds.size) { "Список комплектов повреждён." }
            require(plan.linkedOutingIds.none(String::isBlank) && plan.linkedOutingIds.distinct().size == plan.linkedOutingIds.size) { "Связи с выездами повреждены." }
            require(plan.checklist.map { it.id }.distinct().size == plan.checklist.size) { "В чек-листе повторяется ID пункта." }
            require(plan.checklist.all { it.id.isNotBlank() && it.title.isNotBlank() }) { "Пункты чек-листа должны иметь ID и название." }
        }
    }

    companion object {
        const val PREFERENCES_NAME = "dikora_planner"
        private const val SNAPSHOT_KEY = "plans_v1"
        private const val MAX_PLAN_DURATION_MINUTES = 525_600
        private const val MILLIS_PER_MINUTE = 60_000L
        private val PLAN_FIELDS = setOf(
            "id", "title", "type", "startsAt", "durationMinutes", "placeId", "notes",
            "goals", "status", "gearKitIds", "checklist", "linkedOutingIds", "createdAt",
            "updatedAt", "resourceProfile"
        )
        private val CHECKLIST_FIELDS = setOf("id", "title", "kind", "isCompleted")
        private val RESOURCE_FIELDS = setOf(
            "participants", "reservePercent", "waterRate", "foodRate", "costRate",
            "waterStock", "foodStock", "budgetStock", "fixedCost"
        )
        private val STORAGE_LOCK = Any()
    }
}
