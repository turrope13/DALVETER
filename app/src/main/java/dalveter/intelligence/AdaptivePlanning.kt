package dalveter.intelligence

/** Compares two user plans, not navigation tracks. */
data class RouteChange(val added: List<String>, val removed: List<String>, val modified: List<String>, val reordered: Boolean, val distanceDeltaKm: Double, val durationDeltaMinutes: Long)
object RouteComparison {
    fun compare(before: List<Leg>, after: List<Leg>): RouteChange {
        val a = RoutePlanner.summarize(before); val b = RoutePlanner.summarize(after)
        val old = before.associateBy { it.id }; val new = after.associateBy { it.id }
        val common = old.keys.intersect(new.keys)
        return RouteChange((new.keys-old.keys).sorted(), (old.keys-new.keys).sorted(), common.filter { old[it]!=new[it] }.sorted(), before.map { it.id }.filter { it in common } != after.map { it.id }.filter { it in common }, b.distanceKm-a.distanceKm, b.totalMinutes-a.totalMinutes)
    }
}

data class ExpeditionDay(val day: Int, val hours: Double, val people: Int) {
    init { require(day in 1..30 && hours.isFinite() && hours in 0.1..24.0 && people in 1..100) }
}
data class DailyBalance(val day: Int, val remaining: Double?, val state: BudgetState)
data class MultiDayResource(val id: String, val unit: ResourceUnit, val days: List<DailyBalance>, val totalRequired: Double?)
object MultiDayPlanner {
    /** No resupply is assumed. Reserve applies once, remains protected throughout. */
    fun project(days: List<ExpeditionDay>, budgets: List<ResourceBudget>): List<MultiDayResource> {
        require(days.size in 1..30 && days.map { it.day } == (1..days.size).toList())
        require(budgets.size <= 200 && budgets.map { it.id }.distinct().size == budgets.size)
        return budgets.map { b ->
            var consumed = 0.0
            val rows = days.map { d ->
                b.perPersonPerHour?.let { consumed += it*d.people*d.hours }
                val balance = if (b.available != null && b.perPersonPerHour != null) b.available-consumed-b.reserve else null
                DailyBalance(d.day,balance,when { balance == null -> BudgetState.UNKNOWN; balance < 0 -> BudgetState.SHORTFALL; else -> BudgetState.MEETS_INPUT_PLAN })
            }
            MultiDayResource(b.id,b.unit,rows,b.perPersonPerHour?.let { consumed+b.reserve })
        }
    }
}

data class PowerMode(val watts: Double?, val hours: Double) {
    init { require(watts == null || watts.isFinite() && watts in 0.0..10000.0); require(hours.isFinite() && hours in 0.0..720.0) }
}
class DeviceDuty(val id: String, modes: List<PowerMode>, val batteryWh: Double?) {
    val modes = java.util.Collections.unmodifiableList(modes.toList())
    init { require(id.isNotBlank() && id.length<=128 && modes.size in 1..100 && modes.sumOf { it.hours } <=720.0); require(batteryWh==null || batteryWh.isFinite() && batteryWh in 0.0..1000000.0) }
    fun demandWh(): Double? = if (modes.any { it.hours>0 && it.watts==null }) null else modes.sumOf { (it.watts?:0.0)*it.hours }
}
object DutyEnergyPlanner {
    fun project(devices: List<DeviceDuty>, bankWh: Double?, efficiency: Double): EnergyPlan {
        require(devices.size<=100 && devices.map { it.id }.distinct().size==devices.size)
        require(bankWh==null || bankWh.isFinite() && bankWh in 0.0..1000000.0)
        require(efficiency.isFinite() && efficiency>0 && efficiency<=1)
        val rows=devices.map { d -> val demand=d.demandWh(); EnergyProjection(d.id,demand,if(demand!=null && d.batteryWh!=null) maxOf(0.0,demand-d.batteryWh) else null) }
        val known=rows.sumOf { it.externalWh?:0.0 }; val unknown=rows.count { it.externalWh==null }; val usable=bankWh?.times(efficiency)
        return EnergyPlan(rows,known,unknown,usable,when { usable==null -> BudgetState.UNKNOWN; known>usable -> BudgetState.SHORTFALL; unknown>0 -> BudgetState.UNKNOWN; else -> BudgetState.MEETS_INPUT_PLAN })
    }
}

/** Explicit, ephemeral settings; no names, coordinates or medical profiling. */
data class PlanningProfile(val people: Int=1, val batteryThreshold: Int=20, val freshnessSeconds: Long=300, val reviewIntervalSeconds: Long=3600) {
    init { require(people in 1..100 && batteryThreshold in 0..100 && freshnessSeconds in 0..604800 && reviewIntervalSeconds in 60..604800) }
}
