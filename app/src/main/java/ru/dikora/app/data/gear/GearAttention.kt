package ru.dikora.app.data.gear

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import ru.dikora.app.data.core.LocalTextQuery

/** Recorded issues only. Missing dates do not certify condition or availability. */
enum class GearAttentionReason(val label: String) {
    UNRESOLVED("Запись недоступна или неоднозначна"), OUT_OF_STOCK("Нет в наличии"),
    REPAIR("Требует ремонта"), WORN("Износ"), EXPIRY("Срок годности"), SERVICE("Обслуживание")
}
data class GearAttentionLine(val id: String, val item: GearItem?, val reasons: Set<GearAttentionReason>)

fun reviewGearAttention(items: List<GearItem>, ids: Collection<String>, through: LocalDate): List<GearAttentionLine> {
    val confirmed = confirmedGearById(items)
    return ids.distinct().mapNotNull { id ->
        val item = confirmed[id]
        val reasons = buildSet {
            if (item == null) add(GearAttentionReason.UNRESOLVED)
            else {
                if (item.quantity == 0) add(GearAttentionReason.OUT_OF_STOCK)
                if (item.condition == GearCondition.REPAIR) add(GearAttentionReason.REPAIR)
                if (item.condition == GearCondition.WORN) add(GearAttentionReason.WORN)
                if (item.care.expiresOn?.let { it <= through } == true) add(GearAttentionReason.EXPIRY)
                if (item.care.serviceOn?.let { it <= through } == true) add(GearAttentionReason.SERVICE)
            }
        }
        if (reasons.isEmpty()) null else GearAttentionLine(id, item, reasons)
    }.sortedWith(compareBy<GearAttentionLine> { it.reasons.minOf { reason -> reason.ordinal } }
        .thenBy { it.item?.name.orEmpty() }.thenBy { it.id })
}

/** End date in the selected device zone; reject invalid times and overflow. */
fun gearTripReviewDate(startsAt: Long, durationMinutes: Int, zone: ZoneId): LocalDate? {
    if (startsAt <= 0 || durationMinutes <= 0) return null
    return runCatching { Instant.ofEpochMilli(Math.addExact(startsAt, durationMinutes.toLong() * 60_000L))
        .atZone(zone).toLocalDate().takeIf { it.year in 1..9999 } }.getOrNull()
}

internal fun gearSearchFields(item: GearItem): Sequence<String> = sequenceOf(item.name, item.brand.orEmpty(),
    item.model.orEmpty(), item.description, item.notes, item.category.label, item.direction.label)

fun matchesGearKitSearch(kit: GearKit, inventory: Map<String, GearItem>, query: String): Boolean =
    LocalTextQuery(query).matches(sequenceOf(kit.name) + kit.itemIds.asSequence().distinct()
        .mapNotNull(inventory::get).flatMap(::gearSearchFields))
