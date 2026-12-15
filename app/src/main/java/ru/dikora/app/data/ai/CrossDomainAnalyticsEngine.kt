package ru.dikora.app.data.ai

import ru.dikora.app.data.knowledge.KnowledgeSourceStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class OutingSummary(
    val id: String,
    val title: String,
    val kind: String,
    val startedAt: Long,
    val completedAt: Long?,
    val catchCount: Long,
    val species: List<String>,
    val gearItems: List<String>,
    val gearKits: List<String>,
    val weatherPressure: Float?,
    val weatherTemp: Float?,
    val weatherWind: Float?,
    val placeId: String?,
    val hasRecordedCatch: Boolean = catchCount > 0,
    val catchComplete: Boolean = hasRecordedCatch
)

data class SpeciesStat(
    val species: String,
    val totalCount: Long,
    val outingCount: Int,
    val effectiveLures: List<String> = emptyList()
)

data class WeatherCorrelationStat(
    val isSampleSufficient: Boolean,
    val sampleSize: Int,
    val minRequiredSampleSize: Int = 5,
    val correlationDisclaimer: String,
    val insights: List<String>,
    val warnings: List<String>
)

data class OutingComparisonResult(
    val outing1: OutingSummary,
    val outing2: OutingSummary,
    val comparisonPoints: List<String>,
    val hypotheses: List<String>
)

data class GearAnalytics(
    val mostUsedGear: List<Pair<String, Int>>,
    val effectiveGear: List<Pair<String, Int>>,
    val maintenanceAlerts: List<String>
)

data class CrossAnalyticsReport(
    val totalOutings: Int,
    val totalCatches: Long,
    val speciesStats: List<SpeciesStat>,
    val weatherCorrelation: WeatherCorrelationStat,
    val gearAnalytics: GearAnalytics,
    val detectedPatterns: List<String>,
    val epistemicStatements: List<EpistemicStatement>,
    val outingsWithKnownCatch: Int = 0,
    val fishingOutingsWithIncompleteCatch: Int = 0
)

/**
 * Cross-Domain Analytics Engine (STAGE 55: Intelligence 3.0).
 *
 * Combines data across JOURNAL, GEAR, PLANNER, MAP, and WEATHER modules.
 * Enforces strict sample size verification and correlation != causation disclaimers.
 */
class CrossDomainAnalyticsEngine {

    private fun eventGroups(records: List<AiLocalRecord>) = records
        .filter { it.module == AiModule.JOURNAL && it.kind == "event" }.distinct()
        .groupBy { it.fields["eventId"].orEmpty() }

    private fun validFishEvent(event: AiLocalRecord, outingIds: Set<String>): Boolean =
        !event.fields["eventId"].isNullOrBlank() && event.id in outingIds &&
            event.fields["outingId"] == event.id && event.fields["eventType"] == "FISHING_RESULT"

    private fun metric(row: AiLocalRecord, key: String): Float? {
        val range = when (key) {
            "pressureHpa" -> 100f..1200f
            "temperatureC" -> -100f..70f
            "windMps" -> 0f..150f
            else -> return null
        }
        return row.fields[key]?.toFloatOrNull()?.takeIf { it.isFinite() && it in range }
    }

    private fun confirmedRecords(records: List<AiLocalRecord>, module: AiModule, kind: String? = null): List<AiLocalRecord> =
        records.filter { it.module == module && (kind == null || it.kind == kind) && it.id.isNotBlank() }
            .distinct().groupBy { it.id }.values.mapNotNull { it.singleOrNull() }

