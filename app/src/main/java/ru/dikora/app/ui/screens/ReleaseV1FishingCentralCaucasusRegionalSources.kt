package ru.dikora.app.ui.screens

private const val centralCaucasusIndex = "https://fish.gov.ru/dokumenty/spravochnaya-informacziya/"
private const val centralCaucasusPdf = "https://fish.gov.ru/wp-content/uploads/2025/11/vk.pdf#page="
private const val centralCaucasusReview = "30.12.2026"
private const val balkariaWaters = "Водоёмы Кабардино-Балкарской Республики в сфере Волжско-Каспийских правил"
private const val ossetiaWaters = "Водоёмы Республики Северная Осетия — Алания в сфере Волжско-Каспийских правил"
private const val balkariaSeason = "Сезонный запрет вылова на перечисленных реках и участках. Не распространять этот срок на все водоёмы республики; отдельное исключение для снасти в этом положении не указано."
private const val centralCaucasusCaution = "Последующие изменения и условия конкретной акватории не подтверждены; отсутствие других строк не означает разрешение."

private fun centralCaucasusRule(id: String, region: ReleaseV1FishingRegion, species: Set<String>,
    water: String, period: String?, clause: String, page: Int, scope: String): ReleaseV1FishingRule =
    ReleaseV1FishingRule(id, region, species, water, period,
        "Приказ Минсельхоза № 695 от 13.10.2022, $clause. Текст ведомственной редакции от 11.03.2025 (приказ № 143) сверен $centralCaucasusReview. $scope $centralCaucasusCaution",
        centralCaucasusIndex, null, centralCaucasusPdf + page, clause)

