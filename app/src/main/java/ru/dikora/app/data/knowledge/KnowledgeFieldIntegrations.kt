package ru.dikora.app.data.knowledge

/**
 * Stage 3: Field integrations connecting the Knowledge Encyclopedia with the
 * DALVETER Field Journal, contextual Qwen AI prompts, and regional recommendations.
 */
data class KnowledgeJournalDraft(
    val title: String,
    val body: String,
    val tags: List<String>,
    val articleId: String,
    val category: KnowledgeCategory
)

data class KnowledgeAiPromptSuggestion(
    val chipLabel: String,
    val promptText: String
)

object KnowledgeFieldIntegrations {

    /**
     * Builds a structured field observation draft for the DALVETER Journal from an encyclopedia article.
     */
    fun buildJournalObservationDraft(
        article: KnowledgeArticle,
        region: KnowledgeRegion? = null,
        noteSnippet: String = ""
    ): KnowledgeJournalDraft {
        val headerTitle = buildString {
            append("Наблюдение: ")
            append(article.title)
            article.scientificName?.takeIf { it.isNotBlank() }?.let {
                append(" (")
                append(it)
                append(")")
            }
        }
        val lines = mutableListOf<String>()
        lines += "Раздел энциклопедии: ${article.category.label}"
        region?.let { lines += "Регион наблюдения: ${it.label}" }
        if (article.summary.isNotBlank()) {
            lines += "Краткий ориентир: ${article.summary.trim()}"
        }
        if (noteSnippet.isNotBlank()) {
            lines += "Личная заметка: ${noteSnippet.trim()}"
        }
        lines += "Условия встречи (дата, погода, биотоп, координаты): "
        article.category.riskNotice()?.let { notice ->
            lines += "Памятка безопасности: $notice"
        }

        val tags = buildList {
            add(article.category.label.lowercase())
            add("энциклопедия")
            region?.let { add(it.label.lowercase()) }
        }.distinct()

        return KnowledgeJournalDraft(
            title = headerTitle,
            body = lines.joinToString("\n"),
            tags = tags,
            articleId = article.id,
            category = article.category
        )
    }

