package ru.dikora.app.data.map

import java.io.*
import java.security.MessageDigest
import java.util.concurrent.CancellationException

fun main() {
    val bytes = MAPSFORGE_MAGIC.toByteArray(Charsets.US_ASCII) + ByteArray(4) + ByteArray(20000) { (it % 251).toByte() }
    var passes = 0
    fun test(name: String, run: () -> Unit) { run(); passes++; println("PASS $name") }
    fun rejected(run: () -> Unit) { check(runCatching(run).exceptionOrNull() is IOException) }
    fun copy(input: InputStream = bytes.inputStream(), out: ByteArrayOutputStream = ByteArrayOutputStream(), max: Long = 100000, space: Long = 100000, declared: Long? = null, cancel: () -> Unit = {}) = copyMapCandidate(input, out, max, space, declared, cancel)
    test("exact bytes and SHA256") { val out=ByteArrayOutputStream(); val result=copy(out=out,declared=bytes.size.toLong()); check(out.toByteArray().contentEquals(bytes)); check(result.bytes==bytes.size.toLong()); check(result.sha256==MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it.toInt() and 255)}) }
    test("unknown size exact maximum") { check(copy(max=bytes.size.toLong()).bytes==bytes.size.toLong()) }
    test("short declared size never written past bound") { val out=ByteArrayOutputStream(); rejected { copy(out=out,declared=100) }; check(out.size()<=100) }
    test("space never exceeded") { val out=ByteArrayOutputStream(); rejected { copy(out=out,space=200) }; check(out.size()<=200) }
    test("maximum never exceeded") { val out=ByteArrayOutputStream(); rejected { copy(out=out,max=100) }; check(out.size()<=100) }
    test("truncated source rejected") { rejected { copy(declared=bytes.size.toLong()+1) } }
    test("zero declared size rejected") { val out=ByteArrayOutputStream(); rejected { copy(out=out,declared=0) }; check(out.size()==0) }
    test("bad signature rejected before any bytes written") { val out=ByteArrayOutputStream(); rejected { copy(input=ByteArray(24).inputStream(),out=out) }; check(out.size()==0) }
    test("partial prefix reads") { val source=object: ByteArrayInputStream(bytes) { override fun read(b:ByteArray,off:Int,len:Int)=super.read(b,off,minOf(len,3)) }; check(copy(input=source).bytes==bytes.size.toLong()) }
    test("zero read after prefix") { val source=object: ByteArrayInputStream(bytes) { override fun read(b:ByteArray,off:Int,len:Int)=if(pos>=24) 0 else super.read(b,off,len) }; rejected { copy(input=source) } }
    test("invalid read count") { val source=object: ByteArrayInputStream(bytes) { override fun read(b:ByteArray,off:Int,len:Int)=if(pos>=24) len+1 else super.read(b,off,len) }; rejected { copy(input=source) } }
    test("invalid negative read count") { val source=object: ByteArrayInputStream(bytes) { override fun read(b:ByteArray,off:Int,len:Int)=if(pos>=24) -2 else super.read(b,off,len) }; rejected { copy(input=source) } }
    test("cancellation after read before write") { val out=ByteArrayOutputStream(); var stopped=false; val source=object: ByteArrayInputStream(bytes) { override fun read(b:ByteArray,off:Int,len:Int):Int { val n=super.read(b,off,len); if(pos>24) stopped=true; return n } }; check(runCatching { copy(input=source,out=out,cancel={if(stopped) throw CancellationException()}) }.exceptionOrNull() is CancellationException); check(out.size()==24) }
    test("write error propagated") { val target=object:OutputStream(){ override fun write(b:Int) { throw IOException("disk full") } }; rejected { copyMapCandidate(bytes.inputStream(),target,100000,100000,null) } }
    test("minimum prefix bound") { val out=ByteArrayOutputStream(); rejected { copy(out=out,max=23) }; check(out.size()==0) }
    test("caller owns streams") { var closed=false; val source=object:ByteArrayInputStream(bytes){override fun close(){closed=true;super.close()}}; copy(input=source); check(!closed) }
    test("insufficient space rejected before reading source") {
        val source = object : InputStream() { override fun read(): Int = error("source must not be read") }
        rejected { copy(input=source, space=23) }
    }
    test("cancellation during malformed prefix takes precedence") {
        var stopped = false
        val source = object : InputStream() {
            override fun read(): Int = error("unexpected single read")
            override fun read(b: ByteArray, off: Int, len: Int): Int { stopped = true; return -1 }
        }
        check(runCatching { copy(input=source, cancel={if(stopped) throw CancellationException()}) }.exceptionOrNull() is CancellationException)
    }
    test("cancellation during destination write is observed") {
        var stopped = false
        val target = object : ByteArrayOutputStream() {
            override fun write(b: ByteArray, off: Int, len: Int) { super.write(b,off,len); stopped=true }
        }
        check(runCatching { copy(out=target,cancel={if(stopped) throw CancellationException()}) }.exceptionOrNull() is CancellationException)
        check(target.size()==24)
    }
    println("PASS $passes/$passes map import copy")
}
