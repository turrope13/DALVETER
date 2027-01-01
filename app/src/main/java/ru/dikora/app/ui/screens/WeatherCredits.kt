package ru.dikora.app.ui.screens

import android.content.res.AssetManager
import org.json.JSONObject
import ru.dikora.app.data.core.huntingSources
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus
import ru.dikora.app.data.weather.GFS_ATTRIBUTION
import ru.dikora.app.data.weather.GFS_SOURCE_NAME
import ru.dikora.app.data.weather.MET_SOURCE_NAME
import ru.dikora.app.data.weather.WeatherForecast

internal enum class CreditGroup(val title: String) {
    FORECAST("Погода и астрономия"),
    MAPS("Карты"),
    IMAGES("Иллюстрации и фотографии"),
    REFERENCES("Справочник и официальные источники"),
    TYPE("Шрифты и иконки"),
    CODE("ПО и библиотеки")
}

internal fun licenseGroup(file: String) = when {
    file.startsWith("map") || file.startsWith("natural-earth") ||
        file.startsWith("androidsvg") || file.startsWith("open-location") -> CreditGroup.MAPS
    file.startsWith("sol-") || file.startsWith("llama-") -> CreditGroup.CODE
    else -> CreditGroup.TYPE
}

internal data class Credit(val title: String, val note: String, val url: String = "", val license: String = "", val licenseLabel: String = "Лицензия")

/** Only recognized model providers with centralized attribution; unknown sources keep their disclosure. */
internal fun hasCentralWeatherCredit(forecast: WeatherForecast): Boolean =
    forecast.sourceName == MET_SOURCE_NAME ||
        (forecast.sourceName == GFS_SOURCE_NAME && forecast.attribution == GFS_ATTRIBUTION && forecast.gfsCache != null)

internal fun AssetManager.loadCredits(group: CreditGroup): List<Credit> {
    fun json(file: String) = open("knowledge/$file.json").bufferedReader().use { JSONObject(it.readText()) }
    return when (group) {
        CreditGroup.FORECAST -> listOf(
            Credit("MET Norway · Locationforecast 2.0", "CC BY 4.0 · прогноз преобразован для отображения. Диапазоны температур рассчитаны по доступным точкам. Интервалы осадков 1 и 6 часов могут пересекаться.",
                "https://api.met.no/weatherapi/locationforecast/2.0/", "https://creativecommons.org/licenses/by/4.0/"),
            Credit("Условия MET Norway", "Штормовые предупреждения этим источником не передаются.",
                "https://docs.api.met.no/doc/TermsOfService.html", "https://docs.api.met.no/doc/License.html"),
            Credit("NOAA GFS · dynamical.org", "CC BY 4.0 · NOAA NWS NCEP GFS data processed by dynamical.org. Модельный прогноз преобразован для отображения. Облачность — среднее за предыдущий 1–6-часовой интервал модели. Суммы осадков объединены только при полном покрытии. Штормовые предупреждения не включены.",
                "https://dynamical.org/catalog/noaa-gfs-forecast/", "https://creativecommons.org/licenses/by/4.0/", licenseLabel = "Лицензия GFS"),
            Credit("Солнце и Луна · DALVETER", "Локальные приближённые расчёты. Восход и закат даны для открытого горизонта без поправки на рельеф. Фаза Луны не является наблюдением MET.")
        )
        CreditGroup.MAPS -> listOf(
            Credit("Natural Earth · 1:110m", "Обзорная карта v1 · общественное достояние. Не для навигации.",
                "https://www.naturalearthdata.com/", "https://www.naturalearthdata.com/about/terms-of-use/"),
            Credit("Mapsforge · 0.25.0", "Проект Mapsforge · LGPL v3 с оговоркой. Подробности в уведомлении.",
                "https://github.com/mapsforge/mapsforge/tree/4f81014aa238797c5c0999234da1b462bcf75b7c"),
            Credit("AndroidSVG · 1.4", "Paul LeBeau · Apache 2.0", "https://github.com/BigBadaboom/androidsvg"),
            Credit("Open Location Code", "Google · Apache 2.0 · адаптер DALVETER", "https://github.com/google/open-location-code/tree/448c1cb287d259c30c453474383a31467b632ac6")
        )
        CreditGroup.TYPE -> listOf(
            Credit("Manrope · 2019", "Manrope Project Authors · OFL 1.1", "https://github.com/googlefonts/manrope"),
            Credit("Inter · 2016", "Inter Project Authors · OFL 1.1", "https://github.com/rsms/inter"),
            Credit("Golos Text · 2019", "Golos Text Project Authors · OFL 1.1", "https://github.com/googlefonts/golos-text"),
            Credit("Tabler · 3.34.1 и 3.62.0", "Paweł Kuna · MIT", "https://github.com/tabler/tabler-icons"),
            Credit("Phosphor · 2.1.1", "Phosphor Icons · MIT", "https://github.com/phosphor-icons/core"),
            Credit("Meteocons · 2.0.0", "Bas Milius · MIT", "https://github.com/basmilius/weather-icons"),
            Credit("Material Design Icons · 0.14.15", "Google · Apache 2.0 · адаптация SVG для Android", "https://github.com/google/material-design-icons")
        )
        CreditGroup.CODE -> listOf(
            Credit("Sol · 2020", "Kyle Corry · MIT", "https://github.com/kylecorry31/sol"),
            Credit("llama.cpp · b4445", "Авторы ggml · MIT", "https://github.com/ggml-org/llama.cpp/tree/b4445")
        )
        CreditGroup.IMAGES -> buildList {
            add(Credit("Горы, прогноз на неделю и Луна", "Иллюстрации DALVETER · OpenAI ImageGen · 31.12.2026. Не показывают фактическое место или фазу Луны."))
            val photos = json("photo-credits")
            fun photo(item: JSONObject) {
                add(Credit(item.optString("description"), listOf(item.optString("author"),
                    item.optString("license"), item.optString("transformations")).joinToString(" · "),
                    item.optString("sourceUrl"), item.optString("licenseUrl")))
            }
            photos.keys().asSequence().sorted().forEach { key ->
                val item = photos.getJSONObject(key)
                photo(item)
                item.optJSONArray("gallery")?.let { gallery ->
                    repeat(gallery.length()) { photo(gallery.getJSONObject(it)) }
                }
            }
        }
        CreditGroup.REFERENCES -> buildList {
            add(Credit("Официальные источники", "Перед выездом проверьте действующую редакцию правил и ограничения региона. Ссылка не подтверждает разрешение."))
            huntingSources.forEach { add(Credit(it.label, it.region, it.url)) }
            val catalog = json("catalog-v1")
            val articles = catalog.getJSONArray("articles")
            repeat(articles.length()) {
                val article = articles.getJSONObject(it)
                val status = KnowledgeSourceStatus.entries.find { it.name == article.optString("sourceStatus") }
                add(Credit(article.getString("title"), listOf(article.optString("sourceTitle"),
                    status?.label ?: "Требует проверки", "Каталог №${catalog.getInt("revision")}").joinToString(" · "),
                    article.optString("sourceUrl")))
            }
        }
    }
}
