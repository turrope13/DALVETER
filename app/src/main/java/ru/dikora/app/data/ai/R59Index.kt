package ru.dikora.app.data.ai

import org.json.JSONObject

internal fun r59Key(q: String): String = taxonKey(q).trimEnd('?', '.', '!').replaceFirst(
    Regex("^(?:расскажи про|что такое|кто такой|кто такая|научное название|латинское название|найди|покажи|вид) "), ""
)

internal fun readR59(raw: String): Map<String, List<String>?> {
    val root = JSONObject(raw)
    require(root.getInt("revision") == 59)
    val rows = root.getJSONArray("articles")
    require(rows.length() == 1000)
    val index = mutableMapOf<String, List<String>?>()
    val ids = mutableSetOf<String>()
    for (i in 0 until rows.length()) {
        val a = rows.getJSONObject(i)
        val id = a.getString("id")
        require(ids.add(id))
        if (a.optBoolean("isArchived") || a.optString("sourceStatus") !in setOf("VERIFIED", "PARTIALLY_VERIFIED")) continue
        val title = a.getString("title")
        val evidence = a.optJSONArray("evidence")
        val taxUrl = (0 until (evidence?.length() ?: 0)).mapNotNull { evidence?.optJSONObject(it) }
            .firstOrNull { it.optString("kind") == "TAXONOMY" && it.optString("sourceUrl").startsWith("https://") }
            ?.optString("sourceUrl")
        val latin = a.optString("scientificName", "").takeIf { taxUrl != null && it.isNotBlank() && it != "null" }
        val url = if (latin != null) taxUrl.orEmpty() else a.optString("sourceUrl")
        if (!url.startsWith("https://")) continue
        val fact = latin?.let { "Научное название: $it. Подтверждено только название." }
            ?: "Карточка найдена. Для подробностей откройте статью и проверьте источник."
        val card = listOf(id, title, fact, url)
        val names = mutableListOf(title, latin.orEmpty())
        a.optJSONArray("synonyms")?.let { synonyms ->
            for (j in 0 until synonyms.length()) names.add(synonyms.getString(j))
        }
        for (name in names.filter { it.isNotBlank() }) {
            val key = taxonKey(name).trimEnd('?', '.', '!')
            index[key] = if (key in index && index[key]?.first() != id) null else card
        }
    }
    return index
}