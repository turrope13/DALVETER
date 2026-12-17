package ru.dikora.app.data.gear

fun main() {
    var count = 0
    fun scenario(name: String, block: () -> Unit) { block(); count++; println("PASS $name") }
    fun kit(vararg ids: String, id: String = "kit") = GearKit(id, "Полевой комплект", ids.toList(), false)
    fun item(id: String, quantity: Int) = GearItem(id, "Батарея", GearCategory.OTHER, GearDirection.UNIVERSAL,
        null, null, null, null, GearCondition.GOOD, null, quantity, "", "", 1, 1, GearCare(50))

    val scope = gearPackingDraftScope(kit("a", "b"))
    val empty = GearPackingDraft(scope.key)
    val edited = empty
        .editGearPackingPosition(scope, "a", GearPackingField.QUANTITY, "2")
        .editGearPackingPosition(scope, "a", GearPackingField.WEIGHT, "")
        .editGearPackingPosition(scope, "a", GearPackingField.PACKED, "2")
        .editGearPackingPosition(scope, "b", GearPackingField.PACKED, "0")
        .copy(weightLimit = "950", participants = "", groupLimit = "400")
    val record = saveGearPackingDraft(scope, edited)
    scenario("sparse strict roundtrip retains blank, zero and all limits") {
        check(restoreGearPackingDraft(scope, record) == edited) { "Expected bounded packing edits to survive roundtrip" }
        check(edited.positions.getValue("a").weight == "")
        check(edited.positions["b"]?.weight == null)
        check(edited.positions["b"]?.packed == "0")
        check(edited.participants == "")
        check(restoreGearPackingDraft(scope, saveGearPackingDraft(scope, empty)) == empty)
    }
    scenario("kit id, membership, order and delimiters cannot transfer confirmations") {
        listOf(gearPackingDraftScope(kit("a", "b", id = "other")), gearPackingDraftScope(kit("a", "c")),
            gearPackingDraftScope(kit("b", "a"))).forEach { changed ->
            val restored = restoreGearPackingDraft(changed, record)
            check(restored.notice == GearPackingDraftNotice.CHANGED_SCOPE && restored.positions.isEmpty())
        }
        check(gearPackingDraftScope(kit("a,b", "c")).key != gearPackingDraftScope(kit("a", "b,c")).key)
        check(gearPackingDraftScope(kit("a", "a", "b")).key == scope.key)
        check(gearPackingDraftScope(kit("a", "b").copy(name = "Переименованный")).key == scope.key)
    }
    scenario("tampered row and duplicate ordinal fail closed") {
        val rowStart = record.size - 8
        check(record.size >= 8)
        listOf(record + record.takeLast(4), record.toMutableList().apply { this[rowStart] = "999" },
            record.dropLast(1)).forEach { bad ->
            val restored = restoreGearPackingDraft(scope, bad)
            check(restored.notice == GearPackingDraftNotice.INVALID_STATE && restored.positions.isEmpty())
        }
    }
    scenario("invalid raw input remains invalid and cannot be truncated into valid") {
        val long = "123456789999999999"
        val invalid = empty.editGearPackingPosition(scope, "a", GearPackingField.QUANTITY, long)
            .editGearPackingPosition(scope, "a", GearPackingField.WEIGHT, long)
            .editGearPackingPosition(scope, "a", GearPackingField.PACKED, long)
        val restored = restoreGearPackingDraft(scope, saveGearPackingDraft(scope, invalid))
        val p = restored.positions.getValue("a")
        check(p.quantity?.length == 7 && p.weight?.length == 10 && p.packed?.length == 7)
        check(parseGearUnsignedInput(checkNotNull(p.quantity), 6, 100_000) == null)
        check(parseGearUnsignedInput(checkNotNull(p.weight), 9, 100_000_000) == null)
        check(empty.editGearPackingPosition(scope, "foreign", GearPackingField.PACKED, "2") == empty)
    }
    scenario("saved instance bounds are fixed and oversized confirmation sets are not partly restored") {
        val ids = (0..MAX_SAVED_GEAR_PACKING_EDITS).map { "fixture-$it" }
        val bigScope = gearPackingDraftScope(kit(*ids.toTypedArray()))
        val many = ids.fold(GearPackingDraft(bigScope.key, groupLimit = "450")) { draft, id ->
            draft.editGearPackingPosition(bigScope, id, GearPackingField.PACKED, "1")
        }
        val packed = saveGearPackingDraft(bigScope, many)
        check(packed.size == 5)
        val result = restoreGearPackingDraft(bigScope, packed)
        check(result.notice == GearPackingDraftNotice.TOO_MANY_EDITS && result.positions.isEmpty())
        check(result.groupLimit == "450")
    }
    scenario("changes to current inventory reject a stale confirmation; reset is independent and no data is mutated") {
        val restored = restoreGearPackingDraft(scope, record)
        fun review(stock: List<GearItem>, draft: GearPackingDraft): GearPackingProgress? {
            val estimate = checkNotNull(estimateGearPack(kit("a", "b"), stock, mapOf("a" to GearPackInput(2, 50))))
            return reviewGearPackingProgress(estimate, draft.positions.mapNotNull { (id, row) -> row.packed?.let { id to it } }.toMap())
        }
        val stock = listOf(item("a", 3), item("b", 1))
        val lower = listOf(stock[0].copy(quantity = 1), stock[1])
        check(review(stock, restored)?.packedUnits == 2L)
        check(review(lower, restored)?.invalidIds == setOf("a"))
        check(review(lower, restored)?.packedUnits == 0L)
        val clearOne = restored.editGearPackingPosition(scope, "a", GearPackingField.PACKED, null)
        check(review(lower, clearOne)?.invalidIds?.isEmpty() == true)
        val reset = restored.clearGearPackingMarks()
        check(reset.positions.getValue("a").quantity == "2" && reset.positions.getValue("a").weight == "")
        check(reset.positions["b"] == null && review(stock, reset)?.packedUnits == 0L)
        check(stock[0].quantity == 3 && lower[0].quantity == 1 && restored.positions.getValue("a").packed == "2")
    }
    println("$count packing draft scenarios")
}
