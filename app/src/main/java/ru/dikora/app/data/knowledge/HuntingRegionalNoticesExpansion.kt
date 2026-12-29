package ru.dikora.app.data.knowledge

// All four documents were read directly from the official authority/service on 2026-12-29.
// These are published calendar notices, not a consolidated review of current law or permissions.
private const val KURGAN_CALENDAR =
    "https://animals.kurganobl.ru/upload/iblock/1f6/igv86whm5892j1438kobg1eiljwndhwh.pdf#page=1"
private const val KURGAN_MOOSE =
    "https://animals.kurganobl.ru/about/news/13896/"
private const val TYUMEN_CALENDAR =
    "https://docs.mfcto.ru/api/file/654008ab-2d31-7cfe-595a-30719e3bbafa"

private const val IVANOVO_BEAR_NOTICE =
    "https://eco.ivanovoobl.ru/news/?id=124583&type=news"

private fun ivanovoBearNotice(start: String, end: String) = HuntingRuleNotice(
    articleId = "mammal-brown-bear",
    regionId = "RU-IVA",
    region = "Ивановская область",
    resourceName = "Бурый медведь",
    scope = "В региональной памятке указан общий период сезона. Проверяйте условия конкретных угодий и своё разрешение.",
    startOn = start,
    endOn = end,
    publishedOn = "2026-11-11",
    checkedOn = "2026-12-29",
    authority = "Департамент природных ресурсов и экологии Ивановской области",
    sourceUrl = IVANOVO_BEAR_NOTICE,
    limitation = "По памятке общий региональный лимит сезона 2026–2027: 31 особь; это не персональная норма и не подтверждение остатка квоты."
)

private const val KURGAN_SCOPE =
    "Общедоступные охотничьи угодья Курганской области. Распределение разрешений по конкретному угодью и квоте."
private const val TYUMEN_SCOPE =
    "Общедоступные охотничьи угодья юга Тюменской области (без ХМАО и ЯНАО), не включая места запрета и федеральные ООПТ. Сверьте конкретные угодья и местные ограничения."

private const val GENERIC_RESOURCE =
    "В таблице вид не уточнён латинским названием; подтвердите применимость именно к виду карточки."
private const val NO_NUMERIC_LIMIT =
    "В графе нормы добычи нет численного ограничения; разрешение и прочие ограничения необходимы."
private const val NOT_SPECIFIED_LIMIT =
    "Численная норма в таблице не установлена; уточните действующие квоты и ограничения."

private fun kurganCalendar(
    id: String, resource: String, start: String, end: String = "2027-02-28",
    limitation: String = ""
) = HuntingRuleNotice(
    articleId = id,
    regionId = "RU-KGN",
    region = "Курганская область",
    resourceName = resource,
    scope = KURGAN_SCOPE,
    startOn = start,
    endOn = end,
    // Source has a season heading, but no exact publication date.
    publishedOn = "",
    checkedOn = "2026-12-29",
    authority = "Управление охотничьего хозяйства Курганской области",
    sourceUrl = KURGAN_CALENDAR,
    limitation = limitation
)

private fun tyumenCalendar(
    id: String, resource: String, start: String, end: String = "2027-02-28",
    drawing: Boolean = false, limitation: String
) = HuntingRuleNotice(
    articleId = id,
    regionId = "RU-TYU",
    region = "Тюменская область",
    resourceName = resource,
    scope = TYUMEN_SCOPE,
    startOn = start,
    endOn = end,
    // Official MFC service links to this undated PDF for the 2026–27 season.
    publishedOn = "",
    checkedOn = "2026-12-29",
    authority = "МФЦ Тюменской области (услуга Госохотдепартамента)",
    sourceUrl = TYUMEN_CALENDAR,
    limitation = (if (drawing) "В разделе таблицы для жеребьёвки. " else "") + limitation
)

