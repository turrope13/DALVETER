package dalveter.ai.engine

import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import javax.imageio.ImageIO

fun visionTests(): Int {
    var count=0
    fun expect(label:String,value:Boolean) { check(value){label}; count++; println("PASS VISION $label") }
    fun failure(code:ErrorCode, block:()->Unit)= (runCatching(block).exceptionOrNull() as? BackendFailure)?.code==code
    fun budget(token:Cancellation=Cancellation())=RunBudget(token,60_000)
    fun image(w:Int,h:Int,format:String,transparent:Boolean=false):ByteArray {
        val img=BufferedImage(w,h,if(transparent)BufferedImage.TYPE_INT_ARGB else BufferedImage.TYPE_INT_RGB)
        if(!transparent) { val g=img.createGraphics(); g.color=Color.RED; g.fillRect(0,0,w,h); g.dispose() }
        return ByteArrayOutputStream().use { out -> check(ImageIO.write(img,format,out)); img.flush(); out.toByteArray() }
    }
    val png=image(1600,800,"png"); val jpg=image(120,60,"jpeg"); val alpha=image(4,4,"png",true)
    var opens=0; var data=png; var closed=0
    val source=PhotoSource { opens++; object:ByteArrayInputStream(data) { override fun close(){closed++;super.close()} } }
    val decoder=JvmPhotoDecoder(); val gate=PhotoConsent(); val prep=VisionPreparation(source,decoder,gate)
    fun approve()=checkNotNull(gate.approve("photo_1",true))
    expect("no consent",gate.approve("photo_1",false)==null)
    expect("path rejected",gate.approve("../photo",true)==null)
    expect("URI rejected",gate.approve("content://photo",true)==null)
    expect("foreign approval rejected",failure(ErrorCode.INVALID_INPUT){prep.prepare(checkNotNull(PhotoConsent().approve("photo_1",true)),budget())} && opens==0)
    val obsolete=approve(); val active=approve()
    expect("replaced approval rejected",failure(ErrorCode.INVALID_INPUT){prep.prepare(obsolete,budget())} && opens==0)
    val pixels=prep.prepare(active,budget())
    expect("PNG decoded and scaled",pixels.width==768 && pixels.height==384)
    expect("RGB only",pixels.copyRgb().size==768*384*3)
    expect("pixel color retained",pixels.copyRgb().take(3)==listOf((-1).toByte(),0.toByte(),0.toByte()))
    val copied=pixels.copyRgb(); copied.fill(0)
    expect("pixel defensive copy",pixels.copyRgb()[0]==(-1).toByte())
    expect("source closed",closed==1)
    expect("approval single use",failure(ErrorCode.INVALID_INPUT){prep.prepare(active,budget())} && opens==1)
    pixels.close(); pixels.close()
    expect("closed pixels unavailable",runCatching{pixels.copyRgb()}.isFailure)
    val revoked=approve(); gate.revoke()
    expect("revocation",failure(ErrorCode.INVALID_INPUT){prep.prepare(revoked,budget())})
    expect("cancel before opening",failure(ErrorCode.CANCELLED){prep.prepare(approve(),budget(Cancellation().apply{cancel()}))} && opens==1)
    data=jpg
    prep.prepare(approve(),budget()).use { expect("JPEG decoded",it.width==120 && it.height==60 && it.copyRgb().size==21600) }
    data=alpha
    prep.prepare(approve(),budget()).use { expect("alpha composites onto white",it.copyRgb().all{b->b==(-1).toByte()}) }
    data=byteArrayOf(1,2,3)
    expect("unknown format",failure(ErrorCode.INVALID_INPUT){prep.prepare(approve(),budget())})
    data=png.copyOf(10)
    expect("truncated header",failure(ErrorCode.INVALID_INPUT){prep.prepare(approve(),budget())})
    data=png
    val limited=VisionPreparation(source,decoder,gate,VisionLimits(maxEncodedBytes=16))
    expect("encoded size limit",failure(ErrorCode.RESOURCE_LIMIT){limited.prepare(approve(),budget())})
    val side=VisionPreparation(source,decoder,gate,VisionLimits(maxSourceSide=1000))
    expect("source side limit",failure(ErrorCode.RESOURCE_LIMIT){side.prepare(approve(),budget())})
    val area=VisionPreparation(source,decoder,gate,VisionLimits(maxSourcePixels=100))
    expect("source pixel limit",failure(ErrorCode.RESOURCE_LIMIT){area.prepare(approve(),budget())})
    var decodeCalled=false
    val huge=object:PhotoDecoder {
        override fun probe(bytes:ByteArray,format:PhotoFormat)=PhotoInfo(Int.MAX_VALUE,Int.MAX_VALUE,format)
        override fun decode(bytes:ByteArray,info:PhotoInfo,width:Int,height:Int,budget:RunBudget):VisionPixels { decodeCalled=true; error("must not decode") }
    }
    expect("overflow-safe dimension limit before decode",failure(ErrorCode.RESOURCE_LIMIT){VisionPreparation(source,huge,gate).prepare(approve(),budget())} && !decodeCalled)
    val badDecoder=object:PhotoDecoder by decoder { override fun decode(bytes:ByteArray,info:PhotoInfo,width:Int,height:Int,budget:RunBudget)=VisionPixels(1,1,ByteArray(3)) }
    expect("decoder wrong dimensions",failure(ErrorCode.INVALID_INPUT){VisionPreparation(source,badDecoder,gate).prepare(approve(),budget())})
    val cancelling=Cancellation()
    val interrupted=PhotoSource{object:ByteArrayInputStream(png){override fun read(b:ByteArray,off:Int,len:Int):Int{cancelling.cancel();return super.read(b,off,len)}}}
    expect("cancel during import",failure(ErrorCode.CANCELLED){VisionPreparation(interrupted,decoder,gate).prepare(approve(),budget(cancelling))})
    val stalled=PhotoSource{object:InputStream(){override fun read()=0;override fun read(b:ByteArray,off:Int,len:Int)=0}}
    expect("zero-progress source",failure(ErrorCode.INVALID_INPUT){VisionPreparation(stalled,decoder,gate).prepare(approve(),budget())})
    expect("invalid RGB length",runCatching{VisionPixels(2,2,ByteArray(3))}.isFailure)
    expect("bad output bounds",runCatching{VisionLimits(maxOutputSide=2048)}.isFailure)
    data=image(1,2000,"png")
    prep.prepare(approve(),budget()).use { expect("extreme aspect ratio",it.width==1 && it.height==768) }
    val fox=VisionLabel("fox","Лисица",VisionDomain.ANIMAL);val wolf=VisionLabel("wolf","Волк",VisionDomain.ANIMAL)
    val fungi=VisionLabel("fungi","Гриб A",VisionDomain.FUNGI);val fungi2=VisionLabel("fungi2","Гриб B",VisionDomain.FUNGI)
    val plant=VisionLabel("plant","Растение A",VisionDomain.PLANT)
    val labels=VisionVocabulary(listOf(fox,wolf,fungi,fungi2,plant)); val interpreter=VisionInterpreter(labels)
    fun c(id:String,score:Double)=SpeciesCandidate(id,score)
    fun animal(vararg candidates:SpeciesCandidate)=interpreter.assess(VisionDomain.ANIMAL,candidates.toList())
    val accepted=animal(c("wolf",0.2),c("fox",0.9))
    expect("ranked hypothesis",accepted.status==VisionStatus.HYPOTHESIS && accepted.candidates.first().label==fox)
    expect("animal warning",accepted.notice.contains("Не приближайтесь"))
    val ambiguous=animal(c("fox",0.8),c("wolf",0.77))
    expect("close scores ambiguous",ambiguous.status==VisionStatus.AMBIGUOUS)
    expect("tie ambiguous deterministic",animal(c("wolf",0.8),c("fox",0.8)).candidates.first().label==fox)
    expect("single result ambiguous",animal(c("fox",0.99)).status==VisionStatus.AMBIGUOUS)
    val unknown=animal(c("fox",0.4),c("wolf",0.3))
    expect("low score unknown",unknown.status==VisionStatus.UNKNOWN && unknown.candidates.isEmpty())
    expect("empty unknown",animal().status==VisionStatus.UNKNOWN)
    expect("unrecognized label unknown",animal(c("alien",0.99),c("fox",0.9)).status==VisionStatus.UNKNOWN)
    expect("wrong domain unknown",animal(c("fungi",0.99),c("fox",0.9)).status==VisionStatus.UNKNOWN)
    expect("duplicate label unknown",animal(c("fox",0.99),c("fox",0.9)).status==VisionStatus.UNKNOWN)
    expect("NaN score rejected",runCatching{c("fox",Double.NaN)}.isFailure)
    expect("infinite score rejected",runCatching{c("fox",Double.POSITIVE_INFINITY)}.isFailure)
    expect("out of range score rejected",runCatching{c("fox",1.1)}.isFailure)
    expect("duplicate vocabulary rejected",runCatching{VisionVocabulary(listOf(fox,fox))}.isFailure)
    expect("unsafe label rejected",runCatching{fox.copy(name="a\u202e")}.isFailure)
    expect("bad policy rejected",runCatching{VisionPolicy(minMargin=Double.NaN)}.isFailure)
    val mushroom=interpreter.assess(VisionDomain.FUNGI,listOf(c("fungi",0.99),c("fungi2",0.01)))
    expect("fungi warning even high score",mushroom.notice.contains("Не употребляйте гриб") && mushroom.status==VisionStatus.HYPOTHESIS)
    expect("plant warning even unknown",interpreter.assess(VisionDomain.PLANT,emptyList()).notice.contains("двойники"))
    data=jpg; var retained:VisionPixels?=null
    val service=VisionService(prep,LocalVisionClassifier{p,_,_->retained=p;listOf(c("fox",0.9),c("wolf",0.1))},interpreter)
    expect("service classification",service.analyze(approve(),VisionDomain.ANIMAL,Cancellation()).status==VisionStatus.HYPOTHESIS)
    expect("service closes pixels",runCatching{retained!!.copyRgb()}.isFailure)
    val token=Cancellation()
    val cancelService=VisionService(prep,LocalVisionClassifier{p,_,_->retained=p;token.cancel();emptyList()},interpreter)
    expect("classification cancellation",failure(ErrorCode.CANCELLED){cancelService.analyze(approve(),VisionDomain.ANIMAL,token)})
    expect("cancel closes pixels",runCatching{retained!!.copyRgb()}.isFailure)
    val failService=VisionService(prep,LocalVisionClassifier{p,_,_->retained=p;error("private path")},interpreter)
    expect("classifier error sanitized",failure(ErrorCode.ENGINE_FAILURE){failService.analyze(approve(),VisionDomain.ANIMAL,Cancellation())})
    expect("classifier failure closes pixels",runCatching{retained!!.copyRgb()}.isFailure)
    lateinit var recursive:VisionService
    var nestedBusy=false
    recursive=VisionService(prep,LocalVisionClassifier{_,_,_-> nestedBusy=failure(ErrorCode.BUSY){recursive.analyze(approve(),VisionDomain.ANIMAL,Cancellation())};emptyList()},interpreter)
    expect("service busy",recursive.analyze(approve(),VisionDomain.ANIMAL,Cancellation()).status==VisionStatus.UNKNOWN && nestedBusy)
    expect("service reusable",service.analyze(approve(),VisionDomain.ANIMAL,Cancellation()).status==VisionStatus.HYPOTHESIS)
    val scope=VisionMediaScope(); var ref:MediaRef?=null
    prep.prepare(approve(),budget()).use { p -> scope.withMedia(p){r ->
        ref=r
        expect("scoped image ref",r.kind==Capability.IMAGE && scope.dimensions(r)==(p.width to p.height))
        expect("scoped RGB",scope.resolve(r)?.contentEquals(p.copyRgb())==true)
        expect("foreign ref denied",scope.resolve(MediaRef("other",Capability.IMAGE))==null)
        var denied=false; val worker=Thread{denied=scope.resolve(r)==null};worker.start();worker.join()
        expect("foreign thread denied",denied)
        expect("nested media denied",runCatching{scope.withMedia(p){}}.isFailure)
    } }
    expect("expired media ref denied",scope.resolve(ref!!)==null)
    prep.prepare(approve(),budget()).use { p -> runCatching { scope.withMedia(p){r->ref=r;error("x")} } }
    expect("exception clears scope",scope.resolve(ref!!)==null)
    val metrics=VisionEvaluation.measure(listOf(VisionCase("1",VisionDomain.ANIMAL,"fox",accepted),VisionCase("2",VisionDomain.ANIMAL,null,accepted),VisionCase("3",VisionDomain.ANIMAL,null,unknown),VisionCase("4",VisionDomain.ANIMAL,"wolf",ambiguous))).getValue(VisionDomain.ANIMAL)
    expect("evaluation coverage",metrics.coverage==0.5)
    expect("evaluation selective accuracy",metrics.selectiveAccuracy==0.5)
    expect("evaluation false acceptance",metrics.unknownFalseAcceptance==0.5)
    expect("evaluation ambiguous count",metrics.ambiguous==1)
    expect("evaluation empty",VisionEvaluation.measure(emptyList()).isEmpty())
    expect("undefined accuracy",VisionEvaluation.measure(listOf(VisionCase("1",VisionDomain.ANIMAL,null,unknown))).getValue(VisionDomain.ANIMAL).selectiveAccuracy==null)
    val duplicate=VisionCase("1",VisionDomain.ANIMAL,null,unknown)
    expect("duplicate evaluation ID rejected",runCatching{VisionEvaluation.measure(listOf(duplicate,duplicate))}.isFailure)
    println("VISION TOTAL $count passed")
    return count
}
