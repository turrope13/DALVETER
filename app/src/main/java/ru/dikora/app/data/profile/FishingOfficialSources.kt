package ru.dikora.app.data.profile

internal data class FishingOfficialSource(val label: String, val url: String)

/** Editorial links only. Region is not a classification of a body of water. */
internal object FishingOfficialSources {
    private val national = FishingOfficialSource(
        "Справочник Росрыболовства",
        "https://fish.gov.ru/dokumenty/spravochnaya-informacziya/",
    )
    private val kaliningrad = listOf(
        FishingOfficialSource(
            "Западно-Балтийское территориальное управление",
            "https://fish.gov.ru/territorial_adm/zapadno-baltijskoe/",
        ),
        national,
    )
    private val chukotka = listOf(
        FishingOfficialSource(
            "Северо-Восточное территориальное управление",
            "https://fish.gov.ru/territorial_adm/severo-vostochnoe/",
        ),
        FishingOfficialSource(
            "Дальневосточный бассейн · официальная справочная страница",
            "https://prim.fish.gov.ru/activities/organizatsiya-rybolovstva/vnesenie-izmeneniy/",
        ),
        FishingOfficialSource(
            "Восточно-Сибирское территориальное управление · каталог документов",
            "https://vstu.fish.gov.ru/docs/prikazi-i-rasporiazheniia-mini/",
        ),
        national,
    )
    private val fallback = listOf(national)

    fun forRegion(regionId: String?): List<FishingOfficialSource> = when (regionId) {
        "RU-KGD" -> kaliningrad
        "RU-CHU" -> chukotka
        else -> fallback
    }
}
