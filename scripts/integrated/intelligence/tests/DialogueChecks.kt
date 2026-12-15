package dalveter.intelligence
fun dialogueChecks(): Int {
    var count=0
    fun v(name:String,ok:Boolean) { check(ok){"dialogue $name"}; count++; println("PASS dialogue $name") }
    fun bad(name:String,f:()->Unit)=v(name,runCatching(f).isFailure)
    val cat=EncyclopediaCatalog(listOf(
        CatalogRecord(Article("a","Компас полевой","Ориентирование по компасу",setOf("компас")),"Источник А",100,1),
        CatalogRecord(Article("b","Компас туристический","Компас и ориентирование",setOf("компас")),"Источник Б",101,2),
        CatalogRecord(Article("c","Компас исторический","Компас старый"),null,null,1)))
    val default=Dialogue(cat)
    v("disabled by default",default.answer("компас",110,20).references.size==3 && default.retainedCount()==0)
    v("no implicit retention",default.answer("покажи результаты",110,20).state==DialogueState.NO_CONTEXT)
    val policy=DialoguePolicy(true,30)
    val d=Dialogue(cat,policy=policy)
    fun ask(q:String,t:Long=110,age:Long=20)=d.answer(q,t,age)
    val first=ask("компас")
    v("first answer",first.state==DialogueState.ANSWER && first.intent==Intent.KNOWLEDGE)
    v("retained count",d.retainedCount()==3)
    v("list same order",ask("покажи результаты").references==first.references)
    v("case whitespace",ask("  ПОКАЖИ   РЕЗУЛЬТАТЫ ").state==DialogueState.RESULTS)
    v("no selection yet",ask("повтори статью").state==DialogueState.NO_SUCH_RESULT)
    v("next opens first",ask("следующая статья").selectedNumber==1)
    v("previous lower bound",ask("предыдущая статья").state==DialogueState.NO_SUCH_RESULT)
    v("open second",ask("открой статью 2").references.single().record.article.id=="b")
    v("revision retained",ask("повтори статью").references.single().record.revision==2L)
    v("source retained",ask("повтори статью").references.single().record.source=="Источник Б")
    v("next third",ask("следующая статья").selectedNumber==3)
    v("next upper bound",ask("следующая статья").state==DialogueState.NO_SUCH_RESULT)
    v("invalid selection leaves cursor",ask("повтори статью").selectedNumber==3)
    v("previous second",ask("предыдущая статья").selectedNumber==2)
    v("zero",ask("покажи результат 0").state==DialogueState.NO_SUCH_RESULT)
    v("out of range",ask("покажи результат 999").state==DialogueState.NO_SUCH_RESULT)
    v("freshness recomputed",ask("открой статью 1",125).references.single().freshness==Freshness.STALE)
    v("unknown source remains unknown",ask("открой статью 3",125).references.single().freshness==Freshness.UNKNOWN)
    v("ttl boundary before",ask("покажи результаты",139).state==DialogueState.RESULTS)
    v("ttl not extended",ask("покажи результаты",140).state==DialogueState.NO_CONTEXT && d.retainedCount()==0)
    ask("компас",150); v("clock rollback clears",ask("покажи результаты",149).state==DialogueState.NO_CONTEXT)
    ask("компас",150); v("reset command",ask("очистить диалог",150).state==DialogueState.RESET && d.retainedCount()==0)
    ask("компас",150); d.reset(); v("explicit reset",d.retainedCount()==0)
    ask("компас",150); d.configure(policy); v("identical policy retains",d.retainedCount()==3)
    d.configure(policy.copy(preferences=AssistantPreferences(true,5))); v("policy change clears",d.retainedCount()==0)
    v("compact limit",ask("компас",150).references.size==2 && d.retainedCount()==2)
    d.configure(policy.copy(rememberResults=false)); v("opt out clears",d.retainedCount()==0)
    d.configure(policy)
    for(q in listOf("SOS открой статью 1","не дышит","гриб съедобный","маршрут компас","рюкзак","неттакогослова","а".repeat(8193))) {
        ask("компас",150); val a=ask(q,150); v("independent clears ${q.take(20)}",a.state==DialogueState.ANSWER && d.retainedCount()==0)
    }
    v("emergency priority",ask("SOS открой статью 1",150).intent==Intent.EMERGENCY)
    v("emergency message",ask("112",150).message.contains("не вызывает"))
    v("session isolation",Dialogue(cat,policy=policy).answer("покажи результаты",150,20).state==DialogueState.NO_CONTEXT)
    bad("invalid ttl"){DialoguePolicy(true,29)}
    bad("invalid time"){ask("компас",-1)}
    bad("invalid max age"){ask("компас",150,-1)}
    var calls=0
    val ranker=object:LocalRanker { override fun info()=LocalModelInfo("fake",8192,10); override fun select(request:RankingRequest):String { calls++; return "2" } }
    val md=Dialogue(cat,ranker,policy)
    val ranked=md.answer("компас",110,20,ModelPolicy(true,20))
    v("model order",ranked.modelState==ModelState.RANKED && ranked.references.first().record.article.id=="b")
    v("followup no model invocation",md.answer("открой статью 1",110,20,ModelPolicy(true,20)).references.single().record.article.id=="b" && calls==1)
    val roster=DeviceRoster(listOf(TrackedDevice("collar",DeviceKind.COLLAR)))
    val snapshot=ReviewInput(ContextSnapshot(),roster,TelemetryBatch(emptyList(),listOf(FeedReport("adapter",FeedState.FAILED))),100)
    fun review(i:ReviewInput?=snapshot,t:Long=100,age:Long=60,s:ReviewScope=ReviewScope.ALL,l:Int=20)=DialogueReview.review(i,t,age,s,l)
    v("missing snapshot",review(null).state==SnapshotState.MISSING)
    v("unknown time",review(snapshot.copy(observedAt=null)).state==SnapshotState.UNKNOWN_TIME)
    v("future snapshot",review(t=99).state==SnapshotState.FUTURE)
    v("stale snapshot",review(t=161).state==SnapshotState.STALE)
    v("boundary current",review(t=160).state==SnapshotState.CURRENT)
    v("stale has no notices",review(t=161).notices.isEmpty() && review(t=161).message.contains("не означает безопасность"))
    val all=review()
    v("all scopes",all.total>=4 && all.notices.size==all.total)
    v("route only",review(s=ReviewScope.ROUTE).total==1)
    v("equipment only",review(s=ReviewScope.EQUIPMENT).total>=1 && review(s=ReviewScope.EQUIPMENT).notices.none{it.key.startsWith("feed:")})
    v("expedition missing",review(s=ReviewScope.EXPEDITION).notices.single().key=="expedition:missing")
    v("source failed",review(s=ReviewScope.SOURCES).notices.single().priority==ReviewPriority.VERIFY)
    v("limited page",review(l=1).notices.size==1 && review(l=1).omitted==all.total-1)
    v("full counts preserved",review(l=1).verifyTotal==all.verifyTotal && review(l=1).checkNowTotal==all.checkNowTotal)
    v("priority order",all.notices.zipWithNext().all { (a,b)->a.priority.ordinal<=b.priority.ordinal })
    v("fresh snapshot not safety guarantee",all.message.contains("безопасность не подтверждается"))
    v("no previous snapshot cache",review(null).state==SnapshotState.MISSING)
    bad("review negative age"){review(age=-1)}
    bad("review oversized page"){review(l=101)}
    bad("review invalid observation time"){snapshot.copy(observedAt=-1)}
    return count
}
