package ru.dikora.app.data.knowledge

import java.util.Calendar

enum class KnowledgeSeason(val label: String, val keywords: List<String>) {
    WINTER("Зима", listOf("зим", "снег", "снеж", "лед", "лёд", "мороз", "спячк", "подо льд", "феврал", "январ", "декабр")),
    SPRING("Весна", listOf("весн", "весен", "нерест", "перелёт", "перелет", "таян", "половод", "апрел", "март", "май")),
    SUMMER("Лето", listOf("лет", "июн", "июл", "август", "ягод", "клещ", "жар", "цветен", "гнезд")),
    AUTUMN("Осень", listOf("осен", "сентябр", "октябр", "ноябр", "гриб", "листопад", "замороз", "миграц", "гон"))
}

enum class KnowledgeFieldHazard(val label: String) {
    HIGH_CAUTION("Повышенный риск"),
    REGULATED("Правила и охрана"),
    STANDARD("Справочно")
}

data class KnowledgeFieldQuizQuestion(
    val article: KnowledgeArticle,
    val prompt: String,
    val options: List<String>,
    val correctIndex: Int
)

fun currentKnowledgeSeason(monthZeroBased: Int = Calendar.getInstance().get(Calendar.MONTH)): KnowledgeSeason =
    when (monthZeroBased) {
        Calendar.DECEMBER, Calendar.JANUARY, Calendar.FEBRUARY -> KnowledgeSeason.WINTER
        Calendar.MARCH, Calendar.APRIL, Calendar.MAY -> KnowledgeSeason.SPRING
        Calendar.JUNE, Calendar.JULY, Calendar.AUGUST -> KnowledgeSeason.SUMMER
        else -> KnowledgeSeason.AUTUMN
    }

private val regionTextPatterns: List<Pair<KnowledgeRegion, Regex>> = listOf(
    KnowledgeRegion.KAMCHATKA to Regex("(?<![а-яёa-z])(камчатк|налычев)"),
    KnowledgeRegion.PRIMORYE to Regex("(?<![а-яёa-z])(приморь|приморск|уссурийск)"),
    KnowledgeRegion.SAKHALIN to Regex("(?<![а-яёa-z])(сахалин|курил)"),
    KnowledgeRegion.AMUR to Regex("(?<![а-яёa-z])(приамурь|амурск)"),
    KnowledgeRegion.FAR_EAST to Regex("(?<![а-яёa-z])(дальн[а-яёa-z]+ восток|дальневосточ)"),
    KnowledgeRegion.CHUKOTKA to Regex("(?<![а-яёa-z])(чукотк|чукотск)"),
    KnowledgeRegion.YAKUTIA to Regex("(?<![а-яёa-z])(якути|якутск)"),
    KnowledgeRegion.TRANSBAIKAL to Regex("(?<![а-яёa-z])(забайкаль|байкал)"),
    KnowledgeRegion.SAYAN to Regex("(?<![а-яёa-z])саян"),
    KnowledgeRegion.ALTAI to Regex("(?<![а-яёa-z])алта[йяею]"),
    KnowledgeRegion.EAST_SIBERIA to Regex("(?<![а-яёa-z])восточн[а-яёa-z]+ сибир"),
    KnowledgeRegion.WEST_SIBERIA to Regex("(?<![а-яёa-z])западн[а-яёa-z]+ сибир"),
    KnowledgeRegion.URALS to Regex("(?<![а-яёa-z])(урал[аеу]?(?![а-яёa-z])|уральск)"),
    KnowledgeRegion.NORTH_CAUCASUS to Regex("(?<![а-яёa-z])(кавказ|приэльбрус)"),
    KnowledgeRegion.SOUTH to Regex("(?<![а-яёa-z])(юг[а-яёa-z]* росси|краснодар|ростовск|астрахан)"),
    KnowledgeRegion.VOLGA to Regex("(?<![а-яёa-z])(поволжь|волжск)"),
    KnowledgeRegion.EUROPEAN_NORTH to Regex("(?<![а-яёa-z])(европейск[а-яёa-z]+ север|карели|кольск|архангельск)"),
    KnowledgeRegion.NORTHWEST to Regex("(?<![а-яёa-z])(северо-запад|ленинградск|псковск|новгородск)"),
    KnowledgeRegion.CENTRAL to Regex("(?<![а-яёa-z])(центральн[а-яёa-z]+ росси|подмосков|тверск|рязанск)"),
    KnowledgeRegion.ARCTIC to Regex("(?<![а-яёa-z])(арктик|арктическ|тундр)")
)

