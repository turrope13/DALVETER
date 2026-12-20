package ru.dikora.app.data.ai

/** Defence in depth: a stale or inconsistent producer snapshot must not widen access.
 * The global privacy switch overrides module flags; the successful-read set gates records. */
internal fun AiContextRead.authorizedSnapshot(): AiContextRead {
    val modules = usedModules.filterTo(linkedSetOf()) { isPersonalDataEnabled || it == AiModule.KNOWLEDGE }
    val rows = records.filter { it.module in modules }.map { row ->
        if (row.module == AiModule.MAP && AiModule.JOURNAL !in modules) {
            // These fields are derived from the journal, not from the place itself.
            row.copy(fields = row.fields - setOf("visitCount", "linkedOutingIds", "rawLinkedOutingIds", "lastVisit", "outingKinds"))
        } else row
    }
    // Failed reads may legitimately produce warnings without a successful-read flag.
    // With the global switch off, only public catalogue diagnostics may survive.
    val safeWarnings = if (isPersonalDataEnabled) warnings.toList()
        else warnings.filter { it.startsWith("${AiModule.KNOWLEDGE.label}:") }
    return copy(records = rows, warnings = safeWarnings, usedModules = modules)
}

/** Public knowledge is always readable; a disabled master switch grants no private modules. */
internal fun AiPreferences.allowedPersonalModules(): Set<AiModule> =
    if (usePersonalData) enabledModules.filterTo(linkedSetOf()) { it != AiModule.KNOWLEDGE } else emptySet()

/** Recheck a producer snapshot against the current request's explicit preferences. */
internal fun AiContextRead.restrictToPreferences(preferences: AiPreferences): AiContextRead {
    val allowed = preferences.allowedPersonalModules() + AiModule.KNOWLEDGE
    val safeWarnings = warnings.filter { warning -> allowed.any { warning.startsWith("${it.label}:") } }
    return copy(usedModules = usedModules.intersect(allowed), warnings = safeWarnings,
        isPersonalDataEnabled = isPersonalDataEnabled && preferences.usePersonalData).authorizedSnapshot()
}

/** Revoking access invalidates historical context without deleting a single saved message. */
internal fun conversationsAfterPermissionChange(snapshot: AiSnapshot, next: AiPreferences, now: Long): List<AiConversation> {
    val removed = snapshot.preferences.allowedPersonalModules() - next.allowedPersonalModules()
    if (removed.isEmpty() && !(snapshot.preferences.usePersonalData && !next.usePersonalData)) return snapshot.conversations
    return snapshot.conversations.map { conversation ->
        val lastVersion = maxOf(conversation.updatedAt, conversation.contextResetAt ?: 0L,
            conversation.messages.maxOfOrNull { it.createdAt } ?: 0L)
        require(lastVersion < Long.MAX_VALUE) { "Временная версия диалога исчерпана." }
        val resetAt = maxOf(now, lastVersion + 1L)
        conversation.copy(context = AiLaunchContext(), contextResetAt = resetAt, updatedAt = resetAt)
    }
}

/** Older assistant prose has no complete provenance, even when some citations exist.
 * Keep explicit user turns, but never reuse assistant prose when any private module is disabled. */
internal fun modelHistory(conversation: AiConversation, preferences: AiPreferences): List<AiMessage> {
    val fullAccess = preferences.usePersonalData && preferences.allowedPersonalModules().containsAll(
        AiModule.entries.filter { it != AiModule.KNOWLEDGE })
    return conversation.messages.filter { it.createdAt >= (conversation.contextResetAt ?: 0L) &&
        (it.role == AiMessageRole.USER || fullAccess) }.takeLast(6)
}

/** Keep catalogue recall independent of the personal data switch. */
internal fun boundedContext(
    rows: List<AiLocalRecord>, launch: AiLaunchContext, requested: AiModule?,
    warnings: MutableList<String>
): List<AiLocalRecord> {
    val grouped = rows.groupBy { it.module }
    val order = (listOfNotNull(launch.module, requested) + AiModule.entries).distinct()
    return order.flatMap { module ->
        val raw = grouped[module].orEmpty()
        val candidates = if (module == AiModule.KNOWLEDGE) AiKnowledgeEvidence.eligible(raw) else raw
        if (candidates.size < raw.size) warnings += "${module.label}: неоднозначные, отозванные, устаревшие или повторные записи исключены до ограничения контекста."
        val limit = if (module == AiModule.KNOWLEDGE) 2000 else 600
        if (candidates.size > limit) warnings += "${module.label}: доступно для анализа до $limit записей. Результат может быть неполным."
        val id = launch.recordId?.takeIf { it.isNotBlank() && module == launch.module }
        if (id == null) candidates.take(limit) else {
            // A journal outing and several events intentionally share the same outing ID.
            val (related, rest) = candidates.partition { it.id == id }
            related.take(limit) + rest.take((limit - related.size).coerceAtLeast(0))
        }
    }
}

/** Structured answers keep their source semantics, even if a model is available. */
internal fun useLocalEvidence(module: AiModule?, mode: AiMode, launch: AiLaunchContext): Boolean =
    module == AiModule.WEATHER || module == AiModule.SAFETY || mode == AiMode.SAFETY ||
        mode == AiMode.KNOWLEDGE ||
        (module == AiModule.KNOWLEDGE && launch.module == module && !launch.recordId.isNullOrBlank())

/** Model inputs are projected from the local answer, never arbitrary leading rows.
 * A citation with several incompatible targets is omitted instead of guessing. */
internal fun modelEvidence(context: AiContextRead, sources: List<AiSource>, limit: Int): List<AiLocalRecord> {
    require(limit in 1..20)
    if (sources.isEmpty()) return emptyList()
    val eligible = AiKnowledgeEvidence.eligible(context.authorizedSnapshot().records.filter { it.id.isNotBlank() }).groupBy { it.module to it.id }
    return sources.asSequence().distinctBy { it.module to it.id }.mapNotNull { source ->
        val matches = eligible[source.module to source.id].orEmpty().distinct()
        // For ordinary stable IDs, conflicting content is ambiguous even if one title matches.
        // Journal outing and event rows deliberately share an ID; select by citation there.
        if (source.module != AiModule.JOURNAL) matches.singleOrNull()?.takeIf { it.citation() == source }
        else matches.singleOrNull { it.citation() == source }?.takeIf { candidate ->
            val eventId = candidate.fields["eventId"]?.takeIf { it.isNotBlank() }
            if (candidate.kind == "event" && eventId != null) {
                matches.count { it.kind == "event" && it.fields["eventId"] == eventId } == 1
            } else if (candidate.kind == "outing") matches.count { it.kind == "outing" } == 1
            else true
        }
    }.take(limit).toList()
}

internal fun modelExcerpt(row: AiLocalRecord): String =
    sanitizeAiText(row.title, 120) + " — " + sanitizeAiText(row.body, 160)
