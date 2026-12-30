package ru.dikora.app.data.ai

import java.util.Locale

enum class AiIntent {
    FISHING_ADVICE,
    HUNTING_ADVICE,
    TRIP_PLANNING,
    GEAR_HELP,
    JOURNAL_ANALYTICS,
    WEATHER_ANALYSIS,
    SAFETY_ADVICE,
    SEARCH_KNOWLEDGE,
    ACTION_PROPOSAL,
    GENERAL_DIALOGUE
}

data class ExtractedEntities(
    val species: List<String> = emptyList(),
    val gearTypes: List<String> = emptyList(),
    val season: String? = null,
    val wantsAction: Boolean = false,
    val targetLocation: String? = null
)

object AiEntityExtractor {
    private val FISH_SPECIES = listOf("щука", "щук", "судак", "окунь", "окун", "карась", "карп", "сазан", "сом", "лещ", "форель", "хариус", "налим", "язь", "голавль", "жерех", "лосось")
    private val GAME_SPECIES = listOf("утка", "утк", "гусь", "гус", "лось", "лос", "кабан", "заяц", "зайц", "глухарь", "тетерев", "вальдшнеп", "медведь", "медвед")
    internal val speciesKeys by lazy { (FISH_SPECIES + GAME_SPECIES).mapTo(hashSetOf(), EncyclopediaQuery::key) }
    private val GEAR_TERMS = listOf("спиннинг", "катушка", "удочка", "воблер", "блесна", "джиг", "леска", "шнур", "палатка", "спальник", "спальный", "горелка", "лодка", "эхолот", "рюкзак", "вейдерсы")

    /** Legacy aliases remain in extract() for compatibility; context uses distinct subjects. */
    internal fun distinctSpecies(species: List<String>): List<String> = species.distinctBy { AiRussianStemmer.stem(it) }
    internal fun distinctGear(gear: List<String>): List<String> = gear.distinctBy { if (it == "спальный") "спальник" else it }

    fun extract(text: String): ExtractedEntities {
        val lower = text.lowercase(Locale.ROOT).replace('ё', 'е')
        val words = lower.split(Regex("[^\\p{L}\\p{N}]+"))

        val wordStems = words.filter(String::isNotBlank).mapTo(hashSetOf(), AiRussianStemmer::stem)
        val excluded = EncyclopediaQuery(text).excluded
        val foundSpecies = (FISH_SPECIES + GAME_SPECIES).filter { candidate ->
            if (EncyclopediaQuery.key(candidate) in excluded) return@filter false
            when (candidate) {
                "лось", "лос" -> words.any { it in setOf("лось", "лося", "лосю", "лосем", "лосе", "лоси", "лосей", "лосям", "лосями", "лосях") }
                "лосось" -> words.any { it.startsWith("лосос") }
                else -> AiRussianStemmer.stem(candidate) in wordStems
            }
        }


        val foundGear = mutableListOf<String>()
        for (gear in GEAR_TERMS) {
            val stem = AiRussianStemmer.stem(gear)
            if (stem in wordStems || words.any { it.startsWith(gear) }) {
                foundGear += gear
            }
        }

        // Durations such as «5 лет» are not summer constraints. Multiple seasons
        // must not silently filter evidence to the first matched season.
        val season = buildList {
            if (words.any { it.startsWith("зим") || it.startsWith("мороз") || it == "лед" || it == "льда" }) add("зима")
            if (words.any { it in setOf("лето", "летом", "лета", "лету", "лете") || it.startsWith("летн") || it.startsWith("жар") }) add("лето")
            if (words.any { it.startsWith("осен") }) add("осень")
            if (words.any { it.startsWith("весен") || it.startsWith("весн") }) add("весна")
        }.singleOrNull()

        val wantsAction = words.any {
            it in setOf("собери", "собрать", "чеклист", "список", "комплект", "создай", "подготовь", "добавь", "спланируй")
        }

        return ExtractedEntities(
            species = foundSpecies.distinct(),
            gearTypes = foundGear.distinct(),
            season = season,
            wantsAction = wantsAction
        )
    }
}

object AiIntentRecognizer {
    fun recognize(query: String, history: List<AiMessage>): Pair<AiIntent, Float> {
        val lower = query.lowercase(Locale.ROOT).replace('ё', 'е')
        val words = lower.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotBlank() }
        val stems = words.map { AiRussianStemmer.stem(it) }

        // 1. Safety (highest priority)
        val safetyKeywords = setOf("опасн", "выживан", "медвед", "звер", "укус", "зме", "гадюк", "клещ", "лед", "утонул", "помощ", "sos", "чс", "аптечк", "переохлажд")
        if (stems.any { stem -> safetyKeywords.any { stem.startsWith(it) } }) {
            return AiIntent.SAFETY_ADVICE to 0.95f
        }

