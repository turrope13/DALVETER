package dalveter.intelligence

/** User-provided quantities; no suggested consumption or survival thresholds. */
enum class ResourceUnit { LITER, GRAM, WATT_HOUR, PIECE }
data class ResourceBudget(val id: String, val label: String, val unit: ResourceUnit, val available: Double?, val perPersonPerHour: Double?, val reserve: Double = 0.0) {
    init {
        require(id.isNotBlank() && id.length <= 128 && label.isNotBlank() && label.length <= 200)
        require(listOfNotNull(available, perPersonPerHour, reserve).all { it.isFinite() && it in 0.0..1e9 })
    }
}
enum class BudgetState { UNKNOWN, SHORTFALL, MEETS_INPUT_PLAN }
data class ResourceProjection(val id: String, val unit: ResourceUnit, val required: Double?, val balance: Double?, val state: BudgetState)
object ResourcePlanner {
    fun project(resources: List<ResourceBudget>, people: Int, hours: Double): List<ResourceProjection> {
        require(people in 1..100 && hours.isFinite() && hours in 0.1..720.0)
        require(resources.size <= 200 && resources.map { it.id }.distinct().size == resources.size)
        return resources.map { r ->
            val required = r.perPersonPerHour?.let { it * people * hours + r.reserve }
            val balance = if (required != null && r.available != null) r.available - required else null
            ResourceProjection(r.id, r.unit, required, balance, when { balance == null -> BudgetState.UNKNOWN; balance < 0 -> BudgetState.SHORTFALL; else -> BudgetState.MEETS_INPUT_PLAN })
        }
    }
}

/** Independent device-energy arithmetic; the caller provides measured or estimated rates. */
data class EnergyDevice(val id: String, val watts: Double?, val activeHours: Double, val batteryWh: Double?) {
    init { require(id.isNotBlank() && id.length <= 128); require(watts == null || watts.isFinite() && watts in 0.0..10000.0); require(activeHours.isFinite() && activeHours in 0.0..720.0); require(batteryWh == null || batteryWh.isFinite() && batteryWh in 0.0..1000000.0) }
}
data class EnergyProjection(val id: String, val demandWh: Double?, val externalWh: Double?)
data class EnergyPlan(val devices: List<EnergyProjection>, val knownExternalWh: Double, val unknownDevices: Int, val deliverableWh: Double?, val state: BudgetState)
object EnergyPlanner {
    fun project(devices: List<EnergyDevice>, bankWh: Double?, efficiency: Double): EnergyPlan {
        require(devices.size <= 100 && devices.map { it.id }.distinct().size == devices.size)
        require(bankWh == null || bankWh.isFinite() && bankWh in 0.0..1000000.0)
        require(efficiency.isFinite() && efficiency > 0 && efficiency <= 1)
        val rows = devices.map { d ->
            val demand = d.watts?.times(d.activeHours)
            EnergyProjection(d.id, demand, if (demand != null && d.batteryWh != null) maxOf(0.0, demand - d.batteryWh) else null)
        }
        val known = rows.sumOf { it.externalWh ?: 0.0 }; val unknown = rows.count { it.externalWh == null }; val deliverable = bankWh?.times(efficiency)
        val state = when { deliverable == null -> BudgetState.UNKNOWN; known > deliverable -> BudgetState.SHORTFALL; unknown > 0 -> BudgetState.UNKNOWN; else -> BudgetState.MEETS_INPUT_PLAN }
        return EnergyPlan(rows, known, unknown, deliverable, state)
    }
}

data class Checkpoint(val id: String, val label: String, val dueEpochSeconds: Long, val confirmedEpochSeconds: Long? = null) {
    init { require(id.isNotBlank() && id.length <= 128 && label.isNotBlank() && label.length <= 200); require(dueEpochSeconds in 0..253402300799L); require(confirmedEpochSeconds == null || confirmedEpochSeconds in 0..253402300799L) }
}
enum class CheckpointState { UPCOMING, DUE, OVERDUE, CONFIRMED, INVALID_TIME }
data class CheckpointNotice(val id: String, val state: CheckpointState, val secondsUntilDue: Long)
object CheckpointPlanner {
    fun inspect(checkpoints: List<Checkpoint>, now: Long, dueWindowSeconds: Long): List<CheckpointNotice> {
        require(now in 0..253402300799L && dueWindowSeconds in 0..604800L)
        require(checkpoints.size <= 1000 && checkpoints.map { it.id }.distinct().size == checkpoints.size)
        return checkpoints.sortedWith(compareBy<Checkpoint> { it.dueEpochSeconds }.thenBy { it.id }).map { c ->
            val delta = c.dueEpochSeconds - now
            val state = when { c.confirmedEpochSeconds != null && c.confirmedEpochSeconds > now -> CheckpointState.INVALID_TIME; c.confirmedEpochSeconds != null -> CheckpointState.CONFIRMED; delta < 0 -> CheckpointState.OVERDUE; delta <= dueWindowSeconds -> CheckpointState.DUE; else -> CheckpointState.UPCOMING }
            CheckpointNotice(c.id, state, delta)
        }
    }
}

/** Compares elapsed plan values only. No GPS-derived ETA, route safety or dispatch. */
data class ProgressEstimate(val completedKm: Double, val totalKm: Double, val elapsedMinutes: Long, val plannedMinutes: Long) {
    init { require(totalKm.isFinite() && totalKm in 0.0..3000000.0 && completedKm.isFinite() && completedKm in 0.0..totalKm); require(elapsedMinutes in 0..100000000L && plannedMinutes in 1..100000000L) }
    val distanceFraction: Double? get() = if (totalKm > 0) completedKm / totalKm else null
    val remainingPlanMinutes: Long get() = plannedMinutes - elapsedMinutes
    val averageKmh: Double? get() = if (elapsedMinutes > 0) completedKm / (elapsedMinutes / 60.0) else null
}
