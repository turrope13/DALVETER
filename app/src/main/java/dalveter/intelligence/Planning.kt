package dalveter.intelligence

/** All durations and measurements are supplied by the caller, not predictions. */
data class Leg(val id: String, val label: String, val distanceKm: Double, val movingMinutes: Int, val pauseMinutes: Int = 0) {
    init {
        require(id.isNotBlank() && id.length <= 128 && label.isNotBlank() && label.length <= 200)
        require(distanceKm.isFinite() && distanceKm in 0.0..3000.0)
        require(movingMinutes in 0..43200 && pauseMinutes in 0..43200)
        require(distanceKm == 0.0 || movingMinutes > 0)
    }
}
data class Schedule(val distanceKm: Double, val movingMinutes: Long, val pauseMinutes: Long, val totalMinutes: Long, val movingSpeedKmh: Double?, val endEpochSeconds: Long?, val remainingMinutes: Long?, val notes: List<String>)
object RoutePlanner {
    fun summarize(legs: List<Leg>, startEpochSeconds: Long? = null, deadlineEpochSeconds: Long? = null): Schedule {
        require(legs.size in 1..1000 && legs.map { it.id }.distinct().size == legs.size)
        require(startEpochSeconds == null || startEpochSeconds in 0..253402300799L)
        require(deadlineEpochSeconds == null || (startEpochSeconds != null && deadlineEpochSeconds in startEpochSeconds..253402300799L))
        val distance = legs.sumOf { it.distanceKm }
        val moving = legs.sumOf { it.movingMinutes.toLong() }
        val pause = legs.sumOf { it.pauseMinutes.toLong() }
        val total = moving + pause
        val end = startEpochSeconds?.plus(total * 60L)
        require(end == null || end <= 253402300799L)
        val remaining = if (deadlineEpochSeconds != null && end != null) {
            val delta = deadlineEpochSeconds - end
            delta / 60L - if (delta < 0 && delta % 60L != 0L) 1L else 0L
        } else null
        val notes = mutableListOf("Расчёт по введённым данным; не прогноз времени прибытия и не оценка проходимости.")
        if (remaining != null && remaining < 0) notes += "Плановое время выходит за заданный срок."
        return Schedule(distance, moving, pause, total, if (moving > 0) distance / (moving / 60.0) else null, end, remaining, notes.toList())
    }
}

enum class PackState { UNKNOWN, PACKED, MISSING, NOT_APPLICABLE }
data class PackItem(val id: String, val name: String, val required: Boolean, val state: PackState = PackState.UNKNOWN, val grams: Int? = null) {
    init { require(id.isNotBlank() && id.length <= 128 && name.isNotBlank() && name.length <= 200); require(grams == null || grams in 0..1000000); require(!required || state != PackState.NOT_APPLICABLE) }
}
data class PackSummary(val requiredCount: Int, val packedRequired: Int, val missingRequired: List<String>, val unknownRequired: List<String>, val knownPackedGrams: Long, val packedWithoutWeight: Int)
class PackList(items: List<PackItem>) {
    val items: List<PackItem> = java.util.Collections.unmodifiableList(items.toList())
    init { require(items.size <= 2000 && items.map { it.id }.distinct().size == items.size) }
    fun update(id: String, state: PackState): PackList {
        require(items.any { it.id == id })
        return PackList(items.map { if (it.id == id) it.copy(state = state) else it })
    }
    fun summary(): PackSummary {
        val required = items.filter { it.required }
        val packed = items.filter { it.state == PackState.PACKED }
        return PackSummary(required.size, required.count { it.state == PackState.PACKED }, required.filter { it.state == PackState.MISSING }.map { it.id }, required.filter { it.state == PackState.UNKNOWN }.map { it.id }, packed.sumOf { it.grams?.toLong() ?: 0L }, packed.count { it.grams == null })
    }
}
