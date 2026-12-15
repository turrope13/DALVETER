import ru.dikora.app.ui.map.*
import ru.dikora.app.data.map.*

fun main() {
    val local = MapBasemapAvailability.Available("local credit", true)
    val online = MapBasemapAvailability.Available("online credit", false)
    val missing = MapBasemapAvailability.Unavailable("missing")
    var passed = 0
    fun test(name: String, checkCase: () -> Boolean) { check(checkCase()) { name }; passed++; println("PASS $name") }
    fun decide(catalog: MapSourceReadState, selected: Boolean, file: MapSourceReadState, enabled: Boolean, a: MapBasemapAvailability = missing, b: MapBasemapAvailability? = online): MapSourceSlot =
        selectMapSource(a, b, enabled, mapSourceBlockReason(catalog, selected, file), selected)
    val loading = MapSourceReadState.LOADING
    val ready = MapSourceReadState.READY
    val failed = MapSourceReadState.FAILED
    val unavailable = MapSourceSlot.UNAVAILABLE
    test("initial catalog blocks online even with remembered consent") { decide(loading, false, loading, true) == unavailable }
    test("failed catalog blocks online") { decide(failed, false, ready, true) == unavailable }
    test("selected file loading blocks online") { decide(ready, true, loading, true) == unavailable }
    test("selected file failure blocks online") { decide(ready, true, failed, true) == unavailable }
    test("selected offline renderer unavailable never falls back") { decide(ready, true, ready, true) == unavailable }
    test("offline has priority with consent") { decide(ready, true, ready, true, local) == MapSourceSlot.OFFLINE }
    test("offline works without consent") { decide(ready, true, ready, false, local) == MapSourceSlot.OFFLINE }
    test("no selected map and consent allows online") { decide(ready, false, ready, true) == MapSourceSlot.ONLINE }
    test("no consent blocks online") { decide(ready, false, ready, false) == unavailable }
    test("no selected map does not wait for irrelevant file") { decide(ready, false, loading, true) == MapSourceSlot.ONLINE }
    test("missing online provider") { decide(ready, false, ready, true, missing, null) == unavailable }
    test("unavailable online provider") { decide(ready, false, ready, true, missing, missing) == unavailable }
    test("online provider incorrectly in offline slot is blocked") { decide(ready, false, ready, false, online, null) == unavailable }
    test("offline provider incorrectly in online slot is blocked") { decide(ready, false, ready, true, missing, local) == unavailable }
    test("blocked reason overrides otherwise available source") { decide(loading, true, ready, true, local) == unavailable }
    test("offline summary uses attribution") { mapSourceSummary(local) == "Офлайн · local credit" }
    test("online summary uses attribution") { mapSourceSummary(online) == "Онлайн · online credit" }
    test("missing attribution identified") { mapSourceSummary(MapBasemapAvailability.Available(" ", true)) == "Офлайн · Источник не указан" }
    test("unavailable summary uses explanation") { mapSourceSummary(missing) == "missing" }
    val entry = OfflineMapCatalogEntry("id", "sample", 64, "a".repeat(64), 1, OfflineMapState.RENDERER_OPENED)
    test("verified selected catalog snapshot retains selection") { val s = OfflineMapCatalogSnapshot(listOf(entry), "id", 64); s.activeMap == entry && s.requestedActiveMapId == "id" }
    test("failed selected catalog snapshot retains requested id without active map") { val s = OfflineMapCatalogSnapshot(listOf(entry.copy(state = OfflineMapState.OPEN_FAILED)), null, 64, "id"); s.activeMap == null && s.requestedActiveMapId == "id" }
    test("verification in progress preserves requested selection") { val s = OfflineMapCatalogSnapshot(listOf(entry), "id", 64).copy(entries = listOf(entry.copy(state = OfflineMapState.VERIFYING))); s.activeMap == null && s.requestedActiveMapId == "id" }
    test("explicit deselection clears requested id") { val s = OfflineMapCatalogSnapshot(listOf(entry), null, 64); s.activeMap == null && s.requestedActiveMapId == null }
    var combinations = 0
    for (c in MapSourceReadState.entries) for (f in MapSourceReadState.entries) for (selected in listOf(false, true)) for (consent in listOf(false, true)) for (a in listOf(local, online, missing)) for (b in listOf(local, online, missing, null)) {
        val r = decide(c, selected, f, consent, a, b)
        if (r == MapSourceSlot.ONLINE) check(c == ready && !selected && consent && b == online)
        if (c != ready || selected && f != ready) check(r == unavailable)
        if (r == MapSourceSlot.OFFLINE) check(a == local && c == ready && (!selected || f == ready))
        combinations++
    }
    println("MAP_LAYER_NAMED_PASS=$passed")
    println("MAP_LAYER_MATRIX_PASS=$combinations")
}
