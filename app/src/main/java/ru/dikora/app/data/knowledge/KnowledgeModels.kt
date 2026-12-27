package ru.dikora.app.data.knowledge

import java.util.Locale

enum class KnowledgeCategory(val label: String) {
    FISH("Рыбы"), BIRDS("Птицы"), MAMMALS("Звери"), PLANTS("Растения"), TRACKS("Следы и признаки"),
    GEAR("Снаряжение"), GUIDES("Практические руководства"), SEASONAL("Сезонный календарь"),
    SAFETY("Безопасность"), REGULATIONS("Правила охоты и рыбалки"), FUNGI("Грибы"), INSECTS("Насекомые"), ARACHNIDS("Паукообразные"), AMPHIBIANS("Земноводные"), REPTILES("Пресмыкающиеся")
}

/** Category-level precautions apply regardless of the editorial status of a specific article. */
fun KnowledgeCategory.riskNotice(): String? = when (this) {
    KnowledgeCategory.FUNGI -> "Фото, сравнение и ответ ИИ не подтверждают съедобность гриба. При подозрении на отравление срочно обратись за медицинской помощью."
    KnowledgeCategory.PLANTS -> "Карточка и фото не подтверждают съедобность или безопасность растения. Не пробуй неизвестные растения и ягоды."
    KnowledgeCategory.REGULATIONS -> "Офлайн-копия может устареть. Перед выездом проверь действующие официальные нормы для конкретной территории и даты."
    KnowledgeCategory.REPTILES, KnowledgeCategory.ARACHNIDS, KnowledgeCategory.INSECTS ->
        "Не трогайте незнакомое животное для определения вида. При угрозе жизни после укуса звоните 112."
    KnowledgeCategory.SAFETY -> "Справка не заменяет экстренные службы и медицинскую помощь. При угрозе жизни или здоровью звони 112, если доступна связь."
    else -> null
}

enum class KnowledgeRegion(val label: String) {
    NORTHWEST("Северо-Запад России"), CENTRAL("Центральная Россия"), EUROPEAN_NORTH("Европейский Север"),
    VOLGA("Поволжье"), SOUTH("Юг России"), NORTH_CAUCASUS("Северный Кавказ"), URALS("Урал"),
    WEST_SIBERIA("Западная Сибирь"), EAST_SIBERIA("Восточная Сибирь"), ALTAI("Алтай"),
    SAYAN("Саяны"), TRANSBAIKAL("Забайкалье"), YAKUTIA("Якутия"), FAR_EAST("Дальний Восток"),
    PRIMORYE("Приморье"), AMUR("Приамурье"), SAKHALIN("Сахалин"), KAMCHATKA("Камчатка"),
    CHUKOTKA("Чукотка"), ARCTIC("Арктические территории")
}

enum class KnowledgeSourceStatus(val label: String) {
    REFERENCE("Справочный материал · не подтверждён как проверенный"),
    NEEDS_VERIFICATION("Требует проверки"),
    PARTIALLY_VERIFIED("Проверен частично"),
    VERIFIED("Проверен по указанным источникам"),
    OUTDATED("Устарел · требуется актуализация"),
    WITHDRAWN("Снят с публикации")
}

enum class KnowledgeMaterialType(val label: String) {
    SPECIES_PROFILE("Профиль вида"),
    IDENTIFICATION_GUIDE("Определение и признаки"),
    GEAR_GUIDE("Снаряжение"),
    PRACTICAL_GUIDE("Практическое руководство"),
    SEASONAL_OVERVIEW("Сезонный обзор"),
    SAFETY_GUIDE("Безопасность"),
    REGULATORY_GUIDE("Правила и законодательство")
}