    /**
     * Returns 3 tailored, field-ready Qwen AI prompt suggestions adapted to the article's category.
     */
    fun contextualAiPrompts(article: KnowledgeArticle): List<KnowledgeAiPromptSuggestion> {
        val name = article.scientificName?.takeIf { it.isNotBlank() }
            ?.let { "${article.title} ($it)" }
            ?: article.title
        return when (article.category) {
            KnowledgeCategory.FUNGI -> listOf(
                KnowledgeAiPromptSuggestion(
                    chipLabel = "Опасные двойники",
                    promptText = "Сравни гриб «$name» с его главными несъедобными и ядовитыми двойниками в России: на какие 3–4 признака смотреть в лесу?"
                ),
                KnowledgeAiPromptSuggestion(
                    chipLabel = "Биотоп и сезон",
                    promptText = "В каких лесах, рядом с какими деревьями и в какие месяцы чаще всего встречается «$name»?"
                ),
                KnowledgeAiPromptSuggestion(
                    chipLabel = "Проверка без риска",
                    promptText = "Какие признаки у «$name» нельзя путать и почему при малейшем сомнении гриб нужно оставить в лесу?"
                )
            )
            KnowledgeCategory.FISH -> listOf(
                KnowledgeAiPromptSuggestion(
                    chipLabel = "Снасти и приманки",
                    promptText = "На какие снасти, приманки и на каких глубинах обычно ловят «$name» в разные сезоны?"
                ),
                KnowledgeAiPromptSuggestion(
                    chipLabel = "Отличия от похожих",
                    promptText = "Как отличить «$name» от близких видов рыб по форме плавников, чешуе и окраске?"
                ),
                KnowledgeAiPromptSuggestion(
                    chipLabel = "Нерест и ограничения",
                    promptText = "Когда проходит нерест у «$name» и на какие региональные ограничения вылова стоит обратить внимание?"
                )
            )
            KnowledgeCategory.MAMMALS -> listOf(
                KnowledgeAiPromptSuggestion(
                    chipLabel = "Следы и повадки",
                    promptText = "По каким следам, погрызам, лёжкам и звукам в природе можно распознать присутствие «$name»?"
                ),
                KnowledgeAiPromptSuggestion(
                    chipLabel = "Безопасность при встрече",
                    promptText = "Как безопасно вести себя в лесу или на маршруте при неожиданной встрече с «$name»?"
                ),
                KnowledgeAiPromptSuggestion(
                    chipLabel = "Сезонная активность",
                    promptText = "Как меняются маршруты, питание и активность «$name» весной, летом, осенью и зимой?"
                )
            )
            KnowledgeCategory.REPTILES, KnowledgeCategory.AMPHIBIANS -> listOf(
                KnowledgeAiPromptSuggestion(
                    chipLabel = "Ядовитые двойники",
                    promptText = "Как на безопасной дистанции отличить «$name» от похожих ядовитых и неядовитых видов?"
                ),
                KnowledgeAiPromptSuggestion(
                    chipLabel = "Поведение и дистанция",
                    promptText = "Где чаще всего греется или скрывается «$name» и как избежать случайного контакта на тропе?"
                ),
                KnowledgeAiPromptSuggestion(
                    chipLabel = "Помощь при укусе",
                    promptText = "Какие меры предосторожности важны при встрече с «$name»?"
                )
            )
            KnowledgeCategory.PLANTS -> listOf(
                KnowledgeAiPromptSuggestion(
                    chipLabel = "Ядовитые признаки",
                    promptText = "Какие части растения «$name» могут быть опасны и с какими съедобными видами его путают?"
                ),
                KnowledgeAiPromptSuggestion(
                    chipLabel = "Где растёт",
                    promptText = "В каких биотопах и регионах России чаще всего встречается «$name»?"
                ),
                KnowledgeAiPromptSuggestion(
                    chipLabel = "Сезон цветения",
                    promptText = "Как меняется внешний вид «$name» от весны к осени (листья, цветки, плоды)?"
                )
            )
            KnowledgeCategory.BIRDS -> listOf(
                KnowledgeAiPromptSuggestion(
                    chipLabel = "Голос и полёт",
                    promptText = "По каким особенностям голоса, силуэта в полёте и оперения проще узнать «$name»?"
                ),
                KnowledgeAiPromptSuggestion(
                    chipLabel = "Сезон и миграция",
                    promptText = "В какие месяцы «$name» прилетает, гнездится и улетает в разных регионах России?"
                ),
                KnowledgeAiPromptSuggestion(
                    chipLabel = "Похожие птицы",
                    promptText = "С какими видами птиц чаще всего путают «$name» и в чём их ключевое отличие?"
                )
            )
            KnowledgeCategory.TRACKS -> listOf(
                KnowledgeAiPromptSuggestion(
                    chipLabel = "Размер и аллюр",
                    promptText = "Как измерить отпечаток и длину шага по теме «$name», чтобы не спутать с другим зверем?"
                ),
                KnowledgeAiPromptSuggestion(
                    chipLabel = "Снег и грязь",
                    promptText = "Как меняется форма следа «$name» на рыхлом снегу, насте и влажном грунте?"
                ),
                KnowledgeAiPromptSuggestion(
                    chipLabel = "Свежесть следа",
                    promptText = "По каким признакам в поле можно оценить, насколько свежий след по теме «$name»?"
                )
            )
            else -> listOf(
                KnowledgeAiPromptSuggestion(
                    chipLabel = "Краткий чек-лист",
                    promptText = "Составь короткий полевой чек-лист из 5 пунктов по материалу «$name»."
                ),
                KnowledgeAiPromptSuggestion(
                    chipLabel = "Частые ошибки",
                    promptText = "Какие 3–4 частые ошибки допускают на природе в теме «$name» и как их избежать?"
                ),
                KnowledgeAiPromptSuggestion(
                    chipLabel = "Подготовка к выходу",
                    promptText = "Что стоит проверить заранее перед выходом на маршрут с учётом статьи «$name»?"
                )
            )
        }
    }

    /**
     * Recommends relevant species and field guides for the user's active region,
     * prioritizing articles with verified offline photos.
     */
    fun recommendForRegion(
        entries: List<KnowledgeEntry>,
        region: KnowledgeRegion?,
        excludeArticleId: String? = null,
        limit: Int = 6
    ): List<KnowledgeEntry> {
        if (entries.isEmpty() || limit <= 0) return emptyList()
        return entries.asSequence()
            .filter { !it.article.isArchived && it.article.id != excludeArticleId }
            .filter { region == null || it.article.regions.isEmpty() || region in it.article.regions }
            .sortedWith(
                compareByDescending<KnowledgeEntry> { region != null && region in it.article.regions }
                    .thenByDescending { !it.article.imageAssetPath.isNullOrBlank() }
                    .thenByDescending { it.article.category.materialType() == KnowledgeMaterialType.SPECIES_PROFILE }
                    .thenBy { it.article.title }
            )
            .take(limit)
            .toList()
    }
}
