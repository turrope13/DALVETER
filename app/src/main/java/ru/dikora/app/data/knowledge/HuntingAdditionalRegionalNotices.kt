package ru.dikora.app.data.knowledge

// Official primary acts checked 2026-12-29. Fixed 2026/27 calendar notices only,
// not a consolidated assessment of current permissions, quotas or temporary bans.
private const val CHECKED = "2026-12-29"
private const val IRKUTSK_SOURCE = "https://www.ogirk.ru/pravo/archives/law/386807"
private const val SVERDLOVSK_SOURCE = "https://www.pravo.gov66.ru/49365/"
private const val KB_SOURCE = "https://www.smikbr.ru/arhiv/2026/kbp/05/01d.pdf#page=1"
private const val LOCAL_CAUTION = "Актуальные местные запреты, квоты и разрешения не проверены."

private fun irkutsk(
    id: String, resource: String, start: String, end: String,
    limitation: String = "",
) = HuntingRuleNotice(
    id, "RU-IRK", "Иркутская область", resource,
    "Охотугодья Иркутской области вне федеральных ООПТ. Указ губернатора № 320-уг.",
    start, end, "2026-07-31", CHECKED,
    "Губернатор Иркутской области; официальное опубликование", IRKUTSK_SOURCE,
    listOf(limitation, LOCAL_CAUTION).filter { it.isNotBlank() }.joinToString(" ")
)

private fun sverdlovsk(start: String, end: String, scope: String) = HuntingRuleNotice(
    "mammals-wild-boar", "RU-SVE", "Свердловская область", "Кабан",
    scope, start, end, "2026-02-27", CHECKED,
    "Губернатор Свердловской области; указ № 70-УГ", SVERDLOVSK_SOURCE,
    "Все возрастные и половые группы. Возможны ветеринарные ограничения. $LOCAL_CAUTION"
)

private fun kabardinoBalkaria(
    id: String, resource: String, start: String, end: String, scope: String,
    limitation: String,
) = HuntingRuleNotice(
    id, "RU-KB", "Кабардино-Балкарская Республика", resource,
    scope, start, end, "2026-05-01", CHECKED,
    "Глава КБР; указ № 41-УГ, официальная газета № 18 (974)", KB_SOURCE,
    "$limitation $LOCAL_CAUTION"
)

internal val additionalRegionalHuntingNoticeRows = listOf(
    irkutsk("mammals-red-deer", "Олень благородный", "2026-09-01", "2026-09-30", "Взрослые самцы."),
    irkutsk("mammals-red-deer", "Олень благородный", "2026-10-01", "2027-01-10", "Все возрастные и половые группы; иные периоды здесь не представлены."),
    irkutsk("mammals-wild-boar", "Кабан", "2026-08-01", "2027-02-28", "Все возрастные и половые группы."),
    irkutsk("mammal-moose", "Лось", "2026-09-01", "2026-09-30", "Взрослые самцы."),
    irkutsk("mammal-moose", "Лось", "2026-09-15", "2027-01-10", "Все возрастные и половые группы."),
    irkutsk("mammals-reindeer", "Дикий северный олень", "2026-10-01", "2027-01-10", "Только дикие животные, все возрастные и половые группы."),
    irkutsk("animal-siberian-musk-deer", "Кабарга", "2026-11-01", "2027-01-31", "Проверьте природоохранный статус конкретной популяции."),
    irkutsk("mammal-brown-bear", "Медведь бурый", "2026-08-15", "2026-12-31", "Исключены медвежата младше года и самки с детёнышами этого года."),
    irkutsk("mammal-brown-bear", "Медведь бурый", "2027-03-21", "2027-06-10", "Исключены медвежата младше года и самки с детёнышами этого года."),
    irkutsk("mammals-wolf", "Волк", "2026-08-01", "2027-03-31"),
    irkutsk("mammal-siberian-chipmunk", "Бурундук", "2026-09-15", "2026-10-31", "Видовое уточнение в источнике отсутствует."),
    irkutsk("mammals-mountain-hare", "Заяц-беляк", "2026-09-15", "2027-02-28"),
    irkutsk("mammals-brown-hare", "Заяц-русак", "2026-09-15", "2027-02-28"),
    irkutsk("mammal-red-fox", "Лисица", "2026-09-15", "2027-02-28"),
    irkutsk("mammals-water-vole", "Водяная полёвка", "2026-10-01", "2027-03-31"),
    irkutsk("mammal-sable", "Соболь", "2026-10-15", "2027-02-28"),
    irkutsk("mammals-squirrel", "Белка", "2026-10-15", "2027-02-28", "Видовое уточнение в источнике отсутствует."),
    irkutsk("mammal-eurasian-lynx", "Рысь", "2026-10-15", "2027-02-28", "Видовое уточнение в источнике отсутствует."),
    irkutsk("mammals-wolverine", "Росомаха", "2026-10-15", "2027-02-28"),
    irkutsk("mammal-siberian-weasel", "Колонок", "2026-10-15", "2027-02-28"),
    irkutsk("mammals-stoat", "Горностай", "2026-10-15", "2027-02-28"),
    irkutsk("mammals-weasel", "Ласка", "2026-10-15", "2027-02-28"),
    irkutsk("mammals-mink", "Норка американская", "2026-10-15", "2027-02-28"),
    irkutsk("birds-willow-ptarmigan", "Белая куропатка", "2026-08-28", "2027-02-28", "Виды и подвиды из федеральной либо областной Красной книги исключены."),
    sverdlovsk("2026-06-01", "2026-06-30",
        "Только охотугодья, которыми на законном основании пользуются юридические лица или ИП, вне федеральных ООПТ."),
    sverdlovsk("2026-07-01", "2027-02-28",
        "Охотугодья Свердловской области вне федеральных ООПТ; конкретную территорию нужно сверить отдельно."),
    kabardinoBalkaria("mammals-wild-boar", "Кабан", "2026-06-15", "2027-01-15",
        "Охотугодья КБР вне федеральных ООПТ.", "Все возрастные и половые группы."),
    kabardinoBalkaria("birds-woodcock", "Вальдшнеп", "2027-03-01", "2027-03-10",
        "Вне федеральных ООПТ: Баксанский, Зольский, Прохладненский, Эльбрусский, Лескенский, Майский, Терский, Урванский, Чегемский и Черекский муниципальные районы КБР.",
        "Весенний календарный период; территория ограничена перечисленными районами."),
)