/** A presentation classification derived from the existing V1 category; no catalog data is invented. */
fun KnowledgeCategory.materialType(): KnowledgeMaterialType = when (this) {
    KnowledgeCategory.FISH, KnowledgeCategory.BIRDS, KnowledgeCategory.MAMMALS, KnowledgeCategory.PLANTS, KnowledgeCategory.FUNGI, KnowledgeCategory.INSECTS, KnowledgeCategory.ARACHNIDS, KnowledgeCategory.AMPHIBIANS, KnowledgeCategory.REPTILES -> KnowledgeMaterialType.SPECIES_PROFILE
    KnowledgeCategory.TRACKS -> KnowledgeMaterialType.IDENTIFICATION_GUIDE
    KnowledgeCategory.GEAR -> KnowledgeMaterialType.GEAR_GUIDE
    KnowledgeCategory.GUIDES -> KnowledgeMaterialType.PRACTICAL_GUIDE
    KnowledgeCategory.SEASONAL -> KnowledgeMaterialType.SEASONAL_OVERVIEW
    KnowledgeCategory.SAFETY -> KnowledgeMaterialType.SAFETY_GUIDE
    KnowledgeCategory.REGULATIONS -> KnowledgeMaterialType.REGULATORY_GUIDE
}

enum class KnowledgeEvidenceKind(val label: String) {
    TAXONOMY("Таксономия"), RUSSIAN_OCCURRENCES("Записи присутствия в России"),
    SAFETY_GUIDANCE("Отдельные рекомендации по безопасности")
}

data class KnowledgeEvidence(val kind: KnowledgeEvidenceKind, val checkedOn: String, val sourceUrl: String)

data class KnowledgeArticle(
    val id: String,
    val title: String,
    val category: KnowledgeCategory,
    val summary: String,
    val body: String,
    val imageAssetPath: String?,
    val regionalNotes: String,
    val seasonalNotes: String,
    val sourceTitle: String,
    val sourceUrl: String?,
    val sourceStatus: KnowledgeSourceStatus,
    val verifiedAt: Long?,
    val isOfflineAvailable: Boolean,
    val catalogRevision: Int,
    val isArchived: Boolean = false,
    val regions: Set<KnowledgeRegion> = emptySet(),
    val scientificName: String? = null,
    val evidence: List<KnowledgeEvidence> = emptyList(),
    val subjects: Set<String> = emptySet(),
    val synonyms: Set<String> = emptySet(),
    val relatedIds: Set<String> = emptySet()
)

data class KnowledgeCatalog(val revision: Int, val articles: List<KnowledgeArticle>)

data class KnowledgePersonalRecord(
    val articleId: String,
    val isFavorite: Boolean = false,
    val note: String = "",
    val isSavedOffline: Boolean = false,
    val lastViewedAt: Long? = null
)

data class KnowledgeEntry(val article: KnowledgeArticle, val personal: KnowledgePersonalRecord)

sealed interface KnowledgeCatalogLoadResult {
    data class Success(val catalog: KnowledgeCatalog?) : KnowledgeCatalogLoadResult
    data class Failure(val message: String) : KnowledgeCatalogLoadResult
}

sealed interface KnowledgePersonalLoadResult {
    data class Success(val records: List<KnowledgePersonalRecord>) : KnowledgePersonalLoadResult
    data class Failure(val message: String) : KnowledgePersonalLoadResult
}

sealed interface KnowledgeLoadResult {
    data class Success(
        val entries: List<KnowledgeEntry>,
        val catalogRevision: Int,
        val personalWarning: String? = null,
        val catalogWarning: String? = null,
        /** Raw personal rows from the same read as entries, including retired article IDs. */
        val personalRecords: List<KnowledgePersonalRecord> = emptyList()
    ) : KnowledgeLoadResult
    data class Failure(val message: String) : KnowledgeLoadResult
}

sealed interface KnowledgeWriteResult {
    data object Updated : KnowledgeWriteResult
    data class Failure(val message: String) : KnowledgeWriteResult
}

private val knowledgeSearchSeparators = Regex("[^\\p{L}\\p{N}\\p{M}]+")
// Russian stress is an optional combining acute on a vowel; do not strip other diacritics (й, Latin accents).
private val knowledgeRussianStress = Regex("(?<=[аеёиоуыэюя])\u0301+")

