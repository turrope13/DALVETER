import ru.dikora.app.data.backup.*
import java.io.*
import java.nio.file.Files
import java.util.concurrent.CancellationException
import java.util.zip.ZipOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

fun main() {
    var passed=0
    fun test(name: String, run: () -> Unit) { run(); passed++; println("PASS $name") }
    fun temp(run: (File)->Unit) { val dir=Files.createTempDirectory("dalveter-export-test").toFile(); try { run(dir) } finally { dir.deleteRecursively() } }
    val bytes=ByteArray(131073) { (it % 251).toByte() }
    fun expectFailure(run: ()->Unit) { check(runCatching(run).isFailure) }
    class Fixture(val root: File) {
        var opens=0; var reopens=0; var checks=0; val destination=ByteArrayOutputStream()
        fun export(payload: ByteArray=bytes, limit: Long=bytes.size.toLong(), validate: (InputStream)->Unit={ check(it.readBytes().contentEquals(payload)) },
                   create: (OutputStream)->Unit={ it.write(payload) }, open: ()->OutputStream={destination}, readback: ()->InputStream={destination.toByteArray().inputStream()}, cancel: ()->Unit={}): BackupByteEvidence =
            verifiedBackupExport(root,limit,create,{checks++;validate(it)},{opens++;open()},{reopens++;readback()},cancel)
        fun clean() { check(root.listFiles()!!.isEmpty()) }
    }
    fun bad(n:Int)=object:InputStream(){override fun read()=-1; override fun read(b:ByteArray,off:Int,len:Int)=n}
    test("SHA256 known value") { check(backupByteEvidence("abc".byteInputStream(),3).sha256=="ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad") }
    test("empty evidence allowed for hashing") {check(backupByteEvidence(byteArrayOf().inputStream(),0).size==0L)}
    test("negative limit rejected") {expectFailure{backupByteEvidence(bytes.inputStream(),-1)}}
    test("oversize rejected") {expectFailure{backupByteEvidence(bytes.inputStream(),10)}}
    for (n in listOf(-2,0,10)) test("invalid stream count $n") {expectFailure{backupByteEvidence(bad(n),3)}}
    test("requests at most remaining plus one") { var asked=0; val stream=object:InputStream(){override fun read()=1;override fun read(b:ByteArray,off:Int,len:Int):Int{asked+=len;return len}};expectFailure{backupByteEvidence(stream,3)};check(asked==4) }
    test("exact multi buffer transfer") {val out=ByteArrayOutputStream(); val r=backupByteEvidence(bytes.inputStream(),bytes.size.toLong(),out);check(r.size==bytes.size.toLong()&&out.toByteArray().contentEquals(bytes))}
    test("cancellation after EOF") {var ended=false;val input=object:InputStream(){override fun read():Int{ended=true;return -1};override fun read(b:ByteArray,off:Int,len:Int):Int{ended=true;return -1}};check(runCatching{backupByteEvidence(input,1,checkCancellation={if(ended)throw CancellationException()})}.exceptionOrNull() is CancellationException)}
    test("validated export matches exact bytes") {temp{val f=Fixture(it);check(f.export()==backupByteEvidence(bytes.inputStream(),bytes.size.toLong()));check(f.opens==1&&f.reopens==1&&f.checks==1);f.clean()}}
    test("validation before destination open") {temp{val f=Fixture(it);f.export(validate={check(f.opens==0);check(it.readBytes().contentEquals(bytes))});f.clean()}}
    test("invalid archive never opens destination") {temp{val f=Fixture(it);expectFailure{f.export(validate={throw IOException("invalid")})};check(f.opens==0&&f.reopens==0);f.clean()}}
    test("creation failure never opens destination") {temp{val f=Fixture(it);expectFailure{f.export(create={it.write(42);throw IOException()})};check(f.opens==0&&f.checks==0);f.clean()}}
    test("empty archive rejected") {temp{val f=Fixture(it);expectFailure{f.export(payload=byteArrayOf(),limit=1)};check(f.opens==0);f.clean()}}
    test("over limit during writing") {temp{val f=Fixture(it);expectFailure{f.export(limit=10)};check(f.opens==0);f.clean()}}
    test("single byte writer budget") {temp{val f=Fixture(it);expectFailure{f.export(limit=1,create={it.write(1);it.write(2)})};check(f.opens==0);f.clean()}}
    test("readback short") {temp{val f=Fixture(it);expectFailure{f.export(readback={bytes.copyOf(bytes.size-1).inputStream()})};check(f.reopens==1);f.clean()}}
    test("readback longer") {temp{val f=Fixture(it);expectFailure{f.export(readback={(bytes+byteArrayOf(1)).inputStream()})};f.clean()}}
    test("readback same length wrong bytes") {temp{val f=Fixture(it);expectFailure{f.export(readback={bytes.copyOf().apply{this[0]=42}.inputStream()})};f.clean()}}
    test("provider open failure") {temp{val f=Fixture(it);expectFailure{f.export(open={throw IOException()})};check(f.checks==1&&f.reopens==0);f.clean()}}
    test("provider write failure") {temp{val f=Fixture(it);expectFailure{f.export(open={object:OutputStream(){override fun write(b:Int){throw IOException()}}})};check(f.reopens==0);f.clean()}}
    test("provider close failure") {temp{val f=Fixture(it);expectFailure{f.export(open={object:ByteArrayOutputStream(){override fun close(){throw IOException()}}})};check(f.reopens==0);f.clean()}}
    test("provider read failure") {temp{val f=Fixture(it);expectFailure{f.export(readback={throw IOException()})};f.clean()}}
    test("provider stalled readback") {temp{val f=Fixture(it);expectFailure{f.export(readback={bad(0)})};f.clean()}}
    test("cancellation before destination open") {temp{val f=Fixture(it);expectFailure{f.export(cancel={if(f.checks>0)throw CancellationException()})};check(f.opens==0);f.clean()}}
    test("cancellation while writing destination") {temp{val f=Fixture(it);expectFailure{f.export(cancel={if(f.opens>0)throw CancellationException()})};check(f.reopens==0);f.clean()}}
    test("cancellation while reading destination") {temp{val f=Fixture(it);check(runCatching{f.export(cancel={if(f.reopens>0)throw CancellationException()})}.exceptionOrNull() is CancellationException);f.clean()}}
    test("stage mutation during validation rejected") {temp{val f=Fixture(it);expectFailure{f.export(validate={_ -> it.listFiles()!!.single().resolve("archive.zip").writeBytes(bytes.copyOf().apply{this[0]=42})})};check(f.opens==0);f.clean()}}
    test("stage mutation before copy rejected") {temp{val f=Fixture(it);expectFailure{f.export(open={it.listFiles()!!.single().resolve("archive.zip").writeBytes(bytes.copyOf().apply{this[0]=42});f.destination})};check(f.reopens==0);f.clean()}}
    test("real compressed ZIP validates before transfer") {temp{val f=Fixture(it);val evidence=f.export(limit=1024,create={out->ZipOutputStream(out).use{zip->zip.putNextEntry(ZipEntry("data.json"));zip.write("{}".toByteArray());zip.closeEntry()}},validate={input->ZipInputStream(input).use{zip->check(zip.nextEntry.name=="data.json");check(zip.readBytes().decodeToString()=="{}");check(zip.nextEntry==null)}});check(evidence.size>0);f.clean()}}
    test("unrelated cache entries retained") {temp{val f=Fixture(it);val keep=it.resolve("existing");keep.writeText("keep");f.export();check(keep.readText()=="keep"&&it.listFiles()!!.size==1)}}
    test("reject symlink cache root") {temp{val target=it.resolve("real");target.mkdir();val alias=it.resolve("alias");Files.createSymbolicLink(alias.toPath(),target.toPath());val f=Fixture(alias);expectFailure{f.export()};check(f.opens==0&&target.listFiles()!!.isEmpty())}}
    test("swallowed single-byte budget failure still rejects export") {temp{val f=Fixture(it);expectFailure{f.export(payload=byteArrayOf(1),limit=1,create={out->out.write(1);runCatching{out.write(2)}})};check(f.opens==0&&f.checks==0);f.clean()}}
    test("swallowed bulk budget failure still rejects export") {temp{val f=Fixture(it);expectFailure{f.export(payload=byteArrayOf(1),limit=1,create={out->out.write(1);runCatching{out.write(byteArrayOf(2,3))}})};check(f.opens==0&&f.checks==0);f.clean()}}
    test("swallowed write after close rejects export") {temp{val f=Fixture(it);expectFailure{f.export(payload=byteArrayOf(1),limit=2,create={out->out.write(1);out.close();runCatching{out.write(2)}})};check(f.opens==0&&f.checks==0);f.clean()}}
    test("swallowed invalid write bounds reject export") {temp{val f=Fixture(it);expectFailure{f.export(payload=byteArrayOf(1),limit=2,create={out->out.write(1);runCatching{out.write(byteArrayOf(2),0,2)}})};check(f.opens==0&&f.checks==0);f.clean()}}
    test("successful explicit close is accepted") {temp{val f=Fixture(it);check(f.export(payload=byteArrayOf(1),limit=1,create={out->out.write(1);out.close()}).size==1L);f.clean()}}
    test("hash input buffer cleared on success") {var captured:ByteArray?=null;val stream=object:InputStream(){var first=true;override fun read()=-1;override fun read(b:ByteArray,off:Int,len:Int):Int{captured=b;if(!first)return -1;first=false;b[off]=42;return 1}};check(backupByteEvidence(stream,1).size==1L);check(captured!!.all{it==0.toByte()})}
    test("hash input buffer cleared on failure") {var captured:ByteArray?=null;val stream=object:InputStream(){override fun read()=-1;override fun read(b:ByteArray,off:Int,len:Int):Int{captured=b;b[off]=42;throw IOException()}};expectFailure{backupByteEvidence(stream,1)};check(captured!!.all{it==0.toByte()})}
    println("Cycle 037: $passed scenarios passed")
}
