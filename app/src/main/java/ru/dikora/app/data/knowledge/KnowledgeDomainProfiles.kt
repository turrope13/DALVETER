package ru.dikora.app.data.knowledge

data class FungiDomainPassport(
    val hymenophore: String,
    val treesAndHabitat: String,
    val cutReaction: String,
    val latinFallback: String?,
    val lookalikeKeywords: List<String>
)

data class FishDomainPassport(
    val diet: String,
    val waterType: String,
    val depthLayer: String,
    val winterFishing: Boolean,
    val spawningReminder: String
)

data class MammalDomainPassport(
    val activityCycle: String,
    val winterBehavior: String,
    val encounterProtocol: String?,
    val isHighCaution: Boolean
)

enum class DomainQuickFilter(val label: String) {
    ALL("Все"),
    FISH_PREDATOR("Хищные"),
    FISH_PEACEFUL("Мирные"),
    FISH_WINTER("Зимняя ловля"),
    MAMMAL_PREDATOR("Хищники"),
    MAMMAL_UNGULATE("Копытные"),
    MAMMAL_WINTER_ACTIVE("Зимой активны"),
    FUNGI_TUBULAR("Трубчатые"),
    FUNGI_GILLED("Пластинчатые"),
    FUNGI_CAUTION("Опасные / с двойниками"),
    BIRD_PREDATOR("Хищные"),
    BIRD_WATERFOWL("Водоплавающие"),
    BIRD_MIGRATORY("Перелётные"),
    PLANT_BERRIES("Ягоды и плоды"),
    PLANT_TREES("Деревья и кустарники"),
    PLANT_CAUTION("Ядовитые / осторожность"),
    REPTILE_VENOMOUS("Ядовитые / осторожность"),
    ARTHROPOD_BITING("Кусачие / опасные")
}

fun domainQuickFiltersFor(category: KnowledgeCategory?): List<DomainQuickFilter> = when (category) {
    KnowledgeCategory.FISH -> listOf(DomainQuickFilter.ALL, DomainQuickFilter.FISH_PREDATOR, DomainQuickFilter.FISH_PEACEFUL, DomainQuickFilter.FISH_WINTER)
    KnowledgeCategory.MAMMALS -> listOf(DomainQuickFilter.ALL, DomainQuickFilter.MAMMAL_PREDATOR, DomainQuickFilter.MAMMAL_UNGULATE, DomainQuickFilter.MAMMAL_WINTER_ACTIVE)
    KnowledgeCategory.FUNGI -> listOf(DomainQuickFilter.ALL, DomainQuickFilter.FUNGI_TUBULAR, DomainQuickFilter.FUNGI_GILLED, DomainQuickFilter.FUNGI_CAUTION)
    KnowledgeCategory.BIRDS -> listOf(DomainQuickFilter.ALL, DomainQuickFilter.BIRD_PREDATOR, DomainQuickFilter.BIRD_WATERFOWL, DomainQuickFilter.BIRD_MIGRATORY)
    KnowledgeCategory.PLANTS -> listOf(DomainQuickFilter.ALL, DomainQuickFilter.PLANT_BERRIES, DomainQuickFilter.PLANT_TREES, DomainQuickFilter.PLANT_CAUTION)
    KnowledgeCategory.REPTILES -> listOf(DomainQuickFilter.ALL, DomainQuickFilter.REPTILE_VENOMOUS)
    KnowledgeCategory.INSECTS, KnowledgeCategory.ARACHNIDS -> listOf(DomainQuickFilter.ALL, DomainQuickFilter.ARTHROPOD_BITING)
    else -> emptyList()
}

