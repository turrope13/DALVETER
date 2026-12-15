package dalveter.ai.engine

fun natureTests():Int {
    var count=0
    fun expect(label:String,value:Boolean){check(value){label};count++;println("PASS NATURE $label")}
    fun rejected(label:String,block:()->Unit)=expect(label,runCatching(block).isFailure)
    fun a(id:String,approved:Boolean=true,rev:Long=1,until:Long=200)=KnowledgeArticle(id,rev,"Синтетический материал $id","Тестовый текст, не полевые сведения.","Тестовый источник","test-only",100,until,approved)
    val fox=VisionLabel("fox","Тест A",VisionDomain.ANIMAL);val wolf=VisionLabel("wolf","Тест B",VisionDomain.ANIMAL);val bear=VisionLabel("bear","Тест C",VisionDomain.ANIMAL)
    val f1=VisionLabel("f1","Тест гриб A",VisionDomain.FUNGI);val f2=VisionLabel("f2","Тест гриб B",VisionDomain.FUNGI)
    val p1=VisionLabel("p1","Тест растение A",VisionDomain.PLANT);val p2=VisionLabel("p2","Тест растение B",VisionDomain.PLANT)
    val t1=VisionLabel("t1","Тест след A",VisionDomain.TRACK);val t2=VisionLabel("t2","Тест след B",VisionDomain.TRACK)
    fun ref(id:String)=NatureRef(id,1)
    fun profile(l:VisionLabel)=NatureProfile(l,ref(l.id),listOf("Тестовый признак"),setOf("r1"),setOf(4,5))
    val profiles=listOf(fox,wolf,bear,f1,f2,p1,p2,t1,t2).map(::profile)
    val articles=profiles.map{a(it.label.id)}+listOf(a("similar"),a("hazard"),a("expired",until=130))
    val links=listOf(NatureRelation("fox","wolf",NatureRisk.SIMILAR,ref("similar")),NatureRelation("fox","bear",NatureRisk.POTENTIALLY_HAZARDOUS,ref("hazard")),NatureRelation("f1","f2",NatureRisk.POTENTIALLY_HAZARDOUS,ref("hazard")),NatureRelation("p1","p2",NatureRisk.POTENTIALLY_HAZARDOUS,ref("expired")))
    val catalog=NatureCatalog(profiles,articles,links)
    fun c(id:String,score:Double)=SpeciesCandidate(id,score)
    val raw=listOf(c("wolf",.2),c("fox",.9))
    fun assess(ctx:NatureContext=NatureContext(),now:Long=150)=catalog.assess(VisionDomain.ANIMAL,raw,ctx,now)
    val report=assess(NatureContext("r1",4))
    expect("hypothesis retained",report.status==VisionStatus.HYPOTHESIS)
    expect("rank retained",report.cards.map{it.hypothesis.label.id}==listOf("fox","wolf"))
    expect("exact revision",report.cards.first().evidence?.citation=="fox@1")
    expect("source present",report.cards.first().evidence?.source=="Тестовый источник")
    expect("features present",report.cards.first().features.size==1)
    expect("region documented",report.cards.first().region==ContextMatch.DOCUMENTED)
    expect("month documented",report.cards.first().season==ContextMatch.DOCUMENTED)
    val out=assess(NatureContext("r2",12))
    expect("region nonexclusive",out.cards.first().region==ContextMatch.NOT_DOCUMENTED)
    expect("season nonexclusive",out.cards.first().season==ContextMatch.NOT_DOCUMENTED)
    expect("context never boosts scores",out.cards.map{it.hypothesis}==report.cards.map{it.hypothesis} && out.status==report.status)
    expect("missing context unknown",assess().cards.all{it.region==ContextMatch.UNKNOWN && it.season==ContextMatch.UNKNOWN})
    expect("hazard first",report.comparisons.first().risk==NatureRisk.POTENTIALLY_HAZARDOUS)
    expect("outside shortlist comparison",report.comparisons.first().second==bear)
    expect("hazard warning",report.notices.any{it.contains("опасные двойники")})
    expect("no safety guarantee",report.notices.any{it.contains("не означает безопасность")})
    expect("animal notice preserved",report.notices.first().contains("Не приближайтесь"))
    val future=assess(now=99)
    expect("future review hidden",future.cards.all{it.evidence==null && it.features.isEmpty()} && future.comparisons.isEmpty())
    val expired=assess(now=200)
    expect("expiry exclusive",expired.cards.all{it.evidence==null && it.region==ContextMatch.UNKNOWN && it.season==ContextMatch.UNKNOWN})
    expect("expired relations hidden",expired.comparisons.isEmpty())
    expect("missing evidence notice",expired.notices.any{it.contains("нет актуального")})
    val fungi=catalog.assess(VisionDomain.FUNGI,listOf(c("f1",.99),c("f2",.01)),NatureContext(),150)
    expect("fungi no edibility assurance",fungi.notices.first().contains("Не употребляйте гриб"))
    expect("fungi curated lookalike",fungi.comparisons.size==1)
    val plants=catalog.assess(VisionDomain.PLANT,listOf(c("p1",.99),c("p2",.01)),NatureContext(),150)
    expect("plant caution",plants.notices.first().contains("Не употребляйте"))
    expect("stale plant lookalike excluded",plants.comparisons.isEmpty())
    val tracks=catalog.assess(VisionDomain.TRACK,listOf(c("t1",.9),c("t2",.2)),NatureContext(),150)
    expect("track limitations",tracks.notices.any{it.contains("давность")})
    val ambiguous=catalog.assess(VisionDomain.ANIMAL,listOf(c("fox",.8),c("wolf",.79)),NatureContext("r1",4),150)
    expect("ambiguity retained",ambiguous.status==VisionStatus.AMBIGUOUS)
    val unknown=catalog.assess(VisionDomain.ANIMAL,listOf(c("fox",.2),c("wolf",.1)),NatureContext("r1",4),150)
    expect("unknown not promoted",unknown.status==VisionStatus.UNKNOWN && unknown.cards.isEmpty() && unknown.comparisons.isEmpty())
    expect("unknown ID not promoted",catalog.assess(VisionDomain.ANIMAL,listOf(c("alien",.99),c("fox",.9)),NatureContext(),150).status==VisionStatus.UNKNOWN)
    expect("wrong domain rejected",catalog.assess(VisionDomain.ANIMAL,listOf(c("f1",.99),c("fox",.9)),NatureContext(),150).status==VisionStatus.UNKNOWN)
    expect("cancellation",(runCatching{catalog.assess(VisionDomain.ANIMAL,raw,NatureContext(),150,Cancellation().apply{cancel()})}.exceptionOrNull() as? BackendFailure)?.code==ErrorCode.CANCELLED)
    rejected("invalid region"){NatureContext("../coords")};rejected("invalid month"){NatureContext(month=13)}
    rejected("duplicate profiles"){NatureCatalog(profiles+profiles.first(),articles,links)}
    rejected("duplicate articles"){NatureCatalog(profiles,articles+articles.first(),links)}
    rejected("wrong revision"){NatureCatalog(profiles,articles.map{if(it.id=="fox")it.copy(revision=2)else it},links)}
    rejected("missing article"){NatureCatalog(profiles,articles.filter{it.id!="fox"},links)}
    rejected("missing endpoint"){NatureCatalog(profiles,articles,links+NatureRelation("fox","missing",NatureRisk.SIMILAR,ref("similar")))}
    rejected("cross domain link"){NatureCatalog(profiles,articles,links+NatureRelation("fox","f1",NatureRisk.SIMILAR,ref("similar")))}
    rejected("reversed duplicate"){NatureCatalog(profiles,articles,links+NatureRelation("wolf","fox",NatureRisk.SIMILAR,ref("similar")))}
    rejected("control in features"){profiles.first().copy(features=listOf("\u202Ehidden"))}
    val mutable=mutableListOf("old"); val regions=mutableSetOf("r1")
    val snapshot=NatureCatalog(profiles.map{if(it.label==fox)it.copy(features=mutable,regions=regions)else it},articles,links)
    mutable[0]="new";regions.clear()
    val card=snapshot.assess(VisionDomain.ANIMAL,raw,NatureContext("r1"),150).cards.first()
    expect("snapshot defensive copy",card.features==listOf("old") && card.region==ContextMatch.DOCUMENTED)
    val unapproved=NatureCatalog(profiles,articles.map{if(it.id=="bear")it.copy(approved=false)else it},links).assess(VisionDomain.ANIMAL,raw,NatureContext(),150)
    expect("unreviewed related profile hidden",unapproved.comparisons.none{it.second==bear})
    val interpreter=VisionInterpreter(catalog.vocabulary()); val ok=interpreter.assess(VisionDomain.ANIMAL,raw);val unk=interpreter.assess(VisionDomain.ANIMAL,emptyList())
    fun case(id:String,expected:String?,group:String=id,split:BenchmarkSplit=BenchmarkSplit.HOLDOUT,region:String?="r1",month:Int?=4)=NatureBenchmarkCase(id,VisionDomain.ANIMAL,expected,group,region,month,"fixture","test-only",split)
    val bench=NatureBenchmark(listOf(case("x","fox"),case("y",null,region=null,month=null),case("z",null,region="r2"),case("cal","fox",split=BenchmarkSplit.CALIBRATION)))
    val predictions=mapOf("x" to ok,"y" to unk,"z" to ok)
    val metrics=bench.measure(BenchmarkSplit.HOLDOUT,predictions);val m=metrics.byDomain.getValue(VisionDomain.ANIMAL)
    expect("benchmark total",m.total==3 && m.known==1 && m.unknown==2)
    expect("benchmark selective accuracy",m.selectiveAccuracy==.5)
    expect("benchmark unknown acceptance",m.unknownFalseAcceptance==.5)
    expect("region unknown separate",metrics.byRegion.getValue("(unknown)").getValue(VisionDomain.ANIMAL).total==1)
    expect("month no inference",metrics.byMonth.getValue(4).getValue(VisionDomain.ANIMAL).total==2)
    expect("calibration separate",bench.measure(BenchmarkSplit.CALIBRATION,mapOf("cal" to ok)).byDomain.getValue(VisionDomain.ANIMAL).total==1)
    rejected("incomplete predictions"){bench.measure(BenchmarkSplit.HOLDOUT,predictions-"x")}
    rejected("extra predictions"){bench.measure(BenchmarkSplit.HOLDOUT,predictions+("cal" to ok))}
    rejected("group leakage"){NatureBenchmark(listOf(case("x","fox",group="g"),case("y","fox",group="g",split=BenchmarkSplit.CALIBRATION)))}
    rejected("duplicate benchmark id"){NatureBenchmark(listOf(case("x","fox"),case("x",null)))}
    rejected("wrong prediction domain"){bench.measure(BenchmarkSplit.HOLDOUT,predictions+("x" to interpreter.assess(VisionDomain.FUNGI,listOf(c("f1",.9),c("f2",.1)))))}
    rejected("malformed unknown prediction"){bench.measure(BenchmarkSplit.HOLDOUT,predictions+("x" to ok.copy(status=VisionStatus.UNKNOWN)))}
    rejected("invalid score"){bench.measure(BenchmarkSplit.HOLDOUT,predictions+("x" to ok.copy(candidates=listOf(VisionHypothesis(fox,Double.NaN)))))}
    rejected("unsorted scores"){bench.measure(BenchmarkSplit.HOLDOUT,predictions+("x" to ok.copy(candidates=ok.candidates.reversed())))}
    println("NATURE TOTAL $count passed");return count
}
