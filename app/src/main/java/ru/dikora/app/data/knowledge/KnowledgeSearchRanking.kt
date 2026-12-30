package ru.dikora.app.data.knowledge

private val wordSeparator = Regex("[^\\p{L}\\p{N}\\p{M}]+")

private fun words(value: String): Set<String> =
    value.split(wordSeparator).filterTo(hashSetOf()) { it.isNotBlank() }

/**
 * Explicit, reviewed inflections of common catalogue names. Do not equate arbitrary
 * suffixes or search private notes/body with a stem. Category and full-token checks
 * constrain the added recall; the existing exact/substring ranking still applies.
 */
private data class SpeciesInflection(val category: KnowledgeCategory, val name: String)

private val speciesInflections = buildMap<String, SpeciesInflection> {
    fun forms(category: KnowledgeCategory, name: String, vararg inflected: String) {
        inflected.forEach { put(it, SpeciesInflection(category, name)) }
    }
    forms(KnowledgeCategory.MAMMALS, "лось", "лося", "лосю", "лосем", "лосе", "лоси",
        "лосей", "лосям", "лосями", "лосях")
    forms(KnowledgeCategory.FISH, "лосось", "лосося", "лососю", "лососем", "лососе",
        "лососи", "лососей", "лососям", "лососями", "лососях")
    forms(KnowledgeCategory.MAMMALS, "медведь", "медведя", "медведю", "медведем", "медведе",
        "медведи", "медведей", "медведям", "медведями", "медведях")
    forms(KnowledgeCategory.MAMMALS, "гималайский", "гималайского", "гималайскому",
        "гималайским", "гималайском", "гималайские", "гималайских", "гималайскими")
    forms(KnowledgeCategory.FISH, "щука", "щуки", "щуке", "щуку", "щукой", "щукою",
        "щук", "щукам", "щуками", "щуках")
    forms(KnowledgeCategory.FISH, "судак", "судака", "судаку", "судаком", "судаке",
        "судаки", "судаков", "судакам", "судаками", "судаках")
    forms(KnowledgeCategory.FISH, "ерш", "ерша", "ершу", "ершом", "ерше", "ерши",
        "ершей", "ершам", "ершами", "ершах")
    forms(KnowledgeCategory.BIRDS, "глухарь", "глухаря", "глухарю", "глухарем", "глухаре",
        "глухари", "глухарей", "глухарям", "глухарями", "глухарях")
    forms(KnowledgeCategory.FISH, "окунь", "окуня", "окуню", "окунем", "окуне",
        "окуни", "окуней", "окуням", "окунями", "окунях")
}

/**
 * Preserve substring recall (including inflected Russian names), but promote exact
 * names, complete words and structured subjects above incidental body/URL matches.
 * This ranks text relevance, not scientific reliability or identification certainty.
 */
internal fun rankKnowledgeText(
    entry: KnowledgeEntry,
    title: String,
    query: String,
    terms: List<String>,
    normalize: (String) -> String,
    checkCancellation: () -> Unit
): Int {
    val article = entry.article
    val scientific = normalize(article.scientificName.orEmpty())
    val titleWords = words(title)
    val scientificWords = words(scientific)
    val aliases = article.synonyms.map(normalize)
    val aliasWords by lazy {
        aliases.flatMap { checkCancellation(); words(it) }.toHashSet()
    }
    fun inflectionWeight(term: String): Int {
        val inflection = speciesInflections[term] ?: return -1
        if (inflection.category != article.category) return -1
        checkCancellation()
        return when {
            inflection.name in titleWords -> 55
            inflection.name in aliasWords -> 48
            else -> -1
        }
    }
    val subjects = article.subjects.map(normalize)
    val subjectWords = subjects.flatMap { words(it) }.toHashSet()
    // Allocate and normalize long fields only if a term cannot match a structured field.
    val contentFields by lazy {
        buildList {
            addAll(listOf(article.summary, article.body, article.regionalNotes, article.seasonalNotes,
                article.category.label, article.category.materialType().label, entry.personal.note))
            if (!article.isArchived) addAll(article.regions.map { it.label })
        }.map { checkCancellation(); normalize(it) }
    }
    val metadataFields by lazy {
        (listOf(article.id, article.sourceStatus.label) + article.referenceFields())
            .map { checkCancellation(); normalize(it) }
    }
    // Metadata remains searchable, but substantive text outranks incidental source URLs.
    fun fieldWeight(fields: List<String>, term: String, whole: Int, partial: Int): Int {
        var substring = false
        for (field in fields) {
            checkCancellation()
            if (!field.contains(term)) continue
            substring = true
            if (field.splitToSequence(wordSeparator).any { word ->
                    checkCancellation()
                    word == term
                }) return whole
        }
        return if (substring) partial else -1
    }
    fun bodyWeight(term: String): Int {
        val content = fieldWeight(contentFields, term, 15, 5)
        return if (content >= 0) content else fieldWeight(metadataFields, term, 3, 1)
    }
    // A phrase boost exceeds all per-term contributions together.
    val phraseScore = when {
        title == query -> 6_000
        scientific == query -> 5_500
        query in aliases -> 5_000
        title.startsWith(query) && terms.all { it in titleWords } -> 3_000
        scientific.startsWith(query) && terms.all { it in scientificWords } -> 2_500
        query in subjects -> 2_000
        title.contains(query) -> 700
        scientific.contains(query) -> 600
        else -> 0
    }
    var score = phraseScore
    // Average term relevance keeps scores bounded and exact-phrase priority stable.
    var termScore = 0L
    for (term in terms) {
        checkCancellation()
        val weight = when {
            term in titleWords -> 100
            term in scientificWords -> 90
            term in aliases -> 80
            term in subjectWords -> 65
            aliases.any { term in it } -> 45
            title.contains(term) -> 40
            scientific.contains(term) -> 35
            subjects.any { it.contains(term) } -> 25
            else -> inflectionWeight(term).takeIf { it >= 0 } ?: bodyWeight(term)
        }
        if (weight < 0) return -1
        termScore += weight
    }
    if (terms.isNotEmpty()) score += (termScore / terms.size).toInt()
    return score
}
