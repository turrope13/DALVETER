package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.knowledge.KnowledgeArticle
import ru.dikora.app.data.knowledge.KnowledgeCategory
import ru.dikora.app.data.profile.HomeRegionCatalog
import java.util.Locale

internal enum class ReleaseV1FishingRegion(val label: String) {
    OTHER("Другой регион / не выбран"), MOSCOW("Москва и Московская область"),
    MURMANSK("Мурманская область"), SAKHALIN("Сахалинская область"),
    BELGOROD("Белгородская область"), BRYANSK("Брянская область"), VLADIMIR("Владимирская область"),
    VOLOGDA("Вологодская область"), IVANOVO("Ивановская область"), KALUGA("Калужская область"),
    KOSTROMA("Костромская область"), KURSK("Курская область"), NIZHNY("Нижегородская область"),
    OREL("Орловская область"), RYAZAN("Рязанская область"), SMOLENSK("Смоленская область"),
    TAMBOV("Тамбовская область"), TVER("Тверская область"), TULA("Тульская область"), YAROSLAVL("Ярославская область"),
    ASTRAKHAN("Астраханская область"), KALMYKIA("Республика Калмыкия"), CASPIAN("Каспийское море"),
    VORONEZH("Воронежская область"), VOLGOGRAD("Волгоградская область"), KRASNODAR("Краснодарский край"),
    KALININGRAD("Калининградская область"), LENINGRAD("Ленинградская область"), PETERSBURG("Санкт-Петербург"),
    ARKHANGELSK("Архангельская область"), KOMI("Республика Коми"), KARELIA("Республика Карелия"),
    SAMARA("Самарская область"), TATARSTAN("Республика Татарстан"),
    PSKOV("Псковская область"), NOVGOROD("Новгородская область"),
    BASHKORTOSTAN("Республика Башкортостан"), UDMURTIA("Удмуртская Республика"),
    MARI_EL("Республика Марий Эл"), CHUVASHIA("Чувашская Республика — Чувашия"),
    MORDOVIA("Республика Мордовия"), PENZA("Пензенская область"),
    SARATOV("Саратовская область"), ORENBURG("Оренбургская область"),
    KIROV("Кировская область"), PERM("Пермский край"),
    DAGESTAN("Республика Дагестан"), CHECHNYA("Чеченская Республика"),
    KABARDINO_BALKARIA("Кабардино-Балкарская Республика"), NORTH_OSSETIA("Республика Северная Осетия — Алания")
}
internal data class ReleaseV1FishingSource(val label: String, val url: String)
private const val fishingIndex = "https://fish.gov.ru/dokumenty/spravochnaya-informacziya/"
private const val fishingTerritories = "https://fish.gov.ru/territorialnye-upravleniya/"
private const val fishingGuide = "https://fish.gov.ru/main-news/2026/04/24/edem-na-rybalku-kak-bystro-podgotovitsya/"
private const val moscowSource = "https://moktu.fish.gov.ru/activities/rybookhrana/vnimanie-nerest/gorod-moskva-i-moskovskaya-oblast/"
private const val moscowPrimarySource = "https://fish.gov.ru/wp-content/uploads/2025/11/vk.pdf#page=90"
private const val murmanskSource = "https://murmansk.fish.gov.ru/press/news/o-srokakh-nerestovykh-ogranicheniy-lyubitelskogo-rybolovstva-v-vodnykh-obektakh-murmanskoy-oblasti/"
private const val sakhalinSource = "https://sakhalin.fish.gov.ru/press/regionalnye-novosti/novye-pravila-rybolovstva-na-sakhaline-chto-zhdet-rybakov/"
internal val releaseV1FishingBasinSources = listOf(
    "Дальневосточный" to "dv", "Северный" to "severnye", "Азово-Черноморский" to "ach",
    "Волжско-Каспийский" to "vk", "Западный" to "zapadnye", "Западно-Сибирский" to "zs",
    "Восточно-Сибирский" to "vs", "Байкальский" to "bajkal"
).map { (label, file) -> ReleaseV1FishingSource(label, "https://fish.gov.ru/wp-content/uploads/2025/11/$file.pdf") }