/** Canonical Unicode and punctuation-insensitive text matching; not taxonomic identification. */
internal fun normalizeKnowledgeSearchText(value: String): String =
    java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFC)
        .lowercase(Locale.ROOT).replace('ё', 'е')
        .replace(knowledgeRussianStress, "")
        .replace(knowledgeSearchSeparators, " ").trim()

fun searchKnowledge(
    entries: List<KnowledgeEntry>,
    query: String = "",
    category: KnowledgeCategory? = null,
    favoritesOnly: Boolean = false,
    offlineOnly: Boolean = false,
    materialType: KnowledgeMaterialType? = null,
    regionQuery: String = "",
    seasonQuery: String = "",
    sourceStatus: KnowledgeSourceStatus? = null,
    region: KnowledgeRegion? = null,
    withPhoto: Boolean = false,
    checkCancellation: () -> Unit = {}
): List<KnowledgeEntry> {
    checkCancellation()
    require(listOf(query, regionQuery, seasonQuery).all { it.length <= 512 }) {
        "Поисковый запрос и каждый фильтр должны содержать не более 512 символов."
    }
    fun normalize(value: String) = normalizeKnowledgeSearchText(value)
    val normalized = normalizeKnowledgeSearchText(query)
    // An explicit punctuation-only query must not silently return the entire catalogue.
    if (normalized.isEmpty() && query.isNotBlank()) return emptyList()
    val terms = normalized.split(' ').filter { it.isNotBlank() }.distinct()
    val normalizedRegion = normalize(regionQuery)
    val regionTerms = normalizedRegion.split(' ').filter(String::isNotBlank).distinct()
    val normalizedSeason = normalize(seasonQuery)
    if ((regionQuery.isNotBlank() && normalizedRegion.isEmpty()) ||
        (seasonQuery.isNotBlank() && normalizedSeason.isEmpty())) return emptyList()
    val seasonMonth = knowledgeMonthNumber(normalizedSeason)
    data class Ranked(val entry: KnowledgeEntry, val normalizedTitle: String, val score: Int)
    fun score(entry: KnowledgeEntry, title: String): Int =
        rankKnowledgeText(entry, title, normalized, terms, ::normalizeKnowledgeSearchText, checkCancellation)
    checkCancellation()
    val ranked = unambiguousKnowledgeEntries(entries).asSequence()
        .onEach { checkCancellation() }
        .filter { region == null || (!it.article.isArchived && region in it.article.regions) }
        .filter { !withPhoto || !it.article.imageAssetPath.isNullOrBlank() }
        .filter { category == null || it.article.category == category }
        .filter { materialType == null || it.article.category.materialType() == materialType }
        .filter { sourceStatus == null || it.article.sourceStatus == sourceStatus }
        .filter { !favoritesOnly || it.personal.isFavorite }
        .filter { !offlineOnly || it.personal.isSavedOffline }
        .filter { normalizedRegion.isBlank() || normalize(it.article.regionalNotes).contains(normalizedRegion) ||
            it.article.subjects.any { subject ->
                val field = normalize(subject)
                regionTerms.all { term -> term in field }
            } ||
            (!it.article.isArchived && it.article.regions.any { region -> normalize(region.label).contains(normalizedRegion) }) }
        .filter {
            when {
                normalizedSeason.isBlank() -> true
                seasonMonth != null -> knowledgeSeasonMentionsMonth(it.article.seasonalNotes, seasonMonth, checkCancellation)
                else -> normalize(it.article.seasonalNotes).contains(normalizedSeason)
            }
        }
        .map { entry ->
            val title = normalize(entry.article.title)
            Ranked(entry, title, if (terms.isEmpty()) 0 else score(entry, title))
        }
        .filter { it.score >= 0 }
        .toList()
    checkCancellation()
    val ordering = compareByDescending<Ranked> { it.score }
        .thenByDescending { normalized.isNotEmpty() && it.entry.personal.isFavorite }
        .thenBy { it.entry.article.category.ordinal }
        .thenBy { it.normalizedTitle }.thenBy { it.entry.article.id }
    return ranked.sortedWith { left, right ->
        checkCancellation()
        ordering.compare(left, right)
    }.map { it.entry }
}

