package ru.dikora.app.data.knowledge

/**
 * Stage 4: Interactive multi-step Dichotomous Key Wizard for Fungi, Fish, Tracks, and Reptiles,
 * plus the safety-gated On-Device Offline Species Vision Classifier contract for future LiteRT/PAD packs.
 */
enum class DichotomousDomain(
    val label: String,
    val category: KnowledgeCategory,
    val safetyWarning: String?
) {
    FUNGI(
        label = "Грибы",
        category = KnowledgeCategory.FUNGI,
        safetyWarning = "Ключ лишь сужает круг похожих видов. Никогда не определяйте съедобность гриба только по приложению."
    ),
    FISH(
        label = "Рыбы",
        category = KnowledgeCategory.FISH,
        safetyWarning = null
    ),
    TRACKS(
        label = "Следы зверей",
        category = KnowledgeCategory.TRACKS,
        safetyWarning = "При обнаружении свежих следов медведя или крупного хищника соблюдайте дистанцию и шумовые меры безопасности."
    ),
    REPTILES(
        label = "Змеи и рептилии",
        category = KnowledgeCategory.REPTILES,
        safetyWarning = "Не приближайтесь и не берите змею в руки для осмотра. При укусе звоните 112."
    )
}

data class DichotomousOption(
    val id: String,
    val label: String,
    val hint: String,
    val keywords: List<String>
)

data class DichotomousStep(
    val id: String,
    val question: String,
    val options: List<DichotomousOption>
)

data class DichotomousCandidate(
    val entry: KnowledgeEntry,
    val matchedSteps: Int,
    val totalSteps: Int,
    val matchedKeywords: List<String>,
    val confidencePercent: Int
)

object KnowledgeDichotomousKey {