    fun extractOutingSummaries(records: List<AiLocalRecord>): List<OutingSummary> {
        val outingRecords = confirmedRecords(records, AiModule.JOURNAL, "outing")
        val fishingIds = outingRecords.filter { it.fields["kind"] == "FISHING" }.mapTo(hashSetOf()) { it.id }
        val groups = eventGroups(records)
        val eventRecords = groups.values.mapNotNull { it.singleOrNull() }.filter { validFishEvent(it, fishingIds) }
        val incomplete = hashSetOf<String>()
        for (copies in groups.values) {
            for (event in copies) {
                if (event.fields["eventType"] != "FISHING_RESULT") continue
                if (copies.size != 1 || !validFishEvent(event, fishingIds) || explicitFishCount(event.fields) == null) {
                    if (event.id in fishingIds) incomplete.add(event.id)
                    event.fields["outingId"]?.takeIf { it in fishingIds }?.let(incomplete::add)
                }
            }
        }
        val weatherRecords = confirmedRecords(records, AiModule.WEATHER, "observation")
        val eventsByOuting = eventRecords.groupBy { it.id }
        val weatherByOuting = weatherRecords.groupBy { it.fields["outingId"].orEmpty() }
        val keys = listOf("pressureHpa", "temperatureC", "windMps")

        return outingRecords.map { out ->
            val relEvents = eventsByOuting[out.id].orEmpty()
            val weather = weatherByOuting[out.id].orEmpty().filter { row ->
                row.date != null && row.date > 0 && keys.any { metric(row, it) != null }
            }
            val latest = weather.maxOfOrNull { it.date ?: Long.MIN_VALUE }
            val latestRows = weather.filter { it.date == latest }
            // Do not pick a conflicting simultaneous observation by its ID.
            fun latestMetric(key: String): Float? = latestRows.map { metric(it, key) }.distinct().singleOrNull()
            val counts = relEvents.mapNotNull { explicitFishCount(it.fields) }
            val catchCount = counts.sumOf { it.toLong() }
            val hasRecordedCatch = counts.isNotEmpty()
            val complete = hasRecordedCatch && out.id !in incomplete && !out.fields["eventsIncomplete"].equals("true", ignoreCase = true)
            val speciesList = relEvents.mapNotNull { it.fields["fishSpecies"]?.trim()?.takeIf(String::isNotEmpty) }

            val gearStr = out.fields["gear"].orEmpty()
            val gearList = if (gearStr.isNotBlank()) gearStr.split(";", "·", ",").map { it.trim() }.filter { it.isNotBlank() } else emptyList()
            val kitId = out.fields["actualGearKitId"].orEmpty()

            OutingSummary(
                id = out.id,
                title = out.title,
                kind = out.fields["kind"] ?: "UNKNOWN",
                startedAt = out.date ?: 0L,
                completedAt = out.fields["completedAt"]?.toLongOrNull(),
                catchCount = catchCount,
                species = speciesList.distinct(),
                gearItems = gearList,
                gearKits = if (kitId.isNotBlank()) listOf(kitId) else emptyList(),
                weatherPressure = latestMetric("pressureHpa"),
                weatherTemp = latestMetric("temperatureC"),
                weatherWind = latestMetric("windMps"),
                placeId = out.fields["mapPlaceId"],
                hasRecordedCatch = hasRecordedCatch,
                catchComplete = complete
            )
        }
    }

