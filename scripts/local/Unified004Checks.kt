import ru.dikora.app.data.backup.*
import ru.dikora.app.data.journal.*
import java.io.*
import java.time.*

fun main() {
    var passed=0
    fun test(name:String, block:()->Unit) { block(); passed++; println("PASS $name") }
    fun reader(vararg bytes:Int, limit:Long=100) = ZipStreamReader(bytes.map{it.toByte()}.toByteArray().inputStream(),limit)
    fun bad(n:Int) = object:InputStream(){override fun read()=n; override fun read(b:ByteArray,off:Int,len:Int)=n}
    test("read exact budget and EOF") {val r=reader(1,2,3,limit=3); val b=ByteArray(3); check(r.readExact(b)); check(b.contentEquals(byteArrayOf(1,2,3))); check(r.read()==-1);check(r.position==3L)}
    test("reject byte over budget") {val r=reader(1,2,limit=1);check(r.read()==1);check(runCatching{r.read()}.isFailure)}
    test("reject bulk over budget") {val r=reader(1,2,limit=1);check(runCatching{r.read(ByteArray(20),0,20)}.isFailure)}
    test("pushback not double counted") {val r=reader(1,2,3,4,limit=4);check(r.peekU32()==0x04030201L);check(r.position==0L);check(r.readU32()==0x04030201L);check(r.position==4L);check(r.read()==-1)}
    test("unread and partial bulk") {val r=reader(1,2,3,4,limit=4);val b=ByteArray(2);check(r.readExact(b));r.unread(b,0,2);val all=ByteArray(4);check(r.readExact(all));check(all.contentEquals(byteArrayOf(1,2,3,4)))}
    test("little endian U16") {check(reader(255,1).readU16()==511)}
    test("little endian U64") {check(reader(1,2,3,4,5,6,7,8).readU64()==0x0807060504030201L)}
    test("truncated header") {check(runCatching{reader(1,2).readU32()}.isFailure)}
    test("no rewind before start") {check(runCatching{reader(1).unread(byteArrayOf(1),0,1)}.isFailure)}
    test("bounds checked") {val r=reader(1);check(runCatching{r.read(ByteArray(2),1,2)}.isFailure)}
    test("stalled stream rejected") {check(runCatching{ZipStreamReader(bad(0)).readExact(ByteArray(3))}.isFailure)}
    test("invalid negative read rejected") {check(runCatching{ZipStreamReader(bad(-2)).readExact(ByteArray(3))}.isFailure)}
    test("invalid oversized read rejected") {check(runCatching{ZipStreamReader(bad(4)).readExact(ByteArray(3))}.isFailure)}
    test("invalid single byte rejected") {check(runCatching{ZipStreamReader(bad(256)).read()}.isFailure)}
    test("valid Unicode JSON") {val x="{\"title\":\"Лес 🌲\"}";check(decodeBackupUtf8(x.toByteArray())==x)}
    test("malformed UTF8 rejected") {check(runCatching{decodeBackupUtf8(byteArrayOf(0xc0.toByte(),0xaf.toByte()))}.isFailure)}
    test("truncated UTF8 rejected") {check(runCatching{decodeBackupUtf8(byteArrayOf(0xe2.toByte(),0x82.toByte()))}.isFailure)}
    test("literal replacement character accepted") {check(decodeBackupUtf8("\uFFFD".toByteArray())=="\uFFFD")}
    test("archive path traversal blocked") {listOf("../x","a/../x","/x","a//b","a\\b","C:x").forEach {check(!safeBackupPath(it,255,5))}}
    test("archive path length and depth") {check(!safeBackupPath("a/b/c",255,2));check(!safeBackupPath("abc",2,3));check(safeBackupPath("data/journal.json",255,5))}
    test("timestamp calendar validation") {check(validBackupTimestamp("2024-02-29T12:00:00Z"));check(!validBackupTimestamp("2023-02-29T12:00:00Z"));check(!validBackupTimestamp("2024-01-01T25:00:00Z"))}
    test("metadata exact limit") {val b=ZipMetadataBudget(10);check(b.consume(3,4));check(b.consume(3));check(!b.consume(1))}
    test("metadata overflow and negative values rejected without consumption") {val b=ZipMetadataBudget(10);check(!b.consume(Int.MAX_VALUE,Int.MAX_VALUE));check(!b.consume(-1,2));check(b.consume(10))}
    val zone=ZoneId.of("Europe/Moscow");val today=LocalDate.of(2026,1,15)
    fun outing(id:String,date:String,kind:OutingKind=OutingKind.REST)=OutingEntity(id=id,title=id,kind=kind,startedAt=LocalDate.parse(date).atStartOfDay(zone).toInstant().toEpochMilli())
    fun months(vararg rows:OutingEntity,kind:OutingKind?=null)=recentJournalCalendarMonths(rows.toList(),kind,today,zone)
    test("calendar six months including year boundary") {check(months().keys.toList()==(8..12).map{YearMonth.of(2025,it)}+YearMonth.of(2026,1));check(months().values.all{it==0})}
    test("calendar includes idle months") {val m=months(outing("a","2025-08-01"),outing("b","2026-01-15"));check(m.values.toList()==listOf(1,0,0,0,0,1))}
    test("calendar excludes old and future dates") {check(months(outing("a","2025-07-31"),outing("b","2026-01-16"),outing("c","2026-02-01")).values.sum()==0)}
    test("calendar kind filter") {check(months(outing("a","2026-01-01",OutingKind.FISHING),outing("b","2026-01-02"),kind=OutingKind.FISHING).values.sum()==1)}
    test("calendar identical duplicate collapses") {val a=outing("a","2026-01-01");check(months(a,a).values.sum()==1)}
    test("calendar conflicting and blank IDs excluded") {check(months(outing("a","2026-01-01"),outing("a","2026-01-02"),outing("","2026-01-03")).values.sum()==0)}
    test("calendar local timezone boundary") {val a=outing("a","2026-01-01").copy(startedAt=Instant.parse("2025-12-31T21:30:00Z").toEpochMilli());check(months(a)[YearMonth.of(2026,1)]==1)}
    println("UNIFIED 004: $passed scenarios passed")
}
