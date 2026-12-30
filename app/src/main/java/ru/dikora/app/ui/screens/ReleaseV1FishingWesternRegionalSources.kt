package ru.dikora.app.ui.screens

private const val westernLegalIndex = "https://sztu.fish.gov.ru/organizaciya-i-regulirovanie-rybolovstva/normativnye-pravovye-akty/"
private const val westernLegalPdf = "https://fish.gov.ru/wp-content/uploads/2025/11/zapadnye.pdf#page="
private const val reviewedDate = "30.12.2026"
private const val pskovLakes = "Псковское, Тёплое и Чудское озёра в пределах применимости к Псковской области"
private const val pskovOther = "Прочие рыбохозяйственные водоёмы Псковской области по п. 29.2 б (кроме перечисленных в п. 29.2 а)"
private const val pskovWaters = "Водоёмы Псковской области, подпадающие под Западные бассейновые правила"
private const val novgorodWaters = "Водоёмы Новгородской области, подпадающие под Западные бассейновые правила"
private const val continuingCaution = "Последующие изменения и условия конкретной акватории не подтверждены; отсутствие других строк не означает разрешение."

private fun westernLegalRule(id: String, region: ReleaseV1FishingRegion, species: Set<String>,
    water: String, period: String?, clause: String, page: Int, scope: String): ReleaseV1FishingRule =
    ReleaseV1FishingRule(id, region, species, water, period,
        "Приказ Минсельхоза № 620 от 21.10.2020, $clause. Текст ведомственной редакции от 21.09.2023 (приказ № 747) сверен $reviewedDate. $scope $continuingCaution",
        westernLegalIndex, null, westernLegalPdf + page, clause)

/** Selected restrictions from primary legal text, no claim of current-law completeness. */
internal val releaseV1WesternRegionalRows = listOf(
    westernLegalRule("pskov-29.2a-zander-bream", ReleaseV1FishingRegion.PSKOV, setOf("fish-zander", "fish-bream"),
        pskovLakes, "25 апреля — 15 июня", "п. 29.2 а", 75, "Сезонный запрет вылова судака и леща только в указанных озёрах."),
    westernLegalRule("pskov-29.2a-pike", ReleaseV1FishingRegion.PSKOV, setOf("fish-pike"),
        pskovLakes, "1 апреля — 15 мая", "п. 29.2 а", 75, "Сезонный запрет вылова щуки только в указанных озёрах."),
    westernLegalRule("pskov-29.2a-zhizhitsa", ReleaseV1FishingRegion.PSKOV, emptySet(),
        "Только озеро Жижицкое в Псковской области", "1 апреля (или распадение льда) — 15 июня",
        "п. 29.2 а", 75, "Запрет вылова всех видов водных биоресурсов, начало зависит от указанного в акте условия; проверяйте фактическое состояние льда."),
    westernLegalRule("pskov-29.2b-pike", ReleaseV1FishingRegion.PSKOV, setOf("fish-pike"),
        pskovOther, "1 апреля — 10 мая", "п. 29.2 б", 75, "Сезонный запрет вылова щуки на прочих водоёмах."),
    westernLegalRule("pskov-29.2b-zander", ReleaseV1FishingRegion.PSKOV, setOf("fish-zander"),
        pskovOther, "5 мая — 15 июня", "п. 29.2 б", 75, "Сезонный запрет вылова судака на прочих водоёмах."),
    westernLegalRule("pskov-29.3-grayling", ReleaseV1FishingRegion.PSKOV, setOf("fish-grayling"),
        pskovWaters, null, "п. 29.3", 75, "Хариус внесён в перечень запретных для вылова видов; отдельный период в этом пункте не указан."),
    westernLegalRule("novgorod-30.1-winter", ReleaseV1FishingRegion.NOVGOROD, emptySet(),
        "Только зимовальные ямы Новгородской области по приложению № 4 Западных бассейновых правил",
        "1 ноября — до распадения льда", "п. 30.1", 77, "Ограничение вылова на перечисленных зимовальных ямах, не на всех водоёмах."),
    westernLegalRule("novgorod-30.2-spring", ReleaseV1FishingRegion.NOVGOROD, setOf("fish-zander", "fish-bream", "fish-asp"),
        novgorodWaters, "5 апреля — 1 июня", "п. 30.2", 77, "Сезонный запрет вылова судака, леща и жереха."),
    westernLegalRule("novgorod-30.2-pike", ReleaseV1FishingRegion.NOVGOROD, setOf("fish-pike"),
        novgorodWaters, "5 апреля — 15 мая", "п. 30.2", 78, "Сезонный запрет вылова щуки."),
    westernLegalRule("novgorod-30.2-autumn", ReleaseV1FishingRegion.NOVGOROD,
        setOf("fish-peled", "fish-grayling", "fish-vendace", "fish-eel"),
        novgorodWaters, "1 октября — 20 ноября", "п. 30.2", 78, "В этой строке указаны пелядь, хариус, ряпушка и речной угорь."),
    westernLegalRule("novgorod-30.2-brook-trout", ReleaseV1FishingRegion.NOVGOROD, setOf("fish-trout"),
        novgorodWaters, "1 октября — 20 ноября", "п. 30.2", 78, "Запрет в данном пункте касается ручьевой форели; не переносить на все формы кумжи."),
    westernLegalRule("novgorod-30.2-sig", ReleaseV1FishingRegion.NOVGOROD, setOf("fish-whitefish"),
        novgorodWaters, "1 октября — 20 ноября", "п. 30.2", 78, "В акте указан сиг, не все рыбы семейства сиговых. Действует также отдельный запрет по п. 30.3."),
    westernLegalRule("novgorod-30.3-salmon", ReleaseV1FishingRegion.NOVGOROD, setOf("fish-salmon"),
        novgorodWaters, null, "п. 30.3", 78, "Атлантический лосось (сёмга) внесён в перечень запретных видов; отдельный период в пункте не указан."),
    westernLegalRule("novgorod-30.3-sig", ReleaseV1FishingRegion.NOVGOROD, setOf("fish-whitefish"),
        "Только реки Волхов, Мста и озеро Ильмень в Новгородской области", null, "п. 30.3", 78,
        "В акте указан сиг на названных акваториях, не все рыбы семейства сиговых; отдельный период в пункте не указан.")
)
