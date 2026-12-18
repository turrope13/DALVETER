package ru.dikora.app.data.gear

/** Temporary packing confirmations keyed by the original inventory identifiers. */
internal data class GearPackingProgress(
    val packedUnits: Long,
    val remainingUnits: Long,
    val knownPackedGrams: Long,
    val completePackedGrams: Long?,
    val remainingById: Map<String, Int>,
    val invalidIds: Set<String>,
    val allPacked: Boolean
)

/** Invalid confirmations are excluded rather than silently reduced to the available stock. */
internal fun reviewGearPackingProgress(
    estimate: GearPackEstimate,
    counts: Map<String, String>,
    unresolvedKitCount: Int = 0
): GearPackingProgress? {
    if (unresolvedKitCount < 0) return null
    val ids = estimate.lines.map { it.id }.toSet()
    if (ids.size != estimate.lines.size || counts.keys.any { it !in ids }) return null
    val remaining = linkedMapOf<String, Int>()
    val invalid = linkedSetOf<String>()
    var packedUnits = 0L
    var remainingUnits = 0L
    var knownGrams = 0L
    var unknownMass = false
    for (line in estimate.lines) {
        if (line.requested !in 0..100_000) return null
        val raw = counts[line.id] ?: "0"
        val entered = raw.takeIf { it.length in 1..6 && it.all { digit -> digit in '0'..'9' } }?.toIntOrNull()
        val available = line.available
        val valid = entered != null && entered <= line.requested &&
            (entered == 0 || (line.id.isNotBlank() && !line.ambiguous && available != null && entered <= available))
        val confirmed = if (valid) entered ?: 0 else {
            invalid.add(line.id)
            0
        }
        val outstanding = line.requested - confirmed
        if (outstanding > 0) remaining[line.id] = outstanding
        remainingUnits += outstanding.toLong()
        packedUnits += confirmed.toLong()
        if (confirmed == 0) continue
        val grams = line.unitGrams
        if (grams == null || grams !in 0L..100_000_000L) {
            unknownMass = true
            continue
        }
        val subtotal = grams * confirmed.toLong()
        if (Long.MAX_VALUE - knownGrams < subtotal) return null
        knownGrams += subtotal
    }
    return GearPackingProgress(
        packedUnits = packedUnits,
        remainingUnits = remainingUnits,
        knownPackedGrams = knownGrams,
        completePackedGrams = knownGrams.takeIf { !unknownMass && invalid.isEmpty() && unresolvedKitCount == 0 },
        remainingById = remaining,
        invalidIds = invalid,
        allPacked = packedUnits > 0 && remaining.isEmpty() && invalid.isEmpty() && unresolvedKitCount == 0
    )
}

/** Stable, unambiguous labels within the current kit, independent of ID prefixes. */
internal fun packingPositionNumbers(ids: List<String>): Map<String, Int> =
    ids.distinct().withIndex().associate { it.value to it.index + 1 }
