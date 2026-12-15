package dalveter.intelligence

fun localModelChecks(): Int {
    var count=0
    fun v(name:String,ok:Boolean) { check(ok){"model $name"}; count++; println("PASS model $name") }
    fun bad(name:String,f:()->Unit)=v(name,runCatching(f).isFailure)
    val records=listOf(
        CatalogRecord(Article("a","Компас полевой","Компас и ориентирование",setOf("компас")),"Источник А",90,1),
        CatalogRecord(Article("b","Компас туристический","Компас и магнитный север",setOf("компас")),"Источник Б",100,2),
        CatalogRecord(Article("c","Компас старый","Компас исторический"),"Источник В",1,1),
        CatalogRecord(Article("d","Компас неизвестный","Компас без источника"),null,100,1),
        CatalogRecord(Article("e","Компас будущий","Компас и дата"),"Источник Д",101,1))
    val catalog=EncyclopediaCatalog(records)
    class Fake(var output:String="2",var meta:LocalModelInfo=LocalModelInfo("test",8192,100)):LocalRanker {
        var calls=0; var infos=0; var last:RankingRequest?=null; var error:Exception?=null
        override fun info():LocalModelInfo { infos++; return meta }
        override fun select(request:RankingRequest):String { calls++; last=request; error?.let{throw it}; return output }
    }
    val f=Fake(); val g=GroundedAssistant(catalog,f)
    val p=ModelPolicy(true,200)
    fun a(q:String="компас",policy:ModelPolicy=p,limit:Int=5)=g.answer(q,100,20,policy,limit)
    v("disabled default",a(policy=ModelPolicy()).modelState==ModelState.DISABLED && f.infos==0)
    v("no runtime",GroundedAssistant(catalog).answer("компас",100,20,p).modelState==ModelState.NO_RUNTIME)
    for(q in listOf("SOS компас","112 компас","гриб съедобный компас","лечить компас","рюкзак компас","маршрут компас","космодром","а".repeat(8193))) v("guard ${q.take(20)}",a(q).modelState==ModelState.GUARDED && f.infos==0)
    v("missing budget",a(policy=p.copy(availableWorkingMiB=null)).modelState==ModelState.MEMORY_UNKNOWN)
    v("low budget",a(policy=p.copy(availableWorkingMiB=99)).modelState==ModelState.MEMORY_LOW && f.calls==0)
    f.meta=f.meta.copy(estimatedWorkingMiB=null); v("unknown model memory",a().modelState==ModelState.MEMORY_UNKNOWN); f.meta=f.meta.copy(estimatedWorkingMiB=100)
    val ranked=a(); v("ranked",ranked.modelState==ModelState.RANKED)
    v("promoted",ranked.promotedIds==listOf("b") && ranked.references.first().record.article.id=="b")
    v("retains other references",ranked.references.map{it.record.article.id}.toSet()==records.map{it.article.id}.toSet())
    v("provenance retained",ranked.references.first().record.source=="Источник Б" && ranked.references.first().record.revision==2L)
    v("only fresh context",f.last!!.candidates.map{it.title}==listOf(records[0].article.title,records[1].article.title))
    v("no source metadata sent",f.last!!.candidates.none{it.excerpt.contains("Источник")})
    v("baseline synchronized",ranked.baseline.sources.map{it.article.id}==ranked.references.map{it.record.article.id})
    v("limit",a(limit=1).references.size==1)
    v("no claim of verification",ranked.displayMessage.contains("не подтверждает"))
    for(raw in listOf("0","3","2,2","2,1,2","01","+1","-1","1.0","1;2","1\n2","<1>","[1]","Ответ: 1","1," ,"", "１","1,".repeat(100),"NONE 1")) { f.output=raw; val r=a(); v("reject ${raw.take(20)}",r.modelState==ModelState.INVALID_OUTPUT && r.promotedIds.isEmpty() && r.references.first().record.article.id=="a") }
    f.output="NONE"; v("abstain",a().modelState==ModelState.NO_SELECTION)
    f.output=" 2, 1\n"; v("multiple order",a().promotedIds==listOf("b","a"))
    v("selection limit",a(policy=p.copy(maxSelections=1)).modelState==ModelState.INVALID_OUTPUT)
    f.output="2"; v("candidate limit",a(policy=p.copy(candidateLimit=1,maxSelections=1)).modelState==ModelState.INVALID_OUTPUT)
    f.error=LocalModelUnavailable(); v("unavailable",a().modelState==ModelState.UNAVAILABLE)
    f.error=IllegalStateException("private error"); val err=a(); v("runtime error",err.modelState==ModelState.RUNTIME_ERROR && !err.toString().contains("private error"))
    f.error=java.util.concurrent.CancellationException(); bad("cancel propagates"){a()}
    f.error=InterruptedException(); bad("interrupt propagates"){a()}; v("interrupt restored",Thread.interrupted()); f.error=null
    val stale=GroundedAssistant(EncyclopediaCatalog(listOf(records[2])),f)
    v("no fresh context",stale.answer("компас",100,20,p).modelState==ModelState.NO_CONTEXT)
    val big=records[0].copy(article=records[0].article.copy(excerpt="компас "+"а".repeat(2000)))
    val bigG=GroundedAssistant(EncyclopediaCatalog(listOf(big)),f)
    v("no truncated source",bigG.answer("компас",100,20,p.copy(maxContextChars=1024)).modelState==ModelState.NO_CONTEXT)
    f.meta=f.meta.copy(contextChars=1024); v("model cap",bigG.answer("компас",100,20,p).modelState==ModelState.NO_CONTEXT)
    f.meta=f.meta.copy(contextChars=8192); f.output="1"; v("exact memory boundary",a(policy=p.copy(availableWorkingMiB=100)).modelState==ModelState.RANKED)
    bad("invalid ID"){LocalModelInfo("bad id",1024,1)}
    bad("invalid context"){LocalModelInfo("a",0,1)}
    bad("invalid memory"){LocalModelInfo("a",1024,0)}
    bad("invalid policy"){ModelPolicy(maxContextChars=1)}
    bad("invalid selection"){ModelPolicy(candidateLimit=2,maxSelections=3)}
    bad("invalid limit"){a(limit=0)}
    bad("invalid now"){g.answer("компас",-1,20,p)}
    v("freshness preserved",a().references.any{it.freshness==Freshness.FUTURE} && a().references.any{it.freshness==Freshness.UNKNOWN})
    v("bounded request",f.last!!.contentChars <= p.maxContextChars-256)
    return count
}
