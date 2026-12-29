package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.knowledge.KnowledgeArticle
import ru.dikora.app.data.knowledge.KnowledgeCategory

internal enum class ReleaseV1FishingRegion(val label: String) {
    OTHER("Другой регион / не выбран"), MOSCOW("Москва и Московская область"),
    MURMANSK("Мурманская область"), SAKHALIN("Сахалинская область"),
    BELGOROD("Белгородская область"), BRYANSK("Брянская область"), VLADIMIR("Владимирская область"),
    VOLOGDA("Вологодская область"), IVANOVO("Ивановская область"), KALUGA("Калужская область"),
    KOSTROMA("Костромская область"), KURSK("Курская область"), NIZHNY("Нижегородская область"),
    OREL("Орловская область"), RYAZAN("Рязанская область"), SMOLENSK("Смоленская область"),
    TAMBOV("Тамбовская область"), TVER("Тверская область"), TULA("Тульская область"), YAROSLAVL("Ярославская область"),
    ASTRAKHAN("Астраханская область"), KALMYKIA("Республика Калмыкия"), CASPIAN("Каспийское море")
}
internal data class ReleaseV1FishingSource(val label: String, val url: String)
private const val fishingIndex = "https://fish.gov.ru/dokumenty/spravochnaya-informacziya/"
private const val fishingTerritories = "https://fish.gov.ru/territorialnye-upravleniya/"
private const val fishingGuide = "https://fish.gov.ru/main-news/2026/04/24/edem-na-rybalku-kak-bystro-podgotovitsya/"
private const val moscowSource = "https://moktu.fish.gov.ru/activities/rybookhrana/vnimanie-nerest/gorod-moskva-i-moskovskaya-oblast/"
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
        "В памятке отмечено сезонное ограничение вылова.", moscowSource, null),
    ReleaseV1FishingRule("moscow-other", ReleaseV1FishingRegion.MOSCOW, emptySet(),
        "Прочие рыбохозяйственные водоёмы региона", "1 апреля — 10 июня",
        "Нерестовые ограничения зависят от места и снасти; исключения указаны в официальной памятке.", moscowSource, null),
    ReleaseV1FishingRule("moscow-winter", ReleaseV1FishingRegion.MOSCOW, emptySet(),
        "Зимовальные ямы из приложения № 6 бассейновых правил", "1 октября — 30 апреля",
        "В памятке указан запрет вылова на перечисленных участках.", moscowSource, null),
    ReleaseV1FishingRule("moscow-burbot", ReleaseV1FishingRegion.MOSCOW, setOf("fish-burbot"),
        "Рыбохозяйственные водоёмы региона", "15 декабря — 15 января",
        "В памятке указан отдельный запрет на вылов налима.", moscowSource, null),
    ReleaseV1FishingRule("moscow-sterlet", ReleaseV1FishingRegion.MOSCOW, setOf("fish-sterlet"),
        "Рыбохозяйственные водоёмы региона", null,
        "Стерлядь включена ведомством в перечень запрещённых к вылову видов. Числовой период в этой строке не указан.", moscowSource, null),
    ReleaseV1FishingRule("moscow-trout", ReleaseV1FishingRegion.MOSCOW, setOf("fish-trout"),
        "Рыбохозяйственные водоёмы региона", null,
        "Памятка указывает запрет на вылов жилой пресноводной формы кумжи; форму рыбы и действующую редакцию нужно уточнить.", moscowSource, null),
    ReleaseV1FishingRule("murmansk-67.1", ReleaseV1FishingRegion.MURMANSK, emptySet(),
        "Притоки озёр и водохранилищ, а также предустьевые зоны в пределах 250 м (п. 67.1)", "1 сентября — 30 ноября",
        "Ведомство сообщает об ограничении любительского вылова всех видов в указанной зоне.", murmanskSource, "07.10.2026"),
    ReleaseV1FishingRule("murmansk-67.8", ReleaseV1FishingRegion.MURMANSK, setOf("fish-whitefish", "fish-trout"),
        "Княжегубское водохранилище (п. 67.8)", "1 сентября — 31 октября",
        "Ведомство сообщает о сезонном запрете для сигов и кумжи; это не полный список видов и участков.", murmanskSource, "07.10.2026"),
    ReleaseV1FishingRule("sakhalin-590", ReleaseV1FishingRegion.SAKHALIN, setOf("fish-pink-salmon"),
        "Восточно-Сахалинская подзона", null,
        "Приказ № 590 от 07.09.2026 меняет правила вылова горбуши. Обновления вступают в силу 11.12.2026 и 01.03.2027, а конкретный срок для вида требует проверки применимого пункта.", sakhalinSource, "02.12.2026")
) + releaseV1MoscowRegionalRows + releaseV1VolgaOrderRows
internal fun releaseV1FishingRulesFor(articleId: String, region: ReleaseV1FishingRegion): List<ReleaseV1FishingRule> =
    releaseV1FishingRuleRows.filter { it.region == region && (it.articleIds.isEmpty() || articleId in it.articleIds) }

