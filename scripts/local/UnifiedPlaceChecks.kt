import ru.dikora.app.data.*
import ru.dikora.app.data.map.*
fun main() {
    var passed = 0
    fun test(name: String, condition: Boolean) { check(condition) { name }; println("PASS $name"); passed++ }
    val origin = PlaceCoordinates(55.0, 37.0)
    fun place(id: String, name: String, category: PlaceCategory = PlaceCategory.OTHER, favorite: Boolean = false, lon: Double? = 37.01) =
        PlaceEntry(id, name, "", 1, category, 55.0, lon, isFavorite = favorite)
    val a = place("a", "Берёзовая стоянка", PlaceCategory.CAMP, true)
    val b = place("b", "Березовый берег", PlaceCategory.FISHING)
    val c = place("c", "Сосны", PlaceCategory.CAMP)
    val rows = listOf(a,b,c)
    fun ids(query: String, category: PlaceCategory? = null, favorites: Boolean = false) =
        nearbySavedPlaces(origin, rows, category, favorites, query = query)!!.matches.map { it.place.id }
    test("case and yo", ids("БЕРЕЗ") == listOf("a", "b"))
    test("trim", ids("  стоянка ") == listOf("a"))
    test("combined category", ids("берез", PlaceCategory.FISHING) == listOf("b"))
    test("combined favorites", ids("берез", favorites = true) == listOf("a"))
    test("empty query preserves results", ids(" ") == listOf("a", "b", "c"))
    test("no match", ids("нет").isEmpty())
    test("normalization NFKC", normalizePlaceName(" ＡЁ ") == "aе")
    test("conflicting copies excluded", nearbySavedPlaces(origin, listOf(a, a.copy(name = "different"), a), query = "берез")!!.excluded == 1)
    test("invalid coordinates excluded", nearbySavedPlaces(origin, listOf(a.copy(longitude = null)), query = "берез")!!.excluded == 1)
    test("limit and counts", nearbySavedPlaces(origin, rows, limit = 1, query = "берез")!!.let { it.totalMatches == 2 && it.matches.size == 1 })
    val partial = a.copy(id = "partial", name = "Берёза")
    val other = b.copy(id = "other", name = "Река")
    val whole = a.copy(id = "whole", name = "Берёза", note = "Река")
    val combined = nearbySavedPlaces(origin, listOf(partial, other, whole), query = " БЕРЕЗ река ")!!
    test("multi-term search resets matches per place", combined.totalMatches == 1 && combined.matches.single().place == whole)
    test("invalid origin", nearbySavedPlaces(PlaceCoordinates(Double.NaN, 0.0), rows) == null)
    var cancelled = false
    try { nearbySavedPlaces(origin, rows, query = "берез", checkCancellation = { throw java.util.concurrent.CancellationException() }) } catch(e: java.util.concurrent.CancellationException) { cancelled = true }
    test("cancellation", cancelled)
    println("$passed checks passed")
}
