package ru.dikora.app.data.connect

import java.time.Duration
import java.util.Locale

/** Heuristic for recorded tracks, not sensor-confirmed activity. */
data class ActivityPolicy(val maxGapSeconds: Double = 120.0, val maxSpeedKmh: Double = 70.0,
    val movingThresholdKmh: Double = 1.5, val minStopSeconds: Double = 60.0) {
    init {
        require(maxGapSeconds.isFinite() && maxGapSeconds in 1.0..3600.0)
        require(maxSpeedKmh.isFinite() && maxSpeedKmh in 1.0..300.0)
        require(movingThresholdKmh.isFinite() && movingThresholdKmh > 0 && movingThresholdKmh < maxSpeedKmh)
        require(minStopSeconds.isFinite() && minStopSeconds in 1.0..3600.0)
    }
}

data class TrackActivity(val tracks: Int, val points: Int, val segments: Int,
    val totalEdges: Int, val validEdges: Int, val missingTimeEdges: Int,
    val nonIncreasingEdges: Int, val gapEdges: Int, val implausibleEdges: Int,
    val rawDistanceMeters: Double, val assessedDistanceMeters: Double,
    val movingDistanceMeters: Double, val movingSeconds: Double, val lowSpeedSeconds: Double,
    val probableStopSeconds: Double, val probableStops: Int, val peakSpeedKmh: Double?) {
    val assessedSeconds: Double get() = movingSeconds + lowSpeedSeconds
    val meanSpeedKmh: Double? get() = if (assessedSeconds > 0) assessedDistanceMeters / assessedSeconds * 3.6 else null
    val meanMovingSpeedKmh: Double? get() = if (movingSeconds > 0) movingDistanceMeters / movingSeconds * 3.6 else null
    val activityPercent: Double? get() = if (assessedSeconds > 0) 100 * movingSeconds / assessedSeconds else null
    val edgeCoveragePercent: Double? get() = if (totalEdges > 0) 100.0 * validEdges / totalEdges else null
}

/** Never bridges segments, missing time, long gaps, reversed time or implausible speed.
 * Durations are sums of observed intervals; overlapping tracks may count twice. No interpolation.
 * A probable stop is a contiguous low-speed run, not proof the dog was stationary. */
fun analyzeTrackActivity(tracks: List<DogTrack>, policy: ActivityPolicy = ActivityPolicy(), check: () -> Unit = {}): TrackActivity {
    var points = 0; var segments = 0; var edges = 0; var valid = 0
    var missing = 0; var reversed = 0; var gaps = 0; var implausible = 0
    var raw = 0.0; var assessed = 0.0; var movingDistance = 0.0
    var moving = 0.0; var low = 0.0; var stopSeconds = 0.0; var stops = 0
    var runSeconds = 0.0; var peak: Double? = null
    fun finishLowRun() {
        if (runSeconds >= policy.minStopSeconds) { stops++; stopSeconds += runSeconds }
        runSeconds = 0.0
    }
    for (track in tracks) for (segment in track.segments) {
        check(); segments++; points += segment.size
        for (i in 1 until segment.size) {
            check()
            val a = segment[i - 1]; val b = segment[i]
            val meters = distanceMeters(a, b); raw += meters; edges++
            val start = a.time; val end = b.time
            if (start == null || end == null) { missing++; finishLowRun(); continue }
            if (!end.isAfter(start)) { reversed++; finishLowRun(); continue }
            val d = Duration.between(start, end)
            val seconds = d.seconds.toDouble() + d.nano / 1e9
            if (seconds > policy.maxGapSeconds) { gaps++; finishLowRun(); continue }
            val speed = meters / seconds * 3.6
            if (speed > policy.maxSpeedKmh) { implausible++; finishLowRun(); continue }
            valid++; assessed += meters; peak = maxOf(peak ?: speed, speed)
            if (speed >= policy.movingThresholdKmh) {
                moving += seconds; movingDistance += meters; finishLowRun()
            } else { low += seconds; runSeconds += seconds }
        }
        finishLowRun()
    }
    return TrackActivity(tracks.size, points, segments, edges, valid, missing, reversed, gaps, implausible,
        raw, assessed, movingDistance, moving, low, stopSeconds, stops, peak)
}

