package ru.dikora.app.ui.screens

private const val suraLegalIndex = "https://fish.gov.ru/dokumenty/spravochnaya-informacziya/"
private const val suraLegalPdf = "https://fish.gov.ru/wp-content/uploads/2025/11/vk.pdf#page="
private const val suraReview = "30.12.2026"
private const val mordoviaWaters = "Водоёмы Республики Мордовия, подпадающие под Волжско-Каспийские бассейновые правила"
private const val penzaWaters = "Водоёмы Пензенской области, подпадающие под Волжско-Каспийские бассейновые правила"
private const val suraSeason = "Запрет вылова, с исключением для одной поплавочной либо донной удочки с берега (до двух крючков у одного гражданина) вне нерестовых участков приложения № 2. Другие запреты на виды и места сохраняются."
private const val suraCaution = "Последующие изменения и условия конкретной акватории не подтверждены; отсутствие других строк не означает разрешение."

private fun suraRule(id: String, region: ReleaseV1FishingRegion, species: Set<String>,
    water: String, period: String?, clause: String, page: Int, scope: String): ReleaseV1FishingRule =
    ReleaseV1FishingRule(id, region, species, water, period,
        "Приказ Минсельхоза № 695 от 13.10.2022, $clause. Текст ведомственной редакции от 11.03.2025 (приказ № 143) сверен $suraReview. $scope $suraCaution",
        suraLegalIndex, null, suraLegalPdf + page, clause)

/** Selected amateur-fishing prohibitions with documented spatial limits. */
internal val releaseV1SuraRegionalRows = listOf(
    suraRule("mordovia-68-lake", ReleaseV1FishingRegion.MORDOVIA, emptySet(),
        "Только озеро Светлое (Темниковский район Республики Мордовия)", null, "п. 68", 55,
        "В акте указан запрет вылова на этом озере; отдельный период не указан."),
    suraRule("mordovia-68-urkat", ReleaseV1FishingRegion.MORDOVIA, emptySet(),
        "Река Уркат: 0,5 км вверх от устья; река Мокша: по 0,5 км вверх и вниз от устья Урката",
        null, "п. 68", 55,
        "Запрет касается указанных акваторий. Точные пространственные границы описаны координатами в п. 68; отдельный период не указан."),
    suraRule("mordovia-68-sivin", ReleaseV1FishingRegion.MORDOVIA, emptySet(),
        "Мокша в месте впадения Сивини, по 0,5 км вверх и вниз по Мокше (Краснослободский район)",
        null, "п. 68", 55,
        "Запрет только на указанном участке Мокши, границы которого описаны координатами в п. 68; отдельный период не указан."),
    suraRule("mordovia-68-bridge", ReleaseV1FishingRegion.MORDOVIA, emptySet(),
        "Указанный в п. 68 участок Мокши в Краснослободском районе: 300 м ниже и 500 м выше моста",
        null, "п. 68", 55,
        "Нельзя переносить запрет на любой мост. Конкретный участок определяется координатами из п. 68; отдельный период не указан."),
    suraRule("mordovia-68-spring", ReleaseV1FishingRegion.MORDOVIA, emptySet(),
        mordoviaWaters, "15 апреля — 15 июня", "п. 68", 56, suraSeason),
    suraRule("mordovia-68-species", ReleaseV1FishingRegion.MORDOVIA,
        setOf("fish-sterlet", "fish-asp"), mordoviaWaters, null, "п. 68", 56,
        "Здесь представлены стерлядь и жерех из перечня запретных видов. Отдельный период не указан; это не весь перечень пункта."),
    suraRule("penza-135-upper", ReleaseV1FishingRegion.PENZA, emptySet(),
        "Сурское (Пензенское) водохранилище: верхний бьеф, от плотины гидроузла до административной границы села Камайка",
        null, "п. 135", 98, "Запрет вылова на указанном отрезке; отдельный период не указан."),
    suraRule("penza-135-lower", ReleaseV1FishingRegion.PENZA, emptySet(),
        "Нижний бьеф гидроузла Сурского водохранилища, 1 км от плотины",
        null, "п. 135", 98, "Запрет вылова в указанной зоне ниже гидроузла; отдельный период не указан."),
    suraRule("penza-136-spring", ReleaseV1FishingRegion.PENZA, emptySet(),
        penzaWaters, "15 апреля — 15 июня", "п. 136", 98,
        "$suraSeason Текст пункта продолжается на стр. 99 PDF."),
    suraRule("penza-136-sterlet", ReleaseV1FishingRegion.PENZA, setOf("fish-sterlet"),
        penzaWaters, null, "п. 136", 99,
        "Стерлядь включена в перечень запретных видов. Отдельный период не указан; это не весь перечень пункта.")
)
