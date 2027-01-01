package ru.dikora.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import ru.dikora.app.ui.theme.DikoraAssetImage
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dikora.app.data.weather.WeatherUiState
import ru.dikora.app.data.weather.GpsWeatherPresentation
import ru.dikora.app.ui.theme.DalveterEditorialCard
import ru.dikora.app.ui.theme.DalveterNoticeCard
import ru.dikora.app.ui.theme.DalveterRadius
import ru.dikora.app.ui.theme.DalveterSectionHeader
import ru.dikora.app.ui.theme.DalveterSpacing
import ru.dikora.app.ui.theme.DalveterStatusChip
import ru.dikora.app.ui.theme.DalveterStroke
import ru.dikora.app.ui.theme.rememberDalveterSurfaces

internal enum class ReleaseV2NewsScope { FEDERAL, REGIONAL }
internal enum class ReleaseV2NewsPriority(val rank: Int) { RULES(3), SERVICE(2), ADVISORY(1) }
internal enum class ReleaseV2NewsKind(val label: String) {
    NOTICE("Сообщение ведомства"), REPORT("Отчёт ведомства"), SAFETY("Справочное предупреждение"),
    PROPOSAL("Проект · не действующая норма")
}

internal data class ReleaseV2OfficialNews(
    val id: String,
    val publishedOn: String,
    val category: String,
    val title: String,
    val summary: String,
    val source: String,
    val url: String,
    val scope: ReleaseV2NewsScope,
    val priority: ReleaseV2NewsPriority,
    val regionIds: Set<String> = emptySet(),
    val illustrationId: String = id,
    val checkedOn: String = RELEASE_V2_NEWS_CHECKED,
    val kind: ReleaseV2NewsKind = ReleaseV2NewsKind.NOTICE,
) {
    init {
        require((scope == ReleaseV2NewsScope.FEDERAL) == regionIds.isEmpty())
    }
}

internal const val RELEASE_V2_NEWS_CHECKED = "2026-12-29"
internal const val RELEASE_V2_NEWS_PRIOR_EDITION = "2026-12-31"
internal const val RELEASE_V2_NEWS_EDITION = "2027-01-01"

