package dalveter.ai.engine

fun main() {
    routerTests()
    var count=0
    fun expect(label:String, condition:Boolean) { check(condition) { label }; count++; println("PASS $label") }
    val hash="a".repeat(64)
    val a=Artifact("fixture","r1",hash,100,"https://example.invalid/model","TEST","https://example.invalid/license",Backend.LLAMA_CPP,Format.GGUF,setOf(Capability.TEXT),700,1)
    val e=Evidence(hash,100,true,true,Backend.LLAMA_CPP,"r1",setOf(Capability.TEXT))
    val cat=VerifiedCatalog(listOf(a))
    fun eligible(ev:Evidence)=ModelRouter(cat.models(mapOf(a.modelId to ev))).select(Request(Capability.TEXT),Device(3000,500)) is Route.Local
    expect("verified fixture",eligible(e))
    expect("bad hash",!eligible(e.copy(sha256="b".repeat(64))))
    expect("wrong bytes",!eligible(e.copy(bytes=99)))
    expect("wrong revision",!eligible(e.copy(testedRevision="r2")))
    expect("wrong backend",!eligible(e.copy(testedBackend=Backend.LITERT)))
    expect("capability missing",!eligible(e.copy(testedCapabilities=emptySet())))
    expect("license missing",!eligible(e.copy(licenseReviewed=false)))
    expect("not installed",!eligible(e.copy(installed=false)))
    expect("empty evidence",!cat.models(emptyMap()).single().installed)
    expect("duplicate catalog",runCatching { VerifiedCatalog(listOf(a,a)) }.isFailure)
    expect("insecure source",runCatching { a.copy(source="http://example.invalid") }.isFailure)
    expect("credentials source",runCatching { a.copy(source="https://u:p@example.invalid") }.isFailure)
    expect("invalid digest",runCatching { a.copy(sha256="xyz") }.isFailure)
    expect("format mismatch",runCatching { a.copy(format=Format.LITERT_BUNDLE) }.isFailure)
    expect("path id rejected",runCatching { MediaRef("../photo",Capability.IMAGE) }.isFailure)
    expect("oversized prompt",runCatching { GenerationRequest("x".repeat(16385)) }.isFailure)
    expect("token bound",runCatching { GenerationRequest("x",maxOutputTokens=1025) }.isFailure)
    val s=ResourceSnapshot(4000,300,false,Thermal.NORMAL,80,false)
    expect("memory reserve",ResourcePolicy.device(s).reserveMiB==1000L)
    expect("thermal gate",ResourcePolicy.device(s.copy(thermal=Thermal.HOT)).lowMemory)
    expect("battery gate",ResourcePolicy.device(s.copy(batteryPercent=10)).lowMemory)
    expect("charging",!ResourcePolicy.device(s.copy(batteryPercent=10,charging=true)).lowMemory)
    expect("system threshold",ResourcePolicy.device(s.copy(systemThresholdMiB=1500)).reserveMiB==1500L)
    val request=GenerationRequest("Компас")
    val cancel=Cancellation()
    fun adapter(body:(Cancellation,(String)->Unit)->Unit)=object:LocalBackend {
        override val kind=Backend.LLAMA_CPP
        override fun generate(artifact:Artifact,request:GenerationRequest,cancellation:Cancellation,emit:(String)->Unit) { body(cancellation,emit) }
    }
    fun coordinator(b:List<LocalBackend>, dev:()->Device={Device(3000,500)}, ev:()->Map<String,Evidence> = {mapOf(a.modelId to e)})=EngineCoordinator(cat,b,dev,ev)
    fun events(c:EngineCoordinator,r:GenerationRequest=request,k:Cancellation=Cancellation()):List<EngineEvent> = mutableListOf<EngineEvent>().also { c.run(r,k,it::add) }
    val good=adapter { _,emit -> emit("Тест");emit("овый") }
    expect("stream",events(coordinator(listOf(good)))==listOf(EngineEvent.Delta("Тест"),EngineEvent.Delta("овый"),EngineEvent.Finished("fixture")))
    expect("no adapter fallback",events(coordinator(emptyList())).single() is EngineEvent.KnowledgeFallback)
    expect("image no model",events(coordinator(listOf(good)),request.copy(media=MediaRef("photo",Capability.IMAGE))).single()==EngineEvent.Failed(ErrorCode.NO_MODEL))
    cancel.cancel()
    expect("precancel",events(coordinator(listOf(good)),k=cancel).single()==EngineEvent.Failed(ErrorCode.CANCELLED))
    expect("midcancel",events(coordinator(listOf(adapter { k,emit -> emit("a");k.cancel();emit("b") })))==listOf(EngineEvent.Delta("a"),EngineEvent.Failed(ErrorCode.CANCELLED)))
    expect("no leaked error",events(coordinator(listOf(adapter { _,_-> error("private path") }))).single()==EngineEvent.Failed(ErrorCode.ENGINE_FAILURE))
    expect("empty stream",events(coordinator(listOf(adapter { _,_-> }))).single()==EngineEvent.Failed(ErrorCode.ENGINE_FAILURE))
    expect("bounded stream",events(coordinator(listOf(adapter { _,emit -> emit("x".repeat(65537)) }))).single()==EngineEvent.Failed(ErrorCode.ENGINE_FAILURE))
    var samples=0
    expect("fresh memory recheck",events(coordinator(listOf(good),dev={ if(samples++==0) Device(3000,500) else Device(500,500) })).single()==EngineEvent.Failed(ErrorCode.RESOURCE_LIMIT))
    var snapshots=0
    expect("fresh evidence recheck",events(coordinator(listOf(good),ev={if(snapshots++==0) mapOf(a.modelId to e) else emptyMap()})).single()==EngineEvent.Failed(ErrorCode.RESOURCE_LIMIT))
    lateinit var recursive:EngineCoordinator
    var nested:List<EngineEvent> = emptyList()
    recursive=coordinator(listOf(adapter { _,emit -> nested=events(recursive);emit("a") }))
    expect("busy reentry",events(recursive).last()==EngineEvent.Finished("fixture") && nested.single()==EngineEvent.Failed(ErrorCode.BUSY))
    expect("lease released",events(recursive).last()==EngineEvent.Finished("fixture"))
    expect("duplicate backend",runCatching { coordinator(listOf(good,good)) }.isFailure)
    println("NEW TOTAL $count passed")
    val runtimeCount = runtimeTests()
    val storeCount = storeTests()
    val chatCount = chatTests()
    val knowledgeCount = knowledgeTests()
    val visionCount = visionTests()
    val natureCount = natureTests()
    val voiceCount = voiceTests()
    println("COMBINED TOTAL ${count+20+runtimeCount+storeCount+chatCount+knowledgeCount+visionCount+natureCount+voiceCount} passed")
}
