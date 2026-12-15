package cycle034

import ru.dikora.app.data.core.*
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier
import ru.dikora.app.data.knowledge.*
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

private var passed = 0
private fun scenario(name: String, block: () -> Unit) { block(); passed++; println("PASS $name") }
private class Favorites(var rows: List<Any?> = emptyList()) {
    var commits = 0
    var commitOk = true
    var apply = true
    var readFails = false
    var failAfterWrite = false
    val lock = Any()
    fun store() = FavoriteIdStore(lock, {
        check(!readFails) { "read failed" }; rows.toList()
    }, { next ->
        commits++; if (apply) rows = next.toList(); if (failAfterWrite) readFails = true; commitOk
    })
}
private data class Row(val id: String, val title: String = "")
private const val ID = "00000000-0000-0000-0000-000000000001"
private const val OTHER = "00000000-0000-0000-0000-000000000002"
private fun collection() = KnowledgeCollection(ID, "Original", null, 1, 1, listOf("a", "b"))
private class CollectionMemory(var doc: CollectionDocument = CollectionDocument(collections = listOf(collection()))) : KnowledgeCollectionStorage {
    var writes = 0
    var readFails = false
    var uncertain = false
    override fun load() = if (readFails) CollectionLoadResult.Failure("read") else CollectionLoadResult.Success(doc)
    override fun update(transform: (CollectionDocument) -> CollectionDocument): CollectionWriteResult = synchronized(this) {
        if (readFails) return@synchronized CollectionWriteResult.NotWritten("read")
        val next = try { transform(doc) } catch (e: Exception) { return@synchronized CollectionWriteResult.NotWritten(e.message.orEmpty(), doc) }
        writes++; doc = next
        if (uncertain) CollectionWriteResult.Uncertain("uncertain",doc) else CollectionWriteResult.Updated(doc)
    }
}
fun main() {
    scenario("empty favorites") { check(Favorites().store().load().getOrThrow().isEmpty()) }
    scenario("stable ID encoding order") { val f=Favorites(listOf("z","a")); check(f.store().setFavorite("m",true,false).getOrThrow()==setOf("a","m","z")); check(f.rows==listOf("a","m","z")) }
    scenario("add") { val f=Favorites(); check(f.store().setFavorite("a",true,false).getOrThrow()==setOf("a")) }
    scenario("remove") { val f=Favorites(listOf("a","b")); check(f.store().setFavorite("a",false,true).getOrThrow()==setOf("b")) }
    scenario("blank ID rejected") { val f=Favorites(); check(f.store().setFavorite(" ",true).isFailure && f.commits==0) }
    scenario("duplicate persisted IDs rejected") { val f=Favorites(listOf("a","a")); check(f.store().load().isFailure && f.store().setFavorite("b",true).isFailure && f.commits==0) }
    scenario("null ID rejected") { check(Favorites(listOf(null)).store().load().isFailure) }
    scenario("numeric ID rejected") { check(Favorites(listOf(1)).store().load().isFailure) }
    scenario("blank persisted ID rejected") { check(Favorites(listOf(" ")).store().load().isFailure) }
    scenario("read error not empty") { val f=Favorites();f.readFails=true;check(f.store().load().isFailure && f.store().setFavorite("a",true).isFailure && f.commits==0) }
    scenario("stale addition rejected") { val f=Favorites(listOf("a"));check(f.store().setFavorite("a",true,false).isFailure && f.commits==0) }
    scenario("stale removal rejected") { val f=Favorites();check(f.store().setFavorite("a",false,true).isFailure && f.commits==0) }
    scenario("unrelated edits preserved") { val f=Favorites(listOf("other"));check(f.store().setFavorite("a",true,false).getOrThrow()==setOf("other","a")) }
    scenario("legacy callers compatible") { val f=Favorites();check(f.store().setFavorite("a",true).isSuccess) }
    scenario("no-op confirms commit") { val f=Favorites(listOf("a"));check(f.store().setFavorite("a",true,true).isSuccess && f.commits==1) }
    scenario("commit false with memory change remains failure") { val f=Favorites();f.commitOk=false;check(f.store().setFavorite("a",true,false).isFailure && f.rows==listOf("a")) }
    scenario("retry unchanged document still commits") { val f=Favorites(listOf("a"));f.commitOk=false;check(f.store().setFavorite("a",true,true).isFailure);f.commitOk=true;check(f.store().setFavorite("a",true,true).isSuccess && f.commits==2) }
    scenario("success but wrong observed state rejected") { val f=Favorites();f.apply=false;check(f.store().setFavorite("a",true,false).isFailure) }
    scenario("readback fails after commit") { val f=Favorites();f.failAfterWrite=true;check(f.store().setFavorite("a",true,false).isFailure) }
    scenario("throwing commit rejected") { val store=FavoriteIdStore(Any(),{emptyList()},{error("disk")});check(store.setFavorite("a",true).isFailure) }
    scenario("restore barrier rejects write and resumes") { val f=Favorites();val lease=checkNotNull(LocalRestoreWriteBarrier.instance.tryExclusive());lease.use { check(f.store().setFavorite("a",true).isFailure && f.commits==0) };check(f.store().setFavorite("a",true).isSuccess) }
    scenario("two instances serialize unrelated writes") {
        val f=Favorites();val a=f.store();val b=f.store();val pool=Executors.newFixedThreadPool(2);val start=CountDownLatch(1)
        try { val tasks=listOf(pool.submit<Boolean>{start.await();a.setFavorite("a",true,false).isSuccess},pool.submit<Boolean>{start.await();b.setFavorite("b",true,false).isSuccess});start.countDown();check(tasks.all{it.get(5,TimeUnit.SECONDS)});check(a.load().getOrThrow()==setOf("a","b")) } finally {pool.shutdownNow()}
    }
    scenario("two stale writers cannot both commit same target") {
        val f=Favorites();val a=f.store();val b=f.store();val pool=Executors.newFixedThreadPool(2);val start=CountDownLatch(1)
        try { val tasks=listOf(a,b).map{store->pool.submit<Boolean>{start.await();store.setFavorite("a",true,false).isSuccess}};start.countDown();check(tasks.count{it.get(5,TimeUnit.SECONDS)}==1);check(f.commits==1) } finally {pool.shutdownNow()}
    }
    scenario("unreadable favorites not missing") { check(reviewFavoriteReferences(null,listOf(Row("a")),Row::id)==null) }
    scenario("unreadable targets not missing") { check(reviewFavoriteReferences(setOf("a"),null,Row::id)==null) }
    scenario("empty targets distinguish missing") { check(reviewFavoriteReferences(setOf("a"),emptyList(),Row::id)==FavoriteReferenceReview(0,1,0)) }
    scenario("identical records collapse") { check(reviewFavoriteReferences(setOf("a"),listOf(Row("a"),Row("a")),Row::id)==FavoriteReferenceReview(1,0,0)) }
    scenario("conflicting targets distinct from missing") { check(reviewFavoriteReferences(setOf("a","b","c"),listOf(Row("a","1"),Row("a","2"),Row("b")),Row::id)==FavoriteReferenceReview(1,1,1)) }
    scenario("blank references excluded") { check(reviewFavoriteReferences(setOf(" "),listOf(Row(" ")),Row::id)==FavoriteReferenceReview(0,0,1)) }
    scenario("ten thousand references") { val rows=(0 until 10000).map{Row("$it")};check(reviewFavoriteReferences((0 until 11000).mapTo(hashSetOf()){it.toString()},rows,Row::id)==FavoriteReferenceReview(10000,1000,0)) }
    scenario("collection current edit") { val m=CollectionMemory();val r=KnowledgeCollectionRepository(m,{2});check(r.updateDetails(ID,"New",null,collection()) is CollectionOperationResult.Success);check(m.doc.collections.single().name=="New") }
    scenario("collection stale edit rejected") { val m=CollectionMemory();val r=KnowledgeCollectionRepository(m,{2});r.renameCollection(ID,"Changed");check(r.updateDetails(ID,"Stale",null,collection()) is CollectionOperationResult.Failure);check(m.doc.collections.single().name=="Changed" && m.writes==1) }
    scenario("collection stale deletion rejected") { val m=CollectionMemory();val r=KnowledgeCollectionRepository(m,{2});r.addArticle(ID,"c");check(r.deleteCollection(ID,collection()) is CollectionOperationResult.Failure && m.doc.collections.size==1) }
    scenario("collection delete only selected") { val other=collection().copy(id=OTHER);val m=CollectionMemory(CollectionDocument(collections=listOf(collection(),other)));val r=KnowledgeCollectionRepository(m);check(r.deleteCollection(ID,collection()) is CollectionOperationResult.Success && m.doc.collections==listOf(other)) }
    scenario("stale reorder same IDs rejected") { val m=CollectionMemory();val r=KnowledgeCollectionRepository(m,{2});r.reorderArticles(ID,listOf("b","a"));check(r.reorderArticles(ID,listOf("a","b"),collection()) is CollectionOperationResult.Failure && m.doc.collections.single().articleIds==listOf("b","a")) }
    scenario("current reorder accepted") { val m=CollectionMemory();check(KnowledgeCollectionRepository(m,{2}).reorderArticles(ID,listOf("b","a"),collection()) is CollectionOperationResult.Success) }
    scenario("wrong ID set rejected") { val m=CollectionMemory();check(KnowledgeCollectionRepository(m).reorderArticles(ID,listOf("a","c"),collection()) is CollectionOperationResult.Failure && m.writes==0) }
    scenario("other collection update preserved") { val other=collection().copy(id=OTHER);val m=CollectionMemory(CollectionDocument(collections=listOf(collection(),other)));val r=KnowledgeCollectionRepository(m,{2});r.renameCollection(OTHER,"Other changed");check(r.updateDetails(ID,"New",null,collection()) is CollectionOperationResult.Success && m.doc.collections.last().name=="Other changed") }
    scenario("duplicate collection identities reject read and write") { val m=CollectionMemory(CollectionDocument(collections=listOf(collection(),collection())));val r=KnowledgeCollectionRepository(m);check(r.getAllCollections() is CollectionOperationResult.Failure && r.deleteCollection(ID) is CollectionOperationResult.Failure && m.writes==0) }
    scenario("duplicate article IDs reject read") { val m=CollectionMemory(CollectionDocument(collections=listOf(collection().copy(articleIds=listOf("a","a")))));check(KnowledgeCollectionRepository(m).getAllCollections() is CollectionOperationResult.Failure) }
    scenario("collection storage unavailable") { val m=CollectionMemory();m.readFails=true;val r=KnowledgeCollectionRepository(m);check(r.getAllCollections() is CollectionOperationResult.Failure && r.deleteCollection(ID,collection()) is CollectionOperationResult.Failure) }
    scenario("uncertain write remains uncertain") { val m=CollectionMemory();m.uncertain=true;check(KnowledgeCollectionRepository(m,{2}).updateDetails(ID,"New",null,collection()) is CollectionOperationResult.Uncertain) }
    scenario("collection date monotonic") { val m=CollectionMemory();check(KnowledgeCollectionRepository(m,{0}).updateDetails(ID,"New",null,collection()) is CollectionOperationResult.Success && m.doc.collections.single().updatedAt==2L) }
    scenario("legacy collection mutation compatible") { val m=CollectionMemory();check(KnowledgeCollectionRepository(m).updateDetails(ID,"New",null) is CollectionOperationResult.Success) }
    println("Passed: $passed")
}
