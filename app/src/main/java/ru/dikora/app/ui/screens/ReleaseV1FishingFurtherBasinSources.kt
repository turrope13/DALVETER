package ru.dikora.app.ui.screens

private const val northRegistry = "https://sztu.fish.gov.ru/organizaciya-i-regulirovanie-rybolovstva/normativnye-pravovye-akty/"
private const val northPrimary = "https://fish.gov.ru/wp-content/uploads/2025/11/severnye.pdf#page="
private const val volgaPrimary = "https://fish.gov.ru/wp-content/uploads/2025/11/vk.pdf#page="
private const val samara2026 = "https://samara.fish.gov.ru/press/regionalnye-novosti/v-samarskoy-oblasti-vveli-zapret-na-lovlyu-ryby-do-10-iyunya/"
private const val samara2025 = "https://samara.fish.gov.ru/press/regionalnye-novosti/v-otdele-rybookhrany-po-samarskoy-oblasti-proshlo-soveshchanie-s-lichnym-sostavom-/"
private const val tatarstan2026 = "https://samara.fish.gov.ru/press/regionalnye-novosti/v-gorode-naberezhnye-chelny-respubliki-tatarstan-sostoyalas-proverka-gotovnosti-sil-i-sredstv-rybookh/"
private const val winterPeriod = "1 октября — до распаления льда"

private fun northRule(id: String, region: ReleaseV1FishingRegion, water: String, period: String,
    clause: String, page: Int, scope: String): ReleaseV1FishingRule =
    ReleaseV1FishingRule(id, region, emptySet(), water, period,
        "Приказ Минсельхоза № 292 от 13.05.2021, $clause (сверена опубликованная редакция от 04.07.2023, указанный срок действия до 01.09.2027). $scope Проверьте последующие изменения и условия конкретного участка.",
        northRegistry, null, northPrimary + page, clause)

private fun middleVolgaRule(id: String, region: ReleaseV1FishingRegion, ids: Set<String>, water: String,
    period: String, clause: String, page: Int, source: String, published: String, scope: String): ReleaseV1FishingRule =
    ReleaseV1FishingRule(id, region, ids, water, period,
        "Приказ Минсельхоза № 695 от 13.10.2022, $clause (сверена опубликованная редакция от 11.03.2025). $scope Проверьте последующие изменения и условия конкретного участка.",
        source, published, volgaPrimary + page, clause)

/** Selected geographic/seasonal restrictions; neither completeness nor permission is inferred. */
internal val releaseV1FurtherBasinRows = listOf(
    northRule("arkhangelsk-68.4-winter", ReleaseV1FishingRegion.ARKHANGELSK,
        "Только зимовальные ямы Северной Двины и Вычегды по приложению № 4",
        winterPeriod, "п. 68.4", 64, "Ограничение на перечисленных зимовальных ямах; дата распаления льда зависит от фактических условий."),
    northRule("komi-71.5-winter", ReleaseV1FishingRegion.KOMI,
        "Только зимовальные ямы Вычегды по приложению № 5",
        winterPeriod, "п. 71.5", 70, "Ограничение на перечисленных зимовальных ямах; дата распаления льда зависит от фактических условий."),
    northRule("komi-71.6-winter", ReleaseV1FishingRegion.KOMI,
        "Только зимовальные ямы Печоры по приложению № 6",
        winterPeriod, "п. 71.6", 70, "Ограничение на перечисленных зимовальных ямах; дата распаления льда зависит от фактических условий."),
    northRule("komi-71.1a-spawn", ReleaseV1FishingRegion.KOMI,
        "Только нерестовые участки леща жилой формы в бассейнах Вычегды и Лузы по приложению № 10",
        "20 мая — 20 июня", "п. 71.1 а", 70, "Территориальное ограничение вылова, не только леща; исключения указаны в приказе."),
    northRule("komi-71.1b-spawn", ReleaseV1FishingRegion.KOMI,
        "Только нерестовые участки леща жилой формы в бассейнах Мезени и Печоры по приложению № 10",
        "10 июня — 10 июля", "п. 71.1 б", 70, "Территориальное ограничение вылова, не только леща; исключения указаны в приказе."),
    northRule("karelia-70.1-keret", ReleaseV1FishingRegion.KARELIA,
        "Река Кереть и проточные озёра", "1 мая — 31 октября", "п. 70.1", 64,
        "Ограничение любительского рыболовства только на этих акваториях."),
    northRule("karelia-70.3-lakes", ReleaseV1FishingRegion.KARELIA,
        "Озёра Варацкое и Заборное", "20 апреля — 30 ноября", "п. 70.3", 64,
        "Ограничение любительского рыболовства только на этих акваториях."),
    northRule("karelia-70.4-lakes", ReleaseV1FishingRegion.KARELIA,
        "Озёра Поньгома и Вокшезеро бассейна Поньгомы", "1 октября — 31 октября", "п. 70.4", 64,
        "Ограничение любительского рыболовства только на этих акваториях."),
    middleVolgaRule("samara-142-spawn", ReleaseV1FishingRegion.SAMARA, emptySet(),
        "Рыбохозяйственные водоёмы Самарской области по Волжско-Каспийским правилам, включая Куйбышевское водохранилище с впадающими реками",
        "20 апреля — 10 июня", "п. 142", 102, samara2026, "22.05.2026",
        "Территориальное ограничение вылова; исключения указаны в приказе."),
    middleVolgaRule("samara-142-burbot", ReleaseV1FishingRegion.SAMARA, setOf("fish-burbot"),
        "Саратовское водохранилище в границах Самарской области", "15 декабря — 15 февраля",
        "п. 142", 102, samara2025, "02.12.2025", "Ограничение вылова налима только на указанном участке."),
    middleVolgaRule("tatarstan-74-spawn", ReleaseV1FishingRegion.TATARSTAN, emptySet(),
        "Куйбышевское и Нижнекамское водохранилища и впадающие реки в границах Республики Татарстан",
        "25 апреля — 5 июня", "п. 74", 59, tatarstan2026, "22.04.2026",
        "Территориальное ограничение вылова; исключения указаны в приказе.")
)