fun matchesDomainQuickFilter(entry: KnowledgeEntry, filter: DomainQuickFilter): Boolean {
    if (filter == DomainQuickFilter.ALL) return true
    val a = entry.article
    val text = "${a.title} ${a.summary} ${a.body} ${a.seasonalNotes}".lowercase()
    return when (filter) {
        DomainQuickFilter.ALL -> true
        DomainQuickFilter.FISH_PREDATOR -> a.category == KnowledgeCategory.FISH && fishPassportFor(a).diet == "Хищная"
        DomainQuickFilter.FISH_PEACEFUL -> a.category == KnowledgeCategory.FISH && fishPassportFor(a).diet != "Хищная"
        DomainQuickFilter.FISH_WINTER -> a.category == KnowledgeCategory.FISH && fishPassportFor(a).winterFishing
        DomainQuickFilter.MAMMAL_PREDATOR -> a.category == KnowledgeCategory.MAMMALS &&
            Regex("(хищник|волк|медвед|рысь|лисиц|росомах|куниц|собол|горноста|выдр|барсук|тигр|леопард)").containsMatchIn(text)
        DomainQuickFilter.MAMMAL_UNGULATE -> a.category == KnowledgeCategory.MAMMALS &&
            Regex("(копытн|лось|олень|косул|кабан|изюбр|кабарг|марал|зубр|сайгак)").containsMatchIn(text)
        DomainQuickFilter.MAMMAL_WINTER_ACTIVE -> a.category == KnowledgeCategory.MAMMALS &&
            mammalPassportFor(a).winterBehavior != "Зимняя спячка"
        DomainQuickFilter.FUNGI_TUBULAR -> a.category == KnowledgeCategory.FUNGI && fungiPassportFor(a).hymenophore == "Трубчатый"
        DomainQuickFilter.FUNGI_GILLED -> a.category == KnowledgeCategory.FUNGI && fungiPassportFor(a).hymenophore == "Пластинчатый"
        DomainQuickFilter.FUNGI_CAUTION -> a.category == KnowledgeCategory.FUNGI &&
            (fungiPassportFor(a).lookalikeKeywords.isNotEmpty() || classifyKnowledgeHazard(a) == KnowledgeFieldHazard.HIGH_CAUTION)
        DomainQuickFilter.BIRD_PREDATOR -> a.category == KnowledgeCategory.BIRDS && birdPassportFor(a).diet == "Хищная"
        DomainQuickFilter.BIRD_WATERFOWL -> a.category == KnowledgeCategory.BIRDS && "водоём" in birdPassportFor(a).habitat.lowercase()
        DomainQuickFilter.BIRD_MIGRATORY -> a.category == KnowledgeCategory.BIRDS && birdPassportFor(a).migration == "Перелётная"
        DomainQuickFilter.PLANT_BERRIES -> a.category == KnowledgeCategory.PLANTS && plantPassportFor(a).lifeForm == "Ягодник / плодовое"
        DomainQuickFilter.PLANT_TREES -> a.category == KnowledgeCategory.PLANTS && plantPassportFor(a).lifeForm == "Дерево / кустарник"
        DomainQuickFilter.PLANT_CAUTION -> a.category == KnowledgeCategory.PLANTS && plantPassportFor(a).cautionFlag
        DomainQuickFilter.REPTILE_VENOMOUS -> a.category == KnowledgeCategory.REPTILES && reptileAmphibianPassportFor(a).isVenomousOrCaution
        DomainQuickFilter.ARTHROPOD_BITING -> (a.category == KnowledgeCategory.INSECTS || a.category == KnowledgeCategory.ARACHNIDS) && arthropodPassportFor(a).isBitingOrHazard
    }
}

