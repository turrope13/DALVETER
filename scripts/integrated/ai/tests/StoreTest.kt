package dalveter.ai.engine

import java.io.ByteArrayInputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.Paths
import java.security.MessageDigest

fun storeTests(): Int {
    var count=0
    fun expect(label:String, ok:Boolean) { check(ok){label}; count++; println("PASS store $label") }
    fun failure(block:()->Unit):StoreCode? = try {block();null} catch(e:StoreFailure){e.reason}
    fun backendFailure(block:()->Unit):ErrorCode? = try {block();null} catch(e:BackendFailure){e.code}
    fun hash(b:ByteArray)=MessageDigest.getInstance("SHA-256").digest(b).joinToString(""){"%02x".format(it.toInt() and 255)}
    fun header()=ByteBuffer.allocate(32).order(ByteOrder.LITTLE_ENDIAN).put(byteArrayOf(71,71,85,70)).putInt(3).putLong(1).putLong(1).array()
    val bytes=header(); val a=Artifact("fixture","r1",hash(bytes),bytes.size.toLong(),"https://example.invalid/a","TEST","https://example.invalid/l",Backend.LLAMA_CPP,Format.GGUF,setOf(Capability.TEXT),700,1)
    val root=Files.createTempDirectory("dalveter-model-test")
    try {
        fun budget(c:Cancellation=Cancellation())=RunBudget(c,60_000)
        val s=PrivateModelStore(root,0)
        fun install(artifact:Artifact=a,data:ByteArray=bytes)=s.install(artifact,budget()){ByteArrayInputStream(data)}
        fun staged()=Files.newDirectoryStream(root,".incoming-*.part").use{it.count()}
        expect("missing",failure{s.inspect(a,budget())}==StoreCode.NOT_FOUND)
        expect("short stream",failure{install(data=bytes.copyOf(20))}==StoreCode.SIZE)
        val invalidCount = object : java.io.InputStream() {
            override fun read(): Int = -1
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                bytes.copyInto(b, destinationOffset = off, endIndex = minOf(bytes.size, len))
                return len + 1
            }
        }
        expect("overreported import read rejected",failure{s.install(a,budget()){invalidCount}}==StoreCode.SIZE)
        expect("overreported GGUF header read rejected",backendFailure{GgufProbe.inspect(invalidCount,32)}==ErrorCode.MODEL_INVALID)
        expect("overreported input leaves no staged file",staged()==0)
        expect("long stream",failure{install(data=bytes+byteArrayOf(1))}==StoreCode.SIZE)
        expect("hash mismatch",failure{install(data=bytes.copyOf().also{it[31]=5})}==StoreCode.HASH)
        val bad=bytes.copyOf().also{it[0]=0}; val invalid=a.copy(sha256=hash(bad))
        expect("bad magic despite correct hash",failure{install(invalid,bad)}==StoreCode.FORMAT)
        expect("no partial after errors",staged()==0 && failure{s.inspect(a,budget())}==StoreCode.NOT_FOUND)
        expect("io failure mapped",failure{s.install(a,budget()){throw IOException("private")}}==StoreCode.IO)
        expect("no partial after io failure",staged()==0)
        val cancelled=Cancellation().also{it.cancel()}
        expect("cancel before import",backendFailure{s.install(a,budget(cancelled)){error("not called")}}==ErrorCode.CANCELLED)
        val during=Cancellation()
        expect("cancel during import",backendFailure{s.install(a,budget(during)){object:ByteArrayInputStream(bytes){override fun read(b:ByteArray,off:Int,len:Int):Int {during.cancel(); return super.read(b,off,len)}}}}==ErrorCode.CANCELLED)
        expect("cancel leaves no staged file",staged()==0)
        val low=PrivateModelStore(root,10){20}
        expect("insufficient storage",failure{low.install(a,budget()){error("not called")}}==StoreCode.SPACE)
        val result=install()
        expect("installed hash and size",result==InstalledArtifact(a.sha256,a.bytes))
        expect("dedup no input opened",s.install(a,budget()){error("not called")}==result)
        expect("verified after install",s.inspect(a,budget())==result)
        val l1=s.acquire(a,budget()); val l2=s.acquire(a,budget())
        expect("lease path exists",Files.isRegularFile(Paths.get(l1.path)))
        expect("cannot delete active",failure{s.remove(a)}==StoreCode.BUSY)
        l1.close(); l1.close()
        expect("double close safe",failure{s.remove(a)}==StoreCode.BUSY)
        l2.close()
        val nextBytes=bytes.copyOf().also{it[31]=1}; val next=a.copy(revision="r2",sha256=hash(nextBytes))
        expect("new revision install",install(next,nextBytes).sha256==next.sha256)
        expect("old revision preserved",s.inspect(a,budget())==result)
        expect("old can be removed",s.remove(a) && !s.remove(a))
        expect("new survives old deletion",s.inspect(next,budget()).sha256==next.sha256)
        val p=Paths.get(s.acquire(next,budget()).use{it.path})
        Files.write(p,bytes)
        expect("corruption found on acquire",backendFailure{s.acquire(next,budget())}==ErrorCode.MODEL_INVALID)
        expect("corrupt cache not trusted",failure{install(next,nextBytes)}==StoreCode.HASH)
        expect("explicit recovery",s.remove(next) && install(next,nextBytes).sha256==next.sha256)
        Files.createTempFile(root,".incoming-",".part")
        expect("startup cleanup",s.recoverStaging()==1 && staged()==0)
        expect("cleanup keeps committed",s.inspect(next,budget()).sha256==next.sha256)
        var calls=0
        val installer=ModelInstaller(s,DownloadTransport{calls++;ByteArrayInputStream(bytes)})
        val consent=DownloadConsent(a.modelId,a.revision,a.sha256,a.source)
        expect("download needs consent",failure{installer.download(a,null,budget())}==StoreCode.CONSENT && calls==0)
        expect("consent revision pinned",failure{installer.download(a,consent.copy(revision="other"),budget())}==StoreCode.CONSENT && calls==0)
        expect("consent source pinned",failure{installer.download(a,consent.copy(source="https://example.invalid/b"),budget())}==StoreCode.CONSENT)
        expect("no transport",failure{ModelInstaller(s).download(a,consent,budget())}==StoreCode.NETWORK)
        expect("download with consent",installer.download(a,consent,budget())==result && calls==1)
        expect("existing download no traffic",installer.download(a,consent,budget())==result && calls==1)
        expect("integrity not license or runtime",result.evidence(a,null).let{it.installed && !it.licenseReviewed && it.testedBackend==null})
        val review=Evidence(a.sha256,a.bytes,true,true,a.backend,a.revision,a.capabilities)
        expect("exact reviewed evidence",result.evidence(a,review)==review)
        expect("stale evidence denied",!result.evidence(a,review.copy(testedRevision="r0")).licenseReviewed)
        expect("mismatched hash denied",!result.evidence(next,review).installed)
        expect("route only reviewed model",ModelRouter(VerifiedCatalog(listOf(a)).models(mapOf(a.modelId to result.evidence(a,null)))).select(Request(Capability.TEXT),Device(4000,500)) is Route.KnowledgeOnly)
        expect("verified route",ModelRouter(VerifiedCatalog(listOf(a)).models(mapOf(a.modelId to result.evidence(a,review)))).select(Request(Capability.TEXT),Device(4000,500))==Route.Local(a.modelId))
        // Symlink attack fixture: must never be treated as an installed model.
        s.remove(a); val outside=Files.createTempFile("dalveter-outside",".model")
        try { Files.write(outside,bytes); Files.createSymbolicLink(root.resolve(a.sha256+".model"),outside)
            expect("symlink not accepted",failure{s.inspect(a,budget())}==StoreCode.NOT_FOUND)
            expect("remove symlink leaves target",s.remove(a) && Files.exists(outside))
        } finally {Files.deleteIfExists(outside)}
        expect("transport settings validated",runCatching{HttpsModelTransport(0)}.isFailure)
        println("STORE TOTAL $count passed")
        return count
    } finally {root.toFile().deleteRecursively()}
}