/** Fixed editorial snapshot, not an exhaustive news feed or current legal determination. */
internal val releaseV2OfficialNews = listOf(
    ReleaseV2OfficialNews(
        "astrakhan-checks", "2026-12-24", "Охота · Астраханская область",
        "Проверка соблюдения правил охоты",
        "В Володарском районе прошли совместные проверки соблюдения правил охоты и документов. Это сообщение о контроле, а не новый нормативный акт.",
        "Росгвардия", "https://30.rosguard.gov.ru/News/Article/v-oxotnichix-ugodyax-volodarskogo-rajona-proshli-rejdy-rosgvardii-i-sluzhby-prirodopolzovaniya",
        ReleaseV2NewsScope.REGIONAL, ReleaseV2NewsPriority.ADVISORY, setOf("RU-AST"),
    ),
    ReleaseV2OfficialNews(
        "digital-atlas", "2026-12-23", "Рыбалка · Справочные сервисы",
        "Цифровые правила рыболовства",
        "Ведомство сообщило об оцифровке правил в 14 регионах. На 2027 год запланировано расширение ещё на 20 регионов; данные атласа не встроены в DALVETER.",
        "Росрыболовство", "https://fish.gov.ru/news/2026/12/23/itogi-goda-pochti-100-rossijskogo-vylova-fiksiruetsya-v-elektronnom-vide/",
        ReleaseV2NewsScope.FEDERAL, ReleaseV2NewsPriority.SERVICE, checkedOn = RELEASE_V2_NEWS_PRIOR_EDITION,
    ),
    ReleaseV2OfficialNews(
        "moscow-oblast-waterways", "2026-12-08", "Рыбалка · Московская область",
        "Проверки состояния водоёмов",
        "Ведомство сообщило об обращениях жителей по состоянию рек Подмосковья и соблюдению правил. Поручено провести проверки; изложенные в обращениях факты ещё не подтверждены. Это не новый нормативный акт.",
        "Росрыболовство", "https://fish.gov.ru/territorialnye-upravleniya/2026/12/08/rukovoditel-moskovsko-okskogo-territorialnogo-upravleniya-provel-lichnyj-priem-grazhdan-v-priemnoj-prezidenta-rossijskoj-federaczii/",
        ReleaseV2NewsScope.REGIONAL, ReleaseV2NewsPriority.ADVISORY, setOf("RU-MOS"),
        illustrationId = "astrakhan-checks", checkedOn = RELEASE_V2_NEWS_PRIOR_EDITION,
    ),
    ReleaseV2OfficialNews(
        "far-east-rules", "2026-12-03", "Рыбалка · Дальний Восток",
        "Изменения правил рыболовства",
        "Ведомство сообщило об утверждённых изменениях, вступающих в силу поэтапно с 11 декабря 2026 года и 1 марта 2027 года. Перед выездом уточняйте действующий акт и конкретный водоём.",
        "Росрыболовство", "https://fish.gov.ru/news/2026/12/03/bolshe-vozmozhnostej-dlya-rybakov-pri-sohranenii-rybnyh-zapasov/",
        // Only the recreational regions explicitly named by the source, not a guessed whole basin.
        ReleaseV2NewsScope.REGIONAL, ReleaseV2NewsPriority.RULES, setOf("RU-PRI", "RU-KHA", "RU-SAK"),
        checkedOn = RELEASE_V2_NEWS_PRIOR_EDITION,
    ),
    ReleaseV2OfficialNews(
        "hunt-legal-education", "2026-11-09", "Охота · Правовая справка",
        "Ответственность за незаконную охоту",
        "Прокуратура Татарстана опубликовала разъяснение законодательства об охотничьих ресурсах и ответственности за нарушения. Это разъяснение, а не полный перечень актуальных правил.",
        "Прокуратура Республики Татарстан", "https://epp.genproc.gov.ru/ru/proc_16/activity/legal-education/explain/e8716762/",
        ReleaseV2NewsScope.REGIONAL, ReleaseV2NewsPriority.ADVISORY, setOf("RU-TA"), checkedOn = RELEASE_V2_NEWS_PRIOR_EDITION,
    ),
    ReleaseV2OfficialNews(
        "winter-travel-road-report", "2026-12-24", "Туризм · Дороги",
        "Отчёт об обновлении дорог к зимнему отдыху",
        "Минтранс подвёл итоги ремонта подъездов к местам зимнего туризма в ряде субъектов. Это отчёт о работах за год, а не сведения о текущем состоянии дороги.",
        "Минтранс России", "https://mintrans.gov.ru/press-center/news/13252",
        ReleaseV2NewsScope.FEDERAL, ReleaseV2NewsPriority.ADVISORY,
        illustrationId = "astrakhan-checks", checkedOn = RELEASE_V2_NEWS_EDITION, kind = ReleaseV2NewsKind.REPORT,
    ),
    ReleaseV2OfficialNews(
        "north-ossetia-fishing-signs", "2026-12-16", "Рыбалка · Северная Осетия",
        "Информация о правилах у водоёмов Северной Осетии",
        "Территориальная рыбоохрана сообщила об установке информационных знаков в местах отдыха и любительской рыбалки. Сообщение не меняет действующие правила и не подтверждает разрешение на улов.",
        "Северо-Кавказское управление Росрыболовства", "https://sktu.fish.gov.ru/press/regionalnye-novosti/pravila-na-vidu-anshlagi-o-rezhime-rybolovstva-poyavilis-na-vodoemakh/",
        ReleaseV2NewsScope.REGIONAL, ReleaseV2NewsPriority.ADVISORY, setOf("RU-SE"),
        illustrationId = "digital-atlas", checkedOn = RELEASE_V2_NEWS_EDITION,
    ),
    ReleaseV2OfficialNews(
        "kaliningrad-fishing-control", "2026-12-04", "Рыбалка · Калининградская область",
        "Отчёт рыбоохраны о проверках в Калининградской области",
        "Рыбоохрана сообщила о результатах региональных проверок. Это сведения о контроле на дату публикации, а не изменение норм рыболовства.",
        "Росрыболовство", "https://fish.gov.ru/territorialnye-upravleniya/2026/12/04/obnaruzhili-i-izyali-bolee-170-kg-ryby/",
        ReleaseV2NewsScope.REGIONAL, ReleaseV2NewsPriority.ADVISORY, setOf("RU-KGD"),
        illustrationId = "digital-atlas", checkedOn = RELEASE_V2_NEWS_EDITION, kind = ReleaseV2NewsKind.REPORT,
    ),
    ReleaseV2OfficialNews(
        "irkutsk-ice-crossings", "2026-12-18", "Туризм · Иркутская область",
        "Проверка ледовых переправ",
        "Транспортная прокуратура сообщила о проверке ледовых переправ в Иркутской области. Доступ к несанкционированным переправам ограничивали на дату сообщения; текущую обстановку проверяйте отдельно.",
        "Восточно-Сибирская транспортная прокуратура", "https://epp.genproc.gov.ru/ru/vstp/mass-media/news/regional/e8768443/",
        ReleaseV2NewsScope.REGIONAL, ReleaseV2NewsPriority.ADVISORY, setOf("RU-IRK"),
        illustrationId = "astrakhan-checks", checkedOn = RELEASE_V2_NEWS_EDITION, kind = ReleaseV2NewsKind.SAFETY,
    ),
    ReleaseV2OfficialNews(
        "amur-water-safety-proposal", "2026-12-11", "Безопасность · Амурская область",
        "Проект об ответственности за безопасность детей на воде",
        "Прокуратура Амурской области сообщила о рассмотрении законопроекта в первом чтении. Предлагаемые нормы не следует считать вступившими в силу.",
        "Прокуратура Амурской области", "https://epp.genproc.gov.ru/ru/proc_28/mass-media/news/regional/e8759341/",
        ReleaseV2NewsScope.REGIONAL, ReleaseV2NewsPriority.ADVISORY, setOf("RU-AMU"),
        illustrationId = "astrakhan-checks", checkedOn = RELEASE_V2_NEWS_EDITION, kind = ReleaseV2NewsKind.PROPOSAL,
    ),
    ReleaseV2OfficialNews(
        "kalmykia-winter-family-safety", "2026-12-02", "Туризм · Калмыкия",
        "Безопасность семейного зимнего отдыха",
        "Уполномоченный по правам ребёнка в Калмыкии опубликовал памятку для родителей о рисках катания с горок после регионального мониторинга. Это общая рекомендация, не оценка безопасности конкретного места.",
        "Уполномоченный по правам ребёнка", "https://deti.gov.ru/Press-Centr/region-news/25900",
        ReleaseV2NewsScope.REGIONAL, ReleaseV2NewsPriority.ADVISORY, setOf("RU-KL"),
        illustrationId = "astrakhan-checks", checkedOn = RELEASE_V2_NEWS_EDITION, kind = ReleaseV2NewsKind.SAFETY,
    ),
    ReleaseV2OfficialNews(
        "lena-pillars-winter-access", "2026-12-08", "Туризм · Якутия",
        "Зимний режим посещения Ленских столбов",
        "Парк сообщил об открытии тропы в местности Лабыдьа в ограниченном режиме. На дату сообщения требовались разрешение и инструктаж; актуальные условия посещения уточняйте у администрации.",
        "Национальный парк «Ленские столбы»", "https://lena-pillars.ru/press/news/6496/",
        ReleaseV2NewsScope.REGIONAL, ReleaseV2NewsPriority.ADVISORY, setOf("RU-SA"),
        illustrationId = "astrakhan-checks", checkedOn = RELEASE_V2_NEWS_EDITION,
    ),
    ReleaseV2OfficialNews(
        "baikal-park-winter-routes", "2026-12-07", "Туризм · Бурятия",
        "Изменение режима посещения Забайкальского нацпарка",
        "Администрация сообщила о смягчении ограничений, введённых из-за активности медведей. Два маршрута оставались закрытыми на дату сообщения; текущую доступность уточняйте у парка.",
        "ФГБУ «Заповедное Подлеморье»", "https://zapovednoe-podlemorye.ru/press/news/4571/",
        ReleaseV2NewsScope.REGIONAL, ReleaseV2NewsPriority.ADVISORY, setOf("RU-BU"),
        illustrationId = "astrakhan-checks", checkedOn = RELEASE_V2_NEWS_EDITION, kind = ReleaseV2NewsKind.SAFETY,
    ),
    ReleaseV2OfficialNews(
        "north-digital-fishing-proposal", "2026-12-07", "Рыбалка · Региональные сервисы",
        "Электронные сервисы организованной рыбалки",
        "В Архангельской области используется электронный журнал организаторов рыбалки, в Магаданской и Сахалинской областях его внедряют. В Мурманской области изучают оформление путёвок через Госуслуги. Это разные стадии разработки, а не новые обязанности или доступная всем услуга.",
        "Росрыболовство", "https://fish.gov.ru/news/2026/12/07/na-severe-predlozhili-rasshirit-elektronnyj-uchyot-lyubitelskogo-rybolovstva/",
        ReleaseV2NewsScope.REGIONAL, ReleaseV2NewsPriority.SERVICE, setOf("RU-ARK", "RU-MUR", "RU-MAG", "RU-SAK"),
        illustrationId = "digital-atlas", checkedOn = RELEASE_V2_NEWS_EDITION, kind = ReleaseV2NewsKind.PROPOSAL,
    ),
    ReleaseV2OfficialNews(
        "federal-fishing-compliance", "2026-08-18", "Рыбалка · Правовая справка",
        "Соблюдение правил рыболовства",
        "Росрыболовство опубликовало итоги контроля за первое полугодие и напомнило, что ограничения различаются по региону, конкретному водоёму и периоду. Это информационное сообщение, не изменение правил.",
        "Росрыболовство", "https://fish.gov.ru/news/2026/08/18/v-rossii-snizhaetsya-chislo-narushenij-v-sfere-rybolovstva/",
        ReleaseV2NewsScope.FEDERAL, ReleaseV2NewsPriority.ADVISORY, illustrationId = "far-east-rules",
        checkedOn = RELEASE_V2_NEWS_PRIOR_EDITION,
    ),
).sortedByDescending { it.publishedOn }