@Composable
internal fun ReleaseV1FishingRules(article: KnowledgeArticle) {
    if (article.category != KnowledgeCategory.FISH || article.isArchived) return
    var region by remember(article.id) { mutableStateOf(ReleaseV1FishingRegion.OTHER) }
    var choosing by remember(article.id) { mutableStateOf(false) }
    var showBasins by remember(article.id) { mutableStateOf(false) }
    var openError by remember(article.id) { mutableStateOf(false) }
    val uri = LocalUriHandler.current
    fun open(url: String) { openError = runCatching { uri.openUri(url) }.isFailure }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Рыбалка: сроки и правила", style = MaterialTheme.typography.titleLarge)
        Text("Справочно. Источники просмотрены 29.12.2026. Действующая редакция и полный набор ограничений не подтверждены.", style = MaterialTheme.typography.bodyMedium)
        OutlinedButton(onClick = { choosing = true }, modifier = Modifier.fillMaxWidth()) { Text(region.label) }
        DropdownMenu(expanded = choosing, onDismissRequest = { choosing = false }) {
            ReleaseV1FishingRegion.entries.forEach { option ->
                DropdownMenuItem(text = { Text(option.label) }, onClick = { region = option; choosing = false })
            }
        }
        val rows = releaseV1FishingRulesFor(article.id, region)
        if (rows.isEmpty()) Text("Сроки для выбранного вида и региона не подтверждены. Это не означает, что лов разрешён.")
        rows.forEach { row ->
            Text(row.water, style = MaterialTheme.typography.titleMedium)
            if (row.period != null) Text("Период по источнику: ${row.period}")
            Text(row.notice)
            TextButton(onClick = { open(row.sourceUrl) }) { Text("Официальный источник" + (row.publishedOn?.let { " · $it" } ?: " · дата публикации не указана")) }
            row.primarySourceUrl?.let { primary ->
                TextButton(onClick = { open(primary) }) { Text("Нормативный акт · " + row.primaryClause.orEmpty()) }
            }
        }
        Text("Перед выездом уточните водоём, участок, дату, вид, допустимые снасти, минимальный размер, суточную норму, особые условия и необходимость путёвки. Не проверены отдельно — не считать разрешёнными.")
        TextButton(onClick = { open(fishingGuide) }) { Text("Памятка Росрыболовства") }
        TextButton(onClick = { open(fishingTerritories) }) { Text("Территориальные управления Росрыболовства") }
        TextButton(onClick = { open(fishingIndex) }) { Text("Официальный перечень правил") }
        TextButton(onClick = { showBasins = !showBasins }) { Text(if (showBasins) "Свернуть 8 бассейнов" else "Показать 8 бассейнов") }
        if (showBasins) {
            Text("Справочные редакции на сайте ведомства от 05.11.2025. Требуется проверка последующих изменений, включая поправки 2026 года.")
            releaseV1FishingBasinSources.forEach { source -> TextButton(onClick = { open(source.url) }) { Text(source.label) } }
        }
        if (openError) Text("Не удалось открыть источник. Проверьте подключение к интернету.")
    }
}
