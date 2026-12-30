package ru.dikora.app.ui.screens

private const val kamaLegalIndex = "https://fish.gov.ru/dokumenty/spravochnaya-informacziya/"
private const val kamaLegalPdf = "https://fish.gov.ru/wp-content/uploads/2025/11/vk.pdf#page="
private const val kamaReviewDate = "30.12.2026"
private const val bashkirWaters = "Водоёмы Республики Башкортостан, подпадающие под Волжско-Каспийские бассейновые правила"
private const val udmurtWaters = "Водоёмы Удмуртской Республики, подпадающие под Волжско-Каспийские бассейновые правила"
private const val springRestriction = "Запрет вылова всех видов, с исключением для одной поплавочной либо донной удочки с берега (до двух крючков у одного гражданина) вне нерестовых участков приложения № 2."
private const val kamaCaution = "Последующие изменения и условия конкретной акватории не подтверждены; отсутствие других строк не означает разрешение."

private fun kamaLegalRule(id: String, region: ReleaseV1FishingRegion, species: Set<String>,
    water: String, period: String?, clause: String, page: Int, scope: String): ReleaseV1FishingRule =
    ReleaseV1FishingRule(id, region, species, water, period,
        "Приказ Минсельхоза № 695 от 13.10.2022, $clause. Текст ведомственной редакции от 11.03.2025 (приказ № 143) сверен $kamaReviewDate. $scope $kamaCaution",
        kamaLegalIndex, null, kamaLegalPdf + page, clause)

/** Selected restrictions, not a calendar of legal eligibility or distribution of fish. */
internal val releaseV1KamaRegionalRows = listOf(
    kamaLegalRule("bashkortostan-50-belaya", ReleaseV1FishingRegion.BASHKORTOSTAN, emptySet(),
        "Два участка реки Белая: от Юлдузовского водозабора Илишевского района до границы деревни Ангасяк (Дюртюлинский район); от границы села Красный Яр до границы Бачурино (Уфимский район)",
        null, "п. 50", 43, "Запрет вылова именно на этих двух отрезках, с административными границами названных населённых пунктов; отдельный период не указан."),
    kamaLegalRule("bashkortostan-50-spring", ReleaseV1FishingRegion.BASHKORTOSTAN, emptySet(),
        "$bashkirWaters; п. 50 особо называет Павловское и Нижнекамское водохранилища и впадающие реки",
        "25 апреля — 5 июня", "п. 50", 43, "$springRestriction Другие ограничения и запреты для конкретных мест и видов сохраняются."),
    kamaLegalRule("bashkortostan-50-winter", ReleaseV1FishingRegion.BASHKORTOSTAN, emptySet(),
        "Только зимовальные ямы Башкортостана, перечисленные в приложении № 6",
        "1 октября — 1 мая", "п. 50", 43, "Запрет вылова на определённых зимовальных ямах, не на всех водоёмах."),
    kamaLegalRule("bashkortostan-50-species", ReleaseV1FishingRegion.BASHKORTOSTAN,
        setOf("fish-siberian-taimen", "fish-grayling", "fish-sterlet"), bashkirWaters,
        null, "п. 50", 43, "В этой строке представлены таймень, хариус и стерлядь из перечня запрещённых видов. Отдельный период не указан; это не весь перечень пункта."),
    kamaLegalRule("bashkortostan-50-trout", ReleaseV1FishingRegion.BASHKORTOSTAN, setOf("fish-trout"),
        bashkirWaters, null, "п. 50", 43, "В акте указана только пресноводная жилая форма кумжи (форели); отдельный период не указан."),
    kamaLegalRule("bashkortostan-50-sig", ReleaseV1FishingRegion.BASHKORTOSTAN, setOf("fish-whitefish"),
        "Только озеро Банное в Республике Башкортостан", null, "п. 50", 43,
        "В акте указан сиг в озере Банное, не все рыбы семейства сиговых; отдельный период не указан."),
    kamaLegalRule("udmurtia-77-spring", ReleaseV1FishingRegion.UDMURTIA, emptySet(),
        "Нижнекамское водохранилище и впадающие в него реки в пределах применимости к Удмуртской Республике",
        "25 апреля — 5 июня", "п. 77", 61, "$springRestriction Не распространять этот срок на все водоёмы Удмуртии."),
    kamaLegalRule("udmurtia-77-sturgeons", ReleaseV1FishingRegion.UDMURTIA,
        setOf("fish-sterlet", "fish-siberian-sturgeon", "fish-amur-sturgeon"),
        udmurtWaters, null, "п. 77", 61,
        "В акте указаны осетровые виды рыб; отдельный период не указан. Привязка к карточкам не подтверждает обитание этих видов в регионе."),
    kamaLegalRule("udmurtia-77-trout", ReleaseV1FishingRegion.UDMURTIA, setOf("fish-trout"),
        udmurtWaters, null, "п. 77", 61, "В акте указана только пресноводная жилая форма кумжи (форели); отдельный период не указан."),
    kamaLegalRule("udmurtia-77-taimen", ReleaseV1FishingRegion.UDMURTIA, setOf("fish-siberian-taimen"),
        udmurtWaters, null, "п. 77", 61, "Таймень внесён в перечень запрещённых видов; отдельный период не указан.")
)