    fun stepsFor(domain: DichotomousDomain): List<DichotomousStep> = when (domain) {
        DichotomousDomain.FUNGI -> listOf(
            DichotomousStep(
                id = "fungi_hymenophore",
                question = "Что находится под шляпкой гриба?",
                options = listOf(
                    DichotomousOption("fungi_tubes", "Губка (трубчатый слой)", "Белый, подберёзовик, маслёнок, моховик", listOf("трубчат", "губк", "пор", "бел", "маслен", "подосин", "подберез", "болет")),
                    DichotomousOption("fungi_gills", "Пластинки", "Сыроежка, опёнок, лисичка ложная, мухомор, поганка", listOf("пластинк", "пластинчат", "сыроеж", "опенок", "опят", "мухомор", "поганк", "рядовк", "груздь", "рыжик")),
                    DichotomousOption("fungi_folds", "Складки, шипики или мозговидная шляпка", "Лисичка настоящая, ежовик, сморчок, строчок", listOf("складк", "лисичк", "ежовик", "сморч", "строч", "шипик", "ячеист"))
                )
            ),
            DichotomousStep(
                id = "fungi_stem",
                question = "Есть ли кольцо на ножке, вольва у основания или млечный сок?",
                options = listOf(
                    DichotomousOption("fungi_ring_volva", "Кольцо и/или мешочек (вольва)", "Часто у мухоморов, бледной поганки, шампиньонов, опят", listOf("кольц", "вольв", "юбочк", "покрывал", "мухомор", "поганк", "шампиньон", "опенок")),
                    DichotomousOption("fungi_milk", "Выделяется млечный сок на изломе", "Рыжик, груздь, волнушка, млечник", listOf("млечн", "сок", "рыжик", "груздь", "волнушк")),
                    DichotomousOption("fungi_clean_stem", "Ножка без кольца, вольвы и сока", "Боровики, сыроежки, лисички, моховики", listOf("ножк", "сетк", "чешуйк", "шляпк", "сыроеж", "лисичк", "подберез"))
                )
            ),
            DichotomousStep(
                id = "fungi_habitat",
                question = "Где вырос гриб?",
                options = listOf(
                    DichotomousOption("fungi_conifer", "Хвойный лес (сосна, ель)", "Боровик, рыжик, маслёнок, польский, строчок", listOf("хвойн", "сосн", "ель", "ели", "елов", "ельник", "бор", "маслен", "рыжик")),
                    DichotomousOption("fungi_deciduous", "Лиственный / смешанный лес", "Подберёзовик, подосиновик, лисичка, бледная поганка", listOf("берез", "осин", "дуб", "листвен", "смешан")),
                    DichotomousOption("fungi_wood", "На пне, стволе или валежнике", "Опята, галерина, вешенка, трутовик, чага", listOf("пень", "пня", "пне", "пней", "древес", "валеж", "ствол", "опенок", "галерин", "вешенк", "чаг"))
                )
            )
        )

        DichotomousDomain.FISH -> listOf(
            DichotomousStep(
                id = "fish_body",
                question = "Форма тела и окраска рыбы?",
                options = listOf(
                    DichotomousOption("fish_elongated", "Вытянутое торпедообразное тело", "Щука, судак, жерех, лососевые, налим", listOf("вытянут", "щук", "судак", "лосос", "форел", "хариус", "таймен", "налим", "кета", "горбуш")),
                    DichotomousOption("fish_deep", "Высокое, сжатое с боков тело", "Лещ, карась, карп, плотва, краснопёрка", listOf("высок", "лещ", "карась", "карп", "плотв", "краснопер", "густер", "линь")),
                    DichotomousOption("fish_striped", "Тёмные поперечные полосы или пятна", "Окунь, судак, ёрш, ротан, форель", listOf("полос", "пятн", "окун", "ерш", "ротан", "форел", "судак"))
                )
            ),
            DichotomousStep(
                id = "fish_fins",
                question = "Характерные признаки плавников или головы?",
                options = listOf(
                    DichotomousOption("fish_adipose", "Есть жировой плавник у хвоста", "Лосось, форель, хариус, сиг, корюшка, голец", listOf("жиров", "лосос", "хариус", "сиг", "форел", "голец", "корюшк", "кета", "кижуч")),
                    DichotomousOption("fish_spiny", "Колючие лучи в спинном плавнике", "Окунь, судак, ёрш", listOf("колюч", "окун", "судак", "ерш", "клык")),
                    DichotomousOption("fish_barbels", "Усики у рта или удлинённая пасть", "Сом, налим, сазан, карп, пескарь, щука", listOf("усик", "усат", "усы", "сом", "налим", "сазан", "карп", "щук", "пескар"))
                )
            ),
            DichotomousStep(
                id = "fish_water",
                question = "Тип водоёма?",
                options = listOf(
                    DichotomousOption("fish_fast", "Холодная быстрая река или горный поток", "Хариус, форель, таймень, ленок, голавль", listOf("быстр", "горн", "холод", "перекат", "течен", "хариус", "форел", "таймен")),
                    DichotomousOption("fish_still", "Озеро, пруд, старица, залив", "Карась, линь, щука, окунь, ротан", listOf("озер", "пруд", "стариц", "трав", "ил", "карась", "линь", "щук")),
                    DichotomousOption("fish_big_river", "Крупная река, водохранилище или проходная", "Судак, лещ, сом, сазан, осетровые, кета", listOf("крупн", "водохранил", "проходн", "судак", "лещ", "сом", "осетр", "кета"))
                )
            )
        )

        DichotomousDomain.TRACKS -> listOf(
            DichotomousStep(
                id = "track_type",
                question = "Какой тип отпечатка виден?",
                options = listOf(
                    DichotomousOption("track_hoof", "Копыта (две половинки / пасынки)", "Лось, кабан, косуля, олень", listOf("копыт", "лось", "лося", "лосе", "лоси", "кабан", "косул", "олен")),
                    DichotomousOption("track_paw_claws", "Лапа с заметными когтями", "Волк, лисица, медведь, барсук, росомаха", listOf("когт", "волк", "лис", "медвед", "барсук", "росомах", "собак")),
                    DichotomousOption("track_paw_noclaws", "Округлая лапа без когтей или «четвёрка» прыжка", "Рысь, заяц, белка, куница", listOf("без когт", "рысь", "заяц", "зайц", "белк", "куниц", "прыжк"))
                )
            ),
            DichotomousStep(
                id = "track_size",
                question = "Примерный размер отпечатка?",
                options = listOf(
                    DichotomousOption("track_large", "Крупный (больше 10 см)", "Медведь, лось, кабан, волк, рысь", listOf("крупн", "медвед", "лось", "кабан", "волк", "рысь")),
                    DichotomousOption("track_medium", "Средний (5–10 см)", "Лисица, косуля, заяц, барсук, бобр", listOf("средн", "лис", "косул", "заяц", "барсук", "бобр")),
                    DichotomousOption("track_small", "Мелкий (меньше 5 см)", "Белка, куница, горностай, норка", listOf("мелк", "белк", "куниц", "норк", "горноста"))
                )
            ),
            DichotomousStep(
                id = "track_pattern",
                question = "Рисунок цепочки следов?",
                options = listOf(
                    DichotomousOption("track_straight", "Ровная строчка «след в след»", "Волк, лисица, рысь", listOf("строчк", "цепочк", "волк", "лис", "рысь")),
                    DichotomousOption("track_paired", "Двойные или «буквой Т» прыжки", "Заяц, белка, куница, горностай", listOf("двухчетк", "прыж", "заяц", "белк", "куниц")),
                    DichotomousOption("track_heavy", "Широкий шаг, погрызы или рытвины рядом", "Медведь, кабан, лось, бобр", listOf("погрыз", "рытвин", "медвед", "кабан", "лось", "бобр"))
                )
            )
        )

        DichotomousDomain.REPTILES -> listOf(
            DichotomousStep(
                id = "reptile_body",
                question = "Общий облик животного (наблюдая с безопасной дистанции)?",
                options = listOf(
                    DichotomousOption("reptile_snake", "Змея (без ног, вытянутое тело)", "Гадюка, уж, полоз, щитомордник, медянка", listOf("зме", "гадюк", "уж", "полоз", "щитоморд", "медянк")),
                    DichotomousOption("reptile_lizard", "Ящерица (с лапами или ломким хвостом)", "Прыткая, живородящая ящерица, веретеница", listOf("ящериц", "веретениц", "лап", "хвост")),
                    DichotomousOption("reptile_turtle", "Черепаха (панцирь)", "Болотная, дальневосточная черепаха", listOf("черепах", "панцир"))
                )
            ),
            DichotomousStep(
                id = "reptile_pattern",
                question = "Характерный рисунок на голове или спине?",
                options = listOf(
                    DichotomousOption("reptile_zigzag", "Зигзаг на спине или тёмная окраска, треугольная голова", "Гадюка обыкновенная, степная, щитомордник", listOf("зигзаг", "гадюк", "ядовит", "щитоморд", "вертикальн")),
                    DichotomousOption("reptile_yellow_ears", "Яркие жёлтые/оранжевые пятна по бокам головы", "Обыкновенный уж", listOf("желт", "оранжев", "пятн", "уж")),
                    DichotomousOption("reptile_plain", "Пятнистый, полосатый или однотонный без зигзага", "Водяной уж, медянка, полоз, ящерица", listOf("водян", "медянк", "полоз", "ящериц", "шахмат"))
                )
            ),
            DichotomousStep(
                id = "reptile_habitat",
                question = "Где встречено животное?",
                options = listOf(
                    DichotomousOption("reptile_wet", "У воды, на болоте, во влажном лесу", "Уж, гадюка обыкновенная, болотная черепаха", listOf("вод", "болот", "влажн", "берег", "уж", "гадюк")),
                    DichotomousOption("reptile_dry", "Сухая степь, каменистый склон, прогретая поляна", "Степная гадюка, щитомордник, полоз, прыткая ящерица", listOf("степ", "камен", "сух", "полян", "щитоморд", "полоз"))
                )
            )
        )
    }