/** Selected amateur-fishing prohibitions; no assertion of regional species presence. */
internal val releaseV1CentralCaucasusRegionalRows = listOf(
    centralCaucasusRule("balkaria-59-malka", ReleaseV1FishingRegion.KABARDINO_BALKARIA, emptySet(),
        "Малка и её притоки: участок от истока до селения Хабаз", null, "п. 59", 49,
        "Запрет вылова на указанном участке в Кабардино-Балкарии; отдельный период не указан."),
    centralCaucasusRule("balkaria-59-rivers", ReleaseV1FishingRegion.KABARDINO_BALKARIA, emptySet(),
        "Только реки Кара-Су Балкарский, Кудахурт, Арикская Чёрная речка, Пришибо-Малкинская Чёрная речка", null, "п. 59", 49,
        "В акте указаны именно эти реки; отдельный период запрета вылова не указан."),
    centralCaucasusRule("balkaria-59-springs", ReleaseV1FishingRegion.KABARDINO_BALKARIA, emptySet(),
        "Комплекс родников и ручьёв в бассейнах Чёрной Речки и Урвани, Урванский район",
        null, "п. 59", 49, "Запрет вылова в указанном комплексе вод; отдельный период не указан."),
    centralCaucasusRule("balkaria-59-protected", ReleaseV1FishingRegion.KABARDINO_BALKARIA, emptySet(),
        "Реки на территории Кабардино-Балкарского высокогорного государственного заповедника и национального парка «Приэльбрусье»",
        null, "п. 59", 49, "Запрет относится к рекам на названных охраняемых территориях; отдельный период не указан."),
    centralCaucasusRule("balkaria-59-season-whole", ReleaseV1FishingRegion.KABARDINO_BALKARIA, emptySet(),
        "Реки Большая Золка и Гедуко — каждая по всей длине, от истока до устья",
        "15 апреля — 15 июня", "п. 59", 49, balkariaSeason),
    centralCaucasusRule("balkaria-59-season-central", ReleaseV1FishingRegion.KABARDINO_BALKARIA, emptySet(),
        "Чегем: от впадения в Баксан до селения Лечинкай; Урвань: от Герменчика до впадения Нальчика; Нальчик: от слияния с Урванью до посёлка Белая речка; Черек: от железнодорожного моста до плотины Новая Аксыра",
        "15 апреля — 15 июня", "п. 59", 49, balkariaSeason),
    centralCaucasusRule("balkaria-59-season-other", ReleaseV1FishingRegion.KABARDINO_BALKARIA, emptySet(),
        "Малка: от селения Малка до Хабаза; Урух: от селения Урух до впадения в Терек; Лескен: от Старого Лескена до впадения в Терек; Шалушка с притоками Каменка и Кенже: от истока до впадения в Урвань",
        "15 апреля — 15 июня", "п. 59", 49, "$balkariaSeason Для Малки сохранён также отдельный запрет без указанного периода."),
    centralCaucasusRule("balkaria-59-trout", ReleaseV1FishingRegion.KABARDINO_BALKARIA, setOf("fish-trout"),
        balkariaWaters, null, "п. 59", 49,
        "В перечне указана предкавказская кумжа (форель), только её пресноводная жилая форма. Не переносить это положение на все формы кумжи; отдельный период не указан."),
    centralCaucasusRule("ossetia-71-terek-dam", ReleaseV1FishingRegion.NORTH_OSSETIA, emptySet(),
        "Река Терек: двухкилометровая зона вниз по течению от плотины Павлодольской ГЭС",
        null, "п. 71", 57, "Запрет вылова именно в указанной зоне; отдельный период не указан."),
    centralCaucasusRule("ossetia-71-canals", ReleaseV1FishingRegion.NORTH_OSSETIA, emptySet(),
        "Искусственные каналы Северной Осетии, кроме Терско-Кумского и Алханчурского",
        null, "п. 71", 57,
        "Запрет вылова на искусственных каналах с указанными двумя исключениями; исключения из этого положения не отменяют других ограничений. Отдельный период не указан."),
    centralCaucasusRule("ossetia-71-springs", ReleaseV1FishingRegion.NORTH_OSSETIA, emptySet(),
        "Родники Северной Осетии", null, "п. 71", 57, "В акте указан запрет вылова в родниках; отдельный период не указан."),
    centralCaucasusRule("ossetia-71-floodplain", ReleaseV1FishingRegion.NORTH_OSSETIA, emptySet(),
        "Затопляемые при весеннем половодье участки бассейна Терека, исключительно в административных границах Моздокского района",
        null, "п. 71", 57, "Запрет относится к описанным участкам бассейна; отдельный календарный период в этом положении не указан."),
    centralCaucasusRule("ossetia-71-spring-species", ReleaseV1FishingRegion.NORTH_OSSETIA,
        setOf("fish-bream", "fish-silver-carp"), ossetiaWaters, "15 апреля — 15 июня", "п. 71", 57,
        "Из перечня весеннего запрета здесь представлены лещ и белый толстолобик (в акте указаны толстолобики). Это не весь перечень видов."),
    centralCaucasusRule("ossetia-71-trout-autumn", ReleaseV1FishingRegion.NORTH_OSSETIA, setOf("fish-trout"),
        ossetiaWaters, "15 октября — 15 декабря", "п. 71", 57,
        "Сезонный запрет касается пресноводной жилой формы кумжи (форели)."),
    centralCaucasusRule("ossetia-71-sturgeons", ReleaseV1FishingRegion.NORTH_OSSETIA,
        setOf("fish-sterlet", "fish-siberian-sturgeon", "fish-amur-sturgeon", "fish-kaluga"),
        ossetiaWaters, null, "п. 71", 57,
        "В акте указаны осетровые виды рыб; отдельный период не указан. Привязка к карточкам не подтверждает обитание этих видов в регионе."),
    centralCaucasusRule("ossetia-71-salmon-forms", ReleaseV1FishingRegion.NORTH_OSSETIA, setOf("fish-salmon", "fish-trout"),
        ossetiaWaters, null, "п. 71", 57,
        "Запрет охватывает лососевые виды рыб, кроме пресноводной жилой формы кумжи. Это исключение не отменяет её отдельного осеннего запрета. Карточки отражают только часть перечня, не обитание видов в регионе; отдельный период не указан.")
)