/** Profile-selected geography only. The originating agency's federal status is not geographic scope. */
internal fun releaseV2NewsForRegion(
    regionId: String?,
    entries: List<ReleaseV2OfficialNews> = releaseV2OfficialNews,
): List<ReleaseV2OfficialNews> = entries
    .filter { it.scope == ReleaseV2NewsScope.FEDERAL || (regionId != null && regionId in it.regionIds) }
    .sortedWith(compareBy<ReleaseV2OfficialNews> { it.scope.ordinal }
        .thenByDescending { it.priority.rank }.thenByDescending { it.publishedOn }.thenBy { it.id })

@Composable
internal fun ReleaseV2HomeScreen(
    onOpenWeather: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    openNewsUrl: ((String) -> Unit)? = null,
    onOpenPreparation: (() -> Unit)? = null,
    weatherUiState: WeatherUiState? = null,
    weatherRegionId: String? = null,
    weatherNowMs: Long = System.currentTimeMillis(),
    gpsWeather: GpsWeatherPresentation? = null,
    gpsLocating: Boolean = false,
    newsRegionId: String? = null,
    onOpenMchsNews: (() -> Unit)? = null,
) {
    val uriHandler = LocalUriHandler.current
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss
    val referenceLight = surfaces.isLight && LocalDalveterAppearanceSettings.current.basePalette in
        setOf(AppearanceBasePalette.NEUTRAL, AppearanceBasePalette.SWISS)
    val canvas = if (referenceLight) Color(0xFFFCF2EC) else surfaces.canvas
    val feed = if (referenceLight) Color(0xFFFFF8F2) else surfaces.cardElevated
    val categoryInk = if (referenceLight) Color(0xFF194B2A) else tokens.accentText
    var openErrorId by remember(newsRegionId) { mutableStateOf<String?>(null) }
    var expandedNews by rememberSaveable(newsRegionId) { mutableStateOf<String?>(null) }
    val visibleNews = remember(newsRegionId) { releaseV2NewsForRegion(newsRegionId) }
    val dense = LocalDensity.current.fontScale < 1.5f
    val editorialMeta = if (dense) MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 14.sp) else MaterialTheme.typography.bodySmall

    Column(
        modifier
            .fillMaxSize()
            .background(canvas)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = if (dense) 10.dp else DalveterSpacing.screenHorizontal, vertical = DalveterSpacing.sm)
            .testTag("release-v2-home"),
        verticalArrangement = Arrangement.spacedBy(if (dense) 6.dp else DalveterSpacing.sm),
    ) {
        Text("Главная", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black,
            color = tokens.ink, modifier = Modifier.padding(start = if (dense) 6.dp else 0.dp).semantics { heading() })

        ReleaseV104WeatherHero(onOpenWeather, weatherUiState, weatherRegionId, weatherNowMs, gpsWeather, gpsLocating)

        onOpenPreparation?.let { open -> ReleaseV104TripCard(open) }

        Column(Modifier.padding(horizontal = if (dense) 6.dp else 0.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Новости и изменения", style = if (dense) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black, color = tokens.ink,
                modifier = Modifier.semantics { heading() })
            val checkedDate = RELEASE_V2_NEWS_EDITION.split('-').reversed().joinToString(".")
            val fullSnapshot = "Подборка от $checkedDate · Встроенная подборка, не обновляется автоматически."
            if (dense) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(3.dp).height(14.dp).background(tokens.accent, RoundedCornerShape(2.dp)))
                    Text("Офлайн-подборка · $checkedDate", style = editorialMeta, color = tokens.mutedInk,
                        modifier = Modifier.weight(1f).testTag("release-v2-news-snapshot").clearAndSetSemantics { text = AnnotatedString(fullSnapshot) })
                    Text("Фото: иллюстрации", style = editorialMeta, color = tokens.mutedInk,
                        modifier = Modifier.clearAndSetSemantics { text = AnnotatedString("Фото: иллюстрации, не материалы событий") })
                }
            } else {
                Text(
                    text = fullSnapshot,
                    style = editorialMeta,
                    color = tokens.mutedInk,
                    modifier = Modifier.testTag("release-v2-news-snapshot"),
                )
                Text("Фото: иллюстрации, не материалы событий", style = if (dense) editorialMeta else MaterialTheme.typography.labelSmall, color = tokens.mutedInk)
            }
        }

        Surface(
            shape = RoundedCornerShape(DalveterRadius.card),
            color = feed,
            modifier = Modifier.fillMaxWidth().testTag("v145-news-feed"),
        ) {
            Column(Modifier.padding(start = if (dense) 14.dp else 10.dp, end = 10.dp)) {
                visibleNews.forEachIndexed { index, news ->
                    if (index > 0) HorizontalDivider(color = tokens.hairline, thickness = DalveterStroke.hairline)
                    Column(Modifier.fillMaxWidth().testTag("release-v2-news-${news.id}")) {
                        val expanded = expandedNews == news.id
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            val compact = maxWidth < 300.dp || LocalDensity.current.fontScale >= 1.5f
                            val referenceRow = dense && !compact
                            val sourceLabel = "${news.source} · ${news.publishedOn.split('-').reversed().joinToString(".")}"
                            val openSource: () -> Unit = {
                                openErrorId = if (runCatching { if (openNewsUrl != null) openNewsUrl(news.url) else uriHandler.openUri(news.url) }.isFailure) news.id else null
                            }
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = if (referenceRow) 96.dp else 48.dp)
                                    .testTag("v145-news-row-${news.id}")
                                    .clickable(role = Role.Button, onClickLabel = if (expanded) "Свернуть подробности" else "Подробнее") {
                                        expandedNews = if (expanded) null else news.id
                                    }.padding(vertical = if (dense && !compact) 3.dp else 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(if (dense && !compact) 10.dp else 10.dp),
                            ) {
                                if (!compact) DikoraAssetImage(
                                    assetPath = "images/dalveter/v145/news/${news.illustrationId}.webp",
                                    contentDescription = null,
                                    modifier = Modifier.size(84.dp).testTag("v145-news-photo-${news.id}"),
                                    shape = RoundedCornerShape(12.dp), maxEdge = 256,
                                )
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(if (dense && !compact) 1.dp else 3.dp)) {
                                    Text(if (news.scope == ReleaseV2NewsScope.FEDERAL)
                                        news.category.substringBefore(" · ").replace("Рыбалка", "Рыболовство") + " · Федеральные"
                                        else news.category.replace("Рыбалка", "Рыболовство"),
                                        style = if (dense && !compact) editorialMeta else MaterialTheme.typography.labelMedium,
                                        color = categoryInk, fontWeight = FontWeight.SemiBold)
                                    Text(news.title, style = if (dense && !compact) MaterialTheme.typography.titleSmall.copy(fontSize = 16.sp, lineHeight = 19.sp) else MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold, color = tokens.ink)
                                    if (referenceRow) {
                                        Text(sourceLabel, style = editorialMeta, color = tokens.accentText)
                                    } else {
                                        TextButton(
                                            onClick = openSource,
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                                .testTag("release-v2-news-${news.id}-source"),
                                            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                                        ) {
                                            Text("${news.source} · ${news.publishedOn.split('-').reversed().joinToString(".")}",
                                                modifier = Modifier.weight(1f), style = if (dense && !compact) editorialMeta else MaterialTheme.typography.bodySmall,
                                                color = tokens.accentText)
                                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Открыть источник",
                                                tint = tokens.accentText, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                                val chevron: @Composable () -> Unit = {
                                    Surface(shape = CircleShape, color = if (referenceLight) Color(0xFFF0E3D7) else surfaces.cardSubtle, modifier = Modifier.size(26.dp)) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.KeyboardArrowRight, contentDescription = null,
                                                tint = tokens.ink, modifier = Modifier.size(19.dp))
                                        }
                                    }
                                }
                                if (referenceRow) {
                                    Box(Modifier.size(48.dp).clickable(role = Role.Button, onClickLabel = "Открыть источник", onClick = openSource)
                                        .testTag("release-v2-news-${news.id}-source")
                                        .semantics { contentDescription = "Открыть источник: $sourceLabel" },
                                        contentAlignment = Alignment.Center) { chevron() }
                                } else chevron()
                            }
                        }
                        if (expanded) {
                            if (news.kind != ReleaseV2NewsKind.NOTICE) Text(news.kind.label, style = editorialMeta, color = tokens.accentText)
                            Text(news.summary, modifier = Modifier.padding(vertical = 4.dp)
                                .testTag("v145-news-detail-${news.id}"), style = MaterialTheme.typography.bodyMedium, color = tokens.mutedInk)
                            Text("Источник проверен ${news.checkedOn.split('-').reversed().joinToString(".")}",
                                style = editorialMeta, color = tokens.mutedInk)
                        }
                        if (openErrorId == news.id) Text(
                            "Не удалось открыть источник. Повторите попытку.",
                            modifier = Modifier.padding(vertical = 4.dp).testTag("news-source-error-${news.id}"),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }

        if (visibleNews.none { it.scope == ReleaseV2NewsScope.REGIONAL }) {
            Text(if (newsRegionId == null) "Выберите регион в настройках, чтобы видеть местные новости."
                else "Для выбранного региона в этой подборке нет местных новостей. Это не означает, что изменений нет.",
                modifier = Modifier.testTag("v190-regional-news-empty"), style = editorialMeta, color = tokens.mutedInk)
        }
        if (dense) Text("Встроенная подборка, не обновляется автоматически.", style = editorialMeta, color = tokens.mutedInk)
        DalveterNoticeCard(
            text = "Проверяйте действующие нормативные акты и ограничения для выбранного региона.",
        )
        onOpenMchsNews?.let { open ->
            Surface(
                onClick = open,
                shape = RoundedCornerShape(DalveterRadius.card),
                color = feed,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("home-open-mchs-news"),
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Лента МЧС", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold, color = tokens.ink)
                    Icon(Icons.Rounded.KeyboardArrowRight, contentDescription = null, tint = tokens.ink)
                }
            }
        }
        Spacer(Modifier.height(DalveterSpacing.xs))
    }
}