    fun analyzeWeatherCorrelation(outings: List<OutingSummary>): WeatherCorrelationStat {
        val withWeather = outings.distinct().groupBy { it.id }.values.mapNotNull { it.singleOrNull() }
            .filter { it.id.isNotBlank() && it.kind == "FISHING" && it.hasRecordedCatch && it.catchComplete && it.catchCount >= 0 &&
                (it.weatherPressure?.let { v -> v.isFinite() && v in 100f..1200f } == true || it.weatherTemp?.let { v -> v.isFinite() && v in -100f..70f } == true) }
        val sampleSize = withWeather.size
        val pressureCount = withWeather.count { it.weatherPressure?.let { v -> v.isFinite() && v in 100f..1200f } == true }
        val temperatureCount = withWeather.count { it.weatherTemp?.let { v -> v.isFinite() && v in -100f..70f } == true }
        val isSufficient = maxOf(pressureCount, temperatureCount) >= 5
        val warnings = mutableListOf<String>()
        val insights = mutableListOf<String>()

        val disclaimer = if (!isSufficient) {
            "⚠️ Недостаточный размер выборки (всего $sampleSize выезд(а/ов); давление: $pressureCount, температура: $temperatureCount). Пять записей одного показателя — условный порог достаточности, а не доказательство статистической надёжности. Статистическая корреляция не означает причинно-следственную связь; совпадения в имеющейся выборке не гарантируют аналогичный клёв или активность дичи в будущем."
        } else {
            "⚠️ Статистическая корреляция не означает причинно-следственную связь. Погодные данные в выборке ($sampleSize выездов; давление: $pressureCount, температура: $temperatureCount) отражают зафиксированные совпадения, но не являются прямой гарантией будущих результатов."
        }

        if (!isSufficient) {
            warnings += "Недостаточно сопоставимых записей одного показателя (давление: $pressureCount, температура: $temperatureCount; минимум 5)."
        }

        if (withWeather.isEmpty()) {
            insights += "Нет выездов с одновременно указанным количеством улова и замерами давления или температуры. Добавляйте погодные наблюдения к выездам для корреляционного анализа."
        } else {
            val successful = withWeather.filter { it.catchCount > 0 }
            if (successful.isNotEmpty()) {
                val avgPressure = successful.mapNotNull { it.weatherPressure?.takeIf { value -> value.isFinite() && value in 100f..1200f } }.average()
                if (!avgPressure.isNaN()) {
                    insights += "В результативных выездах среднее атмосферное давление составило %.1f hPa (наблюдаемый диапазон: %.0f–%.0f hPa).".format(
                        Locale.ROOT, avgPressure,
                        successful.mapNotNull { it.weatherPressure?.takeIf { value -> value.isFinite() && value in 100f..1200f } }.minOrNull() ?: avgPressure,
                        successful.mapNotNull { it.weatherPressure?.takeIf { value -> value.isFinite() && value in 100f..1200f } }.maxOrNull() ?: avgPressure
                    )
                }

                val avgTemp = successful.mapNotNull { it.weatherTemp?.takeIf { value -> value.isFinite() && value in -100f..70f } }.average()
                if (!avgTemp.isNaN()) {
                    insights += "Температурный диапазон результативных выездов: от %.1f°C до %.1f°C (в среднем %.1f°C).".format(
                        Locale.ROOT,
                        successful.mapNotNull { it.weatherTemp?.takeIf { value -> value.isFinite() && value in -100f..70f } }.minOrNull() ?: avgTemp,
                        successful.mapNotNull { it.weatherTemp?.takeIf { value -> value.isFinite() && value in -100f..70f } }.maxOrNull() ?: avgTemp,
                        avgTemp
                    )
                }
            } else {
                insights += "Среди выездов с сохранённой погодой пока не зафиксировано уловов."
            }
        }

        return WeatherCorrelationStat(
            isSampleSufficient = isSufficient,
            sampleSize = sampleSize,
            minRequiredSampleSize = 5,
            correlationDisclaimer = disclaimer,
            insights = insights,
            warnings = warnings
        )
    }