private val highCautionRegex = Regex("(ядовит|смертельн|опасн|укус|гадюк|клещ|борщевик|медведь|волк|112|переохлажд|обморожен|отравлен)")
private val regulatedRegex = Regex("(красн[а-яёa-z]+ книг|запрещ|штраф|разрешен|путевк|путёвк|заповедник|нерестов)")

fun inferRegionsFromText(article: KnowledgeArticle): Set<KnowledgeRegion> {
    if (article.regions.isNotEmpty()) return article.regions
    val source = "${article.regionalNotes} ${article.summary}".lowercase()
    return regionTextPatterns.mapNotNullTo(linkedSetOf()) { (region, pattern) ->
        if (pattern.containsMatchIn(source)) region else null
    }
}

fun classifyKnowledgeHazard(article: KnowledgeArticle): KnowledgeFieldHazard {
    val text = "${article.title} ${article.summary}".lowercase()
    if (article.category == KnowledgeCategory.SAFETY || article.category.riskNotice() != null && highCautionRegex.containsMatchIn(text)) {
        return KnowledgeFieldHazard.HIGH_CAUTION
    }
    if (highCautionRegex.containsMatchIn(text)) return KnowledgeFieldHazard.HIGH_CAUTION
    if (article.category == KnowledgeCategory.REGULATIONS || regulatedRegex.containsMatchIn(text)) {
        return KnowledgeFieldHazard.REGULATED
    }
    return KnowledgeFieldHazard.STANDARD
}

fun seasonalKnowledgeRecommendations(
    entries: List<KnowledgeEntry>,
    season: KnowledgeSeason = currentKnowledgeSeason(),
    limit: Int = 8
): List<KnowledgeEntry> {
    if (limit <= 0) return emptyList()
    return entries.asSequence()
        .filter { !it.article.isArchived && it.article.sourceStatus !in setOf(KnowledgeSourceStatus.WITHDRAWN, KnowledgeSourceStatus.OUTDATED) }
        .filter { it.article.isOfflineAvailable }
        .mapNotNull { entry ->
            val a = entry.article
            val seasonalText = "${a.seasonalNotes} ${a.summary} ${a.title}".lowercase()
            val hits = season.keywords.count { it in seasonalText }
            val seasonBoost = if (a.category == KnowledgeCategory.SEASONAL) 2 else 0
            val photoBoost = if (!a.imageAssetPath.isNullOrBlank()) 1 else 0
            val score = hits * 3 + seasonBoost + photoBoost
            if (hits == 0 && seasonBoost == 0) null else entry to score
        }
        .sortedWith(compareByDescending<Pair<KnowledgeEntry, Int>> { it.second }.thenBy { it.first.article.title })
        .take(limit)
        .map { it.first }
        .toList()
}

fun buildFieldQuizQuestions(
    entries: List<KnowledgeEntry>,
    maxQuestions: Int = 5,
    seed: Int = 42
): List<KnowledgeFieldQuizQuestion> {
    val pool = entries.asSequence()
        .filter { !it.article.isArchived && it.article.sourceStatus !in setOf(KnowledgeSourceStatus.WITHDRAWN, KnowledgeSourceStatus.OUTDATED) }
        .filter { it.article.category.materialType() == KnowledgeMaterialType.SPECIES_PROFILE }
        .filter { it.article.summary.length >= 40 && it.article.title.isNotBlank() }
        .distinctBy { it.article.title.lowercase() }
        .toList()
    if (pool.size < 4) return emptyList()
    val rng = java.util.Random(seed.toLong())
    val selected = pool.shuffled(rng).take(maxQuestions)
    return selected.mapNotNull { target ->
        val article = target.article
        val sameCategoryDistractors = pool
            .filter { it.article.id != article.id && it.article.category == article.category }
            .shuffled(rng)
            .take(3)
        val fallbackDistractors = if (sameCategoryDistractors.size < 3) {
            pool.filter { it.article.id != article.id && it !in sameCategoryDistractors }
                .shuffled(rng)
                .take(3 - sameCategoryDistractors.size)
        } else emptyList()
        val distractors = (sameCategoryDistractors + fallbackDistractors).map { it.article.title }
        if (distractors.size < 3) return@mapNotNull null
        val options = (distractors + article.title).shuffled(rng)
        val correctIndex = options.indexOf(article.title)
        val maskedSummary = article.summary
            .replace(article.title, "___", ignoreCase = true)
            .let { if (it.length > 180) it.take(177).trimEnd() + "…" else it }
        val hint = article.scientificName?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        KnowledgeFieldQuizQuestion(
            article = article,
            prompt = "${article.category.label}$hint: $maskedSummary",
            options = options,
            correctIndex = correctIndex
        )
    }
}
