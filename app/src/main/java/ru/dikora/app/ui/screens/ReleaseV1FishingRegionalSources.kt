package ru.dikora.app.ui.screens

import java.util.Locale

private const val guideBase = "https://moktu.fish.gov.ru/activities/rybookhrana/vnimanie-nerest/"
private const val basinWaters = "Водоёмы Волжско-Каспийского бассейна в границах области"
private const val winterWater = "Зимовальные ямы области по приложению № 6 Волжско-Каспийских правил"
private const val springNotice = "В памятке ведомства указан нерестовый период с запретами и оговорёнными исключениями. Проверить место и снасть по источнику."
private const val winterNotice = "В памятке ведомства ограничение вылова относится к перечисленным в приложении ямам, не ко всем водоёмам."
private const val speciesNotice = "Памятка ведомства указывает отдельный запрет вылова указанного вида в этот период."
private fun primaryRule(region: ReleaseV1FishingRegion, id: String): Pair<String, String> {
    if (region == ReleaseV1FishingRegion.TULA && id in setOf("don-pike", "don-zander")) {
        return "https://fish.gov.ru/wp-content/uploads/2025/11/ach.pdf#page=85" to
            (if (id == "don-pike") "п. 47.21" else "п. 47.22")
    }
    val (page, clause) = when (region) {
        ReleaseV1FishingRegion.BELGOROD -> 70 to "92"
        ReleaseV1FishingRegion.BRYANSK -> 72 to "95"
        ReleaseV1FishingRegion.VLADIMIR -> 74 to "98"
        ReleaseV1FishingRegion.VOLOGDA -> 79 to "104"
        ReleaseV1FishingRegion.IVANOVO -> 80 to "107"
        ReleaseV1FishingRegion.KALUGA -> 82 to "110"
        ReleaseV1FishingRegion.KOSTROMA -> 85 to "116"
        ReleaseV1FishingRegion.KURSK -> 87 to "119"
        ReleaseV1FishingRegion.NIZHNY -> 91 to "125"
        ReleaseV1FishingRegion.OREL -> 97 to "132"
        ReleaseV1FishingRegion.RYAZAN -> 100 to "139"
        ReleaseV1FishingRegion.SMOLENSK -> 105 to "148"
        ReleaseV1FishingRegion.TAMBOV -> 107 to "152"
        ReleaseV1FishingRegion.TVER -> 108 to "155–156"
        ReleaseV1FishingRegion.TULA -> 111 to "160"
        ReleaseV1FishingRegion.YAROSLAVL -> 114 to "166"
        else -> error("No primary source for regional advisory")
    }
    return "https://fish.gov.ru/wp-content/uploads/2025/11/vk.pdf#page=$page" to "п. $clause"
}
private class FishingGuideBuilder(private val region: ReleaseV1FishingRegion, slug: String) {
    private val source = guideBase + slug + "/"
    private val prefix = region.name.lowercase(Locale.ROOT)
    val rows = mutableListOf<ReleaseV1FishingRule>()
    fun general(id: String, period: String, water: String = basinWaters, notice: String = springNotice) {
        val primary = primaryRule(region, id)
        rows += ReleaseV1FishingRule("$prefix-$id", region, emptySet(), water, period, notice, source, null, primary.first, primary.second)
    }
    fun winter(period: String = "1 октября — 30 апреля") = general("winter", period, winterWater, winterNotice)
    fun species(id: String, period: String, ids: Set<String>, water: String = basinWaters, notice: String = speciesNotice) {
        val primary = primaryRule(region, id)
        rows += ReleaseV1FishingRule("$prefix-$id", region, ids, water, period, notice, source, null, primary.first, primary.second)
    }
    fun burbot(period: String = "15 декабря — 31 января") = species("burbot", period, setOf("fish-burbot"))
}
private fun guide(region: ReleaseV1FishingRegion, slug: String, content: FishingGuideBuilder.() -> Unit): List<ReleaseV1FishingRule> =
    FishingGuideBuilder(region, slug).apply(content).rows.toList()

