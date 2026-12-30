package ru.dikora.app.ui.screens

private const val easternVolgaIndex = "https://fish.gov.ru/dokumenty/spravochnaya-informacziya/"
private const val easternVolgaPdf = "https://fish.gov.ru/wp-content/uploads/2025/11/vk.pdf#page="
private const val easternVolgaReview = "30.12.2026"
private const val saratovWaters = "Водоёмы Саратовской области в зоне Волжско-Каспийских правил (п. 2.2 исключает бассейн реки Дон)"
private const val orenburgWaters = "Водоёмы Оренбургской области, подпадающие под Волжско-Каспийские бассейновые правила"
private const val saratovSeason = "Запрет вылова, с указанным в п. 145 исключением для одной береговой поплавочной или донной удочки либо спиннинга (до двух крючков у одного гражданина). Другие запреты на виды и места сохраняются."
private const val easternVolgaCaution = "Последующие изменения и условия конкретной акватории не подтверждены; отсутствие других строк не означает разрешение."
private val easternVolgaSturgeonIds = setOf("fish-sterlet", "fish-siberian-sturgeon", "fish-amur-sturgeon", "fish-kaluga")

private fun easternVolgaRule(id: String, region: ReleaseV1FishingRegion, species: Set<String>,
    water: String, period: String?, clause: String, page: Int, scope: String): ReleaseV1FishingRule =
    ReleaseV1FishingRule(id, region, species, water, period,
        "Приказ Минсельхоза № 695 от 13.10.2022, $clause. Текст ведомственной редакции от 11.03.2025 (приказ № 143) сверен $easternVolgaReview. $scope $easternVolgaCaution",
        easternVolgaIndex, null, easternVolgaPdf + page, clause)

/** Selected amateur-fishing prohibitions; no assertion of regional species presence. */
internal val releaseV1EasternVolgaRegionalRows = listOf(
    easternVolgaRule("saratov-145-dam-lower", ReleaseV1FishingRegion.SARATOV, emptySet(),
        "Ниже плотины Саратовской ГЭС по течению: расстояние менее 2 км", null, "п. 145", 103,
        "Запрет действует в указанной зоне; отдельный период не указан."),
    easternVolgaRule("saratov-145-dam-upper", ReleaseV1FishingRegion.SARATOV, emptySet(),
        "Верхний бьеф Саратовского водохранилища: менее 500 м от плотины Саратовской ГЭС", null, "п. 145", 103,
        "Запрет действует в указанной зоне; отдельный период не указан."),
    easternVolgaRule("saratov-145-volgograd-reservoir", ReleaseV1FishingRegion.SARATOV, emptySet(),
        "Волгоградское водохранилище и впадающие в него реки в пределах применимости к Саратовской области",
        "1 мая — 30 июня", "п. 145", 103, saratovSeason),
    easternVolgaRule("saratov-145-saratov-reservoir", ReleaseV1FishingRegion.SARATOV, emptySet(),
        "Саратовское водохранилище и впадающие в него реки в административных границах Саратовской области",
        "20 апреля — 10 июня", "п. 145", 103, saratovSeason),
    easternVolgaRule("saratov-145-uzen", ReleaseV1FishingRegion.SARATOV, emptySet(),
        "Реки Большой Узень и Малый Узень с притоками в пределах применимости к Саратовской области",
        "25 апреля — 25 июня", "п. 145", 103, saratovSeason),
    easternVolgaRule("saratov-145-other", ReleaseV1FishingRegion.SARATOV, emptySet(),
        "$saratovWaters; прочие водные объекты, кроме отдельно названных водохранилищ и впадающих рек, Большого и Малого Узеней с притоками",
        "20 апреля — 20 июня", "п. 145", 103, saratovSeason),
    easternVolgaRule("saratov-145-sturgeons", ReleaseV1FishingRegion.SARATOV, easternVolgaSturgeonIds,
        saratovWaters, null, "п. 145", 104,
        "В перечне указаны осетровые виды рыб; отдельный период не указан. Привязка к карточкам не подтверждает обитание этих видов в регионе."),
    easternVolgaRule("orenburg-129-spring", ReleaseV1FishingRegion.ORENBURG, emptySet(),
        orenburgWaters, "25 апреля — 10 июня", "п. 129", 95,
        "Запрет вылова, с исключением для одной береговой поплавочной или донной удочки (до двух крючков у одного гражданина). Другие запреты сохраняются, включая отдельный запрет на озёрах Светлинского района."),
    easternVolgaRule("orenburg-129-lakes", ReleaseV1FishingRegion.ORENBURG, emptySet(),
        "Только озёра Светлинского района Оренбургской области", "1 мая — 15 мая", "п. 129", 95,
        "Для этих озёр предусмотрен отдельный сезонный запрет вылова; не переносить сюда исключение общего весеннего ограничения."),
    easternVolgaRule("orenburg-129-whitefish", ReleaseV1FishingRegion.ORENBURG,
        setOf("fish-whitefish", "fish-vendace", "fish-peled", "fish-muksun", "fish-baikal-omul", "fish-tugun"),
        "Только Ириклинское водохранилище", "25 октября — 25 ноября", "п. 129", 95,
        "В акте указаны сиговые виды рыб. Связанные карточки рода Coregonus и общая карточка сигов не подтверждают обитание этих видов в водохранилище; список карточек не является полным перечнем запретных видов."),
    easternVolgaRule("orenburg-129-trout", ReleaseV1FishingRegion.ORENBURG, setOf("fish-trout"),
        orenburgWaters, null, "п. 129", 95,
        "В акте указана только пресноводная жилая форма кумжи (форели); отдельный период не указан."),
    easternVolgaRule("orenburg-129-sturgeons", ReleaseV1FishingRegion.ORENBURG, easternVolgaSturgeonIds,
        orenburgWaters, null, "п. 129", 95,
        "В перечне указаны осетровые виды рыб; отдельный период не указан. Привязка к карточкам не подтверждает обитание этих видов в регионе."),
    easternVolgaRule("orenburg-129-grayling", ReleaseV1FishingRegion.ORENBURG, setOf("fish-grayling"),
        "Только бассейны рек Урал и Самара в пределах применимости к Оренбургской области",
        null, "п. 129", 95, "В данном положении запрет на хариуса относится к указанным бассейнам; отдельный период не указан.")
)
