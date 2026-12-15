package dalveter.intelligence
fun memoryChecks(): Int {
    var n=0
    fun v(name:String, ok:Boolean) { check(ok){name}; n++; println("PASS memory/scenario: $name") }
    fun bad(name:String, f:()->Unit) = v(name,runCatching(f).isFailure)
    val store=InMemoryStore(); val mem=PersonalMemory(store)
    v("disabled initially", !mem.snapshot().settings.enabled)
    v("no implicit bookmark", mem.bookmark("a",true)==MemoryChange.DISABLED)
    v("no write while disabled",mem.snapshot().revision==0L)
    v("opt in",mem.configure(MemorySettings(true,AssistantPreferences(true,4)))==MemoryChange.APPLIED)
    v("save",mem.bookmark("b",true)==MemoryChange.APPLIED)
    v("shared store",PersonalMemory(store).snapshot().bookmarks==setOf("b"))
    v("second bookmark",mem.bookmark("a",true)==MemoryChange.APPLIED)
    val snap=mem.snapshot(); val encoded=MemoryCodec.encode(snap); val restored=MemoryCodec.decode(encoded)
    v("codec revision",restored.revision==snap.revision)
    v("codec settings",restored.settings==snap.settings)
    v("codec bookmarks",restored.bookmarks==snap.bookmarks)
    v("codec deterministic",MemoryCodec.encode(restored)==encoded)
    v("old revision conflict",!store.compareAndSet(0,MemorySnapshot(1)))
    bad("wrong revision"){store.compareAndSet(snap.revision,MemorySnapshot(snap.revision+2))}
    bad("invalid ID"){mem.bookmark("a\nb",true)}
    bad("long ID"){mem.bookmark("a".repeat(129),true)}
    bad("disabled nonempty"){MemorySnapshot(bookmarks=listOf("a"))}
    bad("negative revision"){MemorySnapshot(-1)}
    bad("overflow revision"){MemorySnapshot(Long.MAX_VALUE)}
    bad("unknown format"){MemoryCodec.decode(encoded.replace("MEMORY-1","MEMORY-2"))}
    bad("invalid boolean"){MemoryCodec.decode(encoded.replace("true","yes"))}
    bad("duplicate id"){MemoryCodec.decode(encoded+"a\n")}
    bad("truncated data"){MemoryCodec.decode(encoded.dropLast(1))}
    bad("oversized data"){MemoryCodec.decode("x".repeat(66001))}
    val mutable=mutableSetOf("x"); val frozen=MemorySnapshot(0,MemorySettings(true),mutable); mutable+="y"
    v("defensive copy",frozen.bookmarks==setOf("x"))
    bad("immutable set"){(frozen.bookmarks as MutableSet<String>).add("z")}
    val fullStore=InMemoryStore(); fullStore.compareAndSet(0,MemorySnapshot(1,MemorySettings(true),(1..500).map{"a$it"})); val full=PersonalMemory(fullStore)
    v("limit",full.bookmark("new",true)==MemoryChange.LIMIT)
    v("limit unchanged",full.snapshot().bookmarks.size==500)
    v("remove at limit",full.bookmark("a1",false)==MemoryChange.APPLIED)
    v("add after remove",full.bookmark("new",true)==MemoryChange.APPLIED)
    val conflict=PersonalMemory(object:MemoryStore{override fun load()=snap; override fun compareAndSet(expectedRevision:Long,next:MemorySnapshot)=false})
    v("visible conflict",conflict.bookmark("z",true)==MemoryChange.CONFLICT)
    v("remove",mem.bookmark("a",false)==MemoryChange.APPLIED && mem.snapshot().bookmarks==setOf("b"))
    v("opt out purges",mem.configure(MemorySettings(false))==MemoryChange.APPLIED && mem.snapshot().bookmarks.isEmpty())
    v("reset",mem.reset()==MemoryChange.APPLIED && mem.snapshot().settings==MemorySettings())
    fun record(id:String, rev:Long=1)=CatalogRecord(Article(id,"Карта","Навигация"),"fixture",100,rev)
    val a=record("a");val b=record("b");val c=record("c")
    val ledger=RevisionLedger.from(listOf(a,b,c)); val removed=ledger.apply(emptyList(),mapOf("a" to 2L))
    v("tombstone",removed.catalog.article("a")==null && removed.revisions["a"]==2L)
    v("original unchanged",ledger.catalog.article("a")==a)
    bad("rollback after removal"){removed.apply(listOf(a))}
    bad("equal deleted revision"){removed.apply(listOf(record("a",2)))}
    v("new revision restores",removed.apply(listOf(record("a",3))).catalog.article("a")?.revision==3L)
    bad("delete absent"){removed.apply(emptyList(),mapOf("a" to 3L))}
    bad("delete old"){ledger.apply(emptyList(),mapOf("a" to 1L))}
    bad("overlap"){ledger.apply(listOf(record("a",3)),mapOf("a" to 2L))}
    bad("duplicate upsert"){ledger.apply(listOf(a,a))}
    bad("equal conflict"){ledger.apply(listOf(a.copy(source="other")))}
    v("idempotent equal",ledger.apply(listOf(a)).catalog.article("a")==a)
    val pk=PersonalKnowledge(ledger.catalog);val book=MemorySnapshot(0,MemorySettings(true,AssistantPreferences(true,4)),listOf("b","missing"))
    v("bookmark view",pk.bookmarks(book).records.single()==b)
    v("missing bookmark",pk.bookmarks(book).missingIds==listOf("missing"))
    v("disabled view",pk.bookmarks(MemorySnapshot()).records.isEmpty())
    val reply=pk.answer("карта",book,100,10)
    v("compact limit",reply.references.size==2)
    v("tie personalization",reply.references.first().record==b)
    v("aligned sources",reply.reply.sources.map{it.article.id}==reply.references.map{it.record.article.id})
    v("default ranking",pk.answer("карта",MemorySnapshot(),100,10).references.first().record==a)
    v("emergency untouched",pk.answer("SOS карта",book,100,10).reply.intent==Intent.EMERGENCY)
    v("safety sources empty",pk.answer("гриб съедобный карта",book,100,10).references.isEmpty())
    for(q in listOf("тону","вызовите скорую","провалился под лед","тяжелое отравление"))v("distress $q",pk.answer(q,book,100,10).reply.intent==Intent.EMERGENCY)
    val prep=ScenarioState();val active=prep.advance(ScenarioPhase.ACTIVE,100);val ret=active.advance(ScenarioPhase.RETURN,200);val closed=ret.advance(ScenarioPhase.CLOSED,300)
    v("phase active",active.phase==ScenarioPhase.ACTIVE);v("phase return",ret.phase==ScenarioPhase.RETURN);v("phase closed",closed.phase==ScenarioPhase.CLOSED)
    bad("skip"){prep.advance(ScenarioPhase.CLOSED,100)};bad("reverse"){active.advance(ScenarioPhase.PREPARATION,100)};bad("old clock"){active.advance(ScenarioPhase.RETURN,99)}
    v("first review",ReviewCadence.inspect(active,null,100,60).due)
    v("next review",ReviewCadence.inspect(active,100,120,60).nextReviewEpochSeconds==160L)
    v("not due",!ReviewCadence.inspect(active,100,159,60).due)
    v("boundary",ReviewCadence.inspect(active,100,160,60).due)
    v("closed no timing",ReviewCadence.inspect(closed,300,400,60).nextReviewEpochSeconds==null)
    bad("future review"){ReviewCadence.inspect(active,101,100,60)};bad("invalid interval"){ReviewCadence.inspect(active,100,100,0)}
    val one=ReviewNotice("a",ReviewPriority.VERIFY,"test");val two=one.copy(key="b");val three=one.copy(key="c");val four=one.copy(key="d");val changed=one.copy(priority=ReviewPriority.CHECK_NOW)
    val delta=NoticeComparison.compare(listOf(one,two,three),listOf(changed,two,four))
    v("new notice",delta.added==listOf(four));v("changed notice",delta.changed==listOf(changed));v("removed notice",delta.resolved==listOf("c"));v("unchanged notice",delta.unchanged==listOf(two))
    bad("duplicate notices"){NoticeComparison.compare(listOf(one,one),emptyList())}
    val res=ResourceBudget("water","Вода",ResourceUnit.LITER,4.0,1.0);val p1=ResourcePlanner.project(listOf(res),1,2.0);val p2=ResourcePlanner.project(listOf(res),1,5.0)
    v("resource difference",PlanComparison.resources(p1,p2).single().balanceDelta == -3.0)
    v("removed resource",PlanComparison.resources(p1,emptyList()).single().alternative==null)
    v("added resource",PlanComparison.resources(emptyList(),p2).single().baseline==null)
    v("unknown delta",PlanComparison.resources(p1,listOf(p2.single().copy(balance=null))).single().balanceDelta==null)
    bad("unit mismatch"){PlanComparison.resources(p1,listOf(p2.single().copy(unit=ResourceUnit.GRAM)))}
    bad("NaN balance"){PlanComparison.resources(p1,listOf(p2.single().copy(balance=Double.NaN)))}
    return n
}