fun fungiPassportFor(article: KnowledgeArticle): FungiDomainPassport {
    val t = "${article.title} ${article.summary} ${article.body}".lowercase()
    val hymenophore = when {
        Regex("(белый гриб|подберёзовик|подберезовик|подосиновик|маслёнок|масленок|моховик|польский гриб|желчный|сатанинск|трубчат|дубовик)").containsMatchIn(t) -> "Трубчатый"
        Regex("(ежовик|ежёвик|шипик|игольчат)").containsMatchIn(t) -> "Игольчатый"
        Regex("(строчок|сморчок|дождевик|чага|трутовик|весёлка|веселка)").containsMatchIn(t) -> "Сумчатый / пористый"
        else -> "Пластинчатый"
    }
    val trees = when {
        "лиственниц" in t -> "Лиственница"
        "сосн" in t && "берёз" in t || "берез" in t && "сосн" in t -> "Хвойно-лиственный лес"
        "сосн" in t || "ель" in t || "елов" in t || "хвойн" in t -> "Хвойный лес (сосна, ель)"
        "осин" in t -> "Осинники и смешанный лес"
        "берёз" in t || "берез" in t -> "Березняки и смешанный лес"
        "пень" in t || "пни" in t || "древесин" in t || "валеж" in t -> "Пни и валежник"
        else -> "Смешанные и лиственные леса"
    }
    val cutReaction = when {
        Regex("(синеет|посинен)").containsMatchIn(t) -> "Синеет на срезе"
        Regex("(розовеет|краснеет|порозовен)").containsMatchIn(t) -> "Розовеет/краснеет на срезе"
        Regex("(млечн[а-яёa-z]+ сок|сок на срезе)").containsMatchIn(t) -> "Выделяет млечный сок"
        Regex("(темнеет|чернеет)").containsMatchIn(t) -> "Темнеет на срезе"
        else -> "Без резкого изменения цвета"
    }
    val latin = article.scientificName?.takeIf { it.isNotBlank() } ?: when {
        "белый гриб" in t -> "Boletus edulis"
        "подберёзовик" in t || "подберезовик" in t -> "Leccinum scabrum"
        "подосиновик" in t -> "Leccinum aurantiacum"
        "польский гриб" in t -> "Imleria badia"
        "маслёнок обыкновенный" in t || "масленок обыкновенный" in t -> "Suillus luteus"
        "маслёнок зернистый" in t || "масленок зернистый" in t -> "Suillus granulatus"
        "моховик зелёный" in t || "моховик зеленый" in t -> "Xerocomus subtomentosus"
        "лисичка обыкновенная" in t || "лисичка настоящая" in t -> "Cantharellus cibarius"
        "ложная лисичка" in t -> "Hygrophoropsis aurantiaca"
        "опёнок осенний" in t || "опенок осенний" in t -> "Armillaria mellea"
        "шампиньон" in t -> "Agaricus campestris"
        "бледная поганка" in t -> "Amanita phalloides"
        "мухомор красный" in t -> "Amanita muscaria"
        "мухомор пантерный" in t -> "Amanita pantherina"
        "рыжик" in t -> "Lactarius deliciosus"
        "груздь" in t -> "Lactarius resimus"
        "сыроежка" in t -> "Russula spp."
        "свинушка" in t -> "Paxillus involutus"
        "желчный гриб" in t -> "Tylopilus felleus"
        "чага" in t -> "Inonotus obliquus"
        else -> null
    }
    val lookalikes = when {
        "белый гриб" in t || "подберёзовик" in t || "подберезовик" in t -> listOf("желчный", "сатанинск", "польский")
        "желчный" in t -> listOf("белый гриб", "подберёзовик")
        "опёнок" in t || "опенок" in t -> listOf("ложноопёнок", "ложноопенок", "галерина", "чешуйчатка")
        "ложноопёнок" in t || "ложноопенок" in t || "галерина" in t -> listOf("опёнок", "опенок")
        "лисичка" in t && "ложн" !in t -> listOf("ложная лисичка", "ежовик")
        "ложная лисичка" in t -> listOf("лисичка")
        "шампиньон" in t -> listOf("бледная поганка", "мухомор вонючий", "мухомор")
        "бледная поганка" in t || "мухомор" in t -> listOf("шампиньон", "сыроежка", "поплавок")
        "сыроежка" in t -> listOf("бледная поганка", "мухомор")
        "сморчок" in t -> listOf("строчок")
        "строчок" in t -> listOf("сморчок")
        "волнушка" in t || "рыжик" in t || "груздь" in t -> listOf("волнушка", "груздь", "рыжик", "свинушка")
        else -> emptyList()
    }
    return FungiDomainPassport(hymenophore, trees, cutReaction, latin, lookalikes)
}

fun findMushroomLookalikes(article: KnowledgeArticle, allEntries: List<KnowledgeEntry>, limit: Int = 3): List<KnowledgeEntry> {
    if (article.category != KnowledgeCategory.FUNGI) return emptyList()
    val keywords = fungiPassportFor(article).lookalikeKeywords
    if (keywords.isEmpty()) return emptyList()
    return allEntries.asSequence()
        .filter { it.article.id != article.id && it.article.category == KnowledgeCategory.FUNGI }
        .filter { !it.article.isArchived && it.article.sourceStatus != KnowledgeSourceStatus.WITHDRAWN }
        .filter { candidate ->
            val title = candidate.article.title.lowercase()
            keywords.any { kw -> kw in title }
        }
        .take(limit)
        .toList()
}

