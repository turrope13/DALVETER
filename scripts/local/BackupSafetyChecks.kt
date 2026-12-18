import ru.dikora.app.data.backup.*
import java.io.*
import java.nio.file.Files
import java.util.UUID
import java.util.concurrent.CancellationException

fun main() {
    var passed = 0
    var failed = 0
    fun test(name: String, block: () -> Unit) {
        try { block(); passed++; println("PASS $name") }
        catch (e: Exception) { failed++; println("FAIL $name: $e") }
        catch (e: AssertionError) { failed++; println("FAIL $name: $e") }
    }
    fun temp(block: (File) -> Unit) { val dir=Files.createTempDirectory("dalveter-backup-test").toFile(); try { block(dir) } finally { dir.deleteRecursively() } }
    fun badStream(count: Int) = object : InputStream() { override fun read(): Int = -1; override fun read(b: ByteArray, off: Int, len: Int): Int = count }
    test("existing archive never overwritten") { temp { dir -> val file=dir.resolve("old"); file.writeText("original"); check(runCatching { spoolBackupSnapshot(byteArrayOf(1).inputStream(),file,100) }.isFailure); check(file.readText()=="original") } }
    test("existing archive survives cancelled attempt") { temp { dir -> val file=dir.resolve("old"); file.writeText("original"); check(runCatching { spoolBackupSnapshot(byteArrayOf(1).inputStream(),file,100) { throw CancellationException() } }.isFailure); check(file.readText()=="original") } }
    test("existing empty file never claimed") { temp { dir -> val file=dir.resolve("empty"); file.createNewFile(); check(runCatching { spoolBackupSnapshot(byteArrayOf(1).inputStream(),file,100) }.isFailure); check(file.isFile && file.length()==0L) } }
    test("directory is not deleted on write failure") { temp { dir -> val file=dir.resolve("empty"); file.mkdir(); check(runCatching { spoolBackupSnapshot(byteArrayOf(1).inputStream(),file,100) }.isFailure); check(file.isDirectory) } }
    test("symlink and its target preserved") { temp { dir -> val original=dir.resolve("old"); original.writeText("original"); val alias=dir.resolve("alias"); Files.createSymbolicLink(alias.toPath(),original.toPath()); check(runCatching { spoolBackupSnapshot(byteArrayOf(1).inputStream(),alias,100) }.isFailure); check(Files.isSymbolicLink(alias.toPath())); check(original.readText()=="original") } }
    test("broken symlink not followed") { temp { dir -> val missing=dir.resolve("missing"); val alias=dir.resolve("alias"); Files.createSymbolicLink(alias.toPath(),missing.toPath()); check(runCatching { spoolBackupSnapshot(byteArrayOf(1).inputStream(),alias,100) }.isFailure); check(Files.isSymbolicLink(alias.toPath()) && !missing.exists()) } }
    test("new destination exact limit") { temp { dir -> val file=dir.resolve("nested/archive"); val payload=byteArrayOf(0,1,2); check(spoolBackupSnapshot(payload.inputStream(),file,3)==3L); check(file.readBytes().contentEquals(payload)) } }
    test("oversized staging removed") { temp { dir -> val file=dir.resolve("archive"); check(runCatching { spoolBackupSnapshot(byteArrayOf(1,2).inputStream(),file,1) }.isFailure); check(!file.exists()) } }
    test("staging read failure removed") { temp { dir -> val file=dir.resolve("archive"); check(runCatching { spoolBackupSnapshot(badStream(0),file,1) }.isFailure); check(!file.exists()) } }
    test("cancelled new staging removed") { temp { dir -> val file=dir.resolve("archive"); var n=0; check(runCatching { spoolBackupSnapshot(byteArrayOf(1).inputStream(),file,1) { if(++n==3)throw CancellationException() } }.exceptionOrNull() is CancellationException); check(!file.exists()) } }
    for ((label, lastRead) in listOf("стоп чтения" to 0, "отрицательный размер" to -2, "сверх лимита" to 2, "конец потока" to -1)) {
        test("snapshot propagates cancellation before handling $label") { temp { dir ->
            val staged = dir.resolve("incoming.zip")
            val previous = dir.resolve("retained.zip").apply { writeText("original backup") }
            val cancellation = CancellationException("archive selection left")
            var reads = 0
            val source = object : InputStream() {
                override fun read(): Int = error("Unexpected single-byte read")
                override fun read(b: ByteArray, off: Int, len: Int): Int {
                    if (++reads == 1) {
                        b[off] = 42
                        return 1
                    }
                    check(len == 2)
                    return lastRead
                }
            }
            val error = runCatching {
                spoolBackupSnapshot(source, staged, 2) {
                    if (reads == 2) throw cancellation
                }
            }.exceptionOrNull()
            check(!staged.exists()) { "Abandoned staging was retained" }
            check(previous.readText() == "original backup")
            check(error === cancellation) { "Expected original cancellation, got ${error?.javaClass?.simpleName}" }
        } }
    }
    test("checkpoint rejects invalid negative stream result") { temp { dir -> val store=RestoreSnapshotStore(dir,100); check(runCatching { store.create(UUID.randomUUID(),RestoreSnapshotKind.BASELINE,listOf(RestoreSnapshotSource("data.json"){badStream(-2)})) }.isFailure) } }
    test("checkpoint never requests more than remaining plus one") { temp { dir -> val store=RestoreSnapshotStore(dir,3); var asked=0; val stream=object:InputStream(){ override fun read()=1; override fun read(b:ByteArray,off:Int,len:Int):Int{asked+=len; b.fill(1,off,off+len); return len} }; check(runCatching {store.create(UUID.randomUUID(),RestoreSnapshotKind.BASELINE,listOf(RestoreSnapshotSource("data.json"){stream}))}.isFailure); check(asked==4) } }
    test("checkpoint rejects return larger than requested") { temp { dir -> val store=RestoreSnapshotStore(dir,3); check(runCatching {store.create(UUID.randomUUID(),RestoreSnapshotKind.BASELINE,listOf(RestoreSnapshotSource("data.json"){badStream(5)}))}.isFailure) } }
    test("checkpoint rejects stalled stream") { temp { dir -> check(runCatching {RestoreSnapshotStore(dir,3).create(UUID.randomUUID(),RestoreSnapshotKind.BASELINE,listOf(RestoreSnapshotSource("data.json"){badStream(0)}))}.isFailure) } }
    test("checkpoint exact budget across files") { temp { dir -> val store=RestoreSnapshotStore(dir,3); val ref=store.create(UUID.randomUUID(),RestoreSnapshotKind.BASELINE,listOf(RestoreSnapshotSource("a"){byteArrayOf(1).inputStream()},RestoreSnapshotSource("b"){byteArrayOf(2,3).inputStream()})); check(store.verify(ref).verified) } }
    test("checkpoint detects changed bytes") { temp { dir -> val store=RestoreSnapshotStore(dir,3); val id=UUID.randomUUID(); val ref=store.create(id,RestoreSnapshotKind.BASELINE,listOf(RestoreSnapshotSource("a"){byteArrayOf(1).inputStream()})); dir.resolve("$id/BASELINE/data/a").writeBytes(byteArrayOf(2)); check(!store.verify(ref).verified) } }
    test("checkpoint detects unexpected entries") { temp { dir -> val store=RestoreSnapshotStore(dir,3); val id=UUID.randomUUID(); val ref=store.create(id,RestoreSnapshotKind.BASELINE,listOf(RestoreSnapshotSource("a"){byteArrayOf(1).inputStream()})); dir.resolve("$id/BASELINE/data/extra").writeText(""); check(!store.verify(ref).verified) } }
    test("checkpoint retains original on repeated generation") { temp { dir -> val store=RestoreSnapshotStore(dir,3); val id=UUID.randomUUID(); val sources = { n: Byte -> listOf(RestoreSnapshotSource("a"){byteArrayOf(n).inputStream()}) }; val ref=store.create(id,RestoreSnapshotKind.BASELINE,sources(1)); check(runCatching {store.create(id,RestoreSnapshotKind.BASELINE,sources(2))}.isFailure); check(store.verify(ref).verified) } }
    test("checkpoint refuses forged reference") { temp { dir -> val store=RestoreSnapshotStore(dir,3); val ref=store.create(UUID.randomUUID(),RestoreSnapshotKind.BASELINE,listOf(RestoreSnapshotSource("a"){byteArrayOf(1).inputStream()})); check(!store.verify(ref.copy(manifestSha256="0".repeat(64))).verified) } }
    fun rejectJson(text: String, root: Char = '{') {
        val error = runCatching { guardBackupJson(text, root) }.exceptionOrNull()
        check(error is IOException) { "Expected checked JSON rejection, got ${error?.javaClass}" }
    }
    test("JSON standard object") { guardBackupJson("""{"id":"поход","n":-1.25e+4,"ok":true,"v":null,"a":[1,false,{}]}""", '{') }
    test("JSON standard array") { guardBackupJson("""["запись", 0, -0, 0.1, 1E-9, []]""", '[') }
    test("JSON escaped brackets inside string") { guardBackupJson("""{"a":"[{}]\\\"\n\t\u0041"}""", '{') }
    test("JSON separate objects may reuse keys") { guardBackupJson("""[{"id":1},{"id":2}]""", '[') }
    test("JSON exact depth bound") { guardBackupJson("[".repeat(32)+"0"+"]".repeat(32), '[') }
    test("JSON beyond depth bound") { rejectJson("[".repeat(33)+"0"+"]".repeat(33), '[') }
    test("JSON 100000 nested arrays safely rejected") { rejectJson("[".repeat(100_000)+"0"+"]".repeat(100_000), '[') }
    test("JSON 100000 nested objects safely rejected") { rejectJson("{\"a\":".repeat(100_000)+"0"+"}".repeat(100_000)) }
    test("JSON duplicate literal keys") { rejectJson("""{"id":1,"id":2}""") }
    test("JSON duplicate Unicode escaped keys") { rejectJson("""{"id":1,"\u0069d":2}""") }
    test("JSON duplicate escaped slash keys") { rejectJson("""{"a/b":1,"a\/b":2}""") }
    test("JSON nested duplicate keys") { rejectJson("""{"nested":[{"a":1,"a":2}]}""") }
    test("JSON Unicode escaped surrogate keys") { rejectJson("""{"🌲":1,"\ud83c\udf32":2}""") }
    test("JSON rejects trailing document") { rejectJson("{}{}") }
    test("JSON rejects trailing comment") { rejectJson("{} //comment") }
    test("JSON rejects unquoted key") { rejectJson("{id:1}") }
    test("JSON rejects single quotes") { rejectJson("{'id':1}") }
    test("JSON rejects equals separator") { rejectJson("""{"id"=1}""") }
    test("JSON rejects missing object comma") { rejectJson("""{"a":1 "b":2}""") }
    test("JSON rejects trailing object comma") { rejectJson("""{"a":1,}""") }
    test("JSON rejects trailing array comma") { rejectJson("[1,]", '[') }
    test("JSON rejects sparse array") { rejectJson("[1,,2]", '[') }
    test("JSON rejects invalid number spellings") { listOf("01","+1","1.","1e","1e+","--1","NaN","Infinity","0x10").forEach { rejectJson("[$it]", '[') } }
    test("JSON rejects invalid literal") { rejectJson("[True]", '[') }
    test("JSON rejects unescaped control") { rejectJson("{\"a\":\"x\ny\"}") }
    test("JSON rejects invalid escapes") { rejectJson("""{"a":"\q"}"""); rejectJson("""{"a":"\u00xz"}""") }
    test("JSON rejects truncated input") { listOf("{", "{\"a\"", "{\"a\":", "{\"a\":\"", "{\"a\":1").forEach { rejectJson(it) } }
    test("JSON rejects incorrect root") { rejectJson("[]"); rejectJson("{}", '[') }
    test("JSON exact decoded string budget") { guardBackupJson("""["a\u0062"]""", '[', maxStringLength=2) }
    test("JSON exceeds decoded string budget") { check(runCatching { guardBackupJson("""["a\u0062"]""", '[', maxStringLength=1) }.exceptionOrNull() is IOException) }
    test("JSON exceeds key budget") { check(runCatching { guardBackupJson("""{"a\u0062":0}""", '{', maxKeyLength=1) }.exceptionOrNull() is IOException) }
    test("JSON object key count limit") { check(runCatching { guardBackupJson("""{"a":1,"b":2}""", '{', maxObjectKeys=1) }.exceptionOrNull() is IOException) }
    test("JSON text length limit") { check(runCatching { guardBackupJson("[123]", '[', maxTextLength=4) }.exceptionOrNull() is IOException) }
    test("JSON errors do not disclose field values") { val error=runCatching { guardBackupJson("""{"private-coordinate-123":1,"private-coordinate-123":2}""", '{') }.exceptionOrNull(); check(error is IOException && !error.message.orEmpty().contains("private-coordinate-123")) }
    test("JSON exact total value budget") { guardBackupJson("[1,{},[2]]", '[', maxValues=5) }
    test("JSON global nested value budget") { check(runCatching { guardBackupJson("[1,{},[2]]", '[', maxValues=4) }.exceptionOrNull() is IOException) }
    test("JSON wide arrays rejected before allocation") { rejectJson("["+"0,".repeat(500_000)+"0]", '[') }
    test("JSON exact numeric token length") { guardBackupJson("[-1e2]", '[', maxNumberLength=4) }
    test("JSON huge numeric token rejected") { rejectJson("["+"9".repeat(129)+"]", '[') }
    test("JSON paired surrogate accepted") { guardBackupJson("""["\ud83c\udf32","🌲"]""", '[') }
    test("JSON lone high surrogate rejected") { rejectJson("""["\ud83c"]""", '[') }
    test("JSON lone low surrogate rejected") { rejectJson("""{"\udf32":1}""") }
    test("JSON high surrogate followed by ordinary char rejected") { rejectJson("""["\ud83cx"]""", '[') }
    test("spool handles full and short chunks") { temp { dir -> val payload=ByteArray(100_003){(it % 251).toByte()}; val f=dir.resolve("archive"); check(spoolBackupSnapshot(payload.inputStream(),f,payload.size.toLong())==payload.size.toLong()); check(f.readBytes().contentEquals(payload)) } }
    test("snapshot handles multiple chunks and sources") { temp { dir -> val a=ByteArray(131_079){(it % 251).toByte()}; val b=byteArrayOf(9,8,7); val id=UUID.randomUUID(); val store=RestoreSnapshotStore(dir,(a.size+b.size).toLong()); val ref=store.create(id,RestoreSnapshotKind.BASELINE,listOf(RestoreSnapshotSource("a"){a.inputStream()},RestoreSnapshotSource("b"){b.inputStream()})); check(store.verify(ref).verified); check(dir.resolve("$id/BASELINE/data/a").readBytes().contentEquals(a)); check(dir.resolve("$id/BASELINE/data/b").readBytes().contentEquals(b)) } }
    test("JSON rejects long mantissa early") { val e=runCatching { guardBackupJson("["+"9".repeat(100_000)+"]", '[', maxNumberLength=8) }.exceptionOrNull(); check(e is IOException && e.message.orEmpty().contains("offset 10)")) }
    test("JSON counts exponent sign in number budget") { guardBackupJson("[-1e+123]", '[', maxNumberLength=7); check(runCatching { guardBackupJson("[-1e+123]", '[', maxNumberLength=6) }.exceptionOrNull() is IOException) }
    // Capture only the synthetic input buffer, never a user archive.
    fun bufferProbe(mode: String) = temp { dir ->
        var captured: ByteArray? = null
        var reads = 0
        val source = object : InputStream() {
            override fun read(): Int = error("Unexpected single-byte read")
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                captured = b
                if (reads++ > 0) {
                    if (mode == "read-failure") throw IOException("Synthetic failure")
                    return -1
                }
                b.fill(42, off, off + len)
                return if (mode == "oversize") len else 1
            }
            override fun close() { if (mode == "close-failure") throw IOException("Synthetic close failure") }
        }
        val result = runCatching {
            RestoreSnapshotStore(dir, 3).create(UUID.randomUUID(), RestoreSnapshotKind.BASELINE,
                listOf(RestoreSnapshotSource("data.json") { source })) {
                if (mode == "cancel" && captured != null) throw CancellationException()
            }
        }
        check(result.isSuccess == (mode == "success"))
        check(requireNotNull(captured).all { it == 0.toByte() })
    }
    for (mode in listOf("success", "read-failure", "oversize", "close-failure", "cancel")) {
        test("snapshot clears temporary buffer: $mode") { bufferProbe(mode) }
    }
    test("checkpoint hashes original manifest even when caller clears list") { temp { dir ->
        val original = byteArrayOf(1)
        val hash = java.security.MessageDigest.getInstance("SHA-256").digest(original).joinToString("") { "%02x".format(it.toInt() and 255) }
        val manifest = mutableListOf(RestoreCheckpointFile("a", 1, hash))
        dir.resolve("a").writeBytes(byteArrayOf(2))
        val result = verifyRestoreCheckpoint(dir, manifest, 10) { manifest.clear() }
        check(!result.verified) { "Corrupt bytes were not hashed" }
    } }
    test("checkpoint uses initial manifest rather than replacement digest") { temp { dir ->
        fun hash(n: Byte) = java.security.MessageDigest.getInstance("SHA-256").digest(byteArrayOf(n)).joinToString("") { "%02x".format(it.toInt() and 255) }
        val manifest = mutableListOf(RestoreCheckpointFile("a", 1, hash(1)))
        dir.resolve("a").writeBytes(byteArrayOf(2))
        val result = verifyRestoreCheckpoint(dir, manifest, 10) { manifest[0] = RestoreCheckpointFile("a", 1, hash(2)) }
        check(!result.verified)
    } }
    test("journal paths distinguish absent root and actual journal files") { temp { dir ->
        val root = dir.resolve("journal").toPath()
        check(!inspectRestoreJournalPaths(root).anyPresent)
        Files.createDirectory(root)
        check(!inspectRestoreJournalPaths(root).anyPresent)
        Files.write(root.resolve("restore-operation.state.new"), byteArrayOf(1))
        check(inspectRestoreJournalPaths(root) == RestoreJournalPaths(false, false, true))
        Files.write(root.resolve("restore-operation.state.bak"), byteArrayOf(2))
        check(inspectRestoreJournalPaths(root) == RestoreJournalPaths(false, true, true))
        Files.write(root.resolve("restore-operation.state"), byteArrayOf(3))
        check(inspectRestoreJournalPaths(root) == RestoreJournalPaths(true, true, true))
    } }
    test("journal path access failure is never interpreted as absence") { temp { dir ->
        val root = dir.toPath()
        val denied = java.nio.file.AccessDeniedException(root.resolve("restore-operation.state").toString())
        val result = runCatching { inspectRestoreJournalPaths(root) { path ->
            if (path == root) restoreAttributes(path) else throw denied
        } }
        check(result.exceptionOrNull() === denied)
    } }
    test("journal root access failure is not an empty operation") { temp { dir ->
        val denied = java.nio.file.AccessDeniedException(dir.path)
        check(runCatching { inspectRestoreJournalPaths(dir.toPath()) { throw denied } }.exceptionOrNull() === denied)
    } }
    test("journal root and entries reject symlinks and incorrect types") { temp { dir ->
        val root = dir.resolve("journal").apply { mkdir() }
        val target = dir.resolve("unrelated").apply { writeText("keep") }
        val link = root.resolve("restore-operation.state")
        Files.createSymbolicLink(link.toPath(), target.toPath())
        check(runCatching { inspectRestoreJournalPaths(root.toPath()) }.exceptionOrNull() is IOException)
        check(Files.isSymbolicLink(link.toPath()) && target.readText()=="keep")
        Files.delete(link.toPath())
        Files.createDirectory(link.toPath())
        check(runCatching { inspectRestoreJournalPaths(root.toPath()) }.exceptionOrNull() is IOException)
        check(runCatching { inspectRestoreJournalPaths(target.toPath()) }.exceptionOrNull() is IOException)
    } }
    test("strict sidecar JSON keeps valid nested future fields readable") {
        guardBackupJson("""[{"id":"a","future":{"nested":[1,true]}}]""", '[')
        check(runCatching { guardBackupJson("""[{"id":"a","future":{"nested":[1,true]}}]""", '[', maxDepth = 2) }.isFailure)
    }
    test("strict route JSON accepts five-level schema and rejects deeper values") {
        val route = """{"version":1,"routes":[{"id":"a","stops":[{"lat":55.0,"lon":37.0}]}]}"""
        guardBackupJson(route, '{', maxDepth = 5)
        check(runCatching { guardBackupJson(route, '{', maxDepth = 4) }.isFailure)
    }
    test("sidecar JSON rejects duplicate fields and trailing content") {
        for (raw in listOf("""[{"id":"a","id":"b"}]""", """[{"id":"a"}] trailing""")) {
            check(runCatching { guardBackupJson(raw, '[') }.exceptionOrNull() is IOException)
        }
    }
    for ((label, count) in listOf("stall" to 0, "invalid negative" to -2, "oversize" to 11)) {
        test("restore snapshot cancellation after provider $label wins over IO classification") { temp { dir ->
            val cancelled = CancellationException("Synthetic snapshot cancellation")
            val operationId = UUID.randomUUID()
            var returned = false
            val source = object : InputStream() {
                override fun read(): Int = error("Unexpected single-byte read")
                override fun read(b: ByteArray, off: Int, len: Int): Int {
                    returned = true
                    return count
                }
            }
            val result = runCatching {
                RestoreSnapshotStore(dir, 10).create(operationId, RestoreSnapshotKind.BASELINE,
                    listOf(RestoreSnapshotSource("a") { source })) {
                    if (returned) throw cancelled
                }
            }
            check(returned && result.exceptionOrNull() === cancelled) {
                "Original cancellation must be propagated, got ${result.exceptionOrNull()}"
            }
            // The write-once store keeps incomplete evidence, but must not publish a manifest.
            val generation = dir.resolve(operationId.toString()).resolve(RestoreSnapshotKind.BASELINE.name)
            check(generation.resolve("data/a").isFile && generation.resolve("data/a").length() == 0L)
            check(!generation.resolve("manifest.txt").exists())
        } }
    }
    println("Backup safety: $passed scenarios passed, $failed failed")
    check(failed==0)
}