fun recentKnowledge(entries: List<KnowledgeEntry>, limit: Int = 10, includeArchive: Boolean = false): List<KnowledgeEntry> =
    unambiguousKnowledgeEntries(entries).asSequence()
        .filter { (includeArchive || (!it.article.isArchived && it.article.sourceStatus != KnowledgeSourceStatus.WITHDRAWN)) && (it.personal.lastViewedAt ?: 0L) > 0L }
        .sortedWith(compareByDescending<KnowledgeEntry> { it.personal.lastViewedAt }.thenBy { it.article.id })
        .take(limit.coerceIn(0, 100))
        .toList()

fun toggleKnowledgeComparison(ids: List<String>, articleId: String): List<String> = when {
    articleId in ids -> ids - articleId
    articleId.isBlank() || ids.size >= 4 -> ids
    else -> ids + articleId
}

/** A syntactically valid public HTTPS reference is not proof of editorial accuracy.
 * Disallow credentials, unusual ports and opaque/hostless URIs before exposing links. */
internal fun isSafeKnowledgeSource(value: String?): Boolean {
    if (value.isNullOrBlank() || value.length > 4096 || value.any { it.isWhitespace() || it.isISOControl() }) return false
    val uri = try { java.net.URI(value) } catch (_: java.net.URISyntaxException) { return false }
    return uri.scheme == "https" && !uri.isOpaque && !uri.host.isNullOrBlank() &&
        uri.rawUserInfo == null && (uri.port == -1 || uri.port == 443)
}

/** Read immutable bundled photo bytes in a bounded way. Do not trust a filename alone. */
internal fun matchesKnowledgePhoto(input: java.io.InputStream, expectedDigest: String): Boolean {
    if (!expectedDigest.matches(Regex("[a-f0-9]{64}"))) return false
    val digest = java.security.MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(8192)
    var size = 0
    while (true) {
        val requested = minOf(buffer.size, 500_000 - size + 1)
        val count = input.read(buffer, 0, requested)
        if (count == -1) break
        if (count !in 1..requested || count > 500_000 - size) return false
        size += count
        digest.update(buffer, 0, count)
    }
    if (size < 16) return false
    return digest.digest().joinToString("") { "%02x".format(Locale.ROOT, it.toInt() and 255) } == expectedDigest
}


/** Source scope is an editorial tag, independent of article status and network availability. */
internal enum class KnowledgeSourceFilter(val label: String) {
    ALL("Все источники"), LINK("Есть ссылка"), TAXONOMY("Таксономия"),
    RUSSIA("Присутствие в России"), SAFETY("Рекомендации по безопасности"), NONE("Без ссылок");

    fun accepts(article: KnowledgeArticle): Boolean = when (this) {
        ALL -> true
        LINK -> isSafeKnowledgeSource(article.sourceUrl) || article.evidence.any { isSafeKnowledgeSource(it.sourceUrl) }
        NONE -> !LINK.accepts(article)
        TAXONOMY -> article.hasEvidence(KnowledgeEvidenceKind.TAXONOMY)
        RUSSIA -> article.hasEvidence(KnowledgeEvidenceKind.RUSSIAN_OCCURRENCES)
        SAFETY -> article.hasEvidence(KnowledgeEvidenceKind.SAFETY_GUIDANCE)
    }

    private fun KnowledgeArticle.hasEvidence(kind: KnowledgeEvidenceKind) =
        evidence.any { it.kind == kind && isSafeKnowledgeSource(it.sourceUrl) }
}

internal fun KnowledgeArticle.sourceScopes(): List<KnowledgeEvidence> =
    evidence.filter { isSafeKnowledgeSource(it.sourceUrl) }.distinct()
        .sortedWith(compareBy<KnowledgeEvidence> { it.kind.ordinal }.thenByDescending { it.checkedOn }.thenBy { it.sourceUrl })

