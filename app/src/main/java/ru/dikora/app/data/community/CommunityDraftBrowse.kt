package ru.dikora.app.data.community

import ru.dikora.app.data.search.normalizeGlobalSearch

internal enum class CommunityDraftSort(val label: String) {
    UPDATED("Недавние"), OLDEST("Старые"), TITLE("Название")
}
internal fun matchesCommunityDraft(draft: CommunityDraft, query: String): Boolean {
    val terms = normalizeGlobalSearch(query).split(' ').filter(String::isNotBlank).distinct()
    if (terms.isEmpty()) return true
    val fields = (listOf(draft.title, draft.body, draft.region, draft.type.label) + draft.tags).map(::normalizeGlobalSearch)
    return terms.all { term -> fields.any { it.contains(term) } }
}
internal fun sortCommunityDrafts(rows: List<CommunityDraft>, sort: CommunityDraftSort): List<CommunityDraft> {
    val order = when (sort) {
        CommunityDraftSort.UPDATED -> compareByDescending<CommunityDraft> { it.updatedAt.takeIf { time -> time > 0L } ?: Long.MIN_VALUE }
        CommunityDraftSort.OLDEST -> compareBy<CommunityDraft> { it.updatedAt.takeIf { time -> time > 0L } ?: Long.MAX_VALUE }
        CommunityDraftSort.TITLE -> compareBy<CommunityDraft> { normalizeGlobalSearch(it.title) }
    }
    return rows.sortedWith(order.thenBy { it.id })
}

internal enum class CommunityDraftStatusFilter(val label: String) { ALL("Все локальные"), DRAFT("Черновики"), READY("Подготовлено") }

internal fun matchesCommunityDraftStatus(
    status: CommunityDraftStatus,
    filter: CommunityDraftStatusFilter,
    readyOnly: Boolean
): Boolean = when (if (readyOnly) CommunityDraftStatusFilter.READY else filter) {
    CommunityDraftStatusFilter.ALL -> status != CommunityDraftStatus.PUBLISHED
    CommunityDraftStatusFilter.DRAFT -> status == CommunityDraftStatus.DRAFT
    CommunityDraftStatusFilter.READY -> status == CommunityDraftStatus.READY_FOR_PUBLICATION
}
