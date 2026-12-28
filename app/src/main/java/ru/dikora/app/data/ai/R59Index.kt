package ru.dikora.app.data.ai

import org.json.JSONObject

internal fun r59Key(q: String): String = taxonKey(q).trimEnd('?', '.', '!').replaceFirst(
    Regex("^(?:где встречается|где обитает|где наблюдали|где отмечен|расскажи про|что такое|кто такой|кто такая|научное название|латинское название|найди|покажи|вид) "), ""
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
        val regional = a.optString("regionalNotes")
        val occurrence = (0 until (evidence?.length() ?: 0)).mapNotNull { evidence?.optJSONObject(it) }
            .firstOrNull { it.optString("kind") == "RUSSIAN_OCCURRENCES" &&
                it.optString("sourceUrl").startsWith("https://api.gbif.org/v1/occurrence/search?") }
            ?.optString("sourceUrl")
        val base = if (latin != null && occurrence != null && regional.startsWith("Пример") && regional.contains("GBIF"))
            listOf(id, title, fact, url, regional, occurrence)
        else listOf(id, title, fact, url)
        val card = base + listOf(a.optString("category"), a.optString("summary"))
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

internal fun r59Details(question: String, card: List<String>): String {
    val q = taxonKey(question)
    val where = q.startsWith("где ")
    val details = if (where || q.startsWith("расскажи про ") || q == taxonKey(card[1])) {
        if (card.size == 8) "\n\n" + card[4] + "\nИсточник наблюдений · " + card[5]
        else if (where) "\n\nНет подтверждённых примеров регионов в R59." else ""
    } else ""
    return card[2] + "\nИсточник R59 · " + card[3] + details
}

// Only built-in public text crosses the network. The original user question stays on the device.
internal fun r59PublicPrompt(card: List<String>): String = when (card.first()) {
    "fish-perch-eu" -> "Какое научное название у окуня?"
    "gear-layering" -> "Зачем слои одежды?"
    "guide-first-outing" -> "Как планировать маршрут?"
    "guide-leave-no-trace" -> "Как наблюдать за животными?"
    else -> card[1]
}

internal fun wantsR59Overview(q: String): Boolean =
    listOf("расскажи про ", "что такое ", "кто такой ", "кто такая ").any { taxonKey(q).startsWith(it) }

internal fun r59Overview(card: List<String>): String {
    if (card.size < 6) return ""
    val category = card[card.lastIndex - 1]
    if (category !in setOf("FISH", "BIRDS", "MAMMALS", "INSECTS", "AMPHIBIANS", "REPTILES", "PLANTS", "TRACKS", "GEAR"))
        return "\nОткройте полную статью R59 и проверьте ограничения в первоисточнике."
    val summary = card.last()
    if (summary.isBlank() || Regex("съедоб|ядовит|лечени|дозиров|патрон|оружи|первая помощь", RegexOption.IGNORE_CASE).containsMatchIn(summary)) return ""
    return "\nАннотация R59 (частичная проверка) · " + summary
}
