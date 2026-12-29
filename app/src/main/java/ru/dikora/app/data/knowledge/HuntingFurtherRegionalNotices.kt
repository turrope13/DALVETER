package ru.dikora.app.data.knowledge

// Official regional agency notices, verified on 2026-12-29. They describe the
// publication-time calendar, never a current personal authorization.
private const val CHECKED_FURTHER = "2026-12-29"
private const val SARATOV_FUR = "https://ohotasaratov.ru/7539-2/"
private const val SARATOV_MOOSE = "https://ohotasaratov.ru/7464-2/"
private const val NENETS_SEASON = "https://dprea.adm-nao.ru/press-centr/news/40095/"
private const val AMUR_SEASON = "https://max.ru/id2801135236_gos/AZ8WNFpJQ_g"
private const val YUGRA_BEAR = "https://max.ru/depnedraugra/AaIMSAQnCLw"
private const val YUGRA_CHANGE = "https://max.ru/depnedraugra/AaINST1PZ90"
private const val FURTHER_CAUTION = "Актуальные местные запреты, наличие разрешений и остатки квот не подтверждены."

private fun saratovFur(resource: String, id: String, limitation: String = "") = HuntingRuleNotice(
    id, "RU-SAR", "Саратовская область", resource,
    "Охотугодья Саратовской области; конкретное угодье требуется проверить.",
    "2026-10-31", "2027-01-31", "2026-10-30", CHECKED_FURTHER,
    "Комитет охотничьего хозяйства и рыболовства Саратовской области", SARATOV_FUR,
    listOf(limitation, FURTHER_CAUTION).filter { it.isNotBlank() }.joinToString(" ")
)

private fun nenets(
    id: String, resource: String, start: String, end: String,
    limitation: String = "",
) = HuntingRuleNotice(
    id, "RU-NEN", "Ненецкий автономный округ", resource,
    "Охотугодья НАО, за пределами запретных территорий; конкретный участок требуется проверить.",
    start, end, "2026-07-28", CHECKED_FURTHER,
    "Департамент природных ресурсов, экологии и АПК НАО", NENETS_SEASON,
    listOf(limitation, FURTHER_CAUTION).filter { it.isNotBlank() }.joinToString(" ")
)

private fun amur(
    id: String, resource: String, end: String, scope: String, limitation: String,
) = HuntingRuleNotice(
    id, "RU-AMU", "Амурская область", resource, scope,
    "2026-08-01", end, "2026-06-30", CHECKED_FURTHER,
    "Управление по охране животного мира Амурской области; официальное сообщение в MAX",
    AMUR_SEASON,
    "$limitation $FURTHER_CAUTION"
)

private fun yugraBear(start: String, end: String) = HuntingRuleNotice(
    "mammal-brown-bear", "RU-KHM", "Ханты-Мансийский автономный округ — Югра", "Медведь бурый",
    "Охотугодья ХМАО — Югры. Календарь, изложенный ведомством 24.11.2026 до изменения федеральных правил.",
    start, end, "2026-11-24", CHECKED_FURTHER,
    "Депнедра и природных ресурсов Югры; официальное сообщение в MAX", YUGRA_BEAR,
    "После 27.11.2026 возможны продление или сокращение сезона. Ведомство сообщило о подготовке региональных поправок ($YUGRA_CHANGE). Их итоговая редакция не подтверждена. $FURTHER_CAUTION"
)

internal val furtherRegionalHuntingNoticeRows = listOf(
    saratovFur("Лисица", "mammal-red-fox"),
    saratovFur("Заяц-русак", "mammals-brown-hare", "По сообщению комитета, максимум 2 особи в сутки и 10 за сезон."),
    saratovFur("Енотовидная собака", "mammals-raccoon-dog"),
    HuntingRuleNotice(
        "mammal-moose", "RU-SAR", "Саратовская область", "Лось",
        "Общедоступные охотугодья Саратовской области.",
        "2026-10-01", "2027-01-10", "2026-09-18", CHECKED_FURTHER,
        "Комитет охотничьего хозяйства и рыболовства Саратовской области", SARATOV_MOOSE,
        "Все возрастные и половые группы; выдача разрешений по итогам распределения. $FURTHER_CAUTION"
    ),
    nenets("bird-capercaillie", "Глухарь", "2026-09-05", "2027-02-28", "Видовое уточнение в сообщении отсутствует."),
    nenets("birds-black-grouse", "Тетерев", "2026-09-05", "2027-02-28", "Видовое уточнение в сообщении отсутствует."),
    nenets("birds-hazel-grouse", "Рябчик", "2026-09-05", "2027-02-28"),
    nenets("birds-willow-ptarmigan", "Белая куропатка", "2026-09-05", "2027-04-20"),
    nenets("mammals-mountain-hare", "Заяц-беляк", "2026-09-15", "2027-02-28"),
    nenets("mammal-red-fox", "Лисица", "2026-09-15", "2027-02-28"),
    nenets("mammals-arctic-fox", "Песец", "2026-10-01", "2027-03-31"),
    nenets("mammals-water-vole", "Водяная полёвка", "2026-10-01", "2027-03-31"),
    nenets("mammals-wolverine", "Росомаха", "2026-10-15", "2027-02-28"),
    nenets("mammals-stoat", "Горностай", "2026-10-15", "2027-02-28"),
    nenets("mammal-moose", "Лось", "2026-09-15", "2027-01-10", "В сообщении от 28.07.2026 указано распределение разрешений по жеребьёвке; проверьте условия выдачи."),
    nenets("mammal-brown-bear", "Медведь бурый", "2026-08-01", "2026-11-30", "Первоначальный календарь из сообщения 28.07.2026; после ноябрьских федеральных изменений возможна новая региональная редакция."),
    nenets("mammals-wolf", "Волк", "2026-08-01", "2027-03-31"),
    amur("mammals-wild-boar", "Кабан", "2027-02-28",
        "Только общедоступные охотугодья, указанные в сообщении: Альдикон (№ 45), Селиткан (№ 89), Ромненский (№ 49).",
        "В сообщении указана продолжительность не более 30 календарных дней; проверьте актуальные условия и территорию."),
    amur("mammals-wolf", "Волк", "2027-03-31",
        "Общедоступные охотугодья Амурской области, кроме Солнечного (№ 28), Сохатино (№ 46) и Эвенкийского (№ 72).",
        "Перед выездом проверьте перечисленные в источнике территориальные исключения."),
    yugraBear("2026-08-01", "2026-12-31"),
    yugraBear("2027-03-25", "2027-06-10"),
)
