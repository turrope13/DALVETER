package ru.dikora.app.data.core

import java.util.ArrayDeque
import java.util.concurrent.CancellationException

enum class PerformanceOutcome { SUCCESS, FAILURE, CANCELLED }
data class PerformanceSample(val operation: String, val elapsedMillis: Long,
    val outcome: PerformanceOutcome = PerformanceOutcome.SUCCESS)
data class PerformanceSummary(val operation: String, val count: Int, val failures: Int,
    val cancelled: Int, val lastMillis: Long, val medianMillis: Long?, val p95Millis: Long?, val maxMillis: Long?)

/** Percentiles use successful calls only, nearest-rank; no exception text or user input is retained. */
fun summarizePerformance(samples: List<PerformanceSample>): List<PerformanceSummary> =
    samples.groupBy { it.operation }.map { (operation, rows) ->
        val times = rows.filter { it.outcome == PerformanceOutcome.SUCCESS }.map { it.elapsedMillis }.sorted()
        fun percentile(percent: Int): Long? = if (times.isEmpty()) null else
            times[((times.size.toLong() * percent + 99) / 100 - 1).toInt()]
        PerformanceSummary(operation, rows.size, rows.count { it.outcome == PerformanceOutcome.FAILURE },
            rows.count { it.outcome == PerformanceOutcome.CANCELLED }, rows.last().elapsedMillis,
            percentile(50), percentile(95), times.lastOrNull())
    }

class PerformanceMonitor(private val capacity: Int = 64) {
    init { require(capacity > 0) }
    private val samples = ArrayDeque<PerformanceSample>()
    @Synchronized fun record(operation: String, elapsedMillis: Long,
        outcome: PerformanceOutcome = PerformanceOutcome.SUCCESS) {
        require(operation.isNotBlank() && elapsedMillis >= 0)
        if (samples.size == capacity) samples.removeFirst()
        samples.addLast(PerformanceSample(operation, elapsedMillis, outcome))
    }
    @Synchronized fun snapshot(): List<PerformanceSample> = samples.toList()
    @Synchronized fun clear() = samples.clear()

    /** Local snapshot report: operation names are never included in the rendered text. */
    fun diagnosticReport(): String = formatPerformanceDiagnosticReport(snapshot())
    fun <T> measure(operation: String, block: () -> T): T {
        require(operation.isNotBlank())
        val start = System.nanoTime()
        var outcome = PerformanceOutcome.FAILURE
        try { return block().also { outcome = PerformanceOutcome.SUCCESS } }
        catch (e: CancellationException) { outcome = PerformanceOutcome.CANCELLED; throw e }
        finally { record(operation, ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(0), outcome) }
    }
    suspend fun <T> measureSuspending(operation: String, block: suspend () -> T): T {
        require(operation.isNotBlank())
        val start = System.nanoTime()
        var outcome = PerformanceOutcome.FAILURE
        try { return block().also { outcome = PerformanceOutcome.SUCCESS } }
        catch (e: CancellationException) { outcome = PerformanceOutcome.CANCELLED; throw e }
        finally { record(operation, ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(0), outcome) }
    }
    companion object { val session = PerformanceMonitor() }
}