data class ActivityComparison(val distanceDeltaMeters: Double?, val activityDeltaPercentagePoints: Double?, val speedDeltaKmh: Double?)
fun compareActivity(a: TrackActivity, b: TrackActivity): ActivityComparison {
    fun delta(x: Double?, y: Double?): Double? = if (x != null && y != null) x - y else null
    return ActivityComparison(if (a.validEdges > 0 && b.validEdges > 0) a.assessedDistanceMeters - b.assessedDistanceMeters else null,
        delta(a.activityPercent, b.activityPercent), delta(a.meanSpeedKmh, b.meanSpeedKmh))
}

/** Plain-text summary excludes names, coordinates, times, paths and equipment identifiers. */
fun activityReport(a: TrackActivity, b: TrackActivity? = null, policy: ActivityPolicy = ActivityPolicy()): String = buildString {
    fun fmt(value: Double?): String = value?.let { String.format(Locale.ROOT, "%.2f", it) } ?: "нет данных"
    fun appendSummary(label: String, s: TrackActivity) {
        appendLine(label)
        appendLine("Треки: ${s.tracks}; точки: ${s.points}; сегменты: ${s.segments}")
        appendLine("Геометрическая дистанция, км: ${fmt(s.rawDistanceMeters / 1000)}")
        appendLine("Оценённая дистанция, км: ${fmt(s.assessedDistanceMeters.takeIf { s.validEdges > 0 }?.div(1000))}")
        appendLine("Оценённые интервалы: ${s.validEdges}/${s.totalEdges}; доля, %: ${fmt(s.edgeCoveragePercent)}")
        appendLine("Нет времени: ${s.missingTimeEdges}; порядок времени: ${s.nonIncreasingEdges}; разрыв: ${s.gapEdges}; выброс скорости: ${s.implausibleEdges}")
        appendLine("Оценённое время, мин: ${fmt(s.assessedSeconds.takeIf { s.validEdges > 0 }?.div(60))}")
        appendLine("Движение, мин: ${fmt(s.movingSeconds.takeIf { s.validEdges > 0 }?.div(60))}; низкая скорость, мин: ${fmt(s.lowSpeedSeconds.takeIf { s.validEdges > 0 }?.div(60))}")
        appendLine("Доля движения, %: ${fmt(s.activityPercent)}")
        appendLine("Предполагаемые остановки: ${if (s.validEdges > 0) s.probableStops.toString() else "нет данных"}; мин: ${fmt(s.probableStopSeconds.takeIf { s.validEdges > 0 }?.div(60))}")
        appendLine("Средняя / средняя в движении / максимальная интервальная скорость, км/ч: ${fmt(s.meanSpeedKmh)} / ${fmt(s.meanMovingSpeedKmh)} / ${fmt(s.peakSpeedKmh)}")
    }
    appendLine("DALVETER CONNECT — аналитика GPX")
    appendLine("Оценка: разрыв > ${policy.maxGapSeconds} с; скорость > ${policy.maxSpeedKmh} км/ч исключается; движение от ${policy.movingThresholdKmh} км/ч; вероятная остановка от ${policy.minStopSeconds} с низкой скорости.")
    appendSummary("Маршрут A", a)
    if (b != null) {
        appendLine(); appendSummary("Маршрут B", b)
        val d = compareActivity(a, b)
        appendLine("Разница A − B: оценённая дистанция, км ${fmt(d.distanceDeltaMeters?.div(1000))}; активность, п.п. ${fmt(d.activityDeltaPercentagePoints)}; средняя скорость, км/ч ${fmt(d.speedDeltaKmh)}")
    }
    appendLine("Остановки и активность — приблизительные оценки по записанным координатам, не подтверждение состояния собаки. Перекрывающиеся треки могут учитываться повторно. Пропуски не интерполируются.")
}
