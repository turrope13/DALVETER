package ru.dikora.app.data.gear

import ru.dikora.app.data.isSafeLocalPhotoName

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
import java.util.Locale

interface GearStorage {
    fun load(): GearLoadResult
    fun update(transform: (GearSnapshot) -> GearSnapshot): GearUpdateResult
}

/** Separate, local-only store; it never reads or writes MAP/JOURNAL preference keys or Room. */
class SharedPreferencesGearStorage(context: Context) : GearStorage {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    // Do not keep an inventory snapshot alive solely for an unwired readback proof.
    private var restoreReceipt: WeakReference<GearUpdateResult.Updated>? = null

    override fun load(): GearLoadResult = synchronized(STORAGE_LOCK) { loadUnsafe() }

    override fun update(transform: (GearSnapshot) -> GearSnapshot): GearUpdateResult {
        val lease = LocalRestoreWriteBarrier.instance.tryWriter()
            ?: return GearUpdateResult.Rejected("Локальная запись временно заблокирована операцией восстановления.")
        return lease.use {
            withOrdinaryPrimaryWriterAdmission<GearUpdateResult>(appContext,
                { GearUpdateResult.Rejected("Локальная запись заблокирована незавершённым состоянием восстановления.") }) {
                synchronized(STORAGE_LOCK) {
                    restoreReceipt = null
                    val before = when (val result = loadUnsafe(forMutation = true)) {
                        is GearLoadResult.Success -> result.snapshot
                        is GearLoadResult.Failure -> return@synchronized GearUpdateResult.Rejected(result.message)
                    }
                    val updated = try {
                        transform(before).also(::validateSnapshot)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        return@synchronized GearUpdateResult.Rejected(error.message ?: "Изменение снаряжения отклонено.")
                    }
                    try {
                        val committed = persistUnsafe(updated)
                        val observed = loadUnsafe(forMutation = true)
                        when {
                            !committed -> GearUpdateResult.WriteFailed(
                                "Запись на диск не подтверждена. Проверь данные перед повтором.",
                            )
                            observed is GearLoadResult.Success && observed.snapshot == updated ->
                                GearUpdateResult.Updated(updated).also { restoreReceipt = WeakReference(it) }
                            else -> GearUpdateResult.WriteFailed(
                                "Сохранение GEAR не подтверждено повторным чтением. Проверь данные перед повтором.",
                            )
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        GearUpdateResult.WriteFailed(error.message ?: "Не удалось сохранить DALVETER GEAR.")
                    }
                }
            }
        }
    }

    private fun decode(raw: String, forMutation: Boolean): GearSnapshot {
        guardBackupJson(raw, '{')
        val root = JSONObject(raw)
        if (forMutation) root.requireKnownFields(ROOT_FIELDS)
        val snapshot = GearSnapshot(
            items = root.readRows(ITEM_SCHEMA, forMutation) {
                it.toGearItem()
            },
            kits = root.readRows(KIT_SCHEMA, forMutation) {
                it.toGearKit()
            },
        )
        validateSnapshot(snapshot)
        return snapshot
    }

    private fun <T> JSONObject.readRows(
        schema: RowSchema,
        forMutation: Boolean,
        decodeRow: (JSONObject) -> T,
    ): List<T> {
        val array = optJSONArray(schema.key) ?: throw JSONException(schema.missingMessage)
        return List(array.length()) { index ->
            val row = array.optJSONObject(index)
                ?: throw JSONException("${schema.rowLabel} №${index + 1} имеет неверный формат.")
            if (forMutation) row.requireKnownFields(schema.allowedFields)
            decodeRow(row)
        }
    }

    private fun JSONObject.requireKnownFields(allowed: Set<String>) {
        require(keys().asSequence().all { it in allowed }) {
            "GEAR содержит неизвестные поля. Изменение заблокировано для сохранности данных."
        }
    }

    private fun loadUnsafe(forMutation: Boolean = false): GearLoadResult = try {
        val raw = preferences.getString(SNAPSHOT_KEY, null)
        val snapshot = if (raw == null) GearSnapshot().also(::validateSnapshot) else decode(raw, forMutation)
        GearLoadResult.Success(snapshot)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        GearLoadResult.Failure(
            "Не удалось прочитать локальный инвентарь GEAR. Исходные данные не изменены. " +
                (error.message ?: "Проверь хранилище приложения.")
        )
    }

    private fun encodeSnapshot(snapshot: GearSnapshot): String = JSONObject()
        .put("items", JSONArray().apply { snapshot.items.forEach { put(it.toJson()) } })
        .put("kits", JSONArray().apply { snapshot.kits.forEach { put(it.toJson()) } })
        .toString()

    internal fun readRestorePrimaryDocument(
        receipt: GearUpdateResult.Updated,
        expected: GearSnapshot,
        checkCancellation: () -> Unit
    ) = synchronized(STORAGE_LOCK) {
        checkCancellation()
        if (restoreReceipt?.get() !== receipt) throw java.io.IOException("GEAR write receipt not held by this store")
        readConfirmedRestorePrimaryDocument(
            "GEAR", expected, { preferences.getString(SNAPSHOT_KEY, null) },
            { decode(it, forMutation = true) }, ::encodeSnapshot, checkCancellation
        )
    }

    private fun persistUnsafe(snapshot: GearSnapshot): Boolean {
        val encoded = encodeSnapshot(snapshot)
        require(decode(encoded, forMutation = true) == snapshot) {
            "Новые данные GEAR не проходят проверку формата."
        }
        return preferences.edit().putString(SNAPSHOT_KEY, encoded).commit()
    }

    private fun JSONObject.toGearItem(): GearItem = GearItem(
        id = requiredString("id"),
        name = requiredString("name"),
        category = GearCategory.fromStored(requiredString("category")),
        direction = storedEnum<GearDirection>("direction"),
        photoFileName = optionalString("photoFileName"),
        brand = optionalString("brand"),
        model = optionalString("model"),
        purchasedAt = optionalLong("purchasedAt"),
        condition = GearCondition.fromStored(requiredString("condition")),
        cost = optionalDouble("cost"),
        quantity = requiredInt("quantity"),
        description = requiredString("description", allowBlank = true),
        notes = requiredString("notes", allowBlank = true),
        createdAt = requiredLong("createdAt"),
        updatedAt = requiredLong("updatedAt"),
        care = readGearCare(this)
    )

    private fun JSONObject.toGearKit(): GearKit {
        val itemIds = readGearKitItemIds()
        if (!has("isBuiltIn") || opt("isBuiltIn") !is Boolean) throw JSONException("Признак встроенного комплекта повреждён.")
        return GearKit(
            id = requiredString("id"),
            name = requiredString("name"),
            itemIds = itemIds,
            isBuiltIn = getBoolean("isBuiltIn")
        )
    }

    private inline fun <reified T : Enum<T>> JSONObject.storedEnum(key: String): T = try {
        enumValueOf(requiredString(key))
    } catch (error: IllegalArgumentException) {
        throw JSONException("Неизвестное значение поля $key: ${error.message ?: "неверный enum"}.")
    }

    private fun JSONObject.requiredString(key: String, allowBlank: Boolean = false): String {
        val value = opt(key) as? String ?: throw JSONException("Поле $key имеет неверный формат.")
        if (!allowBlank && value.isBlank()) throw JSONException("Поле $key не может быть пустым.")
        return value
    }

    private fun JSONObject.optionalString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return (opt(key) as? String)?.takeIf(String::isNotBlank)
            ?: throw JSONException("Поле $key имеет неверный формат.")
    }

