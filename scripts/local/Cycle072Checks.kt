import ru.dikora.app.data.core.*
import java.util.concurrent.CancellationException

private data class Place(val id:String, val title:String, val position:String?, val note:String = "скрытая запись")
private fun test(label:String, run:()->Unit) {
    run()
    println("PASS $label")
}
fun main() {
    val east=Place("east","Озёра","65.00000, 175.25000")
    val west=Place("west","Сопка","65.00000, -175.25000")
    val origin=Place("missing","Без координат",null)
    val raw=mutableListOf(east,west,origin)
    val index=OfflineIndex(raw,Place::position){sequenceOf(it.title,"Места")}
    raw.clear()
    test("snapshot isolated") { check(index.search("")==listOf(east,west,origin)) }
    test("Russian query across visible fields") { check(index.search("МЕСТА озера")==listOf(east)) }
    test("private notes omitted") { check(index.search("скрытая").isEmpty()) }
    test("punctuation is not a wildcard") { check(index.search("???").isEmpty()) }
    test("overlong query denied") { check(index.search(" ".repeat(257)).isEmpty()) }
    test("decimal pair respects west sign") { check(index.search("65.00000, -175.25000")==listOf(west)) }
    test("east sign differs") { check(index.search("65, 175.25")==listOf(east)) }
    test("Russian decimal commas and semicolon") { check(index.search("65,00; −175,25")==listOf(west)) }
    test("space separated values") { check(index.search("65,0 175,25")==listOf(east)) }
    test("invalid latitude blocked") { check(index.search("91, 175.25").isEmpty()) }
    test("invalid longitude blocked") { check(index.search("65, 180.25").isEmpty()) }
    test("ambiguous separator blocked") { check(index.search("65,00,175,25").isEmpty()) }
    test("digits beyond displayed precision blocked") { check(index.search("65.000000, 175.25").isEmpty()) }
    test("no coordinate match in ordinary entry") { check(OfflineIndex(listOf("65 175 25")){sequenceOf(it)}.search("65, -175.25").isEmpty()) }
    val many=(1..2049).map { Place(it.toString(),if(it==2049)"Дальний берег" else "Стоянка №$it", null) }
    val full=OfflineIndex(many){sequenceOf(it.title)}
    test("last item discoverable beyond previous limits") { check(full.search("Дальний берег").single()==many.last()) }
    test("numeric title searchable") { check(full.search("Стоянка 2048").single()==many[2047]) }
    test("cooperative cancellation") {
        var steps=0
        check(runCatching { full.search("озеро") { if(++steps==5)throw CancellationException() } }.exceptionOrNull() is CancellationException)
    }
    test("pages preserve order without omissions") {
        val matches=full.search("")
        val first=offlinePage(matches,0)
        check(first.total==2049 && first.count==257 && !first.hasPrevious && first.hasNext)
        check((0 until first.count).flatMap{ offlinePage(matches,it).rows }==matches)
    }
    test("last page clamped") {
        val tail=offlinePage(many,Int.MAX_VALUE)
        check(tail.hasPrevious && !tail.hasNext && tail.rows.single()==many.last())
    }
    test("negative page clamped") { check(offlinePage(many,Int.MIN_VALUE).number==0) }
    test("empty page") { check(offlinePage(emptyList<Int>(),2).count==0) }
    test("invalid page size") { check(runCatching{offlinePage(many,0,0)}.isFailure) }
    test("duplicates removed and conflicting rows rejected") {
        val rows=reviewOfflineRecords(listOf(east,east,west,west.copy(title="другая запись"),origin.copy(id=""))){it.id}
        check(rows.records==listOf(east) && rows.conflictCount==1 && rows.blankCount==1)
    }
}
