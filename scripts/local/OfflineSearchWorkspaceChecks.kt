package ru.dikora.app.data.core

import java.util.concurrent.CancellationException
import kotlin.random.Random

private data class Place(val number: Int, val primary: String, val category: String, val coordinates: String? = null)
private fun index(rows: List<Place>) = OfflineIndex(rows, Place::coordinates) { sequenceOf(it.primary, it.category) }

private fun reference(rows: List<Place>, query: String): List<Place> {
    val needle = LocalTextQuery.normalize(query)
    val terms = needle.split(' ').filter(String::isNotEmpty).distinct()
    fun fields(row: Place) = listOf(row.primary, row.category).map(LocalTextQuery::normalize)
    fun rank(values: List<String>): Int = values.minOf { field ->
        when {
            field == needle -> 0
            field.startsWith(needle) -> 1
            field.contains(" $needle") -> 2
            else -> 3
        }
    }
    return rows.filter { row -> terms.all { term -> fields(row).any { it.contains(term) } } }
        .sortedBy { row -> rank(fields(row)) }
}

fun main() {
    var count = 0
    fun test(name: String, block: () -> Unit) { block(); count++; println("PASS $name") }
    val fixtures = listOf(Place(0, "Речной", "Окунь"), Place(1, "Речной сад", "Другое"),
        Place(2, "Окунь", "Другое"), Place(3, "Речной окунь", "Река"),
        Place(4, "Летний речной окунь", "Река"), Place(5, "Речной окунь сегодня", "Река"))
    test("coordinate search treats only exact antimeridian aliases as equivalent") {
        val rows = listOf(Place(0, "East alias", "", "63.25, 180.00000"),
            Place(1, "West alias", "", "63.25, -180.00000"),
            Place(2, "East nearby", "", "63.25, 179.99999"),
            Place(3, "West nearby", "", "63.25, -179.99999"),
            Place(4, "Other latitude", "", "63.24, 180.00000"))
        val lookup = index(rows)
        check(lookup.search("63,25; -180") == rows.take(2)) { "West alias missed east record" }
        check(lookup.search("63.25, +180") == rows.take(2)) { "East alias missed west record" }
        check(lookup.search("63.25, 179.99999") == listOf(rows[2]))
        check(lookup.search("63.25, -179.99999") == listOf(rows[3]))
        check(lookup.search("63.24, -180") == listOf(rows[4]))
        check(lookup.search("63.25, 180.00001").isEmpty())
    }
    test("cross-field partial matches never leak to the next record") {
        check(index(fixtures).search("Речной окунь").map { it.number } == listOf(3, 5, 4, 0))
    }
    test("stable ranking and Cyrillic normalization agree with independent oracle") {
        val rng = Random(56117)
        val fields = listOf("Озёра", "Сосновый бор", "Речной окунь", "рекА", "СОЙКА", "Крутой берег", "", "Зимний сосновый бор", "сойка")
        val queries = listOf("озера река", "сосновый бор", "окуНЬ речной", "берег крутой", "сойка сойка")
        repeat(150) {
            val rows = List(46) { i -> Place(i, fields.random(rng), fields.random(rng)) }
            val q = queries.random(rng)
            check(index(rows).search(q) == reference(rows, q))
        }
    }
    test("coordinate, invalid, blank and single-term requests allocate no multi-term workspace") {
        val rows = listOf(Place(0, "Бор", "Река", "55.2, 37.1"), Place(1, "Речной", "Окунь", "55.2, -37.1"))
        val source = index(rows)
        val unexpected: (Int) -> BooleanArray = { error("unexpected workspace") }
        check(source.searchWithMatchAllocation("55,2; -37,1", unexpected) == listOf(rows[1]))
        check(source.searchWithMatchAllocation("55,2; +37,1", unexpected) == listOf(rows[0]))
        check(source.searchWithMatchAllocation("bad".repeat(90), unexpected).isEmpty())
        check(source.searchWithMatchAllocation("%%!!", unexpected).isEmpty())
        check(source.searchWithMatchAllocation(" ", unexpected) == rows)
        check(source.searchWithMatchAllocation("бор", unexpected) == listOf(rows[0]))
        check(source.searchWithMatchAllocation("бор бор", unexpected) == listOf(rows[0]))
        check(index(emptyList()).searchWithMatchAllocation("речной окунь", unexpected).isEmpty())
    }
    test("cancellation and overlapping queries do not share match bits") {
        val source = index(fixtures)
        val signal = CancellationException("obsolete")
        var polls = 0
        check(runCatching { source.search("речной окунь") { if (++polls == 4) throw signal } }.exceptionOrNull() === signal)
        var nested = false
        val rows = source.search("речной окунь") {
            // Trigger between matching the first and second outer fields.
            if (++polls == 8) {
                nested = true
                check(source.search("сад окунь").isEmpty())
            }
        }
        check(nested && rows == reference(fixtures, "речной окунь"))
    }
    test("multi-term large offline search allocates just one reusable match state") {
        val rows = List(10_000) { i -> fixtures[i % fixtures.size].copy(number = i) }
        var allocations = 0
        val actual = index(rows).searchWithMatchAllocation("речной окунь", { n ->
            allocations++
            BooleanArray(n)
        })
        check(actual == reference(rows, "речной окунь"))
        println("OFFLINE_SEARCH rows=${rows.size} match_arrays=$allocations")
        check(allocations == 1) { "a multi-term pass allocated per record" }
    }
    println("Offline search workspace: $count scenarios passed")
}