internal fun KnowledgeArticle.scopeSummary(): String =
    sourceScopes().map { "${it.kind.label} (${it.checkedOn})" }.distinct().joinToString(" · ")


/** Editorial references are searchable in a library, not topical facts for assistant ranking. */
internal fun KnowledgeArticle.referenceFields(): List<String> = buildList {
    add(sourceTitle)
    sourceUrl?.takeIf(::isSafeKnowledgeSource)?.let(::add)
    sourceScopes().forEach { row ->
        add(row.kind.label)
        add(row.checkedOn)
        add(row.sourceUrl)
    }
}

/** Month numbers are calendar numbers, independent of the device locale. */
private val knowledgeMonthForms = listOf(
    listOf("январь", "января", "январе", "январю", "январем"),
    listOf("февраль", "февраля", "феврале", "февралю", "февралем"),
    listOf("март", "марта", "марте", "марту", "мартом"),
    listOf("апрель", "апреля", "апреле", "апрелю", "апрелем"),
    listOf("май", "мая", "мае", "маю", "маем"),
    listOf("июнь", "июня", "июне", "июню", "июнем"),
    listOf("июль", "июля", "июле", "июлю", "июлем"),
    listOf("август", "августа", "августе", "августу", "августом"),
    listOf("сентябрь", "сентября", "сентябре", "сентябрю", "сентябрем"),
    listOf("октябрь", "октября", "октябре", "октябрю", "октябрем"),
    listOf("ноябрь", "ноября", "ноябре", "ноябрю", "ноябрем"),
    listOf("декабрь", "декабря", "декабре", "декабрю", "декабрем")
).flatMapIndexed { index, forms -> forms.map { it to index + 1 } }.toMap()

internal fun knowledgeMonthNumber(normalizedQuery: String): Int? =
    knowledgeMonthForms[normalizedQuery]

private val knowledgeSeasonWord = Regex("[\\p{L}\\p{N}\\p{M}]+")
private val knowledgeMonthDash = Regex("[\\s\\p{Z}]*[-‐‑‒–—−][\\s\\p{Z}]*")
private val knowledgeMonthSpace = Regex("[\\s\\p{Z}]+")

/**
 * Match explicit month mentions and inclusive written ranges in editorial notes.
 * Keep punctuation until after range recognition: a comma is not a range.
 * This is text retrieval, not an inference about species behaviour.
 */
internal fun knowledgeSeasonMentionsMonth(
    notes: String,
    requestedMonth: Int,
    checkCancellation: () -> Unit = {}
): Boolean {
    if (requestedMonth !in 1..12 || notes.isBlank()) return false
    checkCancellation()
    val text = java.text.Normalizer.normalize(notes, java.text.Normalizer.Form.NFC)
        .lowercase(Locale.ROOT).replace('ё', 'е')
    var previousMonth: Int? = null
    var previousEnd = 0
    var afterThrough = false
    for (word in knowledgeSeasonWord.findAll(text)) {
        checkCancellation()
        val month = knowledgeMonthNumber(word.value)
        if (month == requestedMonth) return true
        val start = previousMonth
        if (start != null) {
            val gap = text.substring(previousEnd, word.range.first)
            if (!afterThrough && word.value == "по" && knowledgeMonthSpace.matches(gap)) {
                afterThrough = true
                previousEnd = word.range.last + 1
                continue
            }
            if (month != null) {
                val isRange = if (afterThrough) knowledgeMonthSpace.matches(gap)
                    else knowledgeMonthDash.matches(gap)
                if (isRange) {
                    val span = (month - start + 12) % 12
                    val offset = (requestedMonth - start + 12) % 12
                    if (offset <= span) return true
                }
            }
        }
        previousMonth = month
        previousEnd = word.range.last + 1
        afterThrough = false
    }
    return false
}