fun fishPassportFor(article: KnowledgeArticle): FishDomainPassport {
    val t = "${article.title} ${article.summary} ${article.body} ${article.seasonalNotes}".lowercase()
    val diet = when {
        Regex("(хищн|щук|судак|окун|сом|налим|жерех|таймен|ленок|хариус|форел|лосос|горбуш|кета|нерк|голец|чавыч|берш|ротан)").containsMatchIn(t) -> "Хищная"
        Regex("(голавл|язь|елец|усач|карп|сазан)").containsMatchIn(t) -> "Всеядная"
        else -> "Мирная"
    }
    val water = when {
        Regex("(горн[а-яёa-z]+ рек|быстр[а-яёa-z]+ течен|перекат|хариус|таймен|форел|ленок)").containsMatchIn(t) -> "Быстрые реки и перекаты"
        Regex("(озер|озёр|пруд|стояч|линь|карась|ротан)").containsMatchIn(t) -> "Озёра и стоячие водоёмы"
        Regex("(морск|проходн|лосос|горбуш|кета|нерк|сельдь|камбал|треск)").containsMatchIn(t) -> "Реки и прибрежные моря"
        else -> "Реки, озёра, водохранилища"
    }
    val depth = when {
        Regex("(донн|у дна|дно|лещ|налим|сом|ёрш|ерш|линь|пескар|судак|стерляд)").containsMatchIn(t) -> "Придонный слой"
        Regex("(поверхност|жерех|уклейк|голавл|чехон|верховодк)").containsMatchIn(t) -> "Поверхность и верхний слой"
        else -> "Средние слои и бровки"
    }
    val winter = Regex("(зим|подо льд|лёд|лед|налим|окун|щук|плотва|лещ|ёрш|ерш|судак|хариус|сиг|корюшк|ротан)").containsMatchIn(t)
    val spawning = when {
        Regex("(осен[а-яёa-z]+ нерест|ноябр|декабр|январ|феврал|налим|лосос|форел|сиг|таймен)").containsMatchIn(t) -> "Осенне-зимний нерест · проверьте региональные правила"
        else -> "Весенний нерест · проверьте сроки нерестового запрета"
    }
    return FishDomainPassport(diet, water, depth, winter, spawning)
}

fun mammalPassportFor(article: KnowledgeArticle): MammalDomainPassport {
    val t = "${article.title} ${article.summary} ${article.body} ${article.seasonalNotes}".lowercase()
    val activity = when {
        Regex("(ночн|летуч[а-яёa-z]+ мыш|барсук|ёж|еж|рысь|волк|бобр)").containsMatchIn(t) -> "Сумеречный и ночной"
        Regex("(белк|суслик|бурундук|пищух|сурок)").containsMatchIn(t) -> "Дневной"
        else -> "Сумеречный и круглосуточный"
    }
    val winter = when {
        Regex("(спячк|берлог|сурок|суслик|бурундук|ёж|еж|барсук|летуч[а-яёa-z]+ мыш|бурый медведь)").containsMatchIn(t) -> "Зимняя спячка"
        else -> "Активен по снегу"
    }
    val highCaution = Regex("(медвед|волк|кабан|рысь|тигр|леопард|росомах|лось)").containsMatchIn(t)
    val protocol = when {
        "медвед" in t -> "Держите дистанцию, не бегите и не смотрите в глаза; говорите спокойно и отходите назад. При угрозе — 112."
        "волк" in t || "рысь" in t || "тигр" in t -> "Сохраняйте дистанцию, не поворачивайтесь спиной, используйте голос и свет. При угрозе — 112."
        "кабан" in t || "лось" in t -> "Не подходите близко (особенно к самкам с детёнышами и в сезон гона), обойдите по дуге."
        else -> null
    }
    return MammalDomainPassport(activity, winter, protocol, highCaution)
}

private val mammalTrackPairs = listOf(
    "медвед" to "медвед",
    "волк" to "волк",
    "лисиц" to "лисиц",
    "заяц" to "заяч",
    "лось" to "лос",
    "рысь" to "рыс",
    "кабан" to "кабан",
    "бобр" to "бобр",
    "косул" to "косул",
    "белк" to "белк",
    "куниц" to "куниц",
    "выдр" to "выдр",
    "олень" to "олен"
)

fun findLinkedTrackOrMammal(article: KnowledgeArticle, allEntries: List<KnowledgeEntry>): KnowledgeEntry? {
    val targetCategory = when (article.category) {
        KnowledgeCategory.MAMMALS -> KnowledgeCategory.TRACKS
        KnowledgeCategory.TRACKS -> KnowledgeCategory.MAMMALS
        else -> return null
    }
    val titleLower = article.title.lowercase()
    val pair = mammalTrackPairs.firstOrNull { (mammalKey, trackKey) ->
        if (article.category == KnowledgeCategory.MAMMALS) mammalKey in titleLower else trackKey in titleLower
    } ?: return null
    val matchKey = if (targetCategory == KnowledgeCategory.TRACKS) pair.second else pair.first
    return allEntries.firstOrNull { candidate ->
        candidate.article.id != article.id &&
            candidate.article.category == targetCategory &&
            !candidate.article.isArchived &&
            candidate.article.sourceStatus != KnowledgeSourceStatus.WITHDRAWN &&
            matchKey in candidate.article.title.lowercase()
    }
}

