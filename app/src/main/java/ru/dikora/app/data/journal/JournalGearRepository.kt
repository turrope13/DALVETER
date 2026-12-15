package ru.dikora.app.data.journal

import ru.dikora.app.data.gear.GearItem
import ru.dikora.app.data.gear.GearKit
import ru.dikora.app.data.gear.GearSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import ru.dikora.app.data.backup.withRestoreWriterResult
import kotlinx.coroutines.withContext

/** Immutable, minimal historical copy of one inventory item used on an outing. */
data class JournalGearItemSnapshot(
    val id: String,
    val name: String,
    val category: String,
    val brand: String?,
    val model: String?
) {
    val brandModel: String
        get() = listOfNotNull(brand, model).joinToString(" ").ifBlank { "Без бренда и модели" }
}

/** Kit membership and the kit's then-current item details are retained independently of GEAR. */
data class JournalGearKitSnapshot(
    val id: String,
    val name: String,
    val items: List<JournalGearItemSnapshot>
)

data class JournalGearSelection(
    val outingId: String,
    /** Items explicitly selected in addition to an optional kit. */
    val items: List<JournalGearItemSnapshot>,
    val kit: JournalGearKitSnapshot?
)

sealed interface JournalGearListResult {
    data class Success(val records: Map<String, JournalGearSelection>) : JournalGearListResult
    data class Failure(val message: String) : JournalGearListResult
}

sealed interface JournalGearUpdateResult {
    data class Updated(val records: Map<String, JournalGearSelection>) : JournalGearUpdateResult
    data class Rejected(val message: String) : JournalGearUpdateResult
    data class WriteFailed(val message: String) : JournalGearUpdateResult
}

interface JournalGearStorage {
    fun load(): JournalGearListResult
    fun update(transform: (Map<String, JournalGearSelection>) -> Map<String, JournalGearSelection>): JournalGearUpdateResult
}

/** Wrapper distinguishes a confirmed empty history from a caller without an expectation. */
data class JournalGearExpectation(val selection: JournalGearSelection?)

/** Captures only chosen inventory rows and kit members, retaining their then-current labels. */
class JournalGearRepository(private val storage: JournalGearStorage) {
    suspend fun loadAll(): JournalGearListResult = withContext(Dispatchers.IO) { storage.load() }

    suspend fun load(outingId: String): JournalGearListResult = withContext(Dispatchers.IO) {
        require(outingId.isNotBlank()) { "ID выезда указан неверно." }
        when (val loaded = storage.load()) {
            is JournalGearListResult.Success -> JournalGearListResult.Success(
                loaded.records[outingId]?.let { mapOf(outingId to it) }.orEmpty()
            )
            is JournalGearListResult.Failure -> loaded
        }
    }

