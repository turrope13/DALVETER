package ru.dikora.app.ui.screens

private const val caucasusFishingIndex = "https://fish.gov.ru/dokumenty/spravochnaya-informacziya/"
private const val caucasusFishingPdf = "https://fish.gov.ru/wp-content/uploads/2025/11/vk.pdf#page="
private const val caucasusFishingReview = "30.12.2026"
private const val dagestanWaters = "Водоёмы Республики Дагестан в сфере Волжско-Каспийских правил"
private const val chechnyaWaters = "Водоёмы Чеченской Республики в сфере Волжско-Каспийских правил"
private const val dagestanChannels = "Рыбоходные каналы, названные в п. 53 для Аракумских, Нижнетерских и Каракольского нерестово-выростных водоёмов; рыбоходный канал Юзбаш (юг Аграханского залива)"
private const val caucasusFishingCaution = "Последующие изменения и условия конкретной акватории не подтверждены; отсутствие других строк не означает разрешение."
private val caucasusSturgeonIds = setOf("fish-sterlet", "fish-siberian-sturgeon", "fish-amur-sturgeon", "fish-kaluga")

private fun caucasusFishingRule(id: String, region: ReleaseV1FishingRegion, species: Set<String>,
    water: String, period: String?, clause: String, page: Int, scope: String): ReleaseV1FishingRule =
    ReleaseV1FishingRule(id, region, species, water, period,
        "Приказ Минсельхоза № 695 от 13.10.2022, $clause. Текст ведомственной редакции от 11.03.2025 (приказ № 143) сверен $caucasusFishingReview. $scope $caucasusFishingCaution",
        caucasusFishingIndex, null, caucasusFishingPdf + page, clause)

/** Selected amateur-fishing prohibitions; habitat and present-day permissions are not inferred. */
internal val releaseV1CaucasusRegionalRows = listOf(
    caucasusFishingRule("dagestan-53-mouths-1km", ReleaseV1FishingRegion.DAGESTAN, emptySet(),
        "В пределах применимости к Дагестану: радиус 1 км от речных устьев, сбросов коллекторов и мест впадения каналов в Каспийское море",
        "В течение всего года", "п. 53", 44,
        "Запрет вылова в названных зонах. На отдельно перечисленных в пункте реках действует также ограничение в радиусе 2 км."),
    caucasusFishingRule("dagestan-53-mouths-2km", ReleaseV1FishingRegion.DAGESTAN, emptySet(),
        "Терек, Сулак, Самур, Подсамурок, Средняя и Кума: устья рек и зоны радиусом 2 км от них в пределах применимости к Дагестану",
        "В течение всего года", "п. 53", 44,
        "Запрет вылова относится именно к перечисленным устьям и окружающим их зонам."),
    caucasusFishingRule("dagestan-53-springs", ReleaseV1FishingRegion.DAGESTAN, emptySet(),
        "Все родниковые воды Республики Дагестан", "В течение всего года", "п. 53", 44,
        "Запрет относится к родниковым водам, а не только к отдельно выбранным источникам."),
    caucasusFishingRule("dagestan-53-rail-bridges", ReleaseV1FishingRegion.DAGESTAN, emptySet(),
        "Реки Самур и Подсамурок: на каждой из них участок от устья до ближайшего к нему железнодорожного моста",
        "В течение всего года", "п. 53", 45,
        "Запрет только на указанных отрезках рек в пределах применимости к Дагестану."),
    caucasusFishingRule("dagestan-53-coast", ReleaseV1FishingRegion.DAGESTAN, emptySet(),
        "Каспийское побережье от устья Сулака до указанной в п. 53 точки; Сулакский и Кизлярский заливы, северная часть Аграханского залива",
        "В течение всего года", "п. 53", 45,
        "Запрет на описанной в акте акватории. Точные конечные точки заданы координатами в п. 53; не переносить этот запрет на всё Каспийское море."),
    caucasusFishingRule("dagestan-53-spring", ReleaseV1FishingRegion.DAGESTAN, emptySet(),
        dagestanWaters, "15 апреля — 15 июня", "п. 53", 45,
        "Сезонный запрет вылова всех видов водных биоресурсов, без отдельного исключения для снасти в этом положении."),
    caucasusFishingRule("dagestan-53-channels-spring", ReleaseV1FishingRegion.DAGESTAN, emptySet(),
        dagestanChannels, "1 марта — 15 июня", "п. 53", 45,
        "Первый сезонный период запрета вылова в перечисленных рыбоходных каналах, не во всех водоёмах региона."),
    caucasusFishingRule("dagestan-53-channels-autumn", ReleaseV1FishingRegion.DAGESTAN, emptySet(),
        dagestanChannels, "1 ноября — 31 декабря", "п. 53", 45,
        "Второй сезонный период запрета вылова в перечисленных рыбоходных каналах."),
    caucasusFishingRule("dagestan-53-sturgeons", ReleaseV1FishingRegion.DAGESTAN, caucasusSturgeonIds,
        dagestanWaters, null, "п. 53", 45,
        "В перечне указаны осетровые виды рыб; отдельный период не указан. Привязка к карточкам не подтверждает обитание этих видов в регионе."),
    caucasusFishingRule("dagestan-53-salmon", ReleaseV1FishingRegion.DAGESTAN, setOf("fish-salmon"),
        dagestanWaters, null, "п. 53", 45,
        "Запрет в акте охватывает лососевые виды рыб, с отдельным исключением для пресноводной жилой формы кумжи. Карточка атлантического лосося отражает лишь часть этого перечня, не его обитание в регионе; отдельный период не указан."),
    caucasusFishingRule("dagestan-53-trout", ReleaseV1FishingRegion.DAGESTAN, setOf("fish-trout"),
        dagestanWaters, null, "п. 53", 45,
        "Из запрета лососевых в данном положении исключена только пресноводная жилая форма кумжи (форели); это не отменяет сезонные и территориальные запреты. Отдельный период в этом положении не указан."),
    caucasusFishingRule("chechnya-80-spring", ReleaseV1FishingRegion.CHECHNYA, emptySet(),
        chechnyaWaters, "15 апреля — 15 июня", "п. 80", 62,
        "Сезонный запрет вылова всех видов водных биоресурсов, без отдельного исключения для снасти в этом положении."),
    caucasusFishingRule("chechnya-80-sturgeons", ReleaseV1FishingRegion.CHECHNYA, caucasusSturgeonIds,
        chechnyaWaters, null, "п. 80", 62,
        "В перечне указаны осетровые виды рыб; это не весь перечень пункта. Отдельный период не указан; привязка к карточкам не подтверждает обитание этих видов в регионе.")
)