    /**
     * Evaluates selected dichotomous key options against the catalog entries for the chosen domain.
     */
    fun evaluate(
        entries: List<KnowledgeEntry>,
        domain: DichotomousDomain,
        selectedOptionIds: List<String>,
        region: KnowledgeRegion? = null,
        limit: Int = 8
    ): List<DichotomousCandidate> {
        val steps = stepsFor(domain)
        val selectedByStep = steps.mapNotNull { step ->
            step.options.firstOrNull { it.id in selectedOptionIds }
        }
        if (selectedByStep.isEmpty()) return emptyList()

        val safetyCap = if (domain == DichotomousDomain.FUNGI || domain == DichotomousDomain.REPTILES) 85 else 92
        val domainEntries = entries.filter { entry ->
            !entry.article.isArchived && (
                entry.article.category == domain.category ||
                    (domain == DichotomousDomain.TRACKS && entry.article.category == KnowledgeCategory.MAMMALS)
                )
        }

        return domainEntries.mapNotNull { entry ->
            // Each field (including each known alias) is independent. A phrase
            // split between fields is not a match; subject tags are not trait evidence.
            val fields = buildList {
                add(entry.article.title)
                add(entry.article.scientificName.orEmpty())
                addAll(entry.article.synonyms)
                add(entry.article.summary)
                add(entry.article.body)
                add(entry.article.regionalNotes)
                add(entry.article.seasonalNotes)
            }.map { normalizeKnowledgeSearchText(it).split(' ').filter(String::isNotEmpty) }
            var matchedSteps = 0
            val matchedKeywords = mutableListOf<String>()
            selectedByStep.forEach { opt ->
                val hits = opt.keywords.filter { kw -> fields.any { matchesDichotomousKeyword(it, kw) } }
                if (hits.isNotEmpty()) {
                    matchedSteps++
                    matchedKeywords.addAll(hits)
                }
            }
            if (matchedSteps == 0) return@mapNotNull null

            val baseScore = (matchedSteps * 100) / steps.size
            val keywordBonus = (matchedKeywords.distinct().size * 4).coerceAtMost(16)
            val regionBonus = if (region != null && region in entry.article.regions) 6 else 0
            val exactCategoryBonus = if (entry.article.category == domain.category) 5 else 0
            val confidence = (baseScore + keywordBonus + regionBonus + exactCategoryBonus).coerceIn(18, safetyCap)

            DichotomousCandidate(
                entry = entry,
                matchedSteps = matchedSteps,
                totalSteps = steps.size,
                matchedKeywords = matchedKeywords.distinct().take(6),
                confidencePercent = confidence
            )
        }.sortedWith(
            compareByDescending<DichotomousCandidate> { it.matchedSteps }
                .thenByDescending { it.confidencePercent }
                .thenByDescending { !it.entry.article.imageAssetPath.isNullOrBlank() }
                .thenBy { it.entry.article.title }
        ).take(limit)
    }