fun fallbackVisualAssetForCategory(category: KnowledgeCategory): String = when (category) {
    KnowledgeCategory.FISH -> "images/fishing_hero.jpg"
    KnowledgeCategory.MAMMALS, KnowledgeCategory.TRACKS -> "images/hunting_hero.jpg"
    KnowledgeCategory.FUNGI -> "visual/bg_autumn_forest_trail.webp"
    KnowledgeCategory.PLANTS -> "visual/bg_spring_birch_forest.webp"
    KnowledgeCategory.BIRDS -> "visual/bg_taiga_lake_sunrise.webp"
    KnowledgeCategory.GEAR -> "images/gear_hero.jpg"
    KnowledgeCategory.SAFETY -> "images/safety_hero.jpg"
    KnowledgeCategory.SEASONAL -> "images/weather_hero.jpg"
    KnowledgeCategory.GUIDES, KnowledgeCategory.REGULATIONS -> "visual/bg_alpine_trail.webp"
    else -> "images/knowledge_hero.jpg"
}

data class BirdDomainPassport(
    val migration: String,
    val habitat: String,
    val diet: String
)

data class PlantDomainPassport(
    val lifeForm: String,
    val habitat: String,
    val cautionFlag: Boolean
)

fun birdPassportFor(article: KnowledgeArticle): BirdDomainPassport {
    val t = "${article.title} ${article.summary} ${article.body} ${article.seasonalNotes}".lowercase()
    val migration = when {
        Regex("(перелётн|перелетн|зимует на юге|улетает|прилетает весной|лебед|гусь|утк|журавл|ласточк|стриж|кукушк|соловей)").containsMatchIn(t) -> "Перелётная"
        Regex("(кочующ|кочёвк|кочевк|свиристел|клёст|клест|снегир)").containsMatchIn(t) -> "Кочующая"
        else -> "Оседлая / частично кочующая"
    }
    val habitat = when {
        Regex("(водоём|водоем|озер|озёр|рек|болот|утк|лебед|гусь|цапл|чайк|крачк|нырок|гагар|кулик)").containsMatchIn(t) -> "Водоёмы и болота"
        Regex("(тайг|хвойн|лес|дупл|дятел|сова|филин|глухар|тетерев|рябчик|клёст|клест)").containsMatchIn(t) -> "Леса и тайга"
        Regex("(степ|луг|поле|тундр|гор|скал)").containsMatchIn(t) -> "Открытые пространства и горы"
        else -> "Смешанные биотопы и опушки"
    }
    val diet = when {
        Regex("(хищн|орёл|орел|орлан|ястреб|сокол|канюк|лунь|коршун|сова|филин|неясыт|сыч|скопа)").containsMatchIn(t) -> "Хищная"
        Regex("(насеком|мухоловк|пеночк|славка|трясогузк|ласточк|стриж|дятел)").containsMatchIn(t) -> "Насекомоядная"
        else -> "Всеядная / растительноядная"
    }
    return BirdDomainPassport(migration, habitat, diet)
}

fun plantPassportFor(article: KnowledgeArticle): PlantDomainPassport {
    val t = "${article.title} ${article.summary} ${article.body}".lowercase()
    val lifeForm = when {
        Regex("(ягод|черник|брусник|клюкв|морошк|голубик|малин|земляник|смородин|облепих|шиповник|калин|рябин|вороний глаз|волчье лыко)").containsMatchIn(t) -> "Ягодник / плодовое"
        Regex("(дерев|сосн|ель|пихт|кедр|лиственниц|берёз|берез|дуб|осин|ольх|ива|клён|клен|кустарник|можжевельник|багульник)").containsMatchIn(t) -> "Дерево / кустарник"
        else -> "Травянистое растение"
    }
    val habitat = when {
        Regex("(болот|торфян|сыр[а-яёa-z]+ мест|клюкв|морошк|багульник)").containsMatchIn(t) -> "Болота и влажные леса"
        Regex("(тайг|хвойн|бор|сосн|ель|черник|брусник)").containsMatchIn(t) -> "Хвойные и смешанные леса"
        Regex("(луг|опушк|поле|склон|степ)").containsMatchIn(t) -> "Луга, опушки, склоны"
        else -> "Леса и прибрежные зоны"
    }
    val caution = Regex("(ядовит|опасн|ожог|борщевик|вороний глаз|волчье лыко|вех|болиголов|белена|дурман|ландыш|лютик|багульник)").containsMatchIn(t)
    return PlantDomainPassport(lifeForm, habitat, caution)
}

