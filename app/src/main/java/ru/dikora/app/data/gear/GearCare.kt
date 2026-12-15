package ru.dikora.app.data.gear

import java.time.LocalDate
import ru.dikora.app.data.core.StoredNumbers

/** Optional user-entered properties. Dates are calendar dates, never inferred from condition. */
data class GearCare(val unitGrams: Long? = null, val expiresOn: LocalDate? = null, val serviceOn: LocalDate? = null) {
    init {
        require(unitGrams == null || unitGrams in 0L..100_000_000L) { "Вес одной единицы вне диапазона." }
        require(listOfNotNull(expiresOn, serviceOn).all { it.year in 1..9999 }) { "Дата вне диапазона." }
    }
    companion object {
        fun fromStored(mass: Any?, expires: Any?, service: Any?): GearCare {
            fun date(value: Any?): LocalDate? {
                if (value == null) return null
                require(value is String && value.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}"))) { "Неверный формат даты снаряжения." }
                return LocalDate.parse(value)
            }
            return GearCare(mass?.let { StoredNumbers.exactLong(it) ?: error("Неверный формат веса снаряжения.") }, date(expires), date(service))
        }
    }
}

/** Blank explicitly clears a property. A malformed form is distinct from an empty valid form. */
fun parseGearCare(mass: String, expires: String, service: String): GearCare? = runCatching {
    require(mass.length <= 64 && expires.length <= 64 && service.length <= 64)
    val text = mass.trim()
    val grams = if (text.isEmpty()) null else {
        require(text.matches(Regex("[0-9]{1,9}")))
        text.toLong()
    }
    GearCare.fromStored(grams, expires.trim().ifEmpty { null }, service.trim().ifEmpty { null })
}.getOrNull()

enum class GearDueStatus { NOT_SET, PAST, TODAY, UPCOMING, LATER }
fun gearDueStatus(date: LocalDate?, today: LocalDate, through: LocalDate): GearDueStatus = when {
    date == null -> GearDueStatus.NOT_SET
    date < today -> GearDueStatus.PAST
    date == today -> GearDueStatus.TODAY
    date <= through -> GearDueStatus.UPCOMING
    else -> GearDueStatus.LATER
}

fun GearDueStatus.requiresReview(): Boolean = this in setOf(GearDueStatus.PAST, GearDueStatus.TODAY, GearDueStatus.UPCOMING)

data class GearMassSummary(val knownGrams: Long, val completeGrams: Long?, val unresolvedIds: Set<String>)

/** Total inventory mass, not packed mass. Unknown/conflicting positions are never treated as measured. */
fun summarizeGearMass(items: List<GearItem>): GearMassSummary {
    var known = 0L
    val unresolved = linkedSetOf<String>()
    for ((id, rows) in items.distinct().groupBy { it.id }) {
        val row = rows.singleOrNull()
        if (row == null || id.isBlank() || row.quantity < 0) { unresolved += id; continue }
        if (row.quantity == 0) continue
        val grams = row.care.unitGrams
        if (grams == null) { unresolved += id; continue }
        val subtotal = grams * row.quantity.toLong()
        if (Long.MAX_VALUE - known < subtotal) { unresolved += id; continue }
        known += subtotal
    }
    return GearMassSummary(known, known.takeIf { unresolved.isEmpty() }, unresolved)
}
