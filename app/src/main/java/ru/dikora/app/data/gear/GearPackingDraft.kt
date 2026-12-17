package ru.dikora.app.data.gear

internal const val MAX_SAVED_GEAR_PACKING_EDITS = 128

internal enum class GearPackingField(val limit: Int) { QUANTITY(7), WEIGHT(10), PACKED(7) }
internal enum class GearPackingDraftNotice { CHANGED_SCOPE, TOO_MANY_EDITS, INVALID_STATE }
internal data class GearPackingPositionDraft(val quantity: String? = null, val weight: String? = null, val packed: String? = null)
internal data class GearPackingDraftScope(val key: String, val ids: List<String>)

internal data class GearPackingDraft(
    val scopeKey: String,
    val positions: Map<String, GearPackingPositionDraft> = emptyMap(),
    val weightLimit: String = "",
    val participants: String? = null,
    val groupLimit: String = "",
    val notice: GearPackingDraftNotice? = null
)

internal fun gearPackingDraftScope(kit: GearKit): GearPackingDraftScope {
    val ids = kit.itemIds.distinct()
    return GearPackingDraftScope(kit.copy(name = "", isBuiltIn = false, itemIds = ids).editorToken(), ids)
}

internal fun GearPackingDraft.editGearPackingPosition(
    scope: GearPackingDraftScope, id: String, field: GearPackingField, raw: String?
): GearPackingDraft {
    if (scopeKey != scope.key || id !in scope.ids) return this
    val old = positions[id] ?: GearPackingPositionDraft()
    val bounded = raw?.take(field.limit)
    val next = when (field) {
        GearPackingField.QUANTITY -> old.copy(quantity = bounded)
        GearPackingField.WEIGHT -> old.copy(weight = bounded)
        GearPackingField.PACKED -> old.copy(packed = bounded)
    }
    return copy(positions = if (next == GearPackingPositionDraft()) positions - id else positions + (id to next))
}

internal fun GearPackingDraft.clearGearPackingMarks(): GearPackingDraft = copy(
    positions = positions.mapValues { (_, edit) -> edit.copy(packed = null) }
        .filterValues { it != GearPackingPositionDraft() }
)

private const val PACKING_HEADER_SIZE = 5
private const val PACKING_ROW_SIZE = 4

private fun packingValue(raw: String?): String = raw?.let { "+$it" }.orEmpty()
private fun readPackingValue(encoded: String): String? = encoded.takeIf { it.isNotEmpty() }?.drop(1)
private fun validPackingValue(encoded: String, max: Int): Boolean =
    encoded.isEmpty() || (encoded.length <= max + 1 && encoded[0] == '+')

/** Bounded UI-only state. Ordinals are usable only after the ordered kit fingerprint matches. */
internal fun saveGearPackingDraft(scope: GearPackingDraftScope, draft: GearPackingDraft): List<String> {
    val settings = listOf(draft.weightLimit, packingValue(draft.participants), draft.groupLimit)
    fun header(notice: GearPackingDraftNotice?) = listOf(scope.key) + settings + notice?.name.orEmpty()
    if (draft.scopeKey != scope.key) return listOf(scope.key, "", "", "", GearPackingDraftNotice.CHANGED_SCOPE.name)
    if (draft.weightLimit.length > 10 || draft.groupLimit.length > 10 || (draft.participants?.length ?: 0) > 5)
        return listOf(scope.key, "", "", "", GearPackingDraftNotice.INVALID_STATE.name)
    if (draft.positions.size > MAX_SAVED_GEAR_PACKING_EDITS) return header(GearPackingDraftNotice.TOO_MANY_EDITS)
    val indexes = scope.ids.withIndex().associate { (index, id) -> id to index }
    val rows = mutableListOf<Pair<Int, GearPackingPositionDraft>>()
    for ((id, position) in draft.positions) {
        val index = indexes[id] ?: return header(GearPackingDraftNotice.INVALID_STATE)
        if ((position.quantity?.length ?: 0) > GearPackingField.QUANTITY.limit ||
            (position.weight?.length ?: 0) > GearPackingField.WEIGHT.limit ||
            (position.packed?.length ?: 0) > GearPackingField.PACKED.limit) {
            return header(GearPackingDraftNotice.INVALID_STATE)
        }
        rows += index to position
    }
    return header(draft.notice) + rows.sortedBy { it.first }.flatMap { (index, edit) ->
        listOf(index.toString(), packingValue(edit.quantity), packingValue(edit.weight), packingValue(edit.packed))
    }
}

internal fun restoreGearPackingDraft(scope: GearPackingDraftScope, record: List<String>): GearPackingDraft {
    val invalid = GearPackingDraft(scope.key, notice = GearPackingDraftNotice.INVALID_STATE)
    if (record.size !in PACKING_HEADER_SIZE..(PACKING_HEADER_SIZE + MAX_SAVED_GEAR_PACKING_EDITS * PACKING_ROW_SIZE) ||
        (record.size - PACKING_HEADER_SIZE) % PACKING_ROW_SIZE != 0) return invalid
    if (record[0] != scope.key) return GearPackingDraft(scope.key, notice = GearPackingDraftNotice.CHANGED_SCOPE)
    if (record[1].length > 10 || !validPackingValue(record[2], 5) || record[3].length > 10) return invalid
    val notice = record[4].takeIf { it.isNotEmpty() }?.let { raw ->
        GearPackingDraftNotice.entries.firstOrNull { it.name == raw } ?: return invalid
    }
    val positions = mutableMapOf<String, GearPackingPositionDraft>()
    for (offset in PACKING_HEADER_SIZE until record.size step PACKING_ROW_SIZE) {
        val index = record[offset].takeIf { it.length in 1..10 }?.toIntOrNull() ?: return invalid
        val id = scope.ids.getOrNull(index) ?: return invalid
        if (id in positions || !validPackingValue(record[offset + 1], GearPackingField.QUANTITY.limit) ||
            !validPackingValue(record[offset + 2], GearPackingField.WEIGHT.limit) ||
            !validPackingValue(record[offset + 3], GearPackingField.PACKED.limit)) return invalid
        positions[id] = GearPackingPositionDraft(readPackingValue(record[offset + 1]),
            readPackingValue(record[offset + 2]), readPackingValue(record[offset + 3]))
    }
    return GearPackingDraft(scope.key, positions, record[1], readPackingValue(record[2]), record[3], notice)
}