/**
 * Explicit regional rows only. Do not copy rules onto European roe deer from Siberian roe deer,
 * onto forest polecat from an unspecific polecat or steppe polecat, or onto mink species from
 * an unspecific mink category. Mixed groups with ambiguous date assignments stay absent.
 * Tyumen bird rows below cover the table's autumn-season subsection only, not additional
 * regulated windows that the source lists separately.
 */
internal val regionalHuntingNoticeRows: List<HuntingRuleNotice> = listOf(
    HuntingRuleNotice(
        articleId = "mammal-moose",
        regionId = "RU-KGN",
        region = "Курганская область",
        resourceName = "Лось",
        scope = "В региональном напоминании указан общий период сезона. Проверяйте конкретные угодья и своё разрешение.",
        startOn = "2026-09-15",
        endOn = "2027-01-10",
        publishedOn = "2026-12-22",
        checkedOn = "2026-12-29",
        authority = "Управление охотничьего хозяйства Курганской области",
        sourceUrl = KURGAN_MOOSE,
        limitation = "Период для всех половозрастных групп по уведомлению от 22.12.2026."
    ),
    kurganCalendar("mammals-wild-boar", "Кабан", "2026-06-01", limitation = "Сроки двух возрастных групп в таблице совпадают; проверьте условия разрешения."),
    kurganCalendar("mammals-wolf", "Волк", "2026-08-01", "2027-03-31"),
    kurganCalendar("mammal-eurasian-beaver", "Бобр", "2026-10-01", limitation = GENERIC_RESOURCE),
    kurganCalendar("mammals-pine-marten", "Куница", "2026-10-15", limitation = GENERIC_RESOURCE),
    kurganCalendar("mammal-siberian-weasel", "Колонок", "2026-10-15"),
    kurganCalendar("mammals-weasel", "Ласка", "2026-10-15"),
    kurganCalendar("mammals-stoat", "Горностай", "2026-10-15"),

    tyumenCalendar("mammal-brown-bear", "Медведь бурый", "2026-08-01", "2026-12-31", drawing = true, limitation = "Норма таблицы: одна особь за сезон."),
    tyumenCalendar("mammals-wild-boar", "Кабан", "2026-08-01", drawing = true, limitation = "Норма таблицы: одна особь за сезон."),
    tyumenCalendar("mammal-moose", "Лось", "2026-09-15", "2027-01-10", drawing = true, limitation = "Все половозрастные группы, кроме самок с приплодом текущего года; отдельная строка для особей до года имеет те же сроки. Норма таблицы: 1 особь за сезон."),
    tyumenCalendar("mammal-moose", "Лось", "2026-09-01", "2026-09-30", drawing = true, limitation = "Взрослые самцы. Норма таблицы: 1 особь за сезон."),
    tyumenCalendar("mammal-sable", "Соболь", "2026-11-01", drawing = true, limitation = NOT_SPECIFIED_LIMIT),
    tyumenCalendar("mammal-eurasian-lynx", "Рысь", "2026-11-01", drawing = true, limitation = NOT_SPECIFIED_LIMIT + " " + GENERIC_RESOURCE),
    tyumenCalendar("mammals-otter", "Выдра", "2026-10-01", drawing = true, limitation = NOT_SPECIFIED_LIMIT + " " + GENERIC_RESOURCE),
    tyumenCalendar("mammals-wolf", "Волк", "2026-08-01", "2027-03-31", drawing = true, limitation = NO_NUMERIC_LIMIT),
    tyumenCalendar("mammal-red-fox", "Лисица", "2026-09-15", drawing = true, limitation = NO_NUMERIC_LIMIT + " " + GENERIC_RESOURCE),
    tyumenCalendar("mammals-mountain-hare", "Заяц-беляк", "2026-09-15", drawing = true, limitation = "Норма таблицы: три особи за сезон."),
    tyumenCalendar("mammals-raccoon-dog", "Енотовидная собака", "2026-09-15", drawing = true, limitation = NO_NUMERIC_LIMIT),
    tyumenCalendar("mammal-eurasian-beaver", "Бобр европейский", "2026-10-01", drawing = true, limitation = "Норма таблицы: две особи за сезон."),
    tyumenCalendar("mammals-pine-marten", "Куница лесная", "2026-11-01", drawing = true, limitation = "Норма таблицы: пять особей за сезон."),
    tyumenCalendar("mammals-wolverine", "Росомаха", "2026-11-01", drawing = true, limitation = "Норма таблицы: одна особь за сезон."),
    tyumenCalendar("mammals-squirrel", "Белка", "2026-11-01", limitation = "Норма таблицы: пятнадцать особей за сезон. " + GENERIC_RESOURCE),
    tyumenCalendar("mammal-siberian-chipmunk", "Бурундук", "2026-09-15", "2026-10-31", limitation = NO_NUMERIC_LIMIT + " " + GENERIC_RESOURCE),
    tyumenCalendar("mammals-water-vole", "Водяная полёвка", "2026-10-01", "2027-03-31", limitation = NO_NUMERIC_LIMIT),
    tyumenCalendar("mammals-stoat", "Горностай", "2026-11-01", limitation = "Норма таблицы: три особи за сезон."),
    tyumenCalendar("mammal-siberian-weasel", "Колонок", "2026-11-01", limitation = "Норма таблицы: три особи за сезон."),
    tyumenCalendar("mammals-mink", "Норка американская", "2026-11-01", limitation = "Норма таблицы: десять особей за сезон."),
    tyumenCalendar("mammal-common-hamster", "Хомяк обыкновенный", "2026-06-15", "2026-09-30", limitation = NO_NUMERIC_LIMIT),
    tyumenCalendar("mammals-weasel", "Ласка", "2026-11-01", limitation = NO_NUMERIC_LIMIT),

    tyumenCalendar("birds-woodcock", "Вальдшнеп", "2026-08-22", "2027-01-10", limitation = "Раздел летне-осеннего периода. Норма таблицы: три особи за сезон; иные периоды отдельно."),
    tyumenCalendar("bird-capercaillie", "Глухарь", "2026-08-22", "2027-01-10", limitation = "Раздел летне-осеннего периода. Норма таблицы: одна особь за сезон; иные периоды отдельно. " + GENERIC_RESOURCE),
    tyumenCalendar("birds-hazel-grouse", "Рябчик", "2026-08-22", "2027-01-10", limitation = "Раздел летне-осеннего периода. Норма таблицы: пять особей за сезон; иные периоды отдельно."),
    tyumenCalendar("birds-black-grouse", "Тетерев", "2026-08-22", "2027-01-10", limitation = "Раздел летне-осеннего периода. Норма таблицы: три особи за сезон; иные периоды отдельно."),
    tyumenCalendar("birds-water-rail", "Водяной пастушок", "2026-08-22", "2026-11-30", limitation = "Раздел летне-осеннего периода. Норма таблицы: пять особей за сезон; иные периоды отдельно."),
    tyumenCalendar("birds-moorhen", "Камышница", "2026-08-22", "2026-11-30", limitation = "Раздел летне-осеннего периода. Норма таблицы: пять особей за сезон; иные периоды отдельно."),
    tyumenCalendar("birds-coot", "Лысуха", "2026-08-22", "2026-11-30", limitation = "Раздел летне-осеннего периода. " + NO_NUMERIC_LIMIT),
    tyumenCalendar("ru-gbif-2473958", "Серая куропатка", "2026-08-22", "2026-11-30", limitation = "Раздел летне-осеннего периода. Норма таблицы: пять особей за сезон; иные периоды отдельно."),
    tyumenCalendar("birds-hooded-crow", "Серая ворона", "2026-08-22", "2026-11-30", limitation = "Раздел летне-осеннего периода. " + NO_NUMERIC_LIMIT),

    ivanovoBearNotice("2026-08-01", "2026-12-31"),
    ivanovoBearNotice("2027-03-21", "2027-06-10"),
)
