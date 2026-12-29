package ru.dikora.app.ui.screens

private const val azovRegistry = "https://rostov.fish.gov.ru/activities/organizatsiya-rybolovstva/pravila-rybolovstva/"
private const val azovPrimary = "https://fish.gov.ru/wp-content/uploads/2025/11/ach.pdf#page="
private const val westRegistry = "https://sztu.fish.gov.ru/organizaciya-i-regulirovanie-rybolovstva/normativnye-pravovye-akty/"
private const val westPrimary = "https://fish.gov.ru/wp-content/uploads/2025/11/zapadnye.pdf#page="
private const val voronezh2026 = "https://rostov.fish.gov.ru/press/regionalnye-novosti/itogi-reydov-v-voronezhskoy-oblasti/"
private const val volgograd2026 = "https://rostov.fish.gov.ru/press/regionalnye-novosti/tsimlyanskiy-otdel-rybookhrany-napominaet-02-02-2026/"
private const val krasnodar2026 = "https://rostov.fish.gov.ru/press/regionalnye-novosti/rezultaty-meropriyatiy-provedennykh-azovo-kubanskim-otdelom-10-02-2026/"
private const val kaliningrad2026 = "https://zbtu.fish.gov.ru/press/regionalnye-novosti/s-1-marta-v-kaliningradskoy-oblasti-zapretyat-lyubitelskuyu-rybalku-na-shchuku/"
private const val voronezhWaters = "Водоёмы Азово-Черноморского бассейна в Воронежской области"
private const val volgogradWaters = "Только водоёмы бассейна Дона в Волгоградской области"
private const val krasnodarWaters = "Водоёмы Азово-Черноморского бассейна в Краснодарском крае"
private const val leningradWaters = "Водоёмы Западного рыбохозяйственного бассейна в Ленинградской области"
private const val petersburgWaters = "Водоёмы Западного рыбохозяйственного бассейна в Санкт-Петербурге"
private fun azovRule(id: String, region: ReleaseV1FishingRegion, ids: Set<String>, water: String,
    period: String, clause: String, page: Int = 85, source: String = azovRegistry, published: String? = null,
    scopeNote: String = "Запрет вылова указанного вида в установленные сроки и на указанной территории."): ReleaseV1FishingRule =
    ReleaseV1FishingRule(id, region, ids, water, period,
        "Приказ Минсельхоза № 1 от 09.01.2020, $clause (сверена опубликованная редакция от 28.07.2025). $scopeNote Проверьте последующие изменения и условия конкретного участка.",
        source, published, azovPrimary + page, clause)
private fun westRule(id: String, region: ReleaseV1FishingRegion, ids: Set<String>, water: String,
    period: String, clause: String, page: Int, source: String = westRegistry, published: String? = null,
    scopeNote: String = "Запрет вылова указанного вида в установленные сроки и на указанной территории."): ReleaseV1FishingRule =
    ReleaseV1FishingRule(id, region, ids, water, period,
        "Приказ Минсельхоза № 620 от 21.10.2020, $clause (сверена редакция от 21.09.2023). $scopeNote Проверьте последующие изменения и условия конкретного участка.",
        source, published, westPrimary + page, clause)

