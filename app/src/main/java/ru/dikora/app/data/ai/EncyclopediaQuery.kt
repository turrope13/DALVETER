package ru.dikora.app.data.ai

import java.text.Normalizer

/** Keep polarity until after tokenization. A contrast or punctuation ends a negative list. */
internal class EncyclopediaQuery(raw: String) {
    val positive = linkedSetOf<String>()
    private val negative = mutableSetOf<String>()
    val species: Set<String>
    val excluded: Set<String>
    val stems: Set<String>

    init {
        var negate = false
        var consumed = false
        for (match in parts.findAll(normalize(raw))) {
            val word = match.value
            when {
                word in setOf("не", "без", "кроме", "исключая") -> {
                    negate = true
                    consumed = false
                }
                word == "только" && negate -> negate = false
                word == "а" || word == "но" || !word.first().isLetterOrDigit() -> negate = false
                word in setOf("и", "или", "ни") -> consumed = false
                word.length < 3 || word in stop -> Unit
                else -> {
                    if (negate && consumed) negate = false
                    if (negate) negative += word else positive += word
                    consumed = negate && !word.endsWith("ую") && !word.endsWith("ого")
                }
            }
        }
        excluded = negative.mapTo(hashSetOf(), ::key)
        positive.removeAll { key(it) in excluded }
        stems = positive.mapTo(linkedSetOf(), ::key)
        species = stems.intersect(AiEntityExtractor.speciesKeys)
    }

    companion object {
        private val parts = Regex("[\\p{L}\\p{N}]+|[,;.!?]")
        private val stop = setOf("про", "для", "или", "что", "как", "где", "когда", "это", "при", "расскажи",
            "покажи", "найди", "сравни", "интересует", "хочу", "статья", "статьи", "энциклопедия")
        fun normalize(text: String) = Normalizer.normalize(text, Normalizer.Form.NFC).lowercase().replace('ё', 'е')
        fun key(word: String): String = when {
            word.startsWith("лосос") -> "лосось"
            word in elk -> "лось"
            else -> canonicalStem(AiRussianStemmer.stem(word))
        }
        private val elk = setOf("лос", "лось", "лося", "лосю", "лосем", "лосе", "лоси", "лосей", "лосям", "лосями", "лосях")
        private fun canonicalStem(stem: String): String = when (stem) {
            "экипировк" -> "снаряжен"
            "мете" -> "погод"
            "заяц" -> "зайц"
            else -> stem
        }
        fun keys(text: String) = parts.findAll(normalize(text)).map { it.value }
            .filter { it.length >= 3 }.map(::key).toSet()
    }
}

/** Cache public article tokens only. Snapshot fields so even in-place metadata edits invalidate. */
internal class EncyclopediaIndex {
    private data class Entry(val row: AiLocalRecord, val title: Set<String>, val terms: Set<String>)
    private var cache = emptyMap<String, Entry>()

    @Synchronized
    fun find(query: EncyclopediaQuery, articles: List<AiLocalRecord>): List<AiLocalRecord> {
        if (query.stems.isEmpty()) return emptyList()
        val entries = articles.map { row ->
            cache[row.id]?.takeIf { it.row == row } ?: run {
                val title = EncyclopediaQuery.keys(row.title.take(500))
                val metadata = AiKnowledgeEvidence.topicalMetadata(row).values.joinToString(" ")
                Entry(row.copy(fields = row.fields.toMap()), title, title + EncyclopediaQuery.keys(row.body.take(8192) + " " + metadata.take(2048)))
            }
        }
        cache = if (entries.size <= 2000) entries.associateBy { it.row.id } else emptyMap()
        val hits = entries.filter { entry ->
            val targets = query.species.ifEmpty { query.stems }
            targets.any { it in entry.terms } && query.excluded.none { it in entry.title || (it in entry.terms && query.species.isEmpty()) }
        }.sortedByDescending { entry ->
            query.stems.sumOf { term -> if (term in entry.title) 4L else if (term in entry.terms) 1L else 0L }
        }
        // Reserve one title hit per named species before applying the display limit.
        val first = query.species.mapNotNull { name -> hits.firstOrNull { name in it.title } }
        return (first + hits).distinctBy { it.row.id }.take(4).map { it.row }
    }
}
