package dalveter.ai.engine

enum class Thermal { NORMAL, WARM, HOT, CRITICAL, UNKNOWN }
data class ResourceSnapshot(val availableMiB: Long, val systemThresholdMiB: Long, val lowMemory: Boolean,
    val thermal: Thermal, val batteryPercent: Int?, val charging: Boolean) {
    init { require(availableMiB >= 0 && systemThresholdMiB >= 0); require(batteryPercent == null || batteryPercent in 0..100) }
}
/** Conservative provisional thresholds; Android adapter and measurements are still needed. */
object ResourcePolicy {
    fun device(s: ResourceSnapshot): Device {
        val reserve = maxOf(512L, s.systemThresholdMiB, s.availableMiB / 4)
        val blocked = s.lowMemory || s.thermal in setOf(Thermal.HOT,Thermal.CRITICAL) ||
            (!s.charging && s.batteryPercent != null && s.batteryPercent <= 10)
        return Device(s.availableMiB, reserve, blocked)
    }
}
