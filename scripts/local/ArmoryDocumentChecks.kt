package ru.dikora.app.data.armory

import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import java.util.UUID
import javax.crypto.KeyGenerator

fun main() {
    var count = 0
    fun test(name: String, block: () -> Unit) { block(); count++; println("PASS $name") }
    val today = LocalDate.of(2026,12,14)
    val d = ArmoryDocument(UUID.randomUUID(),ArmoryDocumentKind.PERMIT,today,today)
    val k = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    val other = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    fun bad(block: () -> Unit) = check(runCatching(block).isFailure)
    fun storeTest(block: (File,ArmoryDocumentStore) -> Unit) {
        val root = Files.createTempDirectory("armory-check").toFile()
        try { block(root, ArmoryDocumentStore(root) { k }) } finally { root.deleteRecursively() }
    }
    test("date validation and leap day") { check(parseArmoryDate("2024-02-29") != null); for(s in listOf("2026-02-29","2026-2-01","2101-01-01","2026-12-14x","")) check(parseArmoryDate(s)==null) }
    test("deadline boundaries and unknown") { val cases=mapOf(-1L to ArmoryDeadline.PASSED,0L to ArmoryDeadline.TODAY,1L to ArmoryDeadline.SOON,30L to ArmoryDeadline.SOON,31L to ArmoryDeadline.LATER); for((days,status) in cases) check(armoryDocumentStatus(d.copy(endDate=today.plusDays(days)),today).deadline==status);check(armoryDocumentStatus(d.copy(endDate=null),today).deadline==ArmoryDeadline.UNKNOWN) }
    test("review is only user date") { check(armoryDocumentStatus(d,today).reviewToday);check(!armoryDocumentStatus(d.copy(reviewedOn=today.plusDays(1)),today).reviewToday) }
    test("codec and 64 records") { val list=List(64){d.copy(id=UUID.randomUUID(),kind=ArmoryDocumentKind.entries[it%4],endDate=if(it%2==0)null else today)};check(ArmoryCodec.open(ArmoryCodec.seal(list,k),k)==list);check(ArmoryCodec.open(ArmoryCodec.seal(emptyList(),k),k).isEmpty()) }
    test("duplicate ids and bounds") { bad{ArmoryCodec.seal(listOf(d,d),k)};bad{ArmoryCodec.seal(List(65){d.copy(id=UUID.randomUUID())},k)};bad{ArmoryCodec.seal(listOf(d.copy(endDate=LocalDate.of(2101,1,1))),k)} }
    test("random IV and wrong key") { val a=ArmoryCodec.seal(listOf(d),k);val b=ArmoryCodec.seal(listOf(d),k);check(!a.contentEquals(b));bad{ArmoryCodec.open(a,other)} }
    test("every byte tamper and truncation") { val a=ArmoryCodec.seal(listOf(d),k); for(i in a.indices){val b=a.clone();b[i]=(b[i].toInt() xor 1).toByte();bad{ArmoryCodec.open(b,k)}}; for(n in a.indices)bad{ArmoryCodec.open(a.copyOf(n),k)};bad{ArmoryCodec.open(a+byteArrayOf(0),k)} }
    test("store reopen and explicit edit") { storeTest { root,s -> check(s.load().revision==null);val a=s.save(listOf(d),null);val b=ArmoryDocumentStore(root){k}.load();check(a==b);val c=s.save(listOf(d.copy(endDate=null)),a.revision);check(c.records.single().endDate==null);check(s.save(emptyList(),c.revision).records.isEmpty()) } }
    test("stale writer preserves current") { storeTest { _,s -> val a=s.save(listOf(d),null);val b=s.save(listOf(d.copy(endDate=null)),a.revision);bad{s.save(emptyList(),a.revision)};check(s.load()==b) } }
    test("damaged file not replaced") { storeTest { root,s -> val a=s.save(listOf(d),null);val f=File(root,"documents.dva");val b=f.readBytes();b[b.lastIndex]=(b.last().toInt() xor 1).toByte();f.writeBytes(b);bad{s.load()};bad{s.save(emptyList(),a.revision)};check(f.readBytes().contentEquals(b)) } }
    test("missing key does not regenerate on read") { storeTest { root,s -> s.save(listOf(d),null);var created=false;val broken=ArmoryDocumentStore(root){create->created=created||create;error("missing")};bad{broken.load()};bad{broken.save(emptyList(),null)};check(!created) } }
    println("Armory documents: $count scenarios passed")
}