    private fun JSONObject.requiredLong(key: String): Long = ru.dikora.app.data.core.StoredNumbers.exactLong(opt(key))
        ?: throw JSONException("Поле $key имеет неверный формат.")

    private fun JSONObject.optionalLong(key: String): Long? {
        if (!has(key) || isNull(key)) return null
        return ru.dikora.app.data.core.StoredNumbers.exactLong(opt(key)) ?: throw JSONException("Поле $key имеет неверный формат.")
    }

    private fun JSONObject.requiredInt(key: String): Int {
        val value = requiredLong(key)
        if (value !in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) throw JSONException("Поле $key вне диапазона.")
        return value.toInt()
    }

    private fun JSONObject.optionalDouble(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        return (opt(key) as? Number)?.toDouble() ?: throw JSONException("Поле $key имеет неверный формат.")
    }

    private fun GearItem.toJson() = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("category", category.name)
        .put("direction", direction.name)
        .put("photoFileName", photoFileName ?: JSONObject.NULL)
        .put("brand", brand ?: JSONObject.NULL)
        .put("model", model ?: JSONObject.NULL)
        .put("purchasedAt", purchasedAt ?: JSONObject.NULL)
        .put("condition", condition.name)
        .put("cost", cost ?: JSONObject.NULL)
        .put("quantity", quantity)
        .put("description", description)
        .put("notes", notes)
        .put("createdAt", createdAt)
        .put("updatedAt", updatedAt)
        .put("unitGrams", care.unitGrams ?: JSONObject.NULL)
        .put("expiresOn", care.expiresOn?.toString() ?: JSONObject.NULL)
        .put("serviceOn", care.serviceOn?.toString() ?: JSONObject.NULL)

