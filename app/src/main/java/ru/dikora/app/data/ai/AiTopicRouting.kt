package ru.dikora.app.data.ai

/** Shared routing for context loading and deterministic answers. No storage or network access. */
internal object AiTopicRouting {
    data class Resolution(val query: String, val module: AiModule?, val inherited: Boolean)

    fun resolve(question: String, mode: AiMode, launch: AiLaunchContext, history: List<String> = emptyList()): Resolution {
        val clean = sanitizeAiText(question).trim()
        val explicit = topicModule(clean)
        // Explicit new topics win; a fishing tool question may refer to a previously named species.
        val candidate = if (mode.module == null) AiFollowUpPolicy.previousTopic(clean, history) else null
        val objectReference = candidate != null && AiFollowUpPolicy.hasObjectReference(clean) &&
            AiEntityExtractor.distinctSpecies(AiEntityExtractor.extract(candidate).species).size == 1 && AiEntityExtractor.extract(clean).species.isEmpty() &&
            AiIntentRecognizer.recognize(clean, emptyList()).first == AiIntent.FISHING_ADVICE
        val prior = candidate.takeIf { explicit == null || objectReference }
        val priorModule = prior?.let(::topicModule)
        val inherited = prior != null && priorModule != null
        val module = mode.module ?: explicit ?: priorModule ?: launch.module.takeIf { mode != AiMode.DATA }
        val expanded = if (inherited) "$clean $prior" else clean
        return Resolution(expanded, module, inherited)
    }

    private val mapFileWords = setOf("gpx", "mbtiles", "mapsforge")
    private val mapWords = Regex("(?:маршрут(?:а|у|ом|е|ы|ов|ам|ами|ах|ный|ная|ное|ные|ного|ному|ным|ных|ной|ную|ными)?|трек(?:а|у|ом|е|и|ов|ам|ами|ах)?|карт(?:а|ы|е|у|ой|ою|ам|ами|ах)?|gpx|mbtiles|mapsforge)")
    private val routeWords = Regex("(?:маршрут(?:а|у|ом|е|ы|ов|ам|ами|ах|ный|ная|ное|ные|ного|ному|ным|ных|ной|ную|ными)?|трек(?:а|у|ом|е|и|ов|ам|ами|ах)?|gpx|mbtiles|mapsforge)")
    private fun words(query: String) = query.lowercase(java.util.Locale.ROOT).replace('ё', 'е')
        .split(Regex("[^\\p{L}\\p{N}]+"))

    /** Geometry and map-file questions cannot be answered from a list of saved places. */
    fun requiresRouteOrMapFile(query: String): Boolean = words(query).any(routeWords::matches)

    /** Backup status is not a personal data source exposed to this assistant. */
    fun isBackupQuery(query: String): Boolean {
        val tokens = words(query).filter(String::isNotBlank)
        return tokens.any { it in setOf("backup", "бэкап", "бэкапа", "бэкапы", "бэкапом") } ||
            tokens.zipWithNext().any { (first, second) ->
                first.startsWith("резервн") && second.startsWith("копи") ||
                    first.startsWith("резервн") && second.startsWith("копирован")
            }
    }

    /** Explicit feature name plus a help question, not ordinary personal-data searches. */
    fun isGlobalSearchHelp(query: String): Boolean {
        val tokens = words(query).filter(String::isNotBlank)
        val feature = tokens.zipWithNext().any { (a, b) ->
            a in setOf("глобальный", "глобального", "глобальном", "глобальным") &&
                b in setOf("поиск", "поиска", "поиске", "поиском")
        }
        return feature && tokens.any { it in setOf("как", "почему", "где", "что", "помощь", "справка") }
    }
    /** Explicit route-panel help; do not intercept personal route or GPS status questions. */
    fun isNavigationHelp(query: String): Boolean {
        val tokens = words(query).filter(String::isNotBlank)
        if (tokens.none { it in setOf("как", "что", "справка", "почему") }) return false
        if (tokens.any { it in setOf("мой", "моего", "моему", "моя", "моей", "мои", "я", "меня", "мне", "сейчас", "где", "сколько") }) return false
        return tokens.windowed(3).any { (a,b,c) -> a.startsWith("отклонени") && b == "от" && c.startsWith("маршрут") } ||
            tokens.windowed(2).any { (a,b) -> a.startsWith("покрыти") && b.startsWith("карт") }
    }
    fun isFixedAppHelp(query: String): Boolean = isBackupQuery(query) || isGlobalSearchHelp(query) || isNavigationHelp(query)

    fun topicModule(query: String): AiModule? {
        // A named map file format is more specific than incidental words such as «план» or «вид».
        val tokens = words(query)
        if (tokens.any { it in mapFileWords }) return AiModule.MAP
        // Explicit SAFETY checklist questions must not be captured by PLANNER's generic checklist term.
        if ("safety" in tokens || (tokens.any { it.startsWith("безопас") } &&
                (tokens.any { it.startsWith("чеклист") } || tokens.zipWithNext().any { (a,b) -> a == "чек" && b.startsWith("лист") }))) return AiModule.SAFETY
        // Personal catch/outing counts are JOURNAL, not encyclopedia species questions.
        if ("сколько" in tokens && (tokens.any { it.startsWith("рыбал") } ||
            tokens.any { it.startsWith("поймал") || it.startsWith("пойман") } &&
                tokens.any { it == "я" || it == "мы" || it.startsWith("улов") || it.startsWith("рыб") })) {
            return AiModule.JOURNAL
        }
        val scores = linkedMapOf(
            AiModule.GEAR to listOf("снаряж", "вещ", "предмет", "комплект", "обслуж", "инвентар", "катуш", "удилищ", "спиннинг", "снаст", "взят", "собрат", "экипир"),
            AiModule.KNOWLEDGE to listOf("стать", "энциклоп", "вид", "рыб", "птиц", "растен", "гриб", "след", "закон", "правил", "определ", "что такое", "животн"),
            AiModule.JOURNAL to listOf("выезд", "дневник", "журнал", "улов", "охот", "сколько езд", "истори", "сравни период"),
            AiModule.PLANNER to listOf("план", "подготов", "чек-лист", "осталось", "следующ поезд", "незаверш"),
            AiModule.MAP to listOf("мест", "координат", "избран", "посещ", "где я", "давно не был"),
            AiModule.WEATHER to listOf("погод", "температур", "ветер", "осадк", "давлен", "прогноз"),
            AiModule.SAFETY to listOf("безопас", "возвращ", "контрольное время", "чеклист safety", "контакт довер"),
            AiModule.COMMUNITY to listOf("community", "публикац", "черновик сообщ")
        )
        val normalized = query.lowercase(java.util.Locale.ROOT).replace('ё', 'е')
        val moduleCounts = scores.mapValues { (module, terms) ->
            terms.count { term -> normalized.contains(term) } +
                if (module == AiModule.MAP && words(normalized).any(mapWords::matches)) 1 else 0
        }
        return moduleCounts.filterValues { it > 0 }.maxByOrNull { it.value }?.key
            ?: AiEntityExtractor.extract(query).let { entities ->
                when { entities.gearTypes.isNotEmpty() -> AiModule.GEAR; entities.species.isNotEmpty() -> AiModule.KNOWLEDGE; else -> null }
            }
    }

}
