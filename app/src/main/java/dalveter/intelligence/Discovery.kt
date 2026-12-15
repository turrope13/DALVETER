package dalveter.intelligence

/** Optional conservative synonym expansion; exact search results remain first. */
class Discovery(private val index: LocalIndex) {
    private val groups = listOf(setOf("карта", "картография", "навигация"), setOf("аккумулятор", "пауэрбанк", "зарядка", "питание"), setOf("ночлег", "палатка", "бивак"), setOf("снаряжение", "экипировка", "рюкзак"))
    fun search(query: String, limit: Int = 5): List<Hit> {
        require(limit in 1..50)
        if (query.length > 8192) return emptyList()
        val primary = index.search(query, limit)
        if (primary.size == limit) return primary
        val terms = tokens(query)
        val alternatives = groups.filter { group -> group.any { word -> terms.any { match(it,word) } } }.flatten().distinct().sorted()
        if (alternatives.isEmpty()) return primary
        val extra = index.search(alternatives.joinToString(" "), 50).filterNot { hit -> primary.any { it.article.id == hit.article.id } }
        return (primary + extra).take(limit)
    }
}
