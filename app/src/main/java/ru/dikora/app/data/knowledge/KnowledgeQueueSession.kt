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
    fun editQuery(raw: String): KnowledgeQueueSession = copy(query = raw.take(128), page = 0, articleFailure = false)
    fun chooseRevisit(value: Boolean): KnowledgeQueueSession = copy(revisit = value, page = 0, articleFailure = false)
    fun chooseRegionalOnly(value: Boolean): KnowledgeQueueSession = copy(regionalOnly = value, page = 0, articleFailure = false)
    fun changePage(value: Int): KnowledgeQueueSession = copy(page = value.coerceAtLeast(0), articleFailure = false)

    fun articleOpened(confirmed: Boolean): KnowledgeQueueSession =
        if (phase != KnowledgeQueuePhase.QUEUE) this
        else if (confirmed) copy(phase = KnowledgeQueuePhase.READER, articleFailure = false)
        else copy(articleFailure = true)

    fun returnFromReader(): KnowledgeQueueSession =
        if (phase == KnowledgeQueuePhase.READER) copy(phase = KnowledgeQueuePhase.QUEUE) else this
    fun toSavedFields(): List<String> = listOf(phase.name, regionalOnly.toString(), revisit.toString(),
        query, page.toString(), articleFailure.toString())
}

/** Only validated bounded UI input; no article IDs or storage writes. */
internal fun restoreKnowledgeQueueSession(fields: List<String>): KnowledgeQueueSession {
    val closed = KnowledgeQueueSession()
    if (fields.size != 6 || fields[3].length > 128 || fields[4].length !in 1..10) return closed
    val phase = KnowledgeQueuePhase.entries.firstOrNull { it.name == fields[0] } ?: return closed
    if (phase == KnowledgeQueuePhase.CLOSED) return closed
    val regionalOnly = fields[1].toBooleanStrictOrNull() ?: return closed
    val revisit = fields[2].toBooleanStrictOrNull() ?: return closed
    val page = fields[4].toIntOrNull()?.takeIf { it >= 0 } ?: return closed
    val failure = fields[5].toBooleanStrictOrNull() ?: return closed
    return KnowledgeQueueSession(phase, regionalOnly, revisit, fields[3], page, failure && phase == KnowledgeQueuePhase.QUEUE)
}
