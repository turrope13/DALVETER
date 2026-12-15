package ru.dikora.app.data.journal

/** Historical label from the newest recorded outing, not the current inventory. */
internal data class JournalGearUsage(val id: String, val name: String, val outingCount: Int)
internal data class JournalGearUsageSummary(val items: List<JournalGearUsage>, val kits: List<JournalGearUsage>)

/** Stable-ID aggregation. Count each item once per confirmed outing, including overlaps with a kit.
 * Do not count orphan snapshots or split a renamed item into multiple historical totals. */
internal fun summarizeJournalGearUsage(
    records: Map<String, JournalGearSelection>, confirmedOutingDates: Map<String, Long>, limit: Int = 5
): JournalGearUsageSummary {
    require(limit >= 0)
    data class Tally(var name: String, var date: Long, var outing: String, var count: Int = 0)
    val items = mutableMapOf<String, Tally>()
    val kits = mutableMapOf<String, Tally>()
    fun MutableMap<String, Tally>.record(id: String, name: String, date: Long, outing: String) {
        if (id.isBlank() || name.isBlank()) return
        val tally = getOrPut(id) { Tally(name, date, outing) }
        tally.count++
        if (date > tally.date || (date == tally.date && outing < tally.outing)) {
            tally.name = name; tally.date = date; tally.outing = outing
        }
    }
    records.forEach { (key, selection) ->
        if (key.isBlank() || key != selection.outingId) return@forEach
        val date = confirmedOutingDates[key] ?: return@forEach
        selection.kit?.let { kits.record(it.id, it.name, date, key) }
        (selection.kit?.items.orEmpty() + selection.items).distinctBy { it.id }.forEach {
            items.record(it.id, it.name, date, key)
        }
    }
    fun Map<String, Tally>.ranked() = entries.map { (id, tally) -> JournalGearUsage(id, tally.name, tally.count) }
        .sortedWith(compareByDescending<JournalGearUsage> { it.outingCount }.thenBy { it.id }).take(limit)
    return JournalGearUsageSummary(items.ranked(), kits.ranked())
}