    fun compareOutings(
        outingId1: String,
        outingId2: String,
        records: List<AiLocalRecord>
    ): OutingComparisonResult? {
        if (outingId1 == outingId2) return null
        val summaries = extractOutingSummaries(records)
        val out1 = summaries.firstOrNull { it.id == outingId1 } ?: return null
        val out2 = summaries.firstOrNull { it.id == outingId2 } ?: return null

        val points = mutableListOf<String>()
        val hypotheses = mutableListOf<String>()

        val df = SimpleDateFormat("dd.MM.yyyy", Locale("ru"))
        val date1 = if (out1.startedAt > 0) df.format(Date(out1.startedAt)) else "не указана"
        val date2 = if (out2.startedAt > 0) df.format(Date(out2.startedAt)) else "не указана"

        points += "Дата: '${out1.title}' ($date1) vs '${out2.title}' ($date2)"
        fun resultLabel(out: OutingSummary): String = if (out.hasRecordedCatch) "${out.catchCount} экз.${if (!out.catchComplete) " (неполные записи)" else ""}" else "количество не указано"
        points += "Результат: ${resultLabel(out1)} vs ${resultLabel(out2)}"

        if (out1.weatherPressure != null && out2.weatherPressure != null) {
            val diff = out1.weatherPressure - out2.weatherPressure
            points += "Давление: %.1f hPa vs %.1f hPa (разница: %+.1f hPa)".format(Locale.ROOT, out1.weatherPressure, out2.weatherPressure, diff)
            if (Math.abs(diff) > 5) {
                hypotheses += "Давление различалось; по двум выездам нельзя установить его влияние на поведение рыбы."
            }
        }

        if (out1.weatherTemp != null && out2.weatherTemp != null) {
            points += "Температура воздуха: %.1f°C vs %.1f°C".format(Locale.ROOT, out1.weatherTemp, out2.weatherTemp)
        }

        val sharedGear = out1.gearItems.intersect(out2.gearItems.toSet())
        val unique1 = out1.gearItems - sharedGear
        val unique2 = out2.gearItems - sharedGear

        if (sharedGear.isNotEmpty()) {
            points += "Общее снаряжение: ${sharedGear.joinToString()}"
        }
        if (unique1.isNotEmpty() || unique2.isNotEmpty()) {
            points += "Отличия по снаряжению: [${out1.title}: ${unique1.joinToString().ifBlank { "—" }}] vs [${out2.title}: ${unique2.joinToString().ifBlank { "—" }}]"
        }

        if (out1.catchComplete && out2.catchComplete && out1.hasRecordedCatch && out2.hasRecordedCatch && out1.catchCount != out2.catchCount) {
            val moreSuccessful = if (out1.catchCount > out2.catchCount) out1 else out2
            hypotheses += "В более результативном выезде '${moreSuccessful.title}' зафиксирован улов ${moreSuccessful.catchCount} экз. Обратите внимание на выбранную тактику и снасти."
        }

        return OutingComparisonResult(
            outing1 = out1,
            outing2 = out2,
            comparisonPoints = points,
            hypotheses = hypotheses
        )
    }

    fun analyzeGearUsage(records: List<AiLocalRecord>): GearAnalytics = analyzeGearUsage(records, extractOutingSummaries(records))

    private fun analyzeGearUsage(records: List<AiLocalRecord>, outings: List<OutingSummary>): GearAnalytics {
        val gearRecords = confirmedRecords(records, AiModule.GEAR, "item")

        val usageCounts = mutableMapOf<String, Int>()
        val effectiveCounts = mutableMapOf<String, Int>()

        outings.forEach { outing ->
            outing.gearItems.distinct().forEach { item ->
                usageCounts[item] = (usageCounts[item] ?: 0) + 1
                if (outing.catchCount > 0) {
                    effectiveCounts[item] = (effectiveCounts[item] ?: 0) + 1
                }
            }
        }

        val mostUsed = usageCounts.entries.sortedByDescending { it.value }.take(5).map { it.key to it.value }
        val effective = effectiveCounts.entries.sortedByDescending { it.value }.take(5).map { it.key to it.value }

        val maintenanceAlerts = mutableListOf<String>()
        gearRecords.forEach { gr ->
            val condition = gr.fields["condition"]
            if (condition == "REPAIR" || condition == "WORN") {
                maintenanceAlerts += "Требует внимания: '${gr.title}' (состояние: $condition)"
            }
        }

        return GearAnalytics(
            mostUsedGear = mostUsed,
            effectiveGear = effective,
            maintenanceAlerts = maintenanceAlerts
        )
    }

