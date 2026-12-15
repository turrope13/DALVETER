package dalveter.ai.engine

fun voiceTests(): Int {
    var count=0
    fun expect(label:String,value:Boolean){check(value){label};count++;println("PASS VOICE $label")}
    fun rejected(label:String,block:()->Unit)=expect(label,runCatching(block).isFailure)
    val capture=VoiceCapture()
    val tone=ShortArray(16000){ if(it%2==0) 3000 else -3000 }
    expect("no implicit start",!capture.start(false,true,true))
    expect("no permission",!capture.start(true,false,true))
    expect("no background",!capture.start(true,true,false))
    expect("no append before start",!capture.append(tone,true,true))
    expect("start",capture.start(true,true,true))
    expect("no duplicate",!capture.start(true,true,true))
    expect("append",capture.append(tone,true,true))
    val audio=checkNotNull(capture.finish(true,true))
    expect("PCM count",audio.samples==16000)
    expect("finish resets",capture.finish(true,true)==null)
    val q=VoiceQuality.inspect(audio)
    expect("one second",q.durationMs==1000L)
    expect("amplitude",q.rms in 0.09..0.10 && q.activeFraction==1.0)
    expect("no warning for signal",q.warnings.isEmpty())
    audio.copySamples().fill(0)
    expect("defensive copy",audio.copySamples()[0]==3000.toShort())
    VoiceAudio.from(ShortArray(16000)).use { val z=VoiceQuality.inspect(it);expect("silence",AudioWarning.QUIET in z.warnings && AudioWarning.LITTLE_ACTIVITY in z.warnings) }
    VoiceAudio.from(ShortArray(100){2000}).use { expect("short",AudioWarning.TOO_SHORT in VoiceQuality.inspect(it).warnings) }
    VoiceAudio.from(ShortArray(16000){Short.MIN_VALUE}).use { expect("negative clipping",VoiceQuality.inspect(it).clippingFraction==1.0) }
    VoiceAudio.from(ShortArray(16000){Short.MAX_VALUE}).use { expect("positive clipping",AudioWarning.CLIPPING in VoiceQuality.inspect(it).warnings) }
    rejected("empty audio"){VoiceAudio.from(shortArrayOf())}
    rejected("oversize audio"){VoiceAudio.from(ShortArray(VoiceAudio.MAX_SAMPLES+1))}
    capture.start(true,true,true);capture.append(tone,true,true)
    expect("permission revoked",!capture.append(tone,false,true) && capture.finish(true,true)==null)
    capture.start(true,true,true);capture.append(tone,true,true)
    expect("foreground lost",!capture.append(tone,true,false) && capture.finish(true,true)==null)
    capture.start(true,true,true);capture.append(tone,true,true)
    expect("permission recheck finish",capture.finish(false,true)==null)
    capture.start(true,true,true);capture.append(tone,true,true)
    expect("foreground recheck finish",capture.finish(true,false)==null)
    capture.start(true,true,true)
    expect("empty capture",capture.finish(true,true)==null)
    capture.start(true,true,true)
    expect("capture cap",!capture.append(ShortArray(VoiceAudio.MAX_SAMPLES+1),true,true) && capture.finish(true,true)==null)
    capture.start(true,true,true);capture.append(tone,true,true);capture.close()
    expect("explicit cancel",capture.finish(true,true)==null)
    capture.start(true,true,true)
    expect("exact cap",capture.append(ShortArray(VoiceAudio.MAX_SAMPLES),true,true))
    checkNotNull(capture.finish(true,true)).use { expect("exact cap finish",it.samples==VoiceAudio.MAX_SAMPLES) }
    val verified=VoiceEvidence(true,true,true,true)
    fun asr(body:(VoiceAudio,RunBudget)->String)=object:LocalSpeechRecognizer { override fun recognize(audio:VoiceAudio,budget:RunBudget)=body(audio,budget) }
    fun tts(body:(String,RunBudget)->VoiceAudio)=object:LocalSpeechSynthesizer {override fun synthesize(text:String,budget:RunBudget)=body(text,budget)}
    val ok=asr{_,_->"  открой карту  "};val synth=tts{_,_->VoiceAudio.from(tone)}
    fun engine(r:LocalSpeechRecognizer?=ok,s:LocalSpeechSynthesizer?=synth,e:VoiceEvidence=verified,allow:Boolean=true,clock:()->Long=System::nanoTime,timeout:Long=30000)=VoiceEngine(r,s,{e},{e},{allow},timeout,clock)
    fun fail(result:VoiceResult<*>,code:ErrorCode)=result==VoiceResult.Failure(code)
    val v=engine()
    val transcript=v.transcribe(audio,Cancellation())
    expect("recognized fixture",transcript is VoiceResult.Success && transcript.value.text=="открой карту")
    expect("missing ASR",fail(engine(r=null).transcribe(audio,Cancellation()),ErrorCode.BACKEND_UNAVAILABLE))
    expect("missing TTS",fail(engine(s=null).speak("ответ",true,Cancellation()),ErrorCode.BACKEND_UNAVAILABLE))
    for(e in listOf(verified.copy(offlineVerified=false),verified.copy(russianVerified=false),verified.copy(licenseVerified=false),verified.copy(artifactVerified=false))){
        expect("ASR denied $e",fail(engine(e=e).transcribe(audio,Cancellation()),ErrorCode.BACKEND_UNAVAILABLE))
        expect("TTS denied $e",fail(engine(e=e).speak("ответ",true,Cancellation()),ErrorCode.BACKEND_UNAVAILABLE))
    }
    expect("resource gate",fail(engine(allow=false).transcribe(audio,Cancellation()),ErrorCode.RESOURCE_LIMIT))
    val cancel=Cancellation();cancel.cancel()
    expect("pre-cancel",fail(v.transcribe(audio,cancel),ErrorCode.CANCELLED))
    VoiceAudio.from(ShortArray(16000)).use { expect("quiet rejected",fail(v.transcribe(it,Cancellation()),ErrorCode.INVALID_INPUT)) }
    expect("blank transcript",fail(engine(r=asr{_,_->" "}).transcribe(audio,Cancellation()),ErrorCode.INVALID_INPUT))
    expect("long transcript",fail(engine(r=asr{_,_->"а".repeat(4097)}).transcribe(audio,Cancellation()),ErrorCode.INVALID_INPUT))
    expect("control character",fail(engine(r=asr{_,_->"a\u0000b"}).transcribe(audio,Cancellation()),ErrorCode.INVALID_INPUT))
    expect("adapter error sanitized",fail(engine(r=asr{_,_->error("private audio")}).transcribe(audio,Cancellation()),ErrorCode.ENGINE_FAILURE))
    val mid=Cancellation()
    expect("mid-cancel",fail(engine(r=asr{_,_->mid.cancel();"test"}).transcribe(audio,mid),ErrorCode.CANCELLED))
    var now=0L
    expect("timeout",fail(engine(r=asr{_,_->now=2_000_000;"test"},clock={now},timeout=1).transcribe(audio,Cancellation()),ErrorCode.TIMEOUT))
    lateinit var recursive:VoiceEngine
    var nested:VoiceResult<VoiceTranscript>?=null
    recursive=engine(r=asr{_,_->nested=recursive.transcribe(audio,Cancellation());"тест"})
    expect("busy",recursive.transcribe(audio,Cancellation()) is VoiceResult.Success && nested==VoiceResult.Failure(ErrorCode.BUSY))
    expect("lease released",recursive.transcribe(audio,Cancellation()) is VoiceResult.Success)
    expect("speak consent",fail(v.speak("ответ",false,Cancellation()),ErrorCode.INVALID_INPUT))
    expect("speak blank",fail(v.speak(" ",true,Cancellation()),ErrorCode.INVALID_INPUT))
    expect("speak long",fail(v.speak("а".repeat(1501),true,Cancellation()),ErrorCode.INVALID_INPUT))
    val out=v.speak("ответ",true,Cancellation())
    expect("speak fixture",out is VoiceResult.Success && out.value.samples==16000)
    if(out is VoiceResult.Success) out.value.close()
    val tcancel=Cancellation();val generated=VoiceAudio.from(tone)
    expect("speak cancel",fail(engine(s=tts{_,_->tcancel.cancel();generated}).speak("ответ",true,tcancel),ErrorCode.CANCELLED))
    rejected("cancelled TTS buffer closed"){generated.copySamples()}
    val gate=VoiceCommandGate()
    expect("command normalize",VoiceCommands.suggest(" ОТКРОЙ\tКАРТУ ")==VoiceNavigation.OPEN_MAP)
    expect("no substring",VoiceCommands.suggest("не открой карту")==null)
    expect("no arbitrary command",VoiceCommands.suggest("удали историю")==null)
    expect("no chaining",VoiceCommands.suggest("открой карту и дневник")==null)
    expect("no review",gate.propose("открой карту",false)==null)
    val p=checkNotNull(gate.propose("открой карту",true))
    expect("foreign gate",VoiceCommandGate().confirm(p,true)==null)
    expect("no confirm",gate.confirm(p,false)==null)
    expect("no reuse after denial",gate.confirm(p,true)==null)
    val a=checkNotNull(gate.propose("открой карту",true));val b=checkNotNull(gate.propose("открой дневник",true))
    expect("stale proposal",gate.confirm(a,true)==null)
    expect("confirmed",gate.confirm(b,true)==VoiceNavigation.OPEN_JOURNAL)
    expect("one use",gate.confirm(b,true)==null)
    val r=checkNotNull(gate.propose("открой снаряжение",true));gate.revoke()
    expect("revoked",gate.confirm(r,true)==null)
    audio.close();audio.close()
    rejected("closed input"){audio.copySamples()}
    expect("closed input sanitized",fail(v.transcribe(audio,Cancellation()),ErrorCode.ENGINE_FAILURE))
    println("VOICE TOTAL $count passed")
    return count
}
