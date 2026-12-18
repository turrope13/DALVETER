package ru.dikora.app.data.core

/** Local snapshot report: operation names are never included in the rendered text. */
internal fun PerformanceMonitor.diagnosticReport(): String = formatPerformanceDiagnosticReport(snapshot())

/** Формирует обезличенный текст без обращения к сети или хранилищу. */
internal fun formatPerformanceDiagnosticReport(samples: List<PerformanceSample>): String {
    val summaries = summarizePerformance(samples)
    return buildString {
        append("Диагностика производительности")
        if (summaries.isEmpty()) {
            append("\nВ текущем сеансе пока нет измерений.")
            return@buildString
        }

        val failures = summaries.sumOf { it.failures }
        val cancelled = summaries.sumOf { it.cancelled }
        append("\nПоследние измерения: ").append(samples.size)
        append("\nУспешно: ").append(samples.size - failures - cancelled)
        append("\nОшибки: ").append(failures)
        append("\nОтменено: ").append(cancelled)
        append("\n\nДлительность рассчитана только для успешных операций.")
        append("\nP95 — время, за которое завершилось не менее 95% успешных вызовов.")

        summaries.forEachIndexed { index, summary ->
            append("\n\nОперация №").append(index + 1)
            append("\nВсего: ").append(summary.count)
            append("; успешно: ").append(summary.count - summary.failures - summary.cancelled)
            append("; ошибки: ").append(summary.failures)
            append("; отменено: ").append(summary.cancelled)
            if (summary.medianMillis == null) {
                append("\nНет успешных измерений длительности.")
            } else {
                append("\nМедиана: ").append(summary.medianMillis).append(" мс")
                append("; P95: ").append(summary.p95Millis).append(" мс")
                append("; максимум: ").append(summary.maxMillis).append(" мс")
            }
        }
        append("\n\nНазвания операций скрыты. Номера действуют только в этом отчёте.")
    }
}
