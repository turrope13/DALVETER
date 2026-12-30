package ru.dikora.app.ui.screens

private const val upperKamaIndex = "https://fish.gov.ru/dokumenty/spravochnaya-informacziya/"
private const val upperKamaPdf = "https://fish.gov.ru/wp-content/uploads/2025/11/vk.pdf#page="
private const val upperKamaReview = "30.12.2026"
private const val kirovWaters = "Водоёмы Кировской области в зоне Волжско-Каспийских правил (п. 2.2 исключает бассейн Северной Двины)"
private const val permWaters = "Водоёмы Пермского края, подпадающие под Волжско-Каспийские бассейновые правила"
private const val upperKamaSeason = "Запрет вылова, с исключением для одной поплавочной либо донной удочки с берега (до двух крючков у одного гражданина) вне нерестовых участков приложения № 2. Другие запреты на виды и места сохраняются."
private const val upperKamaCaution = "Последующие изменения и условия конкретной акватории не подтверждены; отсутствие других строк не означает разрешение."

private fun upperKamaRule(id: String, region: ReleaseV1FishingRegion, species: Set<String>,
    water: String, period: String?, clause: String, page: Int, scope: String): ReleaseV1FishingRule =
    ReleaseV1FishingRule(id, region, species, water, period,
        "Приказ Минсельхоза № 695 от 13.10.2022, $clause. Текст ведомственной редакции от 11.03.2025 (приказ № 143) сверен $upperKamaReview. $scope $upperKamaCaution",
        upperKamaIndex, null, upperKamaPdf + page, clause)

/** Selected amateur-fishing prohibitions; ice-dependent dates are not estimated. */
internal val releaseV1UpperKamaRegionalRows = listOf(
    upperKamaRule("kirov-113-spring", ReleaseV1FishingRegion.KIROV, emptySet(),
        kirovWaters, "С распаления льда — 10 июня", "п. 113", 84,
        "$upperKamaSeason В акте начало зависит от распаления льда; календарная дата не установлена."),
    upperKamaRule("kirov-113-burbot", ReleaseV1FishingRegion.KIROV, setOf("fish-burbot"),
        kirovWaters, "15 декабря — 15 февраля", "п. 113", 84, "Отдельный сезонный запрет вылова налима."),
    upperKamaRule("kirov-113-winter", ReleaseV1FishingRegion.KIROV, emptySet(),
        "Только зимовальные ямы Кировской области из приложения № 6 Волжско-Каспийских правил",
        "1 октября — 1 мая", "п. 113", 84, "Запрет вылова на перечисленных зимовальных ямах, не на всех водоёмах."),
    upperKamaRule("kirov-113-sterlet-vyatka", ReleaseV1FishingRegion.KIROV, setOf("fish-sterlet"),
        "Только бассейн реки Вятка в административных границах Кировской области",
        "1 ноября — 14 апреля", "п. 113", 84, "Отдельный сезонный запрет вылова стерляди в указанном бассейне."),
    upperKamaRule("kirov-113-sterlet-kama", ReleaseV1FishingRegion.KIROV, setOf("fish-sterlet"),
        "Только верховья реки Камы в пределах применимости к Кировской области",
        null, "п. 113", 84, "Отдельный запрет вылова стерляди в верховьях Камы; период в этом положении не указан."),
    upperKamaRule("kirov-113-species", ReleaseV1FishingRegion.KIROV, setOf("fish-grayling", "fish-salmon", "fish-nelma"),
        kirovWaters, null, "п. 113", 84,
        "Здесь представлены хариус, атлантический лосось и нельма из перечня запретных видов. Отдельный период не указан; это не весь перечень пункта."),
    upperKamaRule("kirov-113-trout", ReleaseV1FishingRegion.KIROV, setOf("fish-trout"),
        kirovWaters, null, "п. 113", 84, "В акте указана только пресноводная жилая форма кумжи (форели); отдельный период не указан."),
    upperKamaRule("kirov-113-pyzhyan", ReleaseV1FishingRegion.KIROV, setOf("fish-whitefish"),
        kirovWaters, null, "п. 113", 84,
        "В акте указан сиг-пыжьян, не все рыбы семейства сиговых; отдельный период не указан."),
    upperKamaRule("perm-86-dams", ReleaseV1FishingRegion.PERM, emptySet(),
        "Нижние бьефы Камской и Воткинской ГЭС: менее 2 км от каждой плотины в пределах применимости к Пермскому краю",
        null, "п. 86", 66, "Запрет вылова в указанных зонах; отдельный период не указан."),
    upperKamaRule("perm-86-votkinsk", ReleaseV1FishingRegion.PERM, emptySet(),
        "Воткинское водохранилище в пределах применимости к Пермскому краю",
        "1 мая — 10 июня", "п. 86", 67, "$upperKamaSeason Начало текста пункта на стр. 66 PDF."),
    upperKamaRule("perm-86-kama", ReleaseV1FishingRegion.PERM, emptySet(),
        "Камское водохранилище в пределах применимости к Пермскому краю",
        "5 мая — 15 июня", "п. 86", 67, "$upperKamaSeason Начало текста пункта на стр. 66 PDF."),
    upperKamaRule("perm-86-other", ReleaseV1FishingRegion.PERM, emptySet(),
        "$permWaters; прочие водные объекты, кроме Камского и Воткинского водохранилищ",
        "15 апреля — 15 июня", "п. 86", 67, "$upperKamaSeason Начало текста пункта на стр. 66 PDF."),
    upperKamaRule("perm-86-trout", ReleaseV1FishingRegion.PERM, setOf("fish-trout"),
        permWaters, null, "п. 86", 67, "В акте указана только пресноводная жилая форма кумжи (форели); отдельный период не указан."),
    upperKamaRule("perm-86-taimen", ReleaseV1FishingRegion.PERM, setOf("fish-siberian-taimen"),
        permWaters, null, "п. 86", 67, "Таймень внесён в перечень запрещённых видов; отдельный период не указан."),
    upperKamaRule("perm-86-sterlet", ReleaseV1FishingRegion.PERM, setOf("fish-sterlet"),
        permWaters, null, "п. 86", 67, "Запрет вылова стерляди указан для всех водоёмов региона в сфере действия правил; отдельный период не указан."),
    upperKamaRule("perm-86-grayling", ReleaseV1FishingRegion.PERM, setOf("fish-grayling"),
        "Только реки в окрестностях города Перми, как указано в п. 86",
        null, "п. 86", 67,
        "Запрет вылова хариуса относится к этим рекам; не распространять его на весь край. Точные пространственные пределы понятия «окрестности» в этом пункте не приведены; отдельный период не указан.")
)
