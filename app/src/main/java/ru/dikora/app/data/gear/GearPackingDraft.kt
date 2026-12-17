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

// Isolated RED scaffold: no app caller and deliberately no retained edits yet.
internal fun saveGearPackingDraft(scope: GearPackingDraftScope, draft: GearPackingDraft): List<String> =
    listOf(scope.key)
internal fun restoreGearPackingDraft(scope: GearPackingDraftScope, record: List<String>): GearPackingDraft =
    GearPackingDraft(scope.key)
