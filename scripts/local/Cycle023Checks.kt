import ru.dikora.app.data.core.LocalTextQuery
import ru.dikora.app.data.journal.*
import ru.dikora.app.data.planner.*
import ru.dikora.app.data.knowledge.*
import ru.dikora.app.data.backup.*
import java.io.*
import java.time.*
import java.nio.file.Files
import java.util.concurrent.CancellationException

fun main() {
    var passed=0
    fun test(name:String, block:()->Unit) { block(); passed++; println("PASS $name") }
    fun query(q:String,vararg fields:String)=LocalTextQuery(q).matches(fields.asSequence())
    test("unordered terms") {check(query("щука озеро","Озеро, щука"))}
    test("cross-field terms") {check(query("щука озеро","Озеро","Щука"))}
    test("all terms required") {check(!query("щука окунь","Щука"))}
    test("punctuation normalized") {check(query("северо-запад","Северо запад"))}
    test("canonical Unicode yo") {check(query("е\u0308лка","ЕЛКА"))}
    test("deduplicate query terms") {check(query("лес лес","Лес"))}
    test("unicode spaces") {check(query("лес\u00a0река","река лес"))}
    test("blank query") {check(query("   "))}
    test("punctuation only fails closed") {check(!query("!!!","anything"))}
    test("oversized query fails closed") {check(!query("a".repeat(257),"a".repeat(257)))}
    test("exact query bound") {check(query("a".repeat(256),"a".repeat(256)))}
    val zone=ZoneId.of("Europe/Moscow")
    val a=OutingEntity(id="a",kind=OutingKind.FISHING,title="Рыбалка",note="Щука",startedAt=1000)
    val b=a.copy(id="b",startedAt=2000,title="Озеро",note="Окунь")
    test("journal linked place and note") {check(filterJournalOutings(listOf(a,b),null,"озеро щука",null,zone,mapOf("a" to "Озеро"))==listOf(a))}
    test("journal terms never cross records") {check(filterJournalOutings(listOf(a,b),null,"озеро щука",null,zone).isEmpty())}
    test("journal identical rows collapse") {check(filterJournalOutings(listOf(a,a),null,"",null,zone)==listOf(a))}
    test("journal conflict not mutated or shown") {val rows=listOf(a,a.copy(note="другое"),b);check(filterJournalOutings(rows,null,"щука",null,zone).isEmpty());check(rows.size==3);check(journalExcludedIdentityCount(rows)==1)}
    test("blank identity rejected") {check(filterJournalOutings(listOf(a.copy(id="")),null,"",null,zone).isEmpty())}
    test("sort newest") {check(sortJournalHistory(listOf(a,b),false)==listOf(b,a))}
    test("sort oldest") {check(sortJournalHistory(listOf(b,a),true)==listOf(a,b))}
    test("sort ties deterministic") {val tied=b.copy(startedAt=a.startedAt);check(sortJournalHistory(listOf(tied,a),true)==listOf(a,tied));check(sortJournalHistory(listOf(tied,a),false)==listOf(a,tied))}
    val task=PlannerChecklistEntry("x","Проверить фонарь",PlannerChecklistKind.TASK,false)
    test("planner unordered terms") {check(reviewChecklist(listOf(task),"фонарь проверить",false).shown==listOf(task))}
    test("planner completed filter retained") {check(reviewChecklist(listOf(task.copy(isCompleted=true)),"фонарь",true).shown.isEmpty())}
    test("planner punctuation invalid") {check(reviewChecklist(listOf(task),"...",false).shown.isEmpty())}
    val k=KnowledgeEntry(KnowledgeArticle("a","Щука",KnowledgeCategory.FISH,"summary","body",null,"","","source",null,KnowledgeSourceStatus.NEEDS_VERIFICATION,null,true,1),KnowledgePersonalRecord("a"))
    test("knowledge duplicate collapse") {check(searchKnowledge(listOf(k,k),"щука")==listOf(k))}
    test("knowledge conflicting IDs excluded before filtering") {check(searchKnowledge(listOf(k,k.copy(article=k.article.copy(title="Окунь"))),"щука").isEmpty())}
    test("knowledge mismatched personal ID rejected") {check(searchKnowledge(listOf(k.copy(personal=KnowledgePersonalRecord("b"))),"щука").isEmpty())}
    test("knowledge explicitly archived still searchable") {val x=k.copy(article=k.article.copy(isArchived=true));check(searchKnowledge(listOf(x),"щука")==listOf(x))}
    fun bad(n:Int)=object:InputStream(){override fun read()=n;override fun read(b:ByteArray,off:Int,len:Int)=n}
    test("photo negative invalid") {check(runCatching{copyJournalPhotoBytes(bad(-2),ByteArrayOutputStream(),1)}.isFailure)}
    test("photo invalid oversized count") {check(runCatching{copyJournalPhotoBytes(bad(3),ByteArrayOutputStream(),1)}.isFailure)}
    test("photo stalled stream") {check(runCatching{copyJournalPhotoBytes(bad(0),ByteArrayOutputStream(),1)}.isFailure)}
    test("photo read bounded before overflow") {var requested=0;val out=ByteArrayOutputStream();val stream=object:InputStream(){override fun read()=1;override fun read(b:ByteArray,off:Int,len:Int):Int{requested=len;return len}};check(runCatching{copyJournalPhotoBytes(stream,out,3)}.isFailure);check(requested==4 && out.size()==0)}
    test("photo exact limit") {val out=ByteArrayOutputStream();check(copyJournalPhotoBytes(byteArrayOf(1,2).inputStream(),out,2)==2L);check(out.toByteArray().contentEquals(byteArrayOf(1,2)))}
    test("photo cancellation at EOF") {var calls=0;check(runCatching{copyJournalPhotoBytes(byteArrayOf().inputStream(),ByteArrayOutputStream(),1,{if(++calls==2)throw CancellationException()})}.exceptionOrNull() is CancellationException)}
    test("photo cancellation from beforeWrite") {var cancelled=false;val out=ByteArrayOutputStream();check(runCatching{copyJournalPhotoBytes(byteArrayOf(1).inputStream(),out,1,{if(cancelled)throw CancellationException()},{cancelled=true})}.isFailure);check(out.size()==0)}
    fun temp(block:(File)->Unit){val root=Files.createTempDirectory("cycle023").toFile();try{block(root)}finally{root.deleteRecursively()}}
    test("backup exact bytes persisted") {temp{val p=it.resolve("a");val bytes=ByteArray(65000){(it%127).toByte()};check(spoolBackupSnapshot(bytes.inputStream(),p,65000)==65000L);check(p.readBytes().contentEquals(bytes))}}
    test("backup cancelled after read before writing") {temp{val p=it.resolve("a");var cancelled=false;val input=object:InputStream(){override fun read()=1;override fun read(b:ByteArray,off:Int,len:Int):Int{cancelled=true;return 1}};check(runCatching{spoolBackupSnapshot(input,p,100){if(cancelled)throw CancellationException()}}.exceptionOrNull() is CancellationException);check(!p.exists())}}
    test("backup negative invalid count") {temp{val p=it.resolve("a");check(runCatching{spoolBackupSnapshot(bad(-2),p,100)}.isFailure);check(!p.exists())}}
    println("CYCLE 023: $passed scenarios passed")
}