    fun generateReport(records: List<AiLocalRecord>, userProfile: AiUserProfile? = null): CrossAnalyticsReport {
        val outings = extractOutingSummaries(records)
        val fishingIds = outings.filter { it.kind == "FISHING" }.mapTo(hashSetOf()) { it.id }
        val eventRecords = eventGroups(records).values.mapNotNull { it.singleOrNull() }.filter { validFishEvent(it, fishingIds) }
        val knowledgeRecords = confirmedRecords(records, AiModule.KNOWLEDGE).filter {
            it.verifiedAt != null && it.verifiedAt > 0L && it.fields["status"] == KnowledgeSourceStatus.VERIFIED.label &&
            !it.fields["archived"].equals("true", ignoreCase = true) }

        val speciesMap = eventRecords.mapNotNull { ev ->
            val count = explicitFishCount(ev.fields) ?: return@mapNotNull null
            val species = ev.fields["fishSpecies"]?.trim()?.takeIf(String::isNotEmpty) ?: return@mapNotNull null
            Triple(species, count.toLong(), ev.id)
        }.groupBy { java.text.Normalizer.normalize(it.first, java.text.Normalizer.Form.NFC).lowercase(Locale.ROOT).replace('ё', 'е') }
        val totalCatches = outings.sumOf { it.catchCount }
        val knownOutings = outings.count { it.hasRecordedCatch }
        val incompleteOutings = outings.count { it.kind == "FISHING" && !it.catchComplete }
        val speciesStats = speciesMap.values.map { rows ->
            SpeciesStat(rows.map { it.first }.minOrNull().orEmpty(), rows.sumOf { it.second }, rows.map { it.third }.distinct().size)
        }.sortedWith(compareByDescending<SpeciesStat> { it.totalCount }.thenBy { it.species })

        val weatherStat = analyzeWeatherCorrelation(outings)
        val gearAnalytics = analyzeGearUsage(records, outings)

        val patterns = mutableListOf<String>()
        if (outings.size >= 3) {
            val months = outings.mapNotNull { out ->
                if (out.startedAt > 0) SimpleDateFormat("MMMM", Locale("ru")).format(Date(out.startedAt)) else null
            }
            val popularMonth = months.groupBy { it }.maxByOrNull { it.value.size }
            if (popularMonth != null) {
                patterns += "Наибольшее число выездов приходится на ${popularMonth.key} (${popularMonth.value.size} выезда)."
            }
        }

        // Epistemic classification
        val epistemicStatements = mutableListOf<EpistemicStatement>()

        if (knowledgeRecords.isNotEmpty()) {
            epistemicStatements += EpistemicStatement(
                category = EpistemicCategory.VERIFIED_KNOWLEDGE,
                statement = "Локальная база знаний содержит ${knowledgeRecords.size} верифицированных статей о повадках, тактиках и безопасности.",
                sourceReference = "KNOWLEDGE"
            )
        }

        if (outings.isNotEmpty()) {
            epistemicStatements += EpistemicStatement(
                category = EpistemicCategory.USER_RECORD,
                statement = "В журнале зафиксировано ${outings.size} выездов. " + if (knownOutings > 0) "Записанное количество рыб: $totalCatches; неполных рыбалок: $incompleteOutings." else "Количество рыбы неизвестно.",
                sourceReference = "JOURNAL"
            )
        }

        epistemicStatements += EpistemicStatement(
            category = EpistemicCategory.PRACTICAL_HEURISTIC,
            statement = "Правило опытных рыболовов: при резкой смене ветра или давления меняйте горизонт проводки и снижайте темп анимации.",
            sourceReference = "Эвристика outdoor-экспертов"
        )

        if (weatherStat.insights.isNotEmpty()) {
            epistemicStatements += EpistemicStatement(
                category = EpistemicCategory.STATISTICAL_HYPOTHESIS,
                statement = weatherStat.insights.first() + " (" + weatherStat.correlationDisclaimer + ")",
                sourceReference = "Перекрёстная аналитика WEATHER+JOURNAL"
            )
        }

        return CrossAnalyticsReport(
            totalOutings = outings.size,
            totalCatches = totalCatches,
            speciesStats = speciesStats,
            weatherCorrelation = weatherStat,
            gearAnalytics = gearAnalytics,
            detectedPatterns = patterns,
            epistemicStatements = epistemicStatements,
            outingsWithKnownCatch = knownOutings,
            fishingOutingsWithIncompleteCatch = incompleteOutings
        )
    }
}

internal fun recordedFishCount(fields: Map<String, String>): Int =
    explicitFishCount(fields) ?: 0

internal fun explicitFishCount(fields: Map<String, String>): Int? =
    if (fields["eventType"] == "FISHING_RESULT") fields["fishCount"]?.toIntOrNull()?.takeIf { it >= 0 } else null
