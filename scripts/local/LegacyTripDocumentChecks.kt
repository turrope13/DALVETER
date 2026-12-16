import ru.dikora.app.data.LegacyTripDocument
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

fun main() {
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS $name")}
    val row="""{"id":"new","title":"Поездка","kind":"FISHING","createdAt":1}"""
    fun bad(block:()->Unit) { check(runCatching(block).isFailure) }
    test("empty array preserves whitespace") {
        check(LegacyTripDocument.prepend(" \n[ \t] \n",row)==" \n["+row+" \t] \n")
    }
    test("old unknown fields and unsupported records preserved verbatim") {
        val old="""[ {"id":"old","kind":"FUTURE","extra":{"n":1.2300e+4}},null,17,["future"],{"text":"a\u0020b"} ]"""
        check(LegacyTripDocument.prepend(old,row)=="["+row+","+old.substring(1))
    }
    test("invalid documents and duplicate keys never invoke commit") {
        for(raw in listOf("[","{}","[1,]","[] trailing","[{\"id\":1,\"id\":2}]","[NaN]","[1e]")) {
            var writes=0
            bad { LegacyTripDocument.append({raw},{writes++;true},row) }
            check(writes==0)
        }
    }
    test("invalid new row fails without writing") {
        for(newRow in listOf("[]","{}", "{\"id\":1,\"id\":2}").filter{it!="{}"}) {
            var writes=0;bad { LegacyTripDocument.append({"[]"},{writes++;true},newRow) };check(writes==0)
        }
    }
    test("adapter validation failure before commit leaves document unchanged") {
        var raw="[]";var writes=0
        bad { LegacyTripDocument.append({raw},{raw=it;writes++;true},row){error("adapter rejected")} }
        check(raw=="[]" && writes==0)
    }
    test("confirmed append requires exact readback") {
        var raw="[null]"
        val updated=LegacyTripDocument.append({raw},{raw=it;true},row)
        check(updated==raw && raw=="["+row+",null]")
    }
    test("false commit with changed memory never reports success") {
        var raw="[]";bad { LegacyTripDocument.append({raw},{raw=it;false},row) }
        check(raw=="["+row+"]")
        requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).close()
    }
    test("true commit without matching readback never reports success") {
        val raw="[]";bad { LegacyTripDocument.append({raw},{true},row) }
        requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).close()
    }
    test("exclusive rejects before read or commit") {
        var reads=0;var writes=0
        requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
            bad { LegacyTripDocument.append({reads++;"[]"},{writes++;true},row) }
            check(reads==0 && writes==0)
        }
    }
    test("concurrent appends preserve all records and block exclusive during commit") {
        var raw="[null]"
        val pool=Executors.newFixedThreadPool(8)
        val start=CountDownLatch(1)
        try {
            val work=(1..64).map { i -> pool.submit<String> {
                check(start.await(5,TimeUnit.SECONDS))
                LegacyTripDocument.append({raw},{
                    check(LocalRestoreWriteBarrier.instance.tryExclusive()==null)
                    raw=it;true
                },"""{"id":"item-$i"}""")
            } }
            start.countDown();work.forEach{it.get(10,TimeUnit.SECONDS)}
            check(raw.endsWith(",null]"))
            for(i in 1..64) check(raw.split("""{"id":"item-$i"}""").size==2)
            requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).close()
        } finally { start.countDown();pool.shutdownNow() }
    }
    test("scanner rejects excessive nesting before mutation") {
        val raw="[".repeat(34)+"]".repeat(34)
        var writes=0;bad { LegacyTripDocument.append({raw},{writes++;true},row) };check(writes==0)
    }
    println("Legacy trip document: "+passed+" scenarios")
}
