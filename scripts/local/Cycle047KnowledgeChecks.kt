package ru.dikora.app.data.knowledge

private class CatalogStore(var catalog: KnowledgeCatalog?) : KnowledgeCatalogStorage {
    var writes = 0
    var fail = false
    override fun load() = KnowledgeCatalogLoadResult.Success(catalog)
    override fun replace(catalog: KnowledgeCatalog): KnowledgeWriteResult {
        writes++
        if (fail) return KnowledgeWriteResult.Failure("write failed")
        this.catalog = catalog
        return KnowledgeWriteResult.Updated
    }
}
private class PersonalStore(var records: List<KnowledgePersonalRecord> = emptyList()) : KnowledgePersonalStorage {
    var fail = false
    var readFail = false
    var writes = 0
    @Synchronized override fun load(): KnowledgePersonalLoadResult = if (readFail) KnowledgePersonalLoadResult.Failure("read failed") else KnowledgePersonalLoadResult.Success(records)
    @Synchronized override fun update(transform: (List<KnowledgePersonalRecord>) -> List<KnowledgePersonalRecord>): KnowledgeWriteResult {
        if (readFail) return KnowledgeWriteResult.Failure("read failed")
        return try {
            val next = transform(records)
            if (fail) KnowledgeWriteResult.Failure("write failed") else { records = next; writes++; KnowledgeWriteResult.Updated }
        } catch (e: Exception) { KnowledgeWriteResult.Failure(e.message ?: "error") }
    }
}
private fun article(id: String, title: String = "Окунь", archived: Boolean = false, status: KnowledgeSourceStatus = KnowledgeSourceStatus.NEEDS_VERIFICATION) = KnowledgeArticle(id,title,KnowledgeCategory.FISH,"Речная рыба","Описание",null,"","","Источник","https://example.org",status,null,true,1,archived)
private fun entry(id: String, title: String = "Окунь") = KnowledgeEntry(article(id,title),KnowledgePersonalRecord(id))
fun main() {
    var passed=0
    fun test(name: String, f: () -> Unit) { f(); passed++; println("PASS $name") }
    val cat = KnowledgeCatalog(1,listOf(article("a"),article("b","Щука")))
    val store=CatalogStore(cat)
    val personal=PersonalStore()
    var bundle=cat
    val repo=KnowledgeRepository(store,personal,KnowledgeCatalogProvider { Result.success(bundle) })
    val other=KnowledgeRepository(store,personal,KnowledgeCatalogProvider { Result.success(bundle) })
    test("initial offline load") { check((repo.load() as KnowledgeLoadResult.Success).entries.size==2) }
    test("note write with empty baseline") { check(repo.saveNote("a","  один  ","").getOrThrow().note=="один") }
    test("stale note cannot overwrite") { check(other.saveNote("a","два","").isFailure && personal.records.single().note=="один") }
    test("current note baseline accepted") { check(repo.saveNote("a","два","один").isSuccess) }
    test("unrelated favorite kept") { check(other.setFavorite("a",true,false).isSuccess);check(repo.saveNote("a","три","два").getOrThrow().isFavorite) }
    test("stale favorite fails") { check(other.setFavorite("a",false,false).isFailure && personal.records.single().isFavorite) }
    test("offline flag independent") { check(repo.setSavedOffline("a",true,false).getOrThrow().note=="три") }
    test("stale offline flag fails") { check(other.setSavedOffline("a",false,false).isFailure) }
    test("legacy API remains compatible") { check(repo.saveNote("a","старый вызов").isSuccess) }
    test("record view does not change note") { check(repo.openArticle("a").getOrThrow().personal.note=="старый вызов") }
    test("view advances timestamp") { val x=repo.openArticle("a").getOrThrow().personal.lastViewedAt!!;check(repo.openArticle("a").getOrThrow().personal.lastViewedAt!!>x) }
    test("failed write does not report success") { personal.fail=true;try { check(repo.saveNote("a","не записано","старый вызов").isFailure);check(personal.records.single().note=="старый вызов") } finally { personal.fail=false } }
    test("read-only reference survives history failure") { personal.readFail=true;try { check(repo.openArticle("a").isSuccess);check((repo.load() as KnowledgeLoadResult.Success).personalWarning!=null) } finally { personal.readFail=false } }
    test("missing article cannot create note") { check(repo.saveNote("missing","новая").isFailure) }
    test("blank ID rejected") { check(repo.openArticle(" ").isFailure && repo.saveNote(" ","x").isFailure) }
    test("parallel writers share one expected baseline") {
        repo.saveNote("a","база").getOrThrow()
        val gate=java.util.concurrent.CountDownLatch(1)
        val results=java.util.Collections.synchronizedList(mutableListOf<Boolean>())
        val threads=listOf(repo,other).mapIndexed { i,r -> Thread { gate.await();results.add(r.saveNote("a","правка$i","база").isSuccess) }.apply { start() } }
        gate.countDown();threads.forEach { it.join() };check(results.count{it}==1)
    }
    val original=personal.records
    test("duplicate personal rows not arbitrarily selected") {
        personal.records=original+original.single().copy(note="конфликт")
        val load=repo.load() as KnowledgeLoadResult.Success
        check(load.personalWarning!=null && load.entries.all { it.personal.note.isEmpty() } && load.personalRecords.size==2)
    }
    test("duplicate document blocks unrelated write") { check(repo.saveNote("b","x","").isFailure && personal.records.size==2) }
    test("negative view timestamp blocks personal document") { personal.records=listOf(KnowledgePersonalRecord("a",lastViewedAt=-1));check((repo.load() as KnowledgeLoadResult.Success).personalWarning!=null);check(repo.setFavorite("b",true).isFailure) }
    personal.records=original
    test("invalid bundled IDs cannot initialize catalog") { val empty=CatalogStore(null);val bad=cat.copy(articles=cat.articles+cat.articles.first());val r=KnowledgeRepository(empty,personal,KnowledgeCatalogProvider { Result.success(bad) });check(r.load() is KnowledgeLoadResult.Failure && empty.writes==0) }
    test("invalid bundled ID leaves existing catalog available") { bundle=cat.copy(revision=2,articles=cat.articles+cat.articles.first());check((repo.load() as KnowledgeLoadResult.Success).catalogWarning!=null && store.catalog==cat) }
    test("damaged stored catalog fallback retains original") { bundle=cat;val bad=cat.copy(articles=cat.articles+cat.articles.first());store.catalog=bad;val load=repo.load() as KnowledgeLoadResult.Success;check(load.catalogWarning!=null && load.entries.size==2 && store.catalog==bad) }
    test("direct catalog update rejects damaged existing IDs") { check(repo.updateCatalog(cat.copy(revision=2)).isFailure) }
    test("ambiguous catalog no fallback rejects direct article") { bundle=store.catalog!!;check(repo.openArticle("a").isFailure);check(repo.setFavorite("a",false).isFailure) }
    store.catalog=cat;bundle=cat
    test("archive preserves personal history") { check(repo.updateCatalog(KnowledgeCatalog(2,listOf(article("b","Щука")))).isSuccess);check(repo.openArticle("a").getOrThrow().article.isArchived && personal.records.any{it.articleId=="a"}) }
    test("search overlength explicitly rejected") { check(runCatching{searchKnowledge(listOf(entry("x")),"а".repeat(513))}.isFailure) }
    test("region overlength explicitly rejected") { check(runCatching{searchKnowledge(listOf(entry("x")),regionQuery="а".repeat(513))}.isFailure) }
    test("season overlength explicitly rejected") { check(runCatching{searchKnowledge(listOf(entry("x")),seasonQuery="а".repeat(513))}.isFailure) }
    test("cancellation before normalization") { var called=false;check(runCatching { searchKnowledge(listOf(entry("x")),"x".repeat(513),checkCancellation={called=true;throw java.util.concurrent.CancellationException()}) }.exceptionOrNull() is java.util.concurrent.CancellationException && called) }
    test("canonical search and all terms") { check(searchKnowledge(listOf(entry("x","Ёрш речной"),entry("y","Ёрш")),"ерш речной").map{it.article.id}==listOf("x")) }
    val list=(0 until 10000).map{entry("id$it","Материал $it")}
    test("10000 records exact search") { check(searchKnowledge(list,"материал 9999").first().article.id=="id9999") }
    val conflict=entry("c","Другой окунь");val conflicting=entry("c","Щука")
    val favorite=entry("f").let { it.copy(personal=it.personal.copy(isFavorite=true)) }
    val ambiguousFavorite=conflict.copy(personal=conflict.personal.copy(isFavorite=true))
    test("queue excludes conflicting saved item") { val q=knowledgeReadingQueue(listOf(favorite,ambiguousFavorite,conflicting));check(q.unopened.single()==favorite && q.excludedCount==1) }
    test("queue exact duplicates count once") { val q=knowledgeReadingQueue(listOf(favorite,favorite));check(q.unopenedTotal==1 && q.excludedCount==0) }
    test("queue mismatched personal ID excluded") { check(knowledgeReadingQueue(listOf(favorite.copy(personal=favorite.personal.copy(articleId="bad")))).unopened.isEmpty()) }
    test("identifier bounds raw observations") { val fish=favorite.copy(article=favorite.article.copy(summary="усы"));check(identifyKnowledgeCandidates(listOf(fish),"усы"+" ".repeat(238),null,null).isEmpty()) }
    test("identifier accepts at boundary and deduplicates normalized traits") { val fish=favorite.copy(article=favorite.article.copy(summary="усы"));val r=identifyKnowledgeCandidates(listOf(fish),"Усы, усы"+" ".repeat(232),null,null);check(r.single().matchedTraits==listOf("Усы")) }
    test("identifier cancellation before oversized normalization") { check(runCatching { identifyKnowledgeCandidates(emptyList(),"x".repeat(10000),null,null) { throw java.util.concurrent.CancellationException() } }.exceptionOrNull() is java.util.concurrent.CancellationException) }
    test("identifier top 30 equals independent ranking across orderings") {
        val samples=(0..999).map { i ->
            val e=entry("sample%04d".format(i))
            e.copy(article=e.article.copy(summary=if(i%3==0) "усы полосы" else "усы"))
        }
        val expected=samples.sortedWith(compareByDescending<KnowledgeEntry>{if("полосы" in it.article.summary) 2 else 1}.thenBy{it.article.id}).take(30).map{it.article.id}
        for(seed in 0..4) check(identifyKnowledgeCandidates(samples.shuffled(kotlin.random.Random(seed)),"усы, полосы",null,null).map{it.entry.article.id}==expected)
    }
    val collection=KnowledgeCollection("collection","Подборка",createdAt=1L,updatedAt=1L,articleIds=listOf("c","f","missing"))
    test("collection preserves positions and conflicts") { val rows=browseCollection(collection,listOf(favorite,conflict,conflicting));check(rows.rows.map{it.index}==listOf(0,1,2) && rows.rows[0].entry==null && rows.available==1) }
    test("collection exact copies not double counted") { check(browseCollection(collection,listOf(favorite,favorite)).available==1) }
    test("collection search by id keeps unavailable references") { check(browseCollection(collection,listOf(favorite),"missing").rows.single().entry==null) }
    val shelf=(0..304).map { val id="s$it"; KnowledgeEntry(article(id,"Статья $it"),KnowledgePersonalRecord(id,isFavorite=true)) }
    fun shelfPage(i:Int) = knowledgeReadingQueue(shelf,limit=12,pageIndex=i)
    test("059 every saved title reachable once") {
        val pages=(0..25).flatMap { shelfPage(it).unopened }
        check(pages.size==305 && pages.toSet()==shelf.toSet())
    }
    test("059 oversized index clamped") { check(shelfPage(Int.MAX_VALUE).unopened==shelfPage(25).unopened) }
    test("059 negative index clamped") { check(shelfPage(Int.MIN_VALUE).unopened==shelfPage(0).unopened) }
    test("059 empty page zero limit") { check(knowledgeReadingQueue(shelf,limit=0,pageIndex=15).unopened.isEmpty()) }
    test("059 late search hit before page cap") { check(knowledgeReadingQueue(shelf,query="305").unopenedTotal==0 && knowledgeReadingQueue(shelf,query="304").unopened.single().article.id=="s304") }
    test("059 blank and punctuation differ") { check(knowledgeReadingQueue(shelf,query="...").unopenedTotal==0 && knowledgeReadingQueue(shelf,query=" ").unopenedTotal==305) }
    test("059 long input cannot match a prefix") { check(knowledgeReadingQueue(shelf,query="Статья"+" ".repeat(128)).unopenedTotal==0) }
    test("overlong whitespace query rejected") { check(knowledgeReadingQueue(shelf,query=" ".repeat(129)).unopenedTotal==0) }
    test("128-character whitespace query remains empty filter") { check(knowledgeReadingQueue(shelf,query=" ".repeat(128)).unopenedTotal==305) }
    test("059 scientific query and mixed terms") { val item=favorite.copy(article=favorite.article.copy(title="Окунь",scientificName="Perca fluviatilis"));check(knowledgeReadingQueue(listOf(item),query="окунь PERCA").unopenedTotal==1) }
    test("059 filtering cannot disambiguate conflicting entries") { check(knowledgeReadingQueue(shelf+shelf.last().copy(article=shelf.last().article.copy(title="Другое")),query="304").unopenedTotal==0) }
    test("059 viewed has independent last page") {
        val rows=shelf.mapIndexed { i,e->e.copy(personal=e.personal.copy(lastViewedAt=if(i<14)i+1L else null)) }
        val q=knowledgeReadingQueue(rows,limit=12,pageIndex=1)
        check(q.revisitTotal==14 && q.revisit.size==2 && q.unopened.size==12)
    }
    val occurrence=KnowledgeEvidence(KnowledgeEvidenceKind.RUSSIAN_OCCURRENCES,"2025-11-17","https://source.example.org/ru/otter")
    val sourceEntry=entry("source").let { it.copy(article=it.article.copy(evidence=listOf(occurrence))) }
    test("060 search by topic of evidence") { check(searchKnowledge(listOf(sourceEntry),"присутствия").single()==sourceEntry) }
    test("060 search by date of review") { check(searchKnowledge(listOf(sourceEntry),"2025-11-17").single()==sourceEntry) }
    test("060 URL search ranks below title") { check(searchKnowledge(listOf(sourceEntry,entry("word","Otter")),"otter").first().article.id=="word") }
    test("060 invalid URL not added to search") { val a=sourceEntry.article.copy(sourceUrl="http://bad.example",evidence=emptyList());check(a.referenceFields().none { "bad.example" in it }) }
    val planned=shelf.take(19).mapTo(linkedSetOf()) { it.article.id }
    fun field(page:Int, list:List<KnowledgeEntry> = shelf, ids:Set<String> = planned) =
        fieldReadingPage(list,ids,setOf(KnowledgeCategory.FISH),page)
    test("063 every linked item reachable in plan order") { check((0..2).flatMap { field(it).rows }.map { it.article.id }==planned.toList()) }
    test("063 header counts linked only") { check(field(0).let { it.linked==19 && it.pages==3 && it.missing==0 }) }
    test("063 no duplicates on last page") { check(field(999).rows.size==3) }
    test("063 outdated excluded and counted") { check(field(0,listOf(entry("a").copy(article=article("a",status=KnowledgeSourceStatus.OUTDATED))),setOf("a")).let { it.missing==1 && it.rows.isEmpty() }) }
    test("063 excluded ambiguous reference") { check(field(0,listOf(entry("a"),entry("a","Другое")),setOf("a")).missing==1) }
    test("063 unrelated categories do not hide linked articles") { check(fieldReadingPage(shelf,planned,emptySet(),0).linked==19) }
    test("063 suggestions capped independently") { check(field(0,ids=emptySet()).let { it.pages==1 && it.rows.size==8 && it.linked==0 }) }
    test("063 saved first") { val saved=shelf.last().let { it.copy(personal=it.personal.copy(isSavedOffline=true)) };check(field(0,shelf.take(20)+saved,emptySet()).rows.first()==saved) }
    println("$passed knowledge repository and browse scenarios passed")
}
