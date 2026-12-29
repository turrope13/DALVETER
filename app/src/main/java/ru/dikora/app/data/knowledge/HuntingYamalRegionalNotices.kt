package ru.dikora.app.data.knowledge

private const val YAMAL_SEASON = "https://max.ru/id8901017195_gos/AZ-xtkepH6A"
private const val YAMAL_MOOSE = "https://max.ru/id8901010954_gos/AaCkcJO3R-U"
private const val YAMAL_CAUTION = "Действующая редакция норм, местные ограничения и наличие разрешений не подтверждены."

private fun yamalNotice(id: String, resource: String, start: String, end: String,
    moose: Boolean = false) = HuntingRuleNotice(
    id, "RU-YAN", "Ямало-Ненецкий автономный округ", resource,
    "Опубликованный календарь ЯНАО; применимость к конкретному охотугодью требуется проверить.",
    start, end, if (moose) "2026-09-15" else "2026-07-30", "2026-12-29",
    if (moose) "Служба по охране биоресурсов ЯНАО; официальное сообщение в MAX"
    else "Департамент природных ресурсов ЯНАО; официальное сообщение в MAX",
    if (moose) YAMAL_MOOSE else YAMAL_SEASON,
    if (moose) "Все возрастные и половые группы; по сообщению требуется разрешение и отчёт в течение 10 дней после добычи. $YAMAL_CAUTION" else YAMAL_CAUTION
)

internal val yamalRegionalHuntingNoticeRows = listOf(
    yamalNotice("mammal-brown-bear", "Медведь бурый", "2026-08-01", "2026-12-31"),
    yamalNotice("mammals-wolf", "Волк", "2026-08-01", "2027-03-31"),
    yamalNotice("birds-willow-ptarmigan", "Белая куропатка", "2026-08-15", "2027-04-20"),
    yamalNotice("mammal-moose", "Лось", "2026-09-15", "2027-01-10", moose = true),
)
