package ru.dikora.app.data.core

enum class SmartTaskKind { RETURN_CHECK, SAFETY_UNAVAILABLE, JOURNAL_UNAVAILABLE, ACTIVE_OUTINGS, PREPARATION, GEAR_REPAIR, GEAR_WORN, GEAR_UNAVAILABLE, PREPARATION_UNAVAILABLE, RETURN_APPROACHING, RETURN_TIME_MISSING, GEAR_DATES }
data class SmartTask(val kind: SmartTaskKind, val count: Int? = null)
fun smartTasks(overdue: Int?, active: Int?, incomplete: Int?, repair: Int?, worn: Int?, approaching: Int? = 0, missingDeadline: Int? = 0, gearDates: Int? = 0, safetyPartial: Boolean = false): List<SmartTask> = buildList {
    fun addCount(kind: SmartTaskKind, count: Int?) { if (count != null && count > 0) add(SmartTask(kind, count)) }
    if (safetyPartial) {
        addCount(SmartTaskKind.RETURN_CHECK, overdue)
        addCount(SmartTaskKind.RETURN_APPROACHING, approaching)
        addCount(SmartTaskKind.RETURN_TIME_MISSING, missingDeadline)
        add(SmartTask(SmartTaskKind.SAFETY_UNAVAILABLE))
    } else if (overdue == null || overdue < 0) add(SmartTask(SmartTaskKind.SAFETY_UNAVAILABLE))
    else {
        addCount(SmartTaskKind.RETURN_CHECK, overdue)
        addCount(SmartTaskKind.RETURN_APPROACHING, approaching)
        addCount(SmartTaskKind.RETURN_TIME_MISSING, missingDeadline)
        if (approaching == null || approaching < 0 || missingDeadline == null || missingDeadline < 0) {
            add(SmartTask(SmartTaskKind.SAFETY_UNAVAILABLE))
        }
    }
    if (active == null || active < 0) add(SmartTask(SmartTaskKind.JOURNAL_UNAVAILABLE))
    else addCount(SmartTaskKind.ACTIVE_OUTINGS, active)
    if (incomplete == null || incomplete < 0) add(SmartTask(SmartTaskKind.PREPARATION_UNAVAILABLE))
    else addCount(SmartTaskKind.PREPARATION, incomplete)
    if (repair == null || repair < 0 || worn == null || worn < 0) add(SmartTask(SmartTaskKind.GEAR_UNAVAILABLE))
    addCount(SmartTaskKind.GEAR_REPAIR, repair)
    addCount(SmartTaskKind.GEAR_WORN, worn)
    addCount(SmartTaskKind.GEAR_DATES, gearDates)
}
