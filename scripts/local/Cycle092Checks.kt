package ru.dikora.app.data.backup

import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import kotlin.random.Random

fun main() {
    var passed = 0
    fun test(name: String, action: () -> Unit) { action(); passed++; println("PASS $name") }
    fun source(n: Int) = ByteArray(n) { (it * 31 + 17).toByte() }
    fun rejects(action: () -> Unit) { try { action(); error("Expected IOException") } catch (_: IOException) {} }
    fun invalid(action: () -> Unit) { try { action(); error("Expected IllegalArgumentException") } catch (_: IllegalArgumentException) {} }
    test("full 128 KiB pushback") {
        val bytes = source(131072); val reader = ZipStreamReader(bytes.inputStream(), bytes.size.toLong())
        val a = ByteArray(bytes.size); check(reader.readExact(a)); reader.unread(a, 0, a.size)
        check(reader.position == 0L); check(reader.readExact(a)); check(a.contentEquals(bytes)); check(reader.read() == -1)
    }
    test("nested pushback and mixed reads") {
        val r = ZipStreamReader(byteArrayOf(1,2,3,4,5).inputStream(), 5)
        val a = ByteArray(3); check(r.readExact(a)); r.unread(a,0,3); check(r.read()==1)
        r.unread(byteArrayOf(9),0,1); val b = ByteArray(6){99}; check(r.read(b,1,5)==5)
        check(b.contentEquals(byteArrayOf(99,9,2,3,4,5))); check(r.position==5L); check(r.read()==-1)
    }
    test("pushback capacity rejection preserves state") {
        val bytes=source(131073); val r=ZipStreamReader(bytes.inputStream()); val b=ByteArray(bytes.size)
        check(r.readExact(b)); r.unread(b,1,131072); invalid { r.unread(b,0,1) }
        check(r.position==1L); val result=ByteArray(131072); check(r.readExact(result)); check(result.contentEquals(bytes.copyOfRange(1,bytes.size)))
    }
    test("peek repeatedly does not consume physical budget") {
        val r=ZipStreamReader(byteArrayOf(1,2,3,4).inputStream(),4); repeat(1000){check(r.peekU32()==0x04030201L);check(r.position==0L)}
        check(r.readU32()==0x04030201L);check(r.read()==-1)
    }
    test("partial peek restores bytes") {
        val r=ZipStreamReader(byteArrayOf(5,6,7).inputStream(),3);repeat(10){check(r.peekU32()==null);check(r.position==0L)}
        check(r.readU16()==0x0605);check(r.read()==7);check(r.read()==-1)
    }
    test("mixed fields use independent lengths") {
        val r=ZipStreamReader(ByteArray(14){(it+1).toByte()}.inputStream(),14)
        check(r.readU64()==0x0807060504030201L); check(r.peekU32()==0x0c0b0a09L);check(r.readU32()==0x0c0b0a09L);check(r.readU16()==0x0e0d);check(r.read()==-1)
    }
    test("physical budget terminal even after pushback") {
        val r=ZipStreamReader(byteArrayOf(1,2,3).inputStream(),2);val b=ByteArray(2);check(r.readExact(b));r.unread(b,0,2)
        rejects { r.read(ByteArray(3),0,3) }; rejects { r.read() }; rejects { r.unread(b,0,1) }
    }
    test("short source reads") {
        val bytes=source(257);val input=object:ByteArrayInputStream(bytes){override fun read(b:ByteArray,off:Int,len:Int)=super.read(b,off,minOf(len,3))}
        val r=ZipStreamReader(input,257);val a=ByteArray(257);check(r.readExact(a));check(a.contentEquals(bytes));r.unread(a,0,257);check(r.readExact(a));check(r.read()==-1)
    }
    test("stalled underlying read stays failed") {
        val r=ZipStreamReader(object:InputStream(){override fun read()=1;override fun read(b:ByteArray,off:Int,len:Int)=0})
        rejects{r.read(ByteArray(5),0,5)};rejects{r.peekU32()}
    }
    test("zero length and invalid bounds") {
        val r=ZipStreamReader(byteArrayOf(8).inputStream(),1);check(r.read(ByteArray(0),0,0)==0);invalid{r.read(ByteArray(2),1,2)};check(r.read()==8)
    }
    for(seed in 0..7) test("random stream equivalence seed $seed") {
        val bytes=source(8192);val r=ZipStreamReader(bytes.inputStream(),bytes.size.toLong());val random=Random(seed);var cursor=0
        repeat(3000){
            when(random.nextInt(4)) {
                0 -> {val expected=if(cursor<bytes.size)bytes[cursor++].toInt() and 255 else -1;check(r.read()==expected)}
                1 -> {val n=random.nextInt(1,90);val count=minOf(n,bytes.size-cursor);val buffer=ByteArray(n+4){42};val read=r.read(buffer,2,n);check(read==(if(count==0)-1 else count));check(buffer.copyOfRange(2,2+count).contentEquals(bytes.copyOfRange(cursor,cursor+count)));check(buffer[0]==42.toByte());cursor+=count}
                2 -> {val n=random.nextInt(0,minOf(75,cursor)+1);r.unread(bytes,cursor-n,n);cursor-=n}
                else -> {val expected=if(bytes.size-cursor<4)null else (0..3).fold(0L){a,i->a or ((bytes[cursor+i].toLong() and 255) shl (8*i))};check(r.peekU32()==expected)}
            };check(r.position==cursor.toLong())
        }
    }
    println("RESULT $passed passed")
}