/** Periods from official territorial advisories, not a permission or a complete current-law check. */
internal val releaseV1MoscowRegionalRows = listOf(
    guide(ReleaseV1FishingRegion.BELGOROD, "belgorodskaya-oblast") {
        general("spring", "1 апреля — 10 июня"); winter(); burbot()
    },
    guide(ReleaseV1FishingRegion.BRYANSK, "bryanskaya-i-smolenskaya-oblast") {
        general("south", "22 марта — 1 июня", "Рыбохозяйственные водоёмы указанных в памятке 10 южных муниципальных районов Брянской области", "Границы десяти районов и применимые ограничения см. в памятке Брянской области.")
        general("spring", "1 апреля — 10 июня", "Остальные рыбохозяйственные водоёмы Волжско-Каспийского бассейна в Брянской области"); winter(); burbot()
    },
    guide(ReleaseV1FishingRegion.VLADIMIR, "vladimirskaya-oblast") {
        general("spring", "1 апреля — 10 июня"); winter(); burbot()
    },
    guide(ReleaseV1FishingRegion.VOLOGDA, "vologodskaya-oblast") {
        winter(); general("rybinsk", "15 апреля — 1 июня", "Рыбинское водохранилище в границах Вологодской области")
        species("spring-species", "25 апреля — 5 июня", setOf("fish-zander", "fish-bream", "fish-pike", "fish-asp"))
        species("rybinsk-zander", "1 февраля — 1 июля", setOf("fish-zander"), "Вологодская часть Рыбинского водохранилища")
    },
    guide(ReleaseV1FishingRegion.IVANOVO, "ivanovskaya-oblast") {
        general("spring", "15 апреля — 15 июня")
        species("zander-bream", "1 мая — 5 июня", setOf("fish-zander", "fish-bream"))
        species("pike", "15 апреля — 15 мая", setOf("fish-pike")); burbot()
    },
    guide(ReleaseV1FishingRegion.KALUGA, "kaluzhskaya-oblast") {
        general("spring", "1 апреля — 10 июня"); winter("1 октября — 1 апреля"); burbot()
    },
    guide(ReleaseV1FishingRegion.KOSTROMA, "kostromskaya-oblast") {
        general("spring", "15 апреля — 15 июня", "Иные рыбохозяйственные водоёмы Костромской области вне специальных запретных участков памятки")
        general("chukhloma", "15 апреля — 10 июня", "Чухломское озеро, притоки до 25 км от устьев и исток до 25 км от озера", "Памятка выделяет озеро и указанные отрезки водотоков отдельным сроком."); burbot()
    },
    guide(ReleaseV1FishingRegion.KURSK, "kurskaya-i-orlovskaya-oblasti") {
        general("kurchatov", "22 марта — 1 июня", "Курчатовское водохранилище")
        general("spring", "1 апреля — 10 июня", "Остальные рыбохозяйственные водоёмы Волжско-Каспийского бассейна Курской области"); winter(); burbot()
    },
    guide(ReleaseV1FishingRegion.NIZHNY, "nizhegorodskaya-oblast") {
        general("gorky", "15 апреля — 15 июня", "Нижегородская часть Горьковского водохранилища, его притоки и озёра области")
        general("cheboksary", "10 апреля — 10 июня", "Нижегородская часть Чебоксарского водохранилища с притоками, кроме Оки выше зоны подпора и её притоков")
        general("oka", "1 апреля — 10 июня", "Ока выше зоны подпора Чебоксарского водохранилища с притоками в Нижегородской области")
        general("sura", "20 декабря — 15 марта", "Только участки Суры у устьев Огневки, Медяны, Урги и Пьяны и описанные в памятке отрезки притоков", "Запрет касается участков по границам и координатам памятки.")
        winter(); burbot()
    },
    guide(ReleaseV1FishingRegion.OREL, "orlovskaya-oblast") {
        general("spring", "1 апреля — 10 июня"); winter(); burbot()
    },
    guide(ReleaseV1FishingRegion.RYAZAN, "ryazanskaya-oblast") {
        general("spring", "1 апреля — 10 июня"); winter(); burbot()
    },
    guide(ReleaseV1FishingRegion.SMOLENSK, "smolenskaya-oblast") {
        general("reservoirs", "22 марта — 1 июня", "Десногорское и Смоленское водохранилища")
        general("spring", "1 апреля — 10 июня", "Остальные рыбохозяйственные водоёмы Волжско-Каспийского бассейна Смоленской области"); winter(); burbot()
    },
    guide(ReleaseV1FishingRegion.TAMBOV, "tambovskaya-oblast") {
        general("spring", "1 апреля — 10 июня", notice = "Местная памятка содержит исключения для отдельных береговых снастей. Не переносить исключения из других регионов.")
        winter(); species("tench", "20 июня — 20 июля", setOf("fish-tench")); burbot("1 января — 30 января")
    },
    guide(ReleaseV1FishingRegion.TVER, "tverskaya-oblast") {
        general("rybinsk", "15 апреля — 1 июня", "Рыбинское водохранилище в Тверской области")
        general("ivankovo-uglich", "1 мая — 10 июня", "Иваньковское и Угличское водохранилища, Волга с притоками в Тверской области")
        general("seliger", "1 мая — 10 сентября", "Плёс Весцо и залив Огороды озера Селигер на отрезке от Светлицы до Ляпино")
        general("lakes", "20 апреля — 30 мая", "Озёра Песьво и Удомля")
        general("spring", "5 мая — 15 июня", "Другие рыбохозяйственные водоёмы Волжско-Каспийского бассейна Тверской области")
        winter()
        species("pike-coolers", "12 марта — 20 апреля", setOf("fish-pike"), "Водоёмы-охладители электростанций Тверской области")
        species("pike-other", "22 марта — 30 апреля", setOf("fish-pike"), "Остальные рыбохозяйственные водоёмы Волжско-Каспийского бассейна Тверской области")
        species("ide", "1 апреля — 10 мая", setOf("fish-ide"))
        species("asp", "10 апреля — 10 мая", setOf("fish-asp"))
        species("zander", "1 апреля — 1 мая", setOf("fish-zander")); burbot()
        species("rybinsk-zander", "1 февраля — 1 июля", setOf("fish-zander"), "Рыбинское водохранилище в Тверской области")
    },
    guide(ReleaseV1FishingRegion.TULA, "tulskaya-oblast") {
        general("spring", "1 апреля — 10 июня"); winter(); burbot("15 декабря — 15 января")
        species("don-pike", "20 марта — 25 апреля", setOf("fish-pike"), "Только водоёмы бассейна Дона в Тульской области (Азово-Черноморские правила, п. 47.21)")
        species("don-zander", "15 апреля — 8 июня", setOf("fish-zander"), "Только водоёмы бассейна Дона в Тульской области (Азово-Черноморские правила, п. 47.22)")
    },
    guide(ReleaseV1FishingRegion.YAROSLAVL, "yaroslavskaya-i-vologodskaya-cherepovetskiy-rayon-oblasti") {
        general("rybinsk", "15 апреля — 1 июня", "Ярославская часть Рыбинского водохранилища с притоками")
        general("gorky", "15 апреля — 15 июня", "Горьковское водохранилище с притоками до 25 км от устьев в Ярославской области")
        winter(); general("nero", "20 апреля — 29 мая", "Озеро Неро")
        general("pleshcheyevo-spring1", "20 апреля — 9 мая", "Озеро Плещеево")
        general("pleshcheyevo-spring2", "25 мая — 13 июня", "Озеро Плещеево")
        general("pleshcheyevo-winter", "15 ноября — 24 декабря", "Озеро Плещеево")
        general("spring", "От распаления льда до 10 июня", "Прочие рыбохозяйственные водоёмы Волжско-Каспийского бассейна Ярославской области")
        burbot(); species("rybinsk-zander", "1 февраля — 1 июля", setOf("fish-zander"), "Ярославская часть Рыбинского водохранилища")
    }
).flatten()

