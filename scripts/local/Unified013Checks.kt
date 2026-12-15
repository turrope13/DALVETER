import ru.dikora.app.data.backup.*
import ru.dikora.app.data.map.*
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.FileTime
import java.util.UUID
import java.util.concurrent.CancellationException
fun main() {
 var passed=0
 fun test(name:String, run:(File)->Unit){val d=Files.createTempDirectory("dv013-").toFile();try{run(d);passed++;println("PASS $name")}finally{d.deleteRecursively()}}
 fun source()=listOf(RestoreSnapshotSource("data.json"){"payload".byteInputStream()})
 fun pair(s:RestoreSnapshotStore,id:UUID)=RestoreSnapshotReferences(s.create(id,RestoreSnapshotKind.BASELINE,source()),s.create(id,RestoreSnapshotKind.CANDIDATE,source()))
 test("independent reference round trip"){d->val s=RestoreSnapshotStore(d.resolve("s").apply{mkdir()},100);val r=RestoreSnapshotReferenceStore(d.resolve("r").apply{mkdir()});val p=pair(s,UUID.randomUUID());check(r.persist(p,s)==p);check(r.read(p.operationId)==p);check(runCatching{r.persist(p,s)}.isFailure);check(r.read(p.operationId)==p)}
 test("overlapping reference roots refused"){d->val s=RestoreSnapshotStore(d,100);val r=RestoreSnapshotReferenceStore(d.resolve("r").apply{mkdir()});val p=pair(s,UUID.randomUUID());check(runCatching{r.persist(p,s)}.isFailure)}
 test("reference replacement refused"){d->val s=RestoreSnapshotStore(d.resolve("s").apply{mkdir()},100);val dir=d.resolve("r").apply{mkdir()};val r=RestoreSnapshotReferenceStore(dir);val p=pair(s,UUID.randomUUID());r.persist(p,s);val f=dir.resolve("${p.operationId}.refs");var n=0;check(runCatching{r.read(p.operationId){if(++n==2){val old=d.resolve("old");Files.move(f.toPath(),old.toPath());f.writeBytes(old.readBytes());Files.setLastModifiedTime(f.toPath(),Files.getLastModifiedTime(old.toPath()))}}}.isFailure)}
 test("reference oversized refused"){d->val id=UUID.randomUUID();d.resolve("$id.refs").writeBytes(ByteArray(513));check(runCatching{RestoreSnapshotReferenceStore(d).read(id)}.isFailure)}
 test("reference symlink refused"){d->val id=UUID.randomUUID();val f=d.resolve("target").apply{writeText("safe")};Files.createSymbolicLink(d.resolve("$id.refs").toPath(),f.toPath());check(runCatching{RestoreSnapshotReferenceStore(d).read(id)}.isFailure);check(f.readText()=="safe")}
 test("reference cancellation propagates"){d->check(runCatching{RestoreSnapshotReferenceStore(d).read(UUID.randomUUID()){throw CancellationException()}}.exceptionOrNull() is CancellationException)}
 test("source list mutation does not alter snapshot"){d->val list=source().toMutableList();val s=RestoreSnapshotStore(d,100);val id=UUID.randomUUID();val ref=s.create(id,RestoreSnapshotKind.BASELINE,list){list.clear()};check(s.verify(ref).verified);check(d.resolve("$id/BASELINE/data/data.json").readText()=="payload")}
 test("manifest identical replacement refused"){d->val s=RestoreSnapshotStore(d,100);val id=UUID.randomUUID();val ref=s.create(id,RestoreSnapshotKind.BASELINE,source());val f=d.resolve("$id/BASELINE/manifest.txt");var n=0;check(!s.verify(ref){if(++n==4){val old=d.resolve("old");Files.move(f.toPath(),old.toPath());f.writeBytes(old.readBytes());Files.setLastModifiedTime(f.toPath(),Files.getLastModifiedTime(old.toPath()))}}.verified)}
 test("snapshot root mutation refused"){d->val s=RestoreSnapshotStore(d,100);val ref=s.create(UUID.randomUUID(),RestoreSnapshotKind.BASELINE,source());var n=0;check(!s.verify(ref){if(++n==4)Files.setLastModifiedTime(d.toPath(),FileTime.fromMillis(1234567890000L))}.verified)}
 test("snapshot cancellation propagates"){d->val s=RestoreSnapshotStore(d,100);val ref=s.create(UUID.randomUUID(),RestoreSnapshotKind.BASELINE,source());check(runCatching{s.verify(ref){throw CancellationException()}}.exceptionOrNull() is CancellationException)}
 test("normal map unlink"){d->val f=d.resolve("a.map").apply{writeText("old")};check(MapUnlinkGuard(f).unlink());check(!f.exists())}
 test("missing map removable"){d->check(MapUnlinkGuard(d.resolve("missing.map")).unlink())}
 test("new map after capture preserved"){d->val f=d.resolve("a.map");val g=MapUnlinkGuard(f);f.writeText("new");check(runCatching{g.unlink()}.isFailure);check(f.readText()=="new")}
 test("replacement preserved and index rolled back"){d->val f=d.resolve("a.map").apply{writeText("old")};val g=MapUnlinkGuard(f);var indexed=true;check(runCatching{MapRemovalTransaction.remove({indexed=false;Files.move(f.toPath(),d.resolve("old").toPath());f.writeText("new")},g::unlink,{indexed=true})}.isFailure);check(indexed&&f.readText()=="new")}
 test("map length changed refused"){d->val f=d.resolve("a.map").apply{writeText("old")};val g=MapUnlinkGuard(f);f.appendText("new");check(runCatching{g.unlink()}.isFailure);check(f.readText()=="oldnew")}
 test("map symlink replacement refused"){d->val f=d.resolve("a.map").apply{writeText("old")};val g=MapUnlinkGuard(f);val t=d.resolve("target").apply{writeText("safe")};f.delete();Files.createSymbolicLink(f.toPath(),t.toPath());check(runCatching{g.unlink()}.isFailure);check(Files.isSymbolicLink(f.toPath())&&t.readText()=="safe")}
 test("map directory replacement refused"){d->val dir=d.resolve("maps").apply{mkdir()};val f=dir.resolve("a.map").apply{writeText("old")};val g=MapUnlinkGuard(f);Files.move(dir.toPath(),d.resolve("oldmaps").toPath());dir.mkdir();f.writeText("new");check(runCatching{g.unlink()}.isFailure);check(f.readText()=="new")}
 test("initial symlink refused"){d->val t=d.resolve("target").apply{writeText("safe")};val f=d.resolve("a.map");Files.createSymbolicLink(f.toPath(),t.toPath());check(runCatching{MapUnlinkGuard(f)}.isFailure)}
 println("UNIFIED 013: $passed scenarios passed")
}
