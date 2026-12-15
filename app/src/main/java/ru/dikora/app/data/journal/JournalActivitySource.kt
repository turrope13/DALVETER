package ru.dikora.app.data.journal

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** Only saved rows from the complete local snapshot; no claim of real-world completeness. */
data class JournalActivitySource(
    val counts: Map<YearMonth, Int>,
    val firstRecordedMonth: YearMonth?
)

/** Resolve conflicting identities globally before kind or time filtering. */
fun journalActivitySource(
    outings: List<OutingEntity>,
    kind: OutingKind?,
    today: LocalDate,
    zone: ZoneId
): JournalActivitySource {
    val cutoff = YearMonth.from(today)
    val dated = unambiguousJournalOutings(outings)
        .map { it to YearMonth.from(Instant.ofEpochMilli(it.startedAt).atZone(zone)) }
        .filter { (_, month) -> month < cutoff }
    val first = dated.minOfOrNull { it.second }
    val counts = dated.asSequence()
        .filter { (outing, _) -> kind == null || outing.kind == kind }
        .groupingBy { it.second }
        .eachCount()
    return JournalActivitySource(counts, first)
}
