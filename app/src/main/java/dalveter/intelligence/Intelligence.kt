package dalveter.intelligence

import java.util.Locale

data class Article(val id: String, val title: String, val excerpt: String, val tags: Set<String> = emptySet())
data class Hit(val article: Article, val score: Int)
enum class Intent { EMERGENCY, EQUIPMENT, ROUTE, KNOWLEDGE, UNKNOWN }
data class Reply(val intent: Intent, val text: String, val sources: List<Hit> = emptyList())

data class Trip(val hours: Double, val distanceKm: Double, val people: Int, val overnight: Boolean, val offlineMap: Boolean?, val backupPower: Boolean?, val contactPlan: Boolean?) {
    init { require(hours.isFinite() && hours in 0.1..720.0); require(distanceKm.isFinite() && distanceKm in 0.0..3000.0); require(people in 1..100) }
}
data class ChecklistItem(val id: String, val label: String, val checked: Boolean?)
data class TripReview(val checklist: List<ChecklistItem>, val averageSpeedKmh: Double, val notes: List<String>)

internal val stop = setOf("как", "что", "это", "для", "или", "мне", "можно", "про", "при", "какой", "какие", "нужно", "надо")
private val tokenPattern = Regex("[\\p{L}\\p{N}]+")
internal fun tokens(value: String): Set<String> = tokenPattern.findAll(value.take(8192).lowercase(Locale.ROOT).replace('ё','е')).map { it.value }.filter { it.length >= 2 && it !in stop }.toSet()
internal fun match(a: String, b: String): Boolean = a == b || (a.length >= 5 && b.length >= 5 && a.take(5) == b.take(5)) || (a.length == 5 && b.length == 5 && a.take(4) == b.take(4) && a.last() in "аыяиеуою" && b.last() in "аыяиеуою")

/** Immutable inverted index. Keys encode exactly the existing match() relation. */
class LocalIndex(articles: List<Article>) {
    private data class Posting(val entry: Int, val fields: Int)
    init { require(articles.all { it.id.isNotBlank() && it.title.isNotBlank() && it.excerpt.isNotBlank() }); require(articles.map { it.id }.distinct().size == articles.size) }
    private val entries = articles.map { it.copy(tags = java.util.Collections.unmodifiableSet(it.tags.toSet())) }
    private val postings: Map<String, List<Posting>> = buildMap {
        val index = HashMap<String, MutableList<Posting>>()
        this@LocalIndex.entries.forEachIndexed { id, article ->
            val fields = HashMap<String, Int>()
            fun add(words: Set<String>, mask: Int) {
                for (word in words) for (key in keys(word)) fields[key] = (fields[key] ?: 0) or mask
            }
            add(tokens(article.title), 1); add(article.tags.flatMap(::tokens).toSet(), 2); add(tokens(article.excerpt), 4)
            fields.forEach { (key, mask) -> index.getOrPut(key) { ArrayList() }.add(Posting(id,mask)) }
        }
        putAll(index)
    }
    private fun keys(word: String): List<String> = when {
        word.length < 5 -> listOf("e:$word")
        word.length == 5 && word.last() in "аыяиеуою" -> listOf("p:${word.take(5)}", "s:${word.take(4)}")
        else -> listOf("p:${word.take(5)}")
    }
    fun search(query: String, limit: Int = 5): List<Hit> {
        require(limit in 1..50)
        val terms = tokens(query)
        if (terms.isEmpty() || entries.isEmpty()) return emptyList()
        val scores = IntArray(entries.size)
        val masks = IntArray(entries.size)
        val touched = IntArray(entries.size)
        for (term in terms) {
            var count = 0
            for (key in keys(term)) for (p in postings[key].orEmpty()) {
                if (masks[p.entry] == 0) touched[count++] = p.entry
                masks[p.entry] = masks[p.entry] or p.fields
            }
            for (i in 0 until count) {
                val id = touched[i]; val mask = masks[id]
                scores[id] += (if (mask and 1 != 0) 5 else 0) + (if (mask and 2 != 0) 3 else 0) + (if (mask and 4 != 0) 1 else 0)
                masks[id] = 0
            }
        }
        val best = compareByDescending<Hit> { it.score }.thenBy { it.article.id }
        val heap = java.util.PriorityQueue<Hit>(limit, best.reversed())
        this@LocalIndex.entries.forEachIndexed { id, article ->
            if (scores[id] > 0) {
                val h = Hit(article, scores[id])
                if (heap.size < limit) heap.add(h)
                else if (best.compare(h,heap.peek()) < 0) { heap.poll(); heap.add(h) }
            }
        }
        return heap.sortedWith(best)
    }
}