    suspend fun saveSelection(
        outingId: String,
        selectedItemIds: Set<String>,
        selectedKitId: String?,
        catalog: GearSnapshot,
        expected: JournalGearExpectation? = null
    ): Result<JournalGearSelection?> = withContext(Dispatchers.IO) {
        mutationMutex.withRestoreWriterResult {
            capture {
                require(outingId.isNotBlank()) { "ID выезда указан неверно." }
                require(selectedItemIds.none(String::isBlank) && selectedKitId?.isNotBlank() != false) { "ID снаряжения указан неверно." }
                require(catalog.items.none { it.id.isBlank() } && catalog.kits.none { it.id.isBlank() }) { "В GEAR есть пустые ID." }
                require(catalog.items.map(GearItem::id).distinct().size == catalog.items.size) { "В GEAR повторяется ID предмета." }
                require(catalog.kits.map(GearKit::id).distinct().size == catalog.kits.size) { "В GEAR повторяется ID комплекта." }
                var saved: JournalGearSelection? = null
                when (val update = storage.update { records ->
                    val old = records[outingId]
                    require(expected == null || old == expected.selection) { "История снаряжения изменилась. Открой актуальную запись." }
                    val oldItems = old?.items.orEmpty().associateBy(JournalGearItemSnapshot::id)
                    val catalogItems = catalog.items.associateBy(GearItem::id)
                    val itemSnapshots = selectedItemIds.map { id ->
                        oldItems[id] ?: catalogItems[id]?.toJournalSnapshot()
                        ?: error("Выбранный предмет отсутствует в GEAR и не имеет сохранённого снимка.")
                    }
                    val oldKit = old?.kit
                    val kitSnapshot = if (selectedKitId == null) {
                        null
                    } else if (oldKit?.id == selectedKitId) {
                        oldKit
                    } else {
                        val kit = catalog.kits.singleOrNull { it.id == selectedKitId }
                            ?: error("Выбранный комплект больше не найден в GEAR.")
                        require(kit.itemIds.distinct().size == kit.itemIds.size && kit.itemIds.none(String::isBlank)) { "Состав комплекта неоднозначен." }
                        val members = kit.itemIds.map { itemId ->
                            catalogItems[itemId]?.toJournalSnapshot()
                                ?: error("В комплекте есть отсутствующий предмет; снимок не сохранён.")
                        }
                        JournalGearKitSnapshot(kit.id, kit.name, members)
                    }
                    val record = if (itemSnapshots.isEmpty() && kitSnapshot == null) null
                    else JournalGearSelection(outingId, itemSnapshots, kitSnapshot)
                    record?.let { validateJournalGearRecords(mapOf(outingId to it)) }
                    saved = record
                    if (record == null) records - outingId else records + (outingId to record)
                }) {
                    is JournalGearUpdateResult.Updated -> {
                        require(update.records[outingId] == saved) { "Сохранение снимка не подтверждено." }
                        saved
                    }
                    is JournalGearUpdateResult.Rejected -> error(update.message)
                    is JournalGearUpdateResult.WriteFailed -> error(update.message)
                }
            }
        }
    }

    suspend fun removeOuting(outingId: String): Result<Unit> = withContext(Dispatchers.IO) {
        mutationMutex.withRestoreWriterResult {
            capture {
                require(outingId.isNotBlank()) { "ID выезда указан неверно." }
                when (val update = storage.update { records -> records - outingId }) {
                    is JournalGearUpdateResult.Updated -> require(outingId !in update.records) { "Удаление снимка не подтверждено." }
                    is JournalGearUpdateResult.Rejected -> error(update.message)
                    is JournalGearUpdateResult.WriteFailed -> error(update.message)
                }
            }
        }
    }

    private inline fun <T> capture(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(error)
    }

    private companion object {
        val mutationMutex = Mutex()
    }
}

private fun GearItem.toJournalSnapshot() = JournalGearItemSnapshot(
    id = id,
    name = name,
    category = category.label,
    brand = brand,
    model = model
)

internal fun validateJournalGearRecords(records: Map<String, JournalGearSelection>) {
    require(records.all { (key, record) -> key == record.outingId && key.isNotBlank() }) { "Связь с выездом имеет неверный ID." }
    records.values.forEach { record ->
        require(record.items.isNotEmpty() || record.kit != null) { "Пустая запись снаряжения для выезда недопустима." }
        validateItems(record.items, "выезда")
        record.kit?.let { kit ->
            require(kit.id.isNotBlank() && kit.name.isNotBlank()) { "Снимок комплекта должен иметь ID и название." }
            validateItems(kit.items, "комплекта")
        }
    }
}

private fun validateItems(items: List<JournalGearItemSnapshot>, owner: String) {
    require(items.map(JournalGearItemSnapshot::id).distinct().size == items.size) { "В снимках $owner повторяется ID предмета." }
    require(items.all { it.id.isNotBlank() && it.name.isNotBlank() && it.category.isNotBlank() && it.brand?.isNotBlank() != false && it.model?.isNotBlank() != false }) {
        "Снимок предмета $owner должен иметь ID, название и категорию."
    }
}