/** Recurring calendar wording comes from the cited regulations, not from rolling over a dated 2026 notice. */
internal val releaseV1AdditionalBasinRows = listOf(
    azovRule("voronezh-47.21-pike", ReleaseV1FishingRegion.VORONEZH, setOf("fish-pike"), voronezhWaters,
        "20 марта — 25 апреля", "п. 47.21", source = voronezh2026, published = "01.04.2026"),
    azovRule("voronezh-47.22-zander", ReleaseV1FishingRegion.VORONEZH, setOf("fish-zander"), voronezhWaters,
        "15 апреля — 8 июня", "п. 47.22"),
    azovRule("voronezh-47.13-winter", ReleaseV1FishingRegion.VORONEZH, emptySet(),
        "Только зимовальные ямы Воронежской области по приложению № 1 Азово-Черноморских правил",
        "15 ноября — 31 марта", "п. 47.13", page = 84, scopeNote = "Ограничение вылова на перечисленных зимовальных ямах, не на всех водоёмах."),
    azovRule("volgograd-47.21-pike", ReleaseV1FishingRegion.VOLGOGRAD, setOf("fish-pike"), volgogradWaters,
        "20 марта — 25 апреля", "п. 47.21", source = volgograd2026, published = "02.02.2026"),
    azovRule("volgograd-47.22-zander", ReleaseV1FishingRegion.VOLGOGRAD, setOf("fish-zander"), volgogradWaters,
        "15 апреля — 8 июня", "п. 47.22", source = volgograd2026, published = "02.02.2026"),
    azovRule("volgograd-47.13-winter", ReleaseV1FishingRegion.VOLGOGRAD, emptySet(),
        "Только зимовальные ямы Волгоградской области по приложению № 1 Азово-Черноморских правил",
        "15 ноября — 31 марта", "п. 47.13", page = 84, source = volgograd2026, published = "02.02.2026",
        scopeNote = "Ограничение вылова на перечисленных зимовальных ямах, не на всех водоёмах."),
    azovRule("krasnodar-47.21-pike", ReleaseV1FishingRegion.KRASNODAR, setOf("fish-pike"), krasnodarWaters,
        "15 января — 28 февраля (29 в високосный год)", "п. 47.21", source = krasnodar2026, published = "12.02.2026"),
    azovRule("krasnodar-47.22-zander", ReleaseV1FishingRegion.KRASNODAR, setOf("fish-zander"), krasnodarWaters,
        "15 марта — 30 апреля", "п. 47.22", scopeNote = "Этот сезонный запрет не отменяет круглогодичные запреты отдельных акваторий по п. 47.19."),
    azovRule("krasnodar-47.19-zander", ReleaseV1FishingRegion.KRASNODAR, setOf("fish-zander"),
        "Кубань ниже плотины Краснодарского гидроузла до устья, Протока и азовские лиманы Краснодарского края",
        "Круглый год", "п. 47.19", source = krasnodar2026, published = "12.02.2026", scopeNote = "Круглогодичный запрет вылова судака на указанных акваториях, включая лиманы."),
    westRule("kaliningrad-27.2.2-pike", ReleaseV1FishingRegion.KALININGRAD, setOf("fish-pike"),
        "Внутренние рыбохозяйственные водоёмы Калининградской области, в том числе Куршский и Калининградский заливы",
        "1 марта — 10 апреля", "п. 27.2.2 е", 66, kaliningrad2026, "26.02.2026", scopeNote = "Отдельный запрет любительского вылова щуки. Не смешивать с иным сроком промышленного рыболовства."),
    westRule("kaliningrad-27.2.1-salmon-season", ReleaseV1FishingRegion.KALININGRAD, setOf("fish-salmon"),
        "Только 26-й подрайон Балтийского моря", "1 сентября — 30 ноября", "п. 27.2.1", 65,
        scopeNote = "Сезонный запрет вылова атлантического лосося в подрайоне; действуют также отдельные круглогодичные запреты."),
    westRule("kaliningrad-27.2.1-salmon-mouth", ReleaseV1FishingRegion.KALININGRAD, setOf("fish-salmon"),
        "Только 26-й подрайон Балтийского моря, пояс радиусом 1 морская миля от устьев впадающих в море рек",
        "Круглый год", "п. 27.2.1", 65, scopeNote = "Круглогодичный запрет вылова атлантического лосося в указанном поясе; не считать иные места автоматически разрешёнными."),
    westRule("leningrad-28.2-pike-rivers", ReleaseV1FishingRegion.LENINGRAD, setOf("fish-pike"),
        "Реки Западного рыбохозяйственного бассейна в Ленинградской области", "10 апреля — 20 мая", "п. 28.2 а", 72),
    westRule("leningrad-28.2-pike-narva", ReleaseV1FishingRegion.LENINGRAD, setOf("fish-pike"),
        "Нарвское водохранилище в границах Ленинградской области", "10 апреля — 15 мая", "п. 28.2 а", 72),
    westRule("leningrad-28.2-pike-other", ReleaseV1FishingRegion.LENINGRAD, setOf("fish-pike"),
        "Остальные водоёмы Западного рыбохозяйственного бассейна области, кроме рек и Нарвского водохранилища", "10 апреля — 31 мая", "п. 28.2 а", 72),
    westRule("leningrad-28.2-spring-species", ReleaseV1FishingRegion.LENINGRAD, setOf("fish-zander", "fish-bream", "fish-grayling"),
        leningradWaters, "1 мая — 15 июня", "п. 28.2 б", 72),
    westRule("petersburg-28.2-pike-rivers", ReleaseV1FishingRegion.PETERSBURG, setOf("fish-pike"),
        "Реки Западного рыбохозяйственного бассейна в Санкт-Петербурге", "10 апреля — 20 мая", "п. 28.2 а", 72),
    westRule("petersburg-28.2-pike-other", ReleaseV1FishingRegion.PETERSBURG, setOf("fish-pike"),
        "Остальные водоёмы Западного рыбохозяйственного бассейна Санкт-Петербурга, кроме рек", "10 апреля — 31 мая", "п. 28.2 а", 72),
    westRule("petersburg-28.2-spring-species", ReleaseV1FishingRegion.PETERSBURG, setOf("fish-zander", "fish-bream", "fish-grayling"),
        petersburgWaters, "1 мая — 15 июня", "п. 28.2 б", 72)
)
