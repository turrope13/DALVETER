package ru.dikora.app.ui.screens

private const val middleVolgaIndex = "https://fish.gov.ru/dokumenty/spravochnaya-informacziya/"
private const val middleVolgaPdf = "https://fish.gov.ru/wp-content/uploads/2025/11/vk.pdf#page="
private const val middleVolgaReview = "30.12.2026"
private const val mariWaters = "Водоёмы Республики Марий Эл, подпадающие под Волжско-Каспийские бассейновые правила"
private const val chuvashWaters = "Водоёмы Чувашской Республики, подпадающие под Волжско-Каспийские бассейновые правила"
private const val middleVolgaSpring = "Общий запрет вылова, с исключением для одной береговой поплавочной или донной удочки (до двух крючков у одного гражданина) вне нерестовых участков приложения № 2. Другие запреты на виды и места сохраняются."
private const val middleVolgaCaution = "Последующие изменения и условия конкретной акватории не подтверждены; отсутствие других строк не означает разрешение."

private fun middleVolgaRule(id: String, region: ReleaseV1FishingRegion, species: Set<String>,
    water: String, period: String?, clause: String, page: Int, scope: String): ReleaseV1FishingRule =
    ReleaseV1FishingRule(id, region, species, water, period,
        "Приказ Минсельхоза № 695 от 13.10.2022, $clause. Текст ведомственной редакции от 11.03.2025 (приказ № 143) сверен $middleVolgaReview. $scope $middleVolgaCaution",
        middleVolgaIndex, null, middleVolgaPdf + page, clause)

/** Selected amateur-fishing restrictions, not a calendar of permitted fishing. */
internal val releaseV1MiddleVolgaRegionalRows = listOf(
    middleVolgaRule("mari-el-65-kuibyshev", ReleaseV1FishingRegion.MARI_EL, emptySet(),
        "Куйбышевское водохранилище и впадающие в него реки в пределах применимости к Республике Марий Эл",
        "25 апреля — 5 июня", "п. 65", 53, middleVolgaSpring),
    middleVolgaRule("mari-el-65-other-spring", ReleaseV1FishingRegion.MARI_EL, emptySet(),
        "Чебоксарское водохранилище и прочие рыбохозяйственные водоёмы Марий Эл (кроме Куйбышевского водохранилища и впадающих в него рек, для которых указан отдельный срок)",
        "10 апреля — 10 июня", "п. 65", 53, middleVolgaSpring),
    middleVolgaRule("mari-el-65-burbot", ReleaseV1FishingRegion.MARI_EL, setOf("fish-burbot"),
        mariWaters, "15 декабря — 31 января", "п. 65", 53, "Отдельный сезонный запрет вылова налима."),
    middleVolgaRule("mari-el-65-species", ReleaseV1FishingRegion.MARI_EL,
        setOf("fish-grayling", "fish-bitterling-eu"), mariWaters, null, "п. 65", 53,
        "В этой строке представлены хариус и горчак из перечня запрещённых рыб. Отдельный период не указан; это не весь перечень пункта."),
    middleVolgaRule("mari-el-65-sturgeons", ReleaseV1FishingRegion.MARI_EL,
        setOf("fish-sterlet", "fish-siberian-sturgeon", "fish-amur-sturgeon", "fish-kaluga"),
        mariWaters, null, "п. 65", 53,
        "В акте указаны осетровые виды рыб; отдельный период не указан. Привязка к карточкам не подтверждает обитание этих видов в регионе."),
    middleVolgaRule("chuvashia-83-kuibyshev", ReleaseV1FishingRegion.CHUVASHIA, emptySet(),
        "Куйбышевское водохранилище и впадающие в него реки в пределах применимости к Чувашской Республике",
        "25 апреля — 5 июня", "п. 83", 64, middleVolgaSpring),
    middleVolgaRule("chuvashia-83-other-spring", ReleaseV1FishingRegion.CHUVASHIA, emptySet(),
        "Чебоксарское водохранилище и прочие рыбохозяйственные водоёмы Чувашии (кроме Куйбышевского водохранилища и впадающих в него рек, для которых указан отдельный срок)",
        "10 апреля — 10 июня", "п. 83", 65, middleVolgaSpring),
    middleVolgaRule("chuvashia-83-sura-winter", ReleaseV1FishingRegion.CHUVASHIA, emptySet(),
        "Только участки Суры по 0,5 км выше и ниже устьев рек Чёрная, Выла и Урга; также Чёрная от устья до административной границы села Засурье, Выла от устья до административной границы села Малое Чурашево и Урга в административных границах Чувашии",
        "1 января — 15 марта", "п. 83", 64,
        "Запрет всеми способами вылова в указанных акваториях, не на всей реке Сура. Точные границы участков определены координатами в п. 83 на страницах 64–65 PDF."),
    middleVolgaRule("chuvashia-83-burbot", ReleaseV1FishingRegion.CHUVASHIA, setOf("fish-burbot"),
        chuvashWaters, "15 декабря — 31 января", "п. 83", 65, "Отдельный сезонный запрет вылова налима."),
    middleVolgaRule("chuvashia-83-trout", ReleaseV1FishingRegion.CHUVASHIA, setOf("fish-trout"),
        chuvashWaters, null, "п. 83", 65, "В акте указана только пресноводная жилая форма кумжи (форели); отдельный период не указан."),
    middleVolgaRule("chuvashia-83-species", ReleaseV1FishingRegion.CHUVASHIA,
        setOf("fish-bitterling-eu", "fish-chub", "fish-common-minnow"), chuvashWaters,
        null, "п. 83", 65, "Из перечня запретных видов здесь представлены горчак, голавль и гольяны. Отдельный период не указан; это не весь перечень пункта."),
    middleVolgaRule("chuvashia-83-sterlet", ReleaseV1FishingRegion.CHUVASHIA, setOf("fish-sterlet"),
        "Только бассейн реки Сура в пределах применимости к Чувашской Республике", null, "п. 83", 65,
        "В этом положении запрет вылова стерляди относится к бассейну Суры; отдельный период не указан.")
)
