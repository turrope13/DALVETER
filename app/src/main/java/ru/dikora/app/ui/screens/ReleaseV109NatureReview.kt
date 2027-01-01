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

/**
 * Do not substitute newer, unreviewed content or keep a withdrawn older row visible.
 * The bundled edition remains the only approved text. Current public catalogue
 * data is used solely to decide which exact reviewed rows may still be shown.
 */
internal fun reviewedNatureEntriesForCurrentCatalog(
    bundled: KnowledgeCatalog,
    current: KnowledgeLoadResult,
): List<KnowledgeEntry> {
    val active = current as? KnowledgeLoadResult.Success
        ?: error("Не удалось прочитать актуальную редакцию каталога.")
    require(active.catalogWarning == null) {
        "Не удалось подтвердить актуальную редакцию каталога."
    }
    val originalById = bundled.articles.associateBy { it.id }
    val activeById = active.entries.groupBy { it.article.id }
    return reviewedNatureEntries(bundled).filter { entry ->
        val original = originalById.getValue(entry.article.id)
        val currentEntry = activeById[entry.article.id]?.singleOrNull() ?: return@filter false
        // A revision-number-only bump does not change the reviewed material.
        // Never ignore changes in status, availability, body, sources, or photos.
        currentEntry.article.copy(catalogRevision = original.catalogRevision) == original
    }
}

internal fun reviewedNatureCaption(count: Int): String {
    val noun = when {
        count % 100 in 11..14 -> "материалов"
        count % 10 == 1 -> "материал"
        count % 10 in 2..4 -> "материала"
        else -> "материалов"
    }
    return "Подборка с редакционной проверкой · $count $noun. Остальная часть каталога уточняется."
}
