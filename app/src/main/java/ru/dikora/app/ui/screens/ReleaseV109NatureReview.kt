package ru.dikora.app.ui.screens

import ru.dikora.app.data.knowledge.*

internal const val NATURE_OBSERVATION_NOTICE = "Только для наблюдения. Не употребляйте и не используйте для лечения растения и грибы по карточкам или фото. Вид и безопасность не подтверждены. При подозрении на отравление срочно обратитесь за медицинской помощью."

private val reviewedMorphology = mapOf(
    "plants-pine" to "Хвоинки обычно собраны попарно.",
    "plants-spruce" to "Одиночные хвоинки и свисающие зрелые шишки.",
    "plants-aspen" to "Округлые листья с уплощёнными черешками.",
    "plants-oak" to "Лопастные листья и жёлуди на длинных плодоножках.",
    "plants-maple" to "Пальчато-лопастные листья и парные крылатки.",
    "plants-silver-birch" to "Треугольные зубчатые листья и тонкие ветви.",
    "fungi-porcini" to "Трубчатый гименофор, массивная ножка с сетчатым рисунком.",
    "fungi-orange-bolete" to "Оранжево-красная шляпка и чешуйчатая ножка.",
    "fungi-bay-bolete" to "Каштановая шляпка и трубчатый слой.",
    "fungi-orange-peel" to "Оранжевые чашевидные плодовые тела на почве.",
    "fungi-yellow-jelly" to "Жёлтые студенистые лопасти на древесине.",
    "fungi-turkey-tail" to "Тонкие веерообразные плодовые тела с концентрическими зонами.",
)
private val reviewedSeasonalIds = setOf(
    "season-finland-overview", "season-spring-thaw", "season-autumn-daylight",
    "seasonal-winter-daylight", "seasonal-summer-heat", "seasonal-autumn-rain",
    "seasonal-spring-birds", "seasonal-autumn-migration", "seasonal-winter-tracks",
    "seasonal-summer-insects", "seasonal-spring-flowering", "seasonal-autumn-leaves",
    "seasonal-freeze-thaw",
)
internal val reviewedNatureIds = reviewedMorphology.keys + reviewedSeasonalIds

/** Only the reviewed, immutable bundled edition is admitted; unreviewed content is retained but not shown here. */
internal fun reviewedNatureEntries(catalog: KnowledgeCatalog): List<KnowledgeEntry> {
    require(catalog.revision == 61) { "Требуется проверка новой редакции каталога." }
    val entries = catalog.articles.filter { it.id in reviewedNatureIds }
    require(entries.size == reviewedNatureIds.size && entries.map { it.id }.toSet() == reviewedNatureIds)
    return entries.map { article ->
        val category = when {
            article.id in reviewedSeasonalIds -> KnowledgeCategory.SEASONAL
            article.id.startsWith("plants-") -> KnowledgeCategory.PLANTS
            else -> KnowledgeCategory.FUNGI
        }
        require(article.category == category && !article.isArchived && article.isOfflineAvailable &&
            article.sourceStatus == KnowledgeSourceStatus.PARTIALLY_VERIFIED)
        val morphology = reviewedMorphology[article.id]
        val projected = if (morphology == null) article else article.copy(
            summary = morphology + " Признаки описаны справочно; определение экземпляра по признакам не подтверждено.",
            body = "", regionalNotes = "", seasonalNotes = "",
            subjects = emptySet(), synonyms = emptySet(), relatedIds = emptySet(),
        )
        KnowledgeEntry(projected, KnowledgePersonalRecord(projected.id))
    }
}
