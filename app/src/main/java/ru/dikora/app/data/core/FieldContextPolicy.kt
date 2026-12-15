package ru.dikora.app.data.core

/** Never select one of several live trips, or resolve equal latest timestamps by list order. */
internal data class FieldRecordChoice<T>(val record: T?, val ambiguous: Boolean)

internal fun <T> chooseFieldOuting(rows: List<T>, isOpen: (T) -> Boolean,
    startedAt: (T) -> Long, includeHistory: Boolean): FieldRecordChoice<T> {
    val open = rows.filter(isOpen)
    if (open.size > 1) return FieldRecordChoice(null, true)
    if (open.size == 1) return FieldRecordChoice(open.single(), false)
    if (!includeHistory || rows.isEmpty()) return FieldRecordChoice(null, false)
    val latest = rows.maxOf(startedAt)
    val matches = rows.filter { startedAt(it) == latest }
    return FieldRecordChoice(matches.singleOrNull(), matches.size > 1)
}