        // 2. Weather
        val weatherKeywords = setOf("погод", "давлен", "ветер", "дожд", "гроз", "шторм", "метео", "температур", "прогноз", "мороз", "туман")
        if (stems.any { stem -> weatherKeywords.any { stem.startsWith(it) } }) {
            return AiIntent.WEATHER_ANALYSIS to 0.90f
        }

        // 3. Journal Analytics
        val journalKeywords = setOf("дневник", "выезд", "улов", "статистик", "скольк", "пойман", "трофе", "истори")
        if (stems.any { stem -> journalKeywords.any { stem.startsWith(it) } } && words.any { it in setOf("мой", "моих", "моем", "я", "всего") }) {
            return AiIntent.JOURNAL_ANALYTICS to 0.90f
        }

        // 4. Trip Planning & Checklists
        val tripKeywords = setOf("поездк", "поход", "маршрут", "лагер", "стоян", "план", "ночевк", "автоном", "бивуак")
        if (stems.any { stem -> tripKeywords.any { stem.startsWith(it) } } || (words.contains("чеклист") && !words.contains("рыб"))) {
            return AiIntent.TRIP_PLANNING to 0.88f
        }

        // 5. Gear help & Maintenance
        val gearKeywords = setOf("снаряжен", "экипировк", "катушк", "удилищ", "палатк", "спальник", "горелк", "смазк", "ремкомплект", "чистк", "мембран", "шнур")
        if (stems.any { stem -> gearKeywords.any { stem.startsWith(it) } } && !words.contains("ловить") && !words.contains("рыбалка")) {
            return AiIntent.GEAR_HELP to 0.85f
        }

        // 6. Fishing
        val fishingKeywords = setOf("рыб", "рыбалк", "щук", "судак", "окун", "снаст", "клев", "воблер", "блесн", "джиг", "приманк", "крючок", "спиннинг")
        if (stems.any { stem -> fishingKeywords.any { stem.startsWith(it) } } || words.any { it.startsWith("лосос") }) {
            return AiIntent.FISHING_ADVICE to 0.92f
        }

        // 7. Hunting
        val huntingKeywords = setOf("охот", "дичь", "утк", "гус", "ружь", "патрон", "дроб", "кабан", "заяц", "загон", "скрадок")
        if (stems.any { stem -> huntingKeywords.any { stem.startsWith(it) } } || AiEntityExtractor.extract(query).species.any { it == "лос" || it == "лось" }) {
            return AiIntent.HUNTING_ADVICE to 0.92f
        }

        // A genuine continuation uses the same recognizer on the immediately preceding user turn.
        val prior = AiFollowUpPolicy.previousTopic(query, history.filter { it.role == AiMessageRole.USER }.map { it.text })
        if (prior != null) {
            val priorIntent = recognize(prior, emptyList()).first
            if (priorIntent != AiIntent.GENERAL_DIALOGUE) return priorIntent to 0.70f
        }

        return AiIntent.GENERAL_DIALOGUE to 0.50f
    }
}

/**
 * Dialogue Context Manager: tracks conversation topics, previous entities, and resolves pronouns.
 */
class DialogueContextManager {
    fun enrichQueryWithContext(query: String, recentMessages: List<AiMessage>): String {
        val prior = AiFollowUpPolicy.previousTopic(query, recentMessages.filter { it.role == AiMessageRole.USER }.map { it.text }) ?: return query
        val current = AiEntityExtractor.extract(query)
        val topic = AiEntityExtractor.extract(prior)
        // A named new subject wins, except a referenced object of a fishing question
        // such as «какие блёсны для неё подходят?».
        val currentIntent = AiIntentRecognizer.recognize(query, emptyList()).first
        val priorSpecies = AiEntityExtractor.distinctSpecies(topic.species)
        val priorGear = AiEntityExtractor.distinctGear(topic.gearTypes)
        val referencedSpecies = AiFollowUpPolicy.hasObjectReference(query) && priorSpecies.size == 1 &&
            current.species.isEmpty() && priorGear.isEmpty() &&
            currentIntent in setOf(AiIntent.FISHING_ADVICE, AiIntent.TRIP_PLANNING, AiIntent.GEAR_HELP)
        if (current.species.isNotEmpty() || (!referencedSpecies && (current.gearTypes.isNotEmpty() || currentIntent != AiIntent.GENERAL_DIALOGUE))) return query
        // Do not guess which subject the user means when several were mentioned.
        if (priorSpecies.size > 1 || (priorSpecies.isEmpty() && priorGear.size > 1)) return query
        val resolved = StringBuilder(query)
        if (current.species.isEmpty()) {
            if (priorSpecies.size == 1) {
                resolved.append(" [тема: ").append(priorSpecies.single()).append("]")
            } else if (priorGear.size == 1 && current.gearTypes.isEmpty()) {
                resolved.append(" [снаряжение: ").append(priorGear.single()).append("]")
            }
        }
        val season = topic.season
        if (current.season == null && current.species.isEmpty() && season != null) {
            resolved.append(" [сезон: ").append(season).append("]")
        }

        return resolved.toString()
    }
}

