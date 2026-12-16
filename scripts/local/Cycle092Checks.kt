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
    // Independent little-endian fixture encoder; the parser sees the measured prefix.
    fun footer(zip64: Boolean, count: Long = 2, size: Long = 20, offset: Long = 10,
               locatorOffset: Long = 30, disks: Long = 1, total: Long = count,
               legacyCount: Long = if (zip64) 65535 else count,
               legacySize: Long = if (zip64) 0xFFFFFFFFL else size,
               legacyOffset: Long = if (zip64) 0xFFFFFFFFL else offset,
               disk: Long = 0, comment: ByteArray = byteArrayOf()): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        fun field(v: Long, n: Int) { repeat(n) { out.write((v ushr (8 * it)).toInt() and 255) } }
        if (zip64) {
            field(0x06064b50,4); field(44,8); field(45,2); field(45,2)
            field(disk,4); field(0,4); field(count,8); field(total,8); field(size,8); field(offset,8)
            field(0x07064b50,4); field(0,4); field(locatorOffset,8); field(disks,4)
        }
        field(0x06054b50,4); field(0,2); field(0,2); field(legacyCount,2); field(legacyCount,2)
        field(legacySize,4); field(legacyOffset,4); field(comment.size.toLong(),2); out.write(comment)
        return out.toByteArray()
    }
    fun verifyFooter(bytes: ByteArray, count: Long = 2) {
        val r = ZipStreamReader((ByteArray(30) + bytes).inputStream())
        check(r.readExact(ByteArray(30)))
        readZipDirectoryEnd(r, count, 20, 10)
    }
    test("classic ZIP footer matches measured directory") { verifyFooter(footer(false, comment=byteArrayOf(1,2))) }
    test("ZIP64 footer and locator match measured directory") { verifyFooter(footer(true)) }
    test("classic count exactly 65535 remains valid") { verifyFooter(footer(false, count=65535), 65535) }
    test("ZIP64 counts above classic maximum") { verifyFooter(footer(true, count=65536), 65536) }
    test("legacy sentinel without ZIP64 cannot bypass count") { rejects { verifyFooter(footer(false, legacyCount=65535)) } }
    test("legacy sentinel without ZIP64 cannot bypass size or offset") {
        rejects { verifyFooter(footer(false, legacySize=0xFFFFFFFFL)) }
        rejects { verifyFooter(footer(false, legacyOffset=0xFFFFFFFFL)) }
    }
    test("ZIP64 size offset and counts independently checked") {
        for (f in listOf(footer(true,size=21),footer(true,offset=11),footer(true,total=3),footer(true,count=3),
            footer(true,count=-1),footer(true,disk=1))) rejects { verifyFooter(f) }
    }
    test("ZIP64 locator must point to record on one disk") {
        rejects { verifyFooter(footer(true,locatorOffset=31)) }; rejects { verifyFooter(footer(true,disks=2)) }
        val f=footer(true); rejects { verifyFooter(f.copyOfRange(0,56)+f.copyOfRange(76,f.size)) }
        rejects { verifyFooter(f.copyOfRange(56,f.size)) }
    }
    test("ZIP64 does not excuse inconsistent nonsentinel legacy fields") {
        rejects { verifyFooter(footer(true,legacyCount=3)) }; rejects { verifyFooter(footer(true,legacySize=21)) }
        rejects { verifyFooter(footer(true,legacyOffset=11)) }
    }
    test("ZIP footer truncation and trailing bytes") {
        val f=footer(true,comment=byteArrayOf(42))
        for (n in f.indices) rejects { verifyFooter(f.copyOf(n)) }
        rejects { verifyFooter(f+0.toByte()) }
    }
    fun offsetExtra(value: Long): ByteArray = byteArrayOf(1,0,8,0)+ByteArray(8){(value ushr (8*it)).toByte()}
    test("central ZIP64 offset resolves above 4 GiB") {
        val large=0x100000005L
        check(resolveZipLocalOffset(0xFFFFFFFFL,2,2,offsetExtra(large))==large)
        check(resolveZipLocalOffset(0xFFFFFFFFL,2,2,byteArrayOf(2,0,1,0,9)+offsetExtra(large))==large)
        check(resolveZipLocalOffset(42,2,2,byteArrayOf())==42L)
    }
    test("missing duplicate truncated or negative ZIP64 offsets rejected") {
        for(extra in listOf(byteArrayOf(),offsetExtra(5).copyOf(11),offsetExtra(5)+offsetExtra(6),offsetExtra(-1),
            byteArrayOf(1,0,0,0),offsetExtra(5)+1.toByte()))
            rejects { resolveZipLocalOffset(0xFFFFFFFFL,2,2,extra) }
    }
    test("unsupported ZIP64 entry size cannot masquerade as offset") {
        rejects { resolveZipLocalOffset(0xFFFFFFFFL,0xFFFFFFFFL,2,offsetExtra(5)) }
        rejects { resolveZipLocalOffset(42,2,0xFFFFFFFFL,byteArrayOf()) }
    }
    test("truncated fixed field leaves reader failed") {
        for(width in listOf(2,4,8)) {
            val r=ZipStreamReader(ByteArray(width-1).inputStream())
            rejects { when(width) { 2 -> r.readU16(); 4 -> r.readU32(); else -> r.readU64() } }
            rejects { r.read() }; rejects { r.peekU32() }
        }
    }
    test("ZIP64 invalid record size retains limit classification") {
        val f = footer(true)
        f[4] = 43
        check(runCatching { verifyFooter(f) }.exceptionOrNull() is ZipDirectoryLimitException)
    }
    test("JDK ZipOutputStream actual ZIP64 footer with 65536 entries") {
        val output=java.io.ByteArrayOutputStream()
        val count=65536
        java.util.zip.ZipOutputStream(output).use { zip ->
            repeat(count) {
                val entry=java.util.zip.ZipEntry("e$it")
                entry.method=java.util.zip.ZipEntry.STORED
                entry.size=0;entry.compressedSize=0;entry.crc=0
                zip.putNextEntry(entry);zip.closeEntry()
            }
        }
        val bytes=output.toByteArray()
        val end=bytes.size-22
        val locator=end-20
        fun le(at:Int,n:Int)=(0 until n).fold(0L){v,i->v or ((bytes[at+i].toLong() and 255) shl (8*i))}
        check(le(locator,4)==0x07064b50L)
        val zip64=le(locator+8,8).toInt()
        check(le(zip64,4)==0x06064b50L)
        val cdSize=le(zip64+40,8)
        val cdOffset=le(zip64+48,8)
        check(cdOffset+cdSize==zip64.toLong())
        val r=ZipStreamReader(bytes.inputStream())
        check(r.readExact(ByteArray(zip64)))
        readZipDirectoryEnd(r,count.toLong(),cdSize,cdOffset)
    }
    test("ZIP64 offset accepts unrelated zero-length fields on both sides") {
        val extra = byteArrayOf(2, 0, 0, 0) + offsetExtra(Long.MAX_VALUE) + byteArrayOf(3, 0, 0, 0)
        check(resolveZipLocalOffset(0xFFFFFFFFL, 2, 2, extra) == Long.MAX_VALUE)
    }
    test("ZIP64 offset rejects unrelated malformed field after valid offset") {
        rejects { resolveZipLocalOffset(0xFFFFFFFFL, 2, 2, offsetExtra(5) + byteArrayOf(2, 0, 1, 0)) }
    }
    test("classic ZIP rejects mismatched per-disk and total entries") {
        val f = footer(false)
        f[10] = 3
        rejects { verifyFooter(f) }
    }
    println("RESULT $passed passed")
}
