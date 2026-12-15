package dalveter.intelligence

/** Transport-independent battery snapshot. No Bluetooth, Garmin or GPS communication. */
data class EquipmentReading(val deviceId: String, val battery: Observation<Int>) {
    init { require(deviceId.matches(Regex("[A-Za-z0-9._-]{1,128}")) && battery.value in 0..100) }
}
fun interface EquipmentSource { fun snapshot(): List<EquipmentReading> }
enum class EquipmentState { FRESH, STALE, UNKNOWN, FUTURE, CONFLICT }
data class EquipmentStatus(val deviceId: String, val state: EquipmentState, val percent: Int?, val sources: List<String>)
object EquipmentInspector {
    /** Latest fresh timestamp wins; conflicting values at that instant are not used. */
    fun inspect(readings: List<EquipmentReading>, now: Long, maxAge: Long): List<EquipmentStatus> {
        require(now>=0 && maxAge>=0 && readings.size<=2000)
        return readings.groupBy { it.deviceId }.toSortedMap().map { (id,group) ->
            val fresh=group.filter { it.battery.freshness(now,maxAge)==Freshness.FRESH }
            if(fresh.isEmpty()) {
                val states=group.map { it.battery.freshness(now,maxAge) }
                val state=when { Freshness.FUTURE in states -> EquipmentState.FUTURE; Freshness.STALE in states -> EquipmentState.STALE; else -> EquipmentState.UNKNOWN }
                EquipmentStatus(id,state,null,group.map { it.battery.source }.distinct().sorted())
            } else {
                val latest=fresh.maxOf { requireNotNull(it.battery.observedEpochSeconds) }
                val candidates=fresh.filter { it.battery.observedEpochSeconds==latest }
                val values=candidates.map { it.battery.value }.distinct()
                EquipmentStatus(id,if(values.size==1) EquipmentState.FRESH else EquipmentState.CONFLICT,values.singleOrNull(),candidates.map { it.battery.source }.distinct().sorted())
            }
        }
    }
    fun inspect(source: EquipmentSource, now: Long, maxAge: Long) = inspect(source.snapshot(),now,maxAge)
}
data class EquipmentAdvice(val deviceId: String, val message: String, val checkRequired: Boolean)
object EquipmentAdvisor {
    fun advise(readings: List<EquipmentReading>, now: Long, profile: PlanningProfile): List<EquipmentAdvice> =
        EquipmentInspector.inspect(readings,now,profile.freshnessSeconds).map { status ->
            val percent=status.percent
            when {
                status.state!=EquipmentState.FRESH || percent==null -> EquipmentAdvice(status.deviceId,"Проверьте показания оборудования: ${status.state}.",true)
                percent<=profile.batteryThreshold -> EquipmentAdvice(status.deviceId,"Достигнут заданный порог заряда ($percent%). Проверьте питание.",true)
                else -> EquipmentAdvice(status.deviceId,"Заряд по данным источника: $percent%. Не оценка автономности.",false)
            }
        }.sortedWith(compareByDescending<EquipmentAdvice> { it.checkRequired }.thenBy { it.deviceId })
}
