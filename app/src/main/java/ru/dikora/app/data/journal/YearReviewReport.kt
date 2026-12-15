package ru.dikora.app.data.journal

/** Aggregate-only report; deliberately excludes titles, coordinates, notes and identifiers. */
fun formatYearReviewReport(review: YearReview, catchDataAvailable: Boolean): String = buildString {
    appendLine("DALVETER — годовой отчёт")
    appendLine("Год: ${review.year}")
    appendLine("Всего выездов: ${review.statistics.totalOutings}")
    appendLine("Завершено: ${review.statistics.completedOutings}")
    appendLine()
    appendLine("Выезды по месяцам:")
    review.monthlyCounts.forEachIndexed { index, count ->
        appendLine("${(index + 1).toString().padStart(2, '0')}: $count")
    }
    appendLine()
    if (catchDataAvailable) {
        review.statistics.recordedFishCountOrNull?.let { appendLine("Записанный улов: $it") }
            ?: appendLine("Количество улова неизвестно")
        if (review.statistics.catchPartial) appendLine("Данные улова неполные; сумма относится только к сохранённым корректным количествам.")
        appendLine("Неоднозначные ID результатов: ${review.statistics.ambiguousFishingResultIds}")
        appendLine("Рыбалки без корректного количества: ${review.statistics.fishingOutingsWithoutKnownCount}")
        appendLine("Записи без корректного количества: ${review.statistics.fishingResultsWithoutValidCount}")
        if (review.statistics.excludedFishingResults > 0)
            appendLine("Исключённые записи улова в выездах другого типа: ${review.statistics.excludedFishingResults}")
    } else {
        appendLine("Данные улова недоступны")
    }
    appendLine("Статистика по датам начала выездов; не оценка безопасности или успешности.")
}

/** Stable machine-readable aggregate rows; no user-controlled text fields. */
fun formatYearReviewCsv(review: YearReview, catchDataAvailable: Boolean): String = buildString {
    append("year,metric,month,value\r\n")
    fun row(metric: String, month: String, value: String) {
        append("${review.year},$metric,$month,$value\r\n")
    }
    row("total_outings", "", review.statistics.totalOutings.toString())
    row("completed_outings", "", review.statistics.completedOutings.toString())
    review.monthlyCounts.forEachIndexed { index, count -> row("monthly_outings", (index + 1).toString(), count.toString()) }
    row("catch_data_available", "", if (catchDataAvailable) "1" else "0")
    if (catchDataAvailable) {
        row("catch_count_known", "", if (review.statistics.recordedFishCountOrNull != null) "1" else "0")
        review.statistics.recordedFishCountOrNull?.let { row("recorded_fish_count", "", it.toString()) }
        row("catch_partial", "", if (review.statistics.catchPartial) "1" else "0")
        row("ambiguous_fishing_result_ids", "", review.statistics.ambiguousFishingResultIds.toString())
        row("fishing_outings_without_known_count", "", review.statistics.fishingOutingsWithoutKnownCount.toString())
        row("invalid_count_entries", "", review.statistics.fishingResultsWithoutValidCount.toString())
        if (review.statistics.excludedFishingResults > 0)
            row("excluded_wrong_outing_kind", "", review.statistics.excludedFishingResults.toString())
    }
}