    private fun GearKit.toJson() = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("itemIds", JSONArray(itemIds))
        .put("isBuiltIn", isBuiltIn)

    private fun validateSnapshot(snapshot: GearSnapshot) {
        require(snapshot.items.map { it.id }.distinct().size == snapshot.items.size) { "У предметов повторяется ID." }
        require(snapshot.kits.map { it.id }.distinct().size == snapshot.kits.size) { "У комплектов повторяется ID." }
        require(snapshot.kits.map { it.name.trim().lowercase(Locale.ROOT) }.distinct().size == snapshot.kits.size) {
            "Названия комплектов должны быть уникальными."
        }
        val itemIds = snapshot.items.mapTo(mutableSetOf()) { it.id }
        snapshot.items.forEach { item ->
            require(item.id.isNotBlank() && item.name.isNotBlank()) { "У каждого предмета должны быть ID и название." }
            require(item.category.isAvailableFor(item.direction)) { "Категория не подходит выбранному направлению." }
            require(item.quantity >= 0) { "Количество не может быть отрицательным." }
            require(item.cost == null || (item.cost.isFinite() && item.cost >= 0.0)) { "Стоимость указана неверно." }
            require(item.createdAt > 0L && item.updatedAt >= item.createdAt) { "Даты предмета указаны неверно." }
            require(item.photoFileName == null || isSafePhotoName(item.photoFileName)) { "Имя фото предмета недопустимо." }
        }
        snapshot.kits.forEach { kit ->
            require(kit.id.isNotBlank() && kit.name.isNotBlank()) { "У каждого комплекта должны быть ID и название." }
            require(kit.itemIds.distinct().size == kit.itemIds.size) { "В комплекте повторяется предмет." }
            require(kit.itemIds.all(itemIds::contains)) { "Комплект ссылается на отсутствующий предмет." }
            val preset = GearSnapshot.DEFAULT_KITS.firstOrNull { it.id == kit.id }
            require(kit.isBuiltIn == (preset != null)) { "Признак встроенного комплекта не соответствует его ID." }
            if (preset != null) require(kit.name == preset.name) { "Название встроенного комплекта нельзя менять." }
        }
    }

    private fun isSafePhotoName(name: String): Boolean =
        isSafeLocalPhotoName(name) && !name.endsWith(".tmp")

    private data class RowSchema(
        val key: String,
        val missingMessage: String,
        val rowLabel: String,
        val allowedFields: Set<String>,
    )

    companion object {
        const val PREFERENCES_NAME = "dikora_gear"
        private const val SNAPSHOT_KEY = "snapshot_v1"
        private val ROOT_FIELDS = setOf("items", "kits")
        private val ITEM_FIELDS = setOf(
            "id", "name", "category", "direction", "photoFileName", "brand", "model",
            "purchasedAt", "condition", "cost", "quantity", "description", "notes",
            "createdAt", "updatedAt", "unitGrams", "expiresOn", "serviceOn"
        )
        private val KIT_FIELDS = setOf("id", "name", "itemIds", "isBuiltIn")
        private val ITEM_SCHEMA = RowSchema("items", "Список снаряжения отсутствует.", "Предмет", ITEM_FIELDS)
        private val KIT_SCHEMA = RowSchema("kits", "Список комплектов отсутствует.", "Комплект", KIT_FIELDS)
        private val STORAGE_LOCK = Any()
    }
}

/** Both local snapshots and backup restore must preserve the types and order of kit members. */
internal fun JSONObject.readGearKitItemIds(): List<String> {
    val members = optJSONArray("itemIds") ?: throw JSONException("В комплекте отсутствует список предметов.")
    return List(members.length()) { index ->
        members.opt(index) as? String ?: throw JSONException("ID предмета в комплекте имеет неверный формат.")
    }
}
