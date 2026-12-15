package ru.dikora.app.data.core

/** Positive verified subtotals may be shown, but zero requires a complete source. */
internal fun homeEvidenceCount(complete: Boolean, confirmed: Int): Int? =
    confirmed.takeIf { it >= 0 && (complete || it > 0) }

/** A single nonzero or unknown safety indicator must prevent a reassuring context. */
internal fun homeSafetySignal(overdue: Int?, approaching: Int?, missing: Int?): Int? {
    val counts = listOf(overdue, approaching, missing)
    if (counts.any { it == null || it < 0 }) return null
    return if (counts.any { it != 0 }) 1 else 0
}

/** Only complete sources allow automatic choice; never substitute an unrelated future plan. */
internal fun homeFieldPlanTarget(complete: Boolean, activeIds: List<String>, upcomingId: String?, linkedIds: List<String>): String? {
    if (!complete || activeIds.any(String::isBlank) || activeIds.size > 1) return null
    if (activeIds.isEmpty()) return upcomingId?.takeIf(String::isNotBlank)
    return linkedIds.singleOrNull()?.takeIf(String::isNotBlank)
}