/** Published official advisory, not a decision on current legal eligibility. No ALLOWED state. */
internal data class ReleaseV1FishingRule(
    val id: String, val region: ReleaseV1FishingRegion, val articleIds: Set<String>,
    val water: String, val period: String?, val notice: String, val sourceUrl: String,
    val publishedOn: String?,
    val primarySourceUrl: String? = null,
    val primaryClause: String? = null
)
private val releaseV1FishingRuleRows = listOf(
    ReleaseV1FishingRule("moscow-coolers", ReleaseV1FishingRegion.MOSCOW, emptySet(),
        "Водоёмы охлаждения Шатурской и Электрогорской ГРЭС", "22 марта — 1 июня",
        "В памятке отмечено сезонное ограничение вылова.", moscowSource, null, moscowPrimarySource, "п. 122"),
    ReleaseV1FishingRule("moscow-other", ReleaseV1FishingRegion.MOSCOW, emptySet(),
        "Прочие рыбохозяйственные водоёмы региона", "1 апреля — 10 июня",
        "Нерестовые ограничения зависят от места и снасти; исключения указаны в официальной памятке.", moscowSource, null, moscowPrimarySource, "п. 122"),
    ReleaseV1FishingRule("moscow-winter", ReleaseV1FishingRegion.MOSCOW, emptySet(),
        "Зимовальные ямы из приложения № 6 бассейновых правил", "1 октября — 30 апреля",
        "В памятке указан запрет вылова на перечисленных участках.", moscowSource, null, moscowPrimarySource, "п. 122"),
    ReleaseV1FishingRule("moscow-burbot", ReleaseV1FishingRegion.MOSCOW, setOf("fish-burbot"),
        "Рыбохозяйственные водоёмы региона", "15 декабря — 15 января",
        "В памятке указан отдельный запрет на вылов налима.", moscowSource, null, moscowPrimarySource, "п. 122"),
    ReleaseV1FishingRule("moscow-sterlet", ReleaseV1FishingRegion.MOSCOW, setOf("fish-sterlet"),
        "Рыбохозяйственные водоёмы региона", null,
        "Стерлядь включена ведомством в перечень запрещённых к вылову видов. Числовой период в этой строке не указан.", moscowSource, null, moscowPrimarySource, "п. 122"),
    ReleaseV1FishingRule("moscow-trout", ReleaseV1FishingRegion.MOSCOW, setOf("fish-trout"),
        "Рыбохозяйственные водоёмы региона", null,
        "Памятка указывает запрет на вылов жилой пресноводной формы кумжи; форму рыбы и действующую редакцию нужно уточнить.", moscowSource, null, moscowPrimarySource, "п. 122"),
    ReleaseV1FishingRule("murmansk-67.1", ReleaseV1FishingRegion.MURMANSK, emptySet(),
        "Притоки озёр и водохранилищ, а также предустьевые зоны в пределах 250 м (п. 67.1)", "1 сентября — 30 ноября",
        "Ведомство сообщает об ограничении любительского вылова всех видов в указанной зоне.", murmanskSource, "07.10.2026"),
    ReleaseV1FishingRule("murmansk-67.8", ReleaseV1FishingRegion.MURMANSK, setOf("fish-whitefish", "fish-trout"),
        "Княжегубское водохранилище (п. 67.8)", "1 сентября — 31 октября",
        "Ведомство сообщает о сезонном запрете для сигов и кумжи; это не полный список видов и участков.", murmanskSource, "07.10.2026"),
    ReleaseV1FishingRule("sakhalin-590", ReleaseV1FishingRegion.SAKHALIN, setOf("fish-pink-salmon"),
        "Восточно-Сахалинская подзона", null,
        "Приказ № 590 от 07.09.2026 меняет правила вылова горбуши. Обновления вступают в силу 11.12.2026 и 01.03.2027, а конкретный срок для вида требует проверки применимого пункта.", sakhalinSource, "02.12.2026")
) + releaseV1MoscowRegionalRows + releaseV1VolgaOrderRows + releaseV1AdditionalBasinRows + releaseV1FurtherBasinRows + releaseV1WesternRegionalRows + releaseV1KamaRegionalRows + releaseV1MiddleVolgaRegionalRows + releaseV1SuraRegionalRows + releaseV1EasternVolgaRegionalRows + releaseV1UpperKamaRegionalRows + releaseV1CaucasusRegionalRows + releaseV1CentralCaucasusRegionalRows
internal fun releaseV1FishingRulesFor(articleId: String, region: ReleaseV1FishingRegion): List<ReleaseV1FishingRule> =
    releaseV1FishingRuleRows.filter { it.region == region && (it.articleIds.isEmpty() || articleId in it.articleIds) }

