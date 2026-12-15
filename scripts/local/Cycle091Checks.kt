package ru.dikora.app.data.export
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
fun main() {
    var passed=0; var failed=0
    fun test(name:String, run:()->Unit) { try { run(); passed++; println("PASS $name") } catch(e:Exception) { failed++; println("FAIL $name: ${e.message}") } }
    fun rejects(run:()->Unit) { try { run(); error("Expected IOException") } catch(_:IOException){} }
    fun input(vararg b:Int, limit:Long)=BoundedExportImageInput(ByteArrayInputStream(b.map{it.toByte()}.toByteArray()),limit)
    test("exact budget") { input(1,2,limit=2).use { check(it.readBytes().contentEquals(byteArrayOf(1,2))); check(it.read()==-1) } }
    test("empty zero budget") { input(limit=0).use { check(it.read()==-1) } }
    test("extra byte permanently rejects") { input(1,2,limit=1).use { check(it.read()==1); rejects{it.read()}; rejects{it.read()} } }
    test("bulk retry rejects") { input(1,2,limit=1).use { check(it.read(ByteArray(2))==1); rejects{it.read(ByteArray(2))}; rejects{it.read(ByteArray(2))} } }
    test("skip retry rejects") { input(1,2,limit=1).use { rejects{it.skip(2)}; rejects{it.skip(1)} } }
    test("available bounded") { input(1,2,3,limit=2).use { check(it.available()==2); check(it.read()==1); check(it.available()==1) } }
    test("available at limit") { input(1,2,limit=1).use { it.read(); check(it.available()==0) } }
    test("invalid single byte high") { BoundedExportImageInput(object:InputStream(){override fun read()=256},4).use { rejects{it.read()} } }
    test("invalid single byte low") { BoundedExportImageInput(object:InputStream(){override fun read()=-2},4).use { rejects{it.read()} } }
    test("invalid bulk negative") { BoundedExportImageInput(object:InputStream(){override fun read()=0; override fun read(b:ByteArray,off:Int,len:Int)=-2},4).use { rejects{it.read(ByteArray(2))} } }
    test("stalled bulk permanently rejects") { var calls=0; BoundedExportImageInput(object:InputStream(){override fun read()=0; override fun read(b:ByteArray,off:Int,len:Int):Int { calls++; return if(calls==1) 0 else -1 }},4).use { rejects{it.read(ByteArray(2))}; rejects{it.read(ByteArray(2))}; check(calls==1) } }
    test("source IOException permanently rejects") { var calls=0; BoundedExportImageInput(object:InputStream(){override fun read():Int { calls++; if(calls==1) throw IOException("bad source"); return -1 }},4).use { rejects{it.read()}; rejects{it.read()}; check(calls==1) } }
    test("closed read rejects") { val s=input(1,limit=1); s.close(); rejects{s.read()} }
    test("closed available rejects") { val s=input(1,limit=1); s.close(); rejects{s.available()} }
    test("close idempotent") { var count=0; val s=BoundedExportImageInput(object:InputStream(){override fun read()=-1; override fun close(){count++}},1); s.close(); s.close(); check(count==1) }
    test("zero length valid") { input(1,limit=1).use { check(it.read(ByteArray(0))==0); check(it.read()==1) } }
    test("skip within budget") { input(1,2,3,limit=3).use { check(it.skip(2)==2L); check(it.read()==3); check(it.read()==-1) } }
    test("bad bounds do not poison") { input(1,limit=1).use { try { it.read(ByteArray(1),1,1); error("Expected bounds") } catch(_:IndexOutOfBoundsException){}; check(it.read()==1) } }
    println("RESULT $passed passed, $failed failed"); check(failed==0)
}
