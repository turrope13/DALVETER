package ru.dikora.app.data.news

/** Only independently observed publishers. Region IDs are explicit user-selected catalog keys, never title inference. */
internal enum class MchsNewsSource(
    val publisherName: String,
    val feedUrl: String,
    val host: String,
    val regionId: String?,
    internal val gateName: String,
    internal val cacheFileName: String,
    private val articlePath: Regex,
) {
    FEDERAL(
        "МЧС России", MCHS_PUBLIC_NEWS_FEED, "mchs.gov.ru", null,
        "dalveter_mchs_news_gate_v1", "mchs_news_v1.bin",
        Regex("/deyatelnost/press-centr/(aktualno|novosti|vnimanie|vse-novosti)/[0-9]{5,12}/?"),
    ),
    TATARSTAN(
        "ГУ МЧС России по Республике Татарстан",
        "https://16.mchs.gov.ru/deyatelnost/press-centr/vse-novosti/rss", "16.mchs.gov.ru", "RU-TA",
        "dalveter_mchs_news_tatarstan_gate_v1", "mchs_news_tatarstan_v1.bin",
        Regex("/deyatelnost/press-centr/vse-novosti/[0-9]{7}"),
    );

    internal fun acceptsArticlePath(path: String?) = path != null && articlePath.matches(path)

    companion object {
        fun forSelectedRegion(regionId: String?): MchsNewsSource? =
            if (regionId == TATARSTAN.regionId) TATARSTAN else null
    }
}

