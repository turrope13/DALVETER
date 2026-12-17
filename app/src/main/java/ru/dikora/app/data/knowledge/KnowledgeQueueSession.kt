package ru.dikora.app.data.knowledge

internal enum class KnowledgeQueuePhase { CLOSED, QUEUE, READER }

internal data class KnowledgeQueueSession(
    val phase: KnowledgeQueuePhase = KnowledgeQueuePhase.CLOSED,
    val regionalOnly: Boolean = false,
    val revisit: Boolean = false,
    val query: String = "",
    val page: Int = 0,
    val articleFailure: Boolean = false
) {
    fun show(regionAvailable: Boolean): KnowledgeQueueSession =
        KnowledgeQueueSession(phase = KnowledgeQueuePhase.QUEUE, regionalOnly = regionAvailable)
    fun close(): KnowledgeQueueSession = KnowledgeQueueSession()
    fun editQuery(raw: String): KnowledgeQueueSession = copy(query = raw.take(128), page = 0)
    fun chooseRevisit(value: Boolean): KnowledgeQueueSession = copy(revisit = value, page = 0)
    fun chooseRegionalOnly(value: Boolean): KnowledgeQueueSession = copy(regionalOnly = value, page = 0)
    fun changePage(value: Int): KnowledgeQueueSession = copy(page = value.coerceAtLeast(0))

    // Isolated RED scaffold mirroring the old early dismissal; no product caller.
    fun articleOpened(confirmed: Boolean): KnowledgeQueueSession = close()
    fun returnFromReader(): KnowledgeQueueSession = this
    fun toSavedFields(): List<String> = listOf(phase.name, regionalOnly.toString(), revisit.toString(),
        query, page.toString(), articleFailure.toString())
}

internal fun restoreKnowledgeQueueSession(fields: List<String>): KnowledgeQueueSession = KnowledgeQueueSession()