internal const val RELEASE_V1_CASPIAN_PLACE_ID = "WATER-CASPIAN"
internal data class ReleaseV1FishingPlace(val id: String, val label: String)
private val caspianFishingPlace = ReleaseV1FishingPlace(RELEASE_V1_CASPIAN_PLACE_ID, "Каспийское море (водоём)")
private val fishingRegionByDirectoryId = mapOf(
    "RU-MOW" to ReleaseV1FishingRegion.MOSCOW, "RU-MOS" to ReleaseV1FishingRegion.MOSCOW,
    "RU-MUR" to ReleaseV1FishingRegion.MURMANSK, "RU-SAK" to ReleaseV1FishingRegion.SAKHALIN,
    "RU-BEL" to ReleaseV1FishingRegion.BELGOROD, "RU-BRY" to ReleaseV1FishingRegion.BRYANSK,
    "RU-VLA" to ReleaseV1FishingRegion.VLADIMIR, "RU-VLG" to ReleaseV1FishingRegion.VOLOGDA,
    "RU-IVA" to ReleaseV1FishingRegion.IVANOVO, "RU-KLU" to ReleaseV1FishingRegion.KALUGA,
    "RU-KOS" to ReleaseV1FishingRegion.KOSTROMA, "RU-KRS" to ReleaseV1FishingRegion.KURSK,
    "RU-NIZ" to ReleaseV1FishingRegion.NIZHNY, "RU-ORL" to ReleaseV1FishingRegion.OREL,
    "RU-RYA" to ReleaseV1FishingRegion.RYAZAN, "RU-SMO" to ReleaseV1FishingRegion.SMOLENSK,
    "RU-TAM" to ReleaseV1FishingRegion.TAMBOV, "RU-TVE" to ReleaseV1FishingRegion.TVER,
    "RU-TUL" to ReleaseV1FishingRegion.TULA, "RU-YAR" to ReleaseV1FishingRegion.YAROSLAVL,
    "RU-AST" to ReleaseV1FishingRegion.ASTRAKHAN, "RU-KL" to ReleaseV1FishingRegion.KALMYKIA,
    "RU-VOR" to ReleaseV1FishingRegion.VORONEZH, "RU-VGG" to ReleaseV1FishingRegion.VOLGOGRAD,
    "RU-KDA" to ReleaseV1FishingRegion.KRASNODAR, "RU-KGD" to ReleaseV1FishingRegion.KALININGRAD,
    "RU-LEN" to ReleaseV1FishingRegion.LENINGRAD, "RU-SPE" to ReleaseV1FishingRegion.PETERSBURG,
    "RU-ARK" to ReleaseV1FishingRegion.ARKHANGELSK, "RU-KO" to ReleaseV1FishingRegion.KOMI,
    "RU-KR" to ReleaseV1FishingRegion.KARELIA, "RU-SAM" to ReleaseV1FishingRegion.SAMARA,
    "RU-TA" to ReleaseV1FishingRegion.TATARSTAN,
    "RU-PSK" to ReleaseV1FishingRegion.PSKOV, "RU-NGR" to ReleaseV1FishingRegion.NOVGOROD,
    "RU-BA" to ReleaseV1FishingRegion.BASHKORTOSTAN, "RU-UD" to ReleaseV1FishingRegion.UDMURTIA,
    "RU-ME" to ReleaseV1FishingRegion.MARI_EL, "RU-CU" to ReleaseV1FishingRegion.CHUVASHIA,
    "RU-MO" to ReleaseV1FishingRegion.MORDOVIA, "RU-PNZ" to ReleaseV1FishingRegion.PENZA,
    "RU-SAR" to ReleaseV1FishingRegion.SARATOV, "RU-ORE" to ReleaseV1FishingRegion.ORENBURG,
    "RU-KIR" to ReleaseV1FishingRegion.KIROV, "RU-PER" to ReleaseV1FishingRegion.PERM,
    "RU-DA" to ReleaseV1FishingRegion.DAGESTAN, "RU-CE" to ReleaseV1FishingRegion.CHECHNYA,
    "RU-KB" to ReleaseV1FishingRegion.KABARDINO_BALKARIA, "RU-SE" to ReleaseV1FishingRegion.NORTH_OSSETIA
)
internal fun releaseV1FishingPlaces(query: String): List<ReleaseV1FishingPlace> {
    fun normalize(text: String) = text.trim().lowercase(Locale.ROOT).replace('ё', 'е')
    val options = HomeRegionCatalog.search(query).map { ReleaseV1FishingPlace(it.id, it.name) }
    return if (normalize(caspianFishingPlace.label).contains(normalize(query))) options + caspianFishingPlace else options
}
internal fun releaseV1FishingPlaceLabel(id: String?): String? =
    if (id == RELEASE_V1_CASPIAN_PLACE_ID) caspianFishingPlace.label else HomeRegionCatalog.find(id)?.name
