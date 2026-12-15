import ru.dikora.app.data.connect.*
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.nio.file.Files

fun main() {
    var passed=0
    fun test(name:String, run:()->Unit) { run(); passed++; println("PASS $name") }
    fun reject(run:()->Unit) { check(runCatching(run).isFailure) }
    val bytes=ByteArray(2048){(it%127).toByte()}
    test("exact maximum") { check(readBoundedConnect(ByteArrayInputStream(bytes),4,2048).contentEquals(bytes)) }
    test("short reads") { val input=object:ByteArrayInputStream(bytes){override fun read(b:ByteArray,off:Int,len:Int)=super.read(b,off,minOf(len,7))}; check(readBoundedConnect(input,4,2048).contentEquals(bytes)) }
    test("excess byte") { reject { readBoundedConnect(ByteArrayInputStream(ByteArray(2049)),4,2048) } }
    test("too short") { reject { readBoundedConnect(ByteArrayInputStream(ByteArray(3)),4,2048) } }
    test("no progress") { reject { readBoundedConnect(object:InputStream(){override fun read()=-1; override fun read(b:ByteArray,off:Int,len:Int)=0},4,2048) } }
    test("invalid bounds") { reject { readBoundedConnect(ByteArrayInputStream(bytes),0,2048) }; reject { readBoundedConnect(ByteArrayInputStream(bytes),1,4097) } }
    val root=Files.createTempDirectory("bounded-connect-")
    try {
        val file=root.resolve("profile.bin"); Files.write(file,bytes)
        test("regular file unchanged") { check(readBoundedConnectFile(file.toFile(),4,2048).contentEquals(bytes)); check(Files.readAllBytes(file).contentEquals(bytes)) }
        test("missing file and directory rejected") { reject { readBoundedConnectFile(root.resolve("missing").toFile(),4,2048) }; reject { readBoundedConnectFile(root.toFile(),4,2048) } }
        val link=root.resolve("link"); Files.createSymbolicLink(link,file)
        test("symbolic link rejected") { reject { readBoundedConnectFile(link.toFile(),4,2048) } }
    } finally { root.toFile().deleteRecursively() }
    println("PASSED $passed")
}