class Assistant(private val index: LocalIndex, private val expandSearch: Boolean = false) {
    private val discovery = Discovery(index)
    private fun find(query: String, limit: Int): List<Hit> = if (expandSearch) discovery.search(query, limit) else index.search(query, limit)
    fun answer(query: String): Reply = answer(query, 5)
    fun answer(query: String, resultLimit: Int): Reply {
        require(resultLimit in 1..50)
        val q = query.take(8192).lowercase(Locale.ROOT).replace('ё','е').replace(guardSpace," ")
        if (emergency.containsMatchIn(q)) return emergencyReply()
        if (query.length > 8192) return Reply(Intent.UNKNOWN, "Сократите запрос до 8192 символов. При непосредственной угрозе жизни звоните 112, если доступна связь.")
        if (sensitive.containsMatchIn(q)) return Reply(Intent.UNKNOWN, "Офлайн-помощник не подтверждает съедобность, диагноз или лечение. Не полагайтесь на автоматическое определение; при подозрении на отравление обращайтесь за медицинской помощью.")
        if (equipment.containsMatchIn(q)) return Reply(Intent.EQUIPMENT, "Откройте чек-лист подготовки. Проверьте карту, связь, питание устройств, одежду по условиям и план возвращения. Уточните длительность и условия похода.")
        if (route.containsMatchIn(q)) return Reply(Intent.ROUTE, "Для расчёта средней плановой скорости укажите расстояние и время. Для оценки маршрута нужны актуальные сведения о местности и погоде. Без них безопасный проход не гарантируется.", find(query, resultLimit))
        val hits = find(query, resultLimit)
        if (hits.isEmpty()) return Reply(Intent.UNKNOWN, "В локальной базе не найдено подходящей информации. Уточните запрос или откройте справочник.")
        return Reply(Intent.KNOWLEDGE, "Найдены материалы локального справочника. Проверьте источники и актуальность сведений.", hits)
    }
    private companion object {
        val guardSpace = Regex("[\\s\\p{Z}]+")
        val emergency = Regex("(?<![\\p{L}\\p{N}])(?:sos|сос|112)(?![\\p{L}\\p{N}])|заблуд|потерялся|потерялась|потерялись|не знаю где нахожусь|не могу дышать|не дышит|сильное кровотечение|без сознания|угроза жизни|сломал[аи]? ногу|срочно спас|не могу найти дорогу|тонет|тону|провалил[аи]?сь под лед|провалился под лед|сильное обморожение|тяжелое отравление|вызовите скорую|вызовите спасателей|не хватает воздуха|потерял сознание|потеряла сознание|не могу выбраться")
        val sensitive = Regex("съедоб|ядовит|можно ли есть|можно съесть|отрав|дозиров|таблетк|лечить")
        val equipment = Regex("снаряж|рюкзак|чек.?лист|что взять|экипиров")
        val route = Regex("маршрут|расстояни|скорость|километр|переход")
        fun emergencyReply() = Reply(Intent.EMERGENCY, "Если существует непосредственная угроза жизни, звоните 112, если доступна связь. Передайте спасателям координаты и описание ситуации. Помощник не вызывает спасателей и не подтверждает отправку SOS.")
    }
    fun review(trip: Trip): TripReview {
        val items = mutableListOf(ChecklistItem("map", "Офлайн-карта", trip.offlineMap), ChecklistItem("power", "Резервное питание", trip.backupPower), ChecklistItem("contact", "План связи и возвращения", trip.contactPlan), ChecklistItem("water", "Запас воды и план пополнения", null), ChecklistItem("weather", "Актуальный прогноз и предупреждения", null), ChecklistItem("clothing", "Одежда по условиям", null), ChecklistItem("firstaid", "Аптечка", null))
        if (trip.overnight) items += ChecklistItem("shelter", "Ночлег и теплоизоляция", null)
        val notes = mutableListOf("Скорость рассчитана по заданному времени, без учёта рельефа и остановок.", "Чек-лист не является подтверждением безопасности маршрута.")
        if (trip.offlineMap != true) notes += "Офлайн-карта не подтверждена."
        if (trip.contactPlan != true) notes += "План связи не подтверждён."
        if (trip.backupPower != true) notes += "Резервное питание не подтверждено."
        return TripReview(items.toList(), trip.distanceKm / trip.hours, notes.toList())
    }
}
