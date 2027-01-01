package ru.dikora.app.data.news

/** Only independently observed publishers. Region IDs are explicit user-selected catalog keys, never title inference. */
internal enum class MchsNewsSource(
    val publisherName: String,
    val feedUrl: String,
    val host: String,
    val regionId: String?,
    val regionDisplayName: String?,
    internal val gateName: String,
    internal val cacheFileName: String,
    private val articlePath: Regex,
) {
    FEDERAL(
        "МЧС России", MCHS_PUBLIC_NEWS_FEED, "mchs.gov.ru", null, null,
        "dalveter_mchs_news_gate_v1", "mchs_news_v1.bin",
        Regex("/deyatelnost/press-centr/(aktualno|novosti|vnimanie|vse-novosti)/[0-9]{5,12}/?"),
    ),
    TATARSTAN(
        "ГУ МЧС России по Республике Татарстан",
        "https://16.mchs.gov.ru/deyatelnost/press-centr/vse-novosti/rss", "16.mchs.gov.ru", "RU-TA", "Татарстан",
        "dalveter_mchs_news_tatarstan_gate_v1", "mchs_news_tatarstan_v1.bin",
        Regex("/deyatelnost/press-centr/vse-novosti/[0-9]{7}"),
    ),
    MOSCOW_OBLAST(
        "ГУ МЧС России по Московской области",
        "https://50.mchs.gov.ru/deyatelnost/press-centr/vse-novosti/rss", "50.mchs.gov.ru", "RU-MOS", "Московская область",
        "dalveter_mchs_news_moscow_oblast_gate_v1", "mchs_news_moscow_oblast_v1.bin",
        Regex("/deyatelnost/press-centr/vse-novosti/[0-9]{7}"),
    );

    internal fun acceptsArticlePath(path: String?) = path != null && articlePath.matches(path)

    companion object {
        fun forSelectedRegion(regionId: String?): MchsNewsSource? =
            regionId?.let { exact -> entries.singleOrNull { it.regionId == exact } }
    }
}
