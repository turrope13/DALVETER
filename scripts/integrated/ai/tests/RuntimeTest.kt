package dalveter.ai.engine
import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

fun runtimeTests(): Int {
    var count=0
    fun expect(label:String, ok:Boolean) { check(ok) { label }; count++; println("PASS runtime $label") }
    fun failure(block:()->Unit): ErrorCode? = try { block(); null } catch (e:BackendFailure) { e.code }
    val a = Artifact("fixture","r1","a".repeat(64),100,"https://example.invalid/a","TEST","https://example.invalid/l",Backend.LLAMA_CPP,Format.GGUF,setOf(Capability.TEXT),700,1)
    val request = GenerationRequest("Компас",maxOutputTokens=32)
    val limits = RuntimeLimits(128,10,1)
    var now=0L
    var acquired=0; var released=0; var opened=0; var closed=0
    var input=16; var capacity=128; var returned=3; var supported=true
    var failOpen=false; var failPrepare=false; var failGenerate=false; var expire=false; var empty=false; var cancel=false
    var current=Cancellation()
    val files=ModelFiles { _,budget -> budget.check(); acquired++; object:ModelLease { override val path="fixture"; override fun close(){ released++ } } }
    val native=object:LlamaNativeBinding {
        override fun supports(artifact:Artifact)=supported
        override fun openGguf(path:String,artifact:Artifact,limits:RuntimeLimits,budget:RunBudget):RuntimeSession {
            if(failOpen) throw BackendFailure(ErrorCode.MODEL_INVALID)
            opened++
            return object:RuntimeSession {
                override val contextCapacity get()=capacity
                override fun prepare(request:GenerationRequest,budget:RunBudget):Int { if(failPrepare) error("private"); return input }
                override fun generate(maxTokens:Int,budget:RunBudget,emit:(String)->Unit):Int {
                    check(maxTokens==32)
                    if(failGenerate) throw BackendFailure(ErrorCode.ENGINE_FAILURE)
                    if(expire) now+=10_000_000L
                    if(cancel) current.cancel()
                    if(!empty) emit("ответ")
                    return returned
                }
                override fun close(){closed++}
            }
        }
    }
    val provider=LlamaRuntimeProvider(native)
    val backend=SessionBackend(provider,files,limits,{now})
    fun run():List<String> = mutableListOf<String>().also { backend.generate(a,request,current,it::add) }
    expect("stream",run()==listOf("ответ"))
    expect("lease and session cleanup", acquired==released && opened==closed && closed==1)
    expect("missing binding",!LlamaRuntimeProvider(null).supports(a))
    expect("wrong runtime",!LiteRtRuntimeProvider(null).supports(a))
    supported=false; expect("unsupported",failure{run()}==ErrorCode.BACKEND_UNAVAILABLE); supported=true
    expect("no acquire for unsupported",acquired==1)
    failOpen=true; expect("open error",failure{run()}==ErrorCode.MODEL_INVALID && acquired==released); failOpen=false
    input=97; expect("context overflow",failure{run()}==ErrorCode.CONTEXT_LIMIT); input=96
    expect("context boundary",run().isNotEmpty()); input=16
    capacity=31; expect("capacity smaller than output",failure{run()}==ErrorCode.CONTEXT_LIMIT); capacity=128
    input=0; expect("invalid token count",failure{run()}==ErrorCode.CONTEXT_LIMIT); input=16
    returned=33; expect("output limit",failure{run()}==ErrorCode.ENGINE_FAILURE); returned=3
    returned=0; expect("zero output tokens",failure{run()}==ErrorCode.ENGINE_FAILURE); returned=3
    empty=true; expect("empty generation",failure{run()}==ErrorCode.ENGINE_FAILURE); empty=false
    expire=true; expect("deadline",failure{run()}==ErrorCode.TIMEOUT); expire=false
    cancel=true; expect("midrun cancellation",failure{run()}==ErrorCode.CANCELLED); cancel=false
    val before=acquired; expect("pre-cancel",failure{run()}==ErrorCode.CANCELLED && acquired==before); current=Cancellation()
    failPrepare=true; expect("prepare throws and cleanup",runCatching{run()}.isFailure && opened==closed && acquired==released); failPrepare=false
    failGenerate=true; expect("generate failure",failure{run()}==ErrorCode.ENGINE_FAILURE); failGenerate=false
    expect("all resources released",opened==closed && acquired==released)
    val b=RunBudget(Cancellation(),10,{now}); now+=9_999_999; expect("before deadline",!b.stopRequested()); now++; expect("deadline exact",b.reason()==ErrorCode.TIMEOUT)
    val liteArtifact=a.copy(backend=Backend.LITERT,format=Format.LITERT_BUNDLE)
    val lite=LiteRtRuntimeProvider(object:LiteRtLmBinding {
        override fun supports(artifact:Artifact)=true
        override fun openBundle(path:String,artifact:Artifact,limits:RuntimeLimits,budget:RunBudget)=native.openGguf(path,artifact,limits,budget)
    })
    expect("LiteRT bridge supports bundle",lite.supports(liteArtifact) && !lite.supports(a))
    val out=mutableListOf<String>(); SessionBackend(lite,files,limits,{now}).generate(liteArtifact,request,Cancellation(),out::add)
    expect("LiteRT fixture flow",out==listOf("ответ") && acquired==released && opened==closed)
    fun header(version:Int=3,tensors:Long=1,meta:Long=1)=ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN).put(byteArrayOf(71,71,85,70)).putInt(version).putLong(tensors).putLong(meta).array()
    fun inspect(h:ByteArray,size:Long=h.size.toLong())=GgufProbe.inspect(ByteArrayInputStream(h),size)
    expect("GGUF header",inspect(header())==GgufHeader(3,1,1))
    expect("GGUF v2",inspect(header(2)).version==2)
    expect("GGUF truncated",failure{inspect(header().copyOf(10),24)}==ErrorCode.MODEL_INVALID)
    expect("GGUF short size",failure{inspect(header(),23)}==ErrorCode.MODEL_INVALID)
    expect("GGUF bad magic",failure{inspect(header().also{it[0]=0})}==ErrorCode.MODEL_INVALID)
    expect("GGUF version",failure{inspect(header(4))}==ErrorCode.MODEL_INVALID)
    expect("GGUF zero tensors",failure{inspect(header(tensors=0))}==ErrorCode.MODEL_INVALID)
    expect("GGUF negative count",failure{inspect(header(meta=-1))}==ErrorCode.MODEL_INVALID)
    expect("GGUF enormous count",failure{inspect(header(tensors=Long.MAX_VALUE))}==ErrorCode.MODEL_INVALID)
    val e=Evidence(a.sha256,a.bytes,true,true,a.backend,a.revision,a.capabilities)
    val coordinator=EngineCoordinator(VerifiedCatalog(listOf(a)),listOf(backend),{Device(4000,500)},{mapOf(a.modelId to e)})
    expire=true; val events=mutableListOf<EngineEvent>(); coordinator.run(request,Cancellation(),events::add); expire=false
    expect("typed timeout propagated",events.single()==EngineEvent.Failed(ErrorCode.TIMEOUT))
    expect("provisional limits validation",runCatching{RuntimeLimits(1)}.isFailure)
    println("RUNTIME TOTAL $count passed")
    return count
}
