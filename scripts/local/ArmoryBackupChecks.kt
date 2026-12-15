package ru.dikora.app.data.armory

import java.nio.file.Files
import java.time.LocalDate
import java.util.UUID
import javax.crypto.KeyGenerator

fun main() {
    var passed = 0
    fun test(name: String, block: () -> Unit) { block(); passed++; println("PASS $name") }
    fun bad(block: () -> Unit) = check(runCatching(block).isFailure)
    val p = "sample passphrase 123".toCharArray()
    val d = ArmoryDocument(UUID.randomUUID(), ArmoryDocumentKind.PERMIT, LocalDate.of(2027,1,1), null)
    val e = d.copy(id = UUID.randomUUID(), kind = ArmoryDocumentKind.OTHER, endDate = null)
    val file = ArmoryBackup.seal(listOf(d,e),p)
    test("portable roundtrip and random salt/nonce") { check(ArmoryBackup.open(file,p)==listOf(d,e));check(!file.contentEquals(ArmoryBackup.seal(listOf(d,e),p))) }
    test("empty and 64 records") { val max=List(64){d.copy(id=UUID.randomUUID())};val b=ArmoryBackup.seal(max,p);check(b.size==ArmoryBackup.MAX_BYTES);check(ArmoryBackup.open(b,p)==max);check(ArmoryBackup.open(ArmoryBackup.seal(emptyList(),p),p).isEmpty()) }
    test("wrong password and invalid passwords") { bad{ArmoryBackup.open(file,"incorrect password".toCharArray())};for(s in listOf("short"," ".repeat(12),"x".repeat(129),"пароль пароль"))check(!ArmoryBackup.validPassword(s.toCharArray()));check(ArmoryBackup.validPassword("abc 123 xyz!".toCharArray())) }
    test("header salt nonce ciphertext and tag tampering") { for(i in listOf(0,4,19,20,31,32,file.lastIndex-16,file.lastIndex)){val copy=file.clone();copy[i]=(copy[i].toInt() xor 1).toByte();bad{ArmoryBackup.open(copy,p)}} }
    test("truncation trailing and size rejected") { for(n in listOf(0,31,file.size-1,file.size-33))bad{ArmoryBackup.open(file.copyOf(n),p)};bad{ArmoryBackup.open(file+byteArrayOf(0),p)};bad{ArmoryBackup.open(ByteArray(ArmoryBackup.MAX_BYTES+1),p)} }
    test("merge preserves existing and skips exact duplicates") { val m=mergeArmoryBackup(listOf(d),listOf(d,e));check(m.records==listOf(d,e)&&m.added==1&&m.unchanged==1);check(mergeArmoryBackup(m.records,listOf(d,e)).added==0);check(mergeArmoryBackup(listOf(d),emptyList()).records==listOf(d)) }
    test("conflicting id and duplicate rejected") { bad{mergeArmoryBackup(listOf(d),listOf(d.copy(endDate=null)))};bad{mergeArmoryBackup(listOf(d,d),emptyList())};bad{mergeArmoryBackup(emptyList(),listOf(e,e))} }
    test("merge capacity enforced") { bad{mergeArmoryBackup(List(64){d.copy(id=UUID.randomUUID())},listOf(e))} }
    test("stale import cannot erase concurrent edits") { val root=Files.createTempDirectory("armory-import").toFile();try{val key=KeyGenerator.getInstance("AES").apply{init(256)}.generateKey();val store=ArmoryDocumentStore(root){key};val base=store.save(listOf(d),null);val plan=mergeArmoryBackup(base.records,listOf(e));val changed=store.save(listOf(d.copy(endDate=null)),base.revision);bad{store.save(plan.records,base.revision)};check(store.load()==changed)}finally{root.deleteRecursively()} }
    p.fill('\u0000')
    println("Armory backup: $passed scenarios passed")
}
