package dalveter.intelligence
fun presentationChecks(): Int {
    var count=0
    fun v(name:String,ok:Boolean) { check(ok){"presentation $name"}; count++; println("PASS presentation $name") }
    val cat=EncyclopediaCatalog(listOf(CatalogRecord(Article("a","Компас полевой","Ориентирование"),"Источник",100,2),CatalogRecord(Article("b","Компас старый","Описание"),null,null,1)))
    val dialogue=Dialogue(cat,policy=DialoguePolicy(true,60))
    val worker=AssistantScreenWorker(dialogue)
    val ask=AssistantAction.Ask("компас")
    fun answer(a:AssistantAction=ask,t:Long=110)=(worker.run(a,t,20) as ScreenResult.Answer).card
    val first=answer()
    v("answer state",first.state==DialogueState.ANSWER)
    v("knowledge intent",first.intent==Intent.KNOWLEDGE)
    v("article count",first.articles.size==2)
    val a=first.articles.first{it.id=="a"}
    v("title",a.title=="Компас полевой")
    v("excerpt",a.excerpt=="Ориентирование")
    v("revision",a.revision==2L)
    v("source",a.source=="Источник")
    v("review date",a.reviewedAt==100L)
    v("freshness",a.freshness==Freshness.FRESH)
    v("unknown source",first.articles.first{it.id=="b"}.source==null)
    v("unknown date",first.articles.first{it.id=="b"}.reviewedAt==null)
    v("unknown freshness",first.articles.first{it.id=="b"}.freshness==Freshness.UNKNOWN)
    v("no emergency",!first.urgent)
    v("selected number",answer(AssistantAction.Ask("открой статью 1")).selectedNumber==1)
    v("stale recalculation",answer(AssistantAction.Ask("открой статью 1"),125).articles.single().freshness==Freshness.STALE)
    val emergency=answer(AssistantAction.Ask("SOS"),125)
    v("emergency urgency",emergency.urgent)
    v("emergency no articles",emergency.articles.isEmpty())
    v("emergency no model",emergency.modelState==null)
    v("emergency no dispatch",emergency.message.contains("не вызывает"))
    v("emergency cleared context",answer(AssistantAction.Ask("покажи результаты"),125).state==DialogueState.NO_CONTEXT)
    v("unknown query",answer(AssistantAction.Ask("космодром"),125).articles.isEmpty())
    v("equipment action",answer(AssistantAction.from(QuickAction.CHECKLIST),125).intent==Intent.EQUIPMENT)
    v("clear action",answer(AssistantAction.from(QuickAction.CLEAR_DIALOGUE),125).state==DialogueState.RESET)
    v("worker reset",run { answer(t=130); worker.reset(); dialogue.retainedCount()==0 })
    for(q in QuickAction.values()) {
        v("quick ${q.name}",when(val action=AssistantAction.from(q)) { is AssistantAction.Ask -> q.scope==null && action.query==q.query; is AssistantAction.Review -> q.query==null && action.scope==q.scope })
    }
    v("freshness labels distinct",Freshness.values().map(AssistantPresentation::freshnessLabel).distinct().size==4)
    v("snapshot labels distinct",SnapshotState.values().map(AssistantPresentation::snapshotLabel).distinct().size==5)
    v("priority labels distinct",ReviewPriority.values().map(AssistantPresentation::priorityLabel).distinct().size==3)
    val notices=listOf(ReviewNotice("z",ReviewPriority.INFORMATION,"Info"),ReviewNotice("b",ReviewPriority.CHECK_NOW,"Check"),ReviewNotice("a",ReviewPriority.VERIFY,"Verify"))
    val page=ReviewPage(SnapshotState.CURRENT,ReviewScope.ALL,notices,7,2,3,4,"Test")
    val card=AssistantPresentation.review(page)
    v("priority order",card.notices.map{it.key}==listOf("b","a","z"))
    v("full counts",card.counts==ReviewCounts(7,2,3,4))
    v("scope retained",card.scope==ReviewScope.ALL)
    v("message retained",card.message=="Test")
    v("current not safe",card.statusLabel.contains("безопасность не подтверждена"))
    for(s in SnapshotState.values().filter{it!=SnapshotState.CURRENT}) {
        val c=AssistantPresentation.review(page.copy(state=s))
        v("$s no counts",c.counts==null)
        v("$s no notices",c.notices.isEmpty())
    }
    val missing=worker.run(AssistantAction.Review(ReviewScope.EQUIPMENT),130,20) as ScreenResult.Review
    v("worker missing",missing.card.state==SnapshotState.MISSING && missing.card.counts==null)
    v("worker scope",missing.card.scope==ReviewScope.EQUIPMENT)
    val result=ScreenResult.Answer(first)
    val review=ScreenResult.Review(card)
    val gate=AssistantScreenGate()
    v("initial idle",gate.state()==ScreenState.Idle)
    val ticket1=gate.begin(ask)!!
    v("loading",gate.state()==ScreenState.Loading(RequestKind.ANSWER))
    val ticket2=gate.begin(AssistantAction.Review(ReviewScope.ALL))!!
    v("new ticket distinct",ticket1!==ticket2)
    v("old answer rejected",!gate.complete(ticket1,result))
    v("old error rejected",!gate.fail(ticket1))
    v("wrong kind rejected",!gate.complete(ticket2,result))
    v("wrong scope rejected",!gate.complete(ticket2,missing))
    v("loading retained",gate.state()==ScreenState.Loading(RequestKind.REVIEW))
    v("review delivered",gate.complete(ticket2,review))
    v("ready",gate.state()==ScreenState.Ready(review))
    v("duplicate rejected",!gate.complete(ticket2,review))
    v("late failure rejected",!gate.fail(ticket2))
    val other=AssistantScreenGate()
    val foreign=other.begin(ask)!!
    val ticket3=gate.begin(ask)!!
    v("foreign ticket rejected",!gate.complete(foreign,result))
    v("error delivered",gate.fail(ticket3))
    v("generic error",(gate.state() as ScreenState.Failed).message.contains("Повторите"))
    v("late result after failure",!gate.complete(ticket3,result))
    val ticket4=gate.begin(ask)!!
    gate.clear()
    v("clear idle",gate.state()==ScreenState.Idle)
    v("clear rejects late",!gate.complete(ticket4,result))
    val ticket5=gate.begin(ask)!!
    v("answer delivered",gate.complete(ticket5,result))
    gate.close()
    v("close drops ready",gate.state()==ScreenState.Closed)
    v("closed begin rejected",gate.begin(ask)==null)
    gate.clear()
    v("closed stays closed",gate.state()==ScreenState.Closed)
    v("closed failure rejected",!gate.fail(ticket5))
    other.close()
    v("close pending result rejected",!other.complete(foreign,result))
    return count
}
