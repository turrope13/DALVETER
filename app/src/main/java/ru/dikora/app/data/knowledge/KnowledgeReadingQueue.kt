package ru.dikora.app.data.knowledge

data class KnowledgeReadingQueue(val unopened: List<KnowledgeEntry>, val revisit: List<KnowledgeEntry>, val excludedCount: Int,
    val unopenedTotal: Int = unopened.size, val revisitTotal: Int = revisit.size)

/** Personal saved materials only. A recorded view is not proof of learning or completion. */
fun knowledgeReadingQueue(entries: List<KnowledgeEntry>, region: KnowledgeRegion? = null,
    limit: Int = 30, pageIndex: Int = 0, query: String = ""): KnowledgeReadingQueue {
    val saved = entries.filter { it.personal.isFavorite || it.personal.isSavedOffline }
    val eligible = unambiguousKnowledgeEntries(entries)
        .filter { (it.personal.isFavorite || it.personal.isSavedOffline) &&
            it.article.isOfflineAvailable && !it.article.isArchived &&
            it.article.sourceStatus !in setOf(KnowledgeSourceStatus.WITHDRAWN, KnowledgeSourceStatus.OUTDATED) }
    val normalized = if (query.length <= 128) normalizeKnowledgeSearchText(query) else ""
    val terms = normalized.split(" ").filter(String::isNotBlank).distinct()
    val selected = eligible.filter { entry ->
        if (region != null && region !in entry.article.regions) return@filter false
        if (query.length > 128) return@filter false
        if (query.isBlank()) return@filter true
        if (terms.isEmpty()) return@filter false
        val names = normalizeKnowledgeSearchText(entry.article.title + " " + entry.article.scientificName.orEmpty())
        terms.all { it in names }
    }
    val count = limit.coerceIn(0, 100)
    fun page(rows: List<KnowledgeEntry>): List<KnowledgeEntry> {
        if (count == 0 || rows.isEmpty()) return emptyList()
        val offset = pageIndex.coerceIn(0, rows.lastIndex / count) * count
        return rows.subList(offset, offset + minOf(count, rows.size - offset)).toList()
    }
    val priority = compareByDescending<KnowledgeEntry> {
        it.article.sourceStatus == KnowledgeSourceStatus.VERIFIED &&
            (it.article.verifiedAt ?: 0L) > 0L
    }
        .thenByDescending { it.personal.isSavedOffline }.thenBy { it.article.title }.thenBy { it.article.id }
    val unopened = selected.filter { (it.personal.lastViewedAt ?: 0L) <= 0L }
    val revisit = selected.filter { (it.personal.lastViewedAt ?: 0L) > 0L }
    return KnowledgeReadingQueue(
        page(unopened.sortedWith(priority)),
        page(revisit.sortedWith(
            compareBy<KnowledgeEntry> { it.personal.lastViewedAt }.then(priority))),
        (saved.map { it.article.id }.distinct().size - eligible.size).coerceAtLeast(0), unopened.size, revisit.size)
}

internal data class FieldReadingPage(
    val rows: List<KnowledgeEntry>, val page: Int, val pages: Int,
    val linked: Int, val missing: Int
)

/** Keep every available plan reference reachable, and constrain the suggested reading list. */
internal fun fieldReadingPage(entries: List<KnowledgeEntry>, linkedIds: Set<String>,
    categories: Set<KnowledgeCategory>, requested: Int): FieldReadingPage {
    val eligible = knowledgeBrowseScope(entries, availableOfflineOnly = true)
        .filter { it.article.sourceStatus != KnowledgeSourceStatus.OUTDATED }
    val byId = eligible.associateBy { it.article.id }
    val linked = linkedIds.mapNotNull(byId::get)
    val suggestions = eligible.asSequence()
        .filter { it.article.id !in linkedIds && it.article.category in categories }
        .sortedWith(compareByDescending<KnowledgeEntry> { it.personal.isSavedOffline }
            .thenByDescending { it.personal.isFavorite }
            .thenByDescending { it.article.sourceStatus == KnowledgeSourceStatus.VERIFIED }
            .thenByDescending { it.article.sourceStatus == KnowledgeSourceStatus.PARTIALLY_VERIFIED }
            .thenBy { it.article.title }.thenBy { it.article.id })
        .take((8 - linked.size).coerceAtLeast(0)).toList()
    val rows = linked + suggestions
    val pages = (rows.size + 7) / 8
    val page = requested.coerceIn(0, (pages - 1).coerceAtLeast(0))
    return FieldReadingPage(rows.drop(page * 8).take(8), page, pages, linked.size, linkedIds.size - linked.size)
}

// One presentation decision used only when the currently selected page has no rows.
internal data class ReadingQueueEmptyNotice(val message: String, val switchToRevisit: Boolean? = null)

internal fun KnowledgeReadingQueue.emptyNotice(
    revisit: Boolean,
    regionalOnly: Boolean,
    hasQuery: Boolean
): ReadingQueueEmptyNotice {
    val otherTotal = if (revisit) unopenedTotal else revisitTotal
    if (hasQuery && otherTotal > 0) {
        return ReadingQueueEmptyNotice(
            message = if (revisit) "Совпадения есть среди новых материалов."
            else "Совпадения есть среди ранее открытых материалов.",
            switchToRevisit = !revisit
        )
    }
    return ReadingQueueEmptyNotice(
        when {
            hasQuery -> "Совпадений нет. Измени запрос."
            regionalOnly -> "В этом регионе список пуст. Сними фильтр региона."
            revisit -> "Нет ранее открытых материалов."
            else -> "Новых материалов нет. Добавь статью в избранное или сохрани её офлайн."
        }
    )
}