private const val volgaDocs = "https://vktu.fish.gov.ru/otraslevaya-deyatelnost/otdel-organizatsii-rybolovstva/normativno-pravovye-dokumenty/"
private const val order693 = volgaDocs + "%D0%9F%D1%80%D0%B8%D0%BA%D0%B0%D0%B7_%D0%9C%D0%B8%D0%BD%D1%81%D0%B5%D0%BB%D1%8C%D1%85%D0%BE%D0%B7%D0%B0_%D0%A0%D0%A4_%D0%BE%D1%82_29.10.2026_693.pdf"
private const val order557 = volgaDocs + "%D0%9F%D1%80%D0%B8%D0%BA%D0%B0%D0%B7%20%D0%9C%D0%B8%D0%BD%D1%81%D0%B5%D0%BB%D1%8C%D1%85%D0%BE%D0%B7%D0%B0%20%D0%A0%D0%A4%20%D0%BE%D1%82%2001.09.2025%20%E2%84%96%20557.pdf"
private const val order570 = volgaDocs + "%D0%9F%D1%80%D0%B8%D0%BA%D0%B0%D0%B7_%D0%9C%D0%B8%D0%BD%D1%81%D0%B5%D0%BB%D1%8C%D1%85%D0%BE%D0%B7%D0%B0_%D0%A0%D0%A4_%D0%BE%D1%82_01.09.2026_570.pdf"
private const val roachScope = "Водоёмы семи районов Астраханской области: Икрянинского, Камызякского, Володарского, Лиманского, Красноярского, Наримановского и Приволжского"
private const val pikePeriod = "11 декабря 2026 — 15 февраля 2027"
private const val pikeOrderNotice = "Пункт 1 приказа Минсельхоза № 693 от 29.10.2026 (регистрация 24.11.2026 № 89263): запрет любительского вылова щуки на указанной территории."
internal val releaseV1VolgaOrderRows = listOf(
    ReleaseV1FishingRule("astrakhan-693-pike", ReleaseV1FishingRegion.ASTRAKHAN, setOf("fish-pike"), "Водоёмы в границах Астраханской области", pikePeriod, pikeOrderNotice, order693, null),
    ReleaseV1FishingRule("kalmykia-693-pike", ReleaseV1FishingRegion.KALMYKIA, setOf("fish-pike"), "Волга и её водотоки в Калмыкии", pikePeriod, pikeOrderNotice, order693, null),
    ReleaseV1FishingRule("caspian-693-pike", ReleaseV1FishingRegion.CASPIAN, setOf("fish-pike"), "Каспийское море", pikePeriod, pikeOrderNotice, order693, null),
    ReleaseV1FishingRule("astrakhan-557-roach", ReleaseV1FishingRegion.ASTRAKHAN, setOf("fish-roach"), roachScope, "1 января 2026 — 31 декабря 2026", "Пункты 2 и 5 приказа № 557 от 01.09.2025 устанавливают запрет любительского вылова плотвы на этой территории в 2026 году.", order557, null),
    ReleaseV1FishingRule("astrakhan-693-roach", ReleaseV1FishingRegion.ASTRAKHAN, setOf("fish-roach"), roachScope, "1 января 2027 — 31 декабря 2027", "Пункт 3 приказа № 693 от 29.10.2026 устанавливает запрет любительского вылова плотвы на этой территории в 2027 году.", order693, null),
    ReleaseV1FishingRule("caspian-570-area", ReleaseV1FishingRegion.CASPIAN, emptySet(), "Только акватория Каспийского моря в пределах полигона из 26 точек по пункту 1 приказа № 570", "1 января 2027 — 31 декабря 2027", "Приказ № 570 от 01.09.2026 устанавливает запрет рыболовства в указанном полигоне, кроме научно-исследовательского и контрольного. Проверить координаты в акте; не распространять на всё море.", order570, null)
)