    /**
     * Lexical candidate search only, not a confirmed trait or species identification.
     * Short roots (up to three characters) require a whole token. Longer roots
     * use word-start matching; multi-word keywords stay within one text field.
     */
    internal fun matchesDichotomousKeyword(tokens: List<String>, keyword: String): Boolean {
        val words = normalizeKnowledgeSearchText(keyword).split(' ').filter(String::isNotEmpty)
        if (words.isEmpty() || tokens.size < words.size) return false
        return (0..(tokens.size - words.size)).any { start ->
            words.indices.all { offset ->
                val word = words[offset]
                val token = tokens[start + offset]
                if (offset == words.lastIndex && word.length >= 4) token.startsWith(word) else token == word
            }
        }
    }
}

// ============================================================================
// Stage 4B: On-Device Offline Species Vision Classifier Contract (LiteRT / PAD)
// ============================================================================

data class VisionPrediction(
    val articleId: String,
    val scientificName: String?,
    val confidencePercent: Int,
    val safetyDisclaimerRequired: Boolean
)

sealed interface VisionClassificationResult {
    data class Ready(
        val predictions: List<VisionPrediction>,
        val modelVersion: String
    ) : VisionClassificationResult

    data class Unavailable(val reason: String) : VisionClassificationResult
}

interface OfflineSpeciesVisionClassifier {
    val isModelInstalled: Boolean
    val modelVersion: String
    suspend fun classify(
        imageBytes: ByteArray,
        hintCategory: KnowledgeCategory? = null
    ): VisionClassificationResult
}

/**
 * Safety-gated default implementation used until the optional Play Asset Delivery
 * LiteRT vision model pack is downloaded and verified on-device.
 */
object SafetyGatedUnavailableVisionClassifier : OfflineSpeciesVisionClassifier {
    override val isModelInstalled: Boolean = false
    override val modelVersion: String = "pad-vision-not-installed"

    override suspend fun classify(
        imageBytes: ByteArray,
        hintCategory: KnowledgeCategory?
    ): VisionClassificationResult = VisionClassificationResult.Unavailable(
        reason = "Офлайн-модель распознавания по фото ещё не установлена. Используйте пошаговый дихотомический ключ."
    )

    /**
     * Enforces mandatory safety disclaimers and confidence ceiling for high-risk biological categories.
     */
    fun applySafetyGate(
        rawPredictions: List<VisionPrediction>,
        category: KnowledgeCategory?
    ): List<VisionPrediction> {
        val highRisk = category in setOf(
            KnowledgeCategory.FUNGI,
            KnowledgeCategory.PLANTS,
            KnowledgeCategory.REPTILES,
            KnowledgeCategory.ARACHNIDS,
            KnowledgeCategory.INSECTS
        )
        val cap = if (highRisk) 85 else 95
        return rawPredictions.map { pred ->
            pred.copy(
                confidencePercent = pred.confidencePercent.coerceIn(1, cap),
                safetyDisclaimerRequired = highRisk || pred.safetyDisclaimerRequired
            )
        }
    }
}