data class ReptileAmphibianPassport(
    val riskLabel: String,
    val habitat: String,
    val safetyProtocol: String?,
    val isVenomousOrCaution: Boolean
)

data class ArthropodPassport(
    val riskLabel: String,
    val seasonPeak: String,
    val protectionTip: String,
    val isBitingOrHazard: Boolean
)

fun reptileAmphibianPassportFor(article: KnowledgeArticle): ReptileAmphibianPassport {
    val t = "${article.title} ${article.summary} ${article.body}".lowercase()
    val venomous = Regex("(гадюк|щитомордник|гюрз|ядовит|укус змеи)").containsMatchIn(t)
    val habitat = when {
        Regex("(болот|водоём|водоем|озер|озёр|пруд|реч|лягушк|тритон|(?<![а-яёa-z])уж(?![а-яёa-z]))").containsMatchIn(t) -> "У воды, болота и сырые луга"
        Regex("(степ|сух|песч|склон|скал|ящериц|полоз)").containsMatchIn(t) -> "Сухие опушки, склоны и степи"
        else -> "Лесные поляны, вырубки, кустарник"
    }
    val protocol = if (venomous) {
        "Не приближайтесь и не пытайтесь поймать змею. При укусе звоните 112 и следуйте указаниям диспетчера."
    } else null
    return ReptileAmphibianPassport(
        riskLabel = if (venomous) "Возможна опасность · держитесь на расстоянии" else "Ядовитость не установлена · держитесь на расстоянии",
        habitat = habitat,
        safetyProtocol = protocol,
        isVenomousOrCaution = venomous
    )
}

fun findReptileLookalikes(article: KnowledgeArticle, allEntries: List<KnowledgeEntry>, limit: Int = 3): List<KnowledgeEntry> {
    if (article.category != KnowledgeCategory.REPTILES) return emptyList()
    val t = article.title.lowercase()
    val keywords = when {
        "гадюк" in t -> listOf("уж", "медянк", "щитомордник")
        "уж" in t -> listOf("гадюк", "медянк")
        "медянк" in t -> listOf("гадюк", "уж", "веретениц")
        else -> emptyList()
    }
    if (keywords.isEmpty()) return emptyList()
    return allEntries.asSequence()
        .filter { it.article.id != article.id && it.article.category == KnowledgeCategory.REPTILES }
        .filter { !it.article.isArchived && it.article.sourceStatus != KnowledgeSourceStatus.WITHDRAWN }
        .filter { candidate ->
            val ct = candidate.article.title.lowercase()
            keywords.any { kw -> kw in ct }
        }
        .take(limit)
        .toList()
}

fun arthropodPassportFor(article: KnowledgeArticle): ArthropodPassport {
    val t = "${article.title} ${article.summary} ${article.body} ${article.seasonalNotes}".lowercase()
    val isTick = "клещ" in t
    val isVenomousSpider = Regex("(каракурт|тарантул|крестовик|паук)").containsMatchIn(t) && article.category == KnowledgeCategory.ARACHNIDS
    val isBiting = isTick || Regex("(оса|шершен|пчел|шмел|слепен|комар|мошк|гнус|овод|каракурт|ядовит|укус|жало)").containsMatchIn(t)
    val riskLabel = when {
        isTick -> "Переносчик инфекций · обязателен осмотр"
        isBiting -> "Возможен укус / аллергическая реакция"
        isVenomousSpider -> "Осторожность · не брать в руки"
        else -> "Низкий риск"
    }
    val peak = when {
        isTick -> "Весна – осень (пик: май–июнь)"
        Regex("(лето|июн|июл|август)").containsMatchIn(t) -> "Тёплый сезон (июнь–август)"
        else -> "Тёплое время года"
    }
    val tip = when {
        isTick -> "Закрытая одежда, репеллент/акарицид и осмотр каждые 2 часа. При присасывании обратитесь в медучреждение."
        isBiting -> "Используйте репеллент и москитную сетку; при резкой аллергической реакции вызывайте 112."
        else -> "Наблюдайте на дистанции, не разрушайте гнёзда и укрытия."
    }
    return ArthropodPassport(riskLabel, peak, tip, isBiting)
}