internal fun releaseV1FishingRulesForPlace(articleId: String, placeId: String?): List<ReleaseV1FishingRule> {
    val region = if (placeId == RELEASE_V1_CASPIAN_PLACE_ID) ReleaseV1FishingRegion.CASPIAN else placeId?.let(fishingRegionByDirectoryId::get)
    return region?.let { releaseV1FishingRulesFor(articleId, it) }.orEmpty()
}

@Composable
internal fun ReleaseV1FishingRules(article: KnowledgeArticle, profileRegionId: String? = null) {
    if (article.category != KnowledgeCategory.FISH || article.isArchived) return
    var placeId by rememberSaveable(article.id, profileRegionId) { mutableStateOf(HomeRegionCatalog.find(profileRegionId)?.id) }
    var choosing by rememberSaveable(article.id) { mutableStateOf(false) }
    var query by rememberSaveable(article.id) { mutableStateOf("") }
    var placePage by rememberSaveable(article.id) { mutableStateOf(0) }
    val placeLabel = releaseV1FishingPlaceLabel(placeId)
    var showBasins by remember(article.id) { mutableStateOf(false) }
    var openError by remember(article.id) { mutableStateOf(false) }
    val uri = LocalUriHandler.current
    val focus = LocalFocusManager.current
    fun open(url: String) { openError = runCatching { uri.openUri(url) }.isFailure }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Рыбалка: сроки и правила", modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        Text("Справочно. Источники просмотрены 29.12.2026. Действующая редакция и полный набор ограничений не подтверждены.", style = MaterialTheme.typography.bodyMedium)
        OutlinedButton(onClick = { query = ""; placePage = 0; choosing = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v1-fishing-place-open")) { Text(placeLabel ?: "Выбрать регион или водоём") }
        if (choosing) {
            val options = remember(query) { releaseV1FishingPlaces(query) }
            val pageSize = 8
            val pageCount = ((options.size + pageSize - 1) / pageSize).coerceAtLeast(1)
            val visiblePage = placePage.coerceIn(0, pageCount - 1)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it.take(100); placePage = 0 },
                label = { Text("Поиск региона или водоёма") }, singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("v1-fishing-place-search")
            )
            if (options.isEmpty()) Text("Регион не найден")
            else {
                options.drop(visiblePage * pageSize).take(pageSize).forEach { option ->
                    TextButton(
                        onClick = { focus.clearFocus(force = true); placeId = option.id; choosing = false; openError = false },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v1-fishing-place-${option.id}")
                    ) { Text(option.label) }
                }
                if (pageCount > 1) {
                    Text("Страница ${visiblePage + 1} из $pageCount", modifier = Modifier.testTag("v1-fishing-place-page"))
                    TextButton(enabled = visiblePage > 0, onClick = { focus.clearFocus(force = true); placePage = visiblePage - 1 }, modifier = Modifier.heightIn(min = 48.dp).testTag("v1-fishing-place-prev")) { Text("Предыдущая страница") }
                    TextButton(enabled = visiblePage + 1 < pageCount, onClick = { focus.clearFocus(force = true); placePage = visiblePage + 1 }, modifier = Modifier.heightIn(min = 48.dp).testTag("v1-fishing-place-next")) { Text("Следующая страница") }
                }
            }
            TextButton(onClick = { focus.clearFocus(force = true); choosing = false }, modifier = Modifier.heightIn(min = 48.dp).testTag("v1-fishing-place-close")) { Text("Закрыть выбор") }
        }
        val rows = remember(article.id, placeId) { releaseV1FishingRulesForPlace(article.id, placeId) }
        if (placeLabel == null) {
            Text("Сначала выберите территорию. Даты не определяются по ареалу рыб.")
        } else if (rows.isEmpty()) {
            Text("Сроки для выбранного вида и региона не подтверждены. Это не означает, что лов разрешён.")
        }
        if (placeLabel != null) TextButton(onClick = { placeId = null; openError = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Сбросить выбор") }
        rows.forEach { row ->
            Text(row.water, style = MaterialTheme.typography.titleMedium)
            if (row.period != null) Text("Период по источнику: ${row.period}")
            Text(row.notice)
            TextButton(onClick = { open(row.sourceUrl) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Официальный источник" + (row.publishedOn?.let { " · $it" } ?: " · дата публикации не указана")) }
            row.primarySourceUrl?.let { primary ->
                TextButton(onClick = { open(primary) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Нормативный акт · " + row.primaryClause.orEmpty()) }
            }
        }
        Text("Перед выездом уточните водоём, участок, дату, вид, допустимые снасти, минимальный размер, суточную норму, особые условия и необходимость путёвки. Не проверены отдельно — не считать разрешёнными.")
        TextButton(onClick = { open(fishingGuide) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Памятка Росрыболовства") }
        TextButton(onClick = { open(fishingTerritories) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Территориальные управления Росрыболовства") }
        TextButton(onClick = { open(fishingIndex) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Официальный перечень правил") }
        TextButton(onClick = { showBasins = !showBasins }, modifier = Modifier.heightIn(min = 48.dp)) { Text(if (showBasins) "Свернуть 8 бассейнов" else "Показать 8 бассейнов") }
        if (showBasins) {
            Text("Справочные редакции на сайте ведомства от 05.11.2025. Требуется проверка последующих изменений, включая поправки 2026 года.")
            releaseV1FishingBasinSources.forEach { source -> TextButton(onClick = { open(source.url) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(source.label) } }
        }
        if (openError) Text("Не удалось открыть источник. Проверьте подключение к интернету.")
    }
}

internal enum class RegionalFishingReferenceState {
    HAS_SPECIES_NOTICE,
    REGION_GENERAL_ONLY,
    NO_REGIONAL_NOTICE,
}

internal fun regionalFishingSpeciesReferenceState(
    articleId: String,
    placeId: String?,
): RegionalFishingReferenceState {
    val rows = releaseV1FishingRulesForPlace(articleId, placeId)
    if (rows.isEmpty()) return RegionalFishingReferenceState.NO_REGIONAL_NOTICE
    return if (rows.any { articleId in it.articleIds }) {
        RegionalFishingReferenceState.HAS_SPECIES_NOTICE
    } else {
        RegionalFishingReferenceState.REGION_GENERAL_ONLY
    }
}

internal fun prioritizeRegionalFishingReferences(
    entries: List<ru.dikora.app.data.knowledge.KnowledgeEntry>,
    placeId: String?,
    checkCancellation: () -> Unit = {},
): List<ru.dikora.app.data.knowledge.KnowledgeEntry> {
    if (placeId.isNullOrBlank()) return entries
    val withSpeciesNotice = mutableListOf<ru.dikora.app.data.knowledge.KnowledgeEntry>()
    val others = mutableListOf<ru.dikora.app.data.knowledge.KnowledgeEntry>()
    for (entry in entries) {
        checkCancellation()
        if (regionalFishingSpeciesReferenceState(entry.article.id, placeId) == RegionalFishingReferenceState.HAS_SPECIES_NOTICE) {
            withSpeciesNotice += entry
        } else {
            others += entry
        }
    }
    return withSpeciesNotice + others
}
