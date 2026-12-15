import ru.dikora.app.data.core.*
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CancellationException

fun main() {
    var passed = 0
    fun test(name: String, run: () -> Unit) { run(); passed++; println("PASS $name") }
    val root = Files.createTempDirectory("cycle094")
    try {
        val real = Files.createDirectory(root.resolve("real"))
        val first = Files.createDirectory(real.resolve("first"))
        val nested = Files.createDirectory(first.resolve("nested"))
        val second = Files.createDirectory(real.resolve("second"))
        Files.write(nested.resolve("a"), ByteArray(9)); Files.write(second.resolve("b"), ByteArray(13))
        val alias = Files.createSymbolicLink(root.resolve("alias"), real)
        val aliasFirst = alias.resolve("first").toFile()
        val direct = first.toFile()
        fun batch(vararg dirs: File) = inspectOptionalStorageBatch(dirs.mapIndexed { i, f -> i to f }).map { it.second }
        test("ancestor alias same root") { val x = batch(direct, aliasFirst); check(x[1].overlappingRoot && summarizeStorageUsage(x).observedBytes == 9L) }
        test("ancestor alias reversed") { val x = batch(aliasFirst, direct); check(x[1].overlappingRoot && summarizeStorageUsage(x).observedBytes == 9L) }
        test("ancestor alias nested child") { val x = batch(direct, alias.resolve("first/nested").toFile()); check(x[1].overlappingRoot && x[1].observedBytes == 0L) }
        test("ancestor alias nested parent") { val x = batch(nested.toFile(), aliasFirst); check(x[1].overlappingRoot && summarizeStorageUsage(x).observedBytes == 9L) }
        test("different siblings via alias") { check(summarizeStorageUsage(batch(direct, alias.resolve("second").toFile())) == StorageUsageSummary(22, true, 0)) }
        test("symlink root still rejected") { val x = inspectLocalStorage(alias.toFile()); check(x.rootUnavailable && !x.complete && x.observedBytes == 0L) }
        test("symlink entry not read") { val link = Files.createSymbolicLink(first.resolve("external"), second); try { val x=inspectLocalStorage(direct); check(!x.complete && x.observedBytes == 9L && x.skippedEntries == 1) } finally { Files.delete(link) } }
        test("missing optional path") { check(inspectOptionalStorage(root.resolve("missing").toFile()).complete) }
        test("missing root through alias overlaps direct parent") { val x=batch(direct,alias.resolve("first/missing/deep").toFile()); check(x[1].overlappingRoot && !x[1].complete) }
        test("missing root through alias reversed overlaps parent") { val x=batch(alias.resolve("first/missing/deep").toFile(),direct); check(x[0].complete && x[1].overlappingRoot) }
        test("missing alias sibling does not overlap") { val x=batch(direct,alias.resolve("second/missing").toFile()); check(x[1].complete && !x[1].overlappingRoot) }
        test("same missing path through alias overlaps") { val x=batch(first.resolve("missing/deep").toFile(),alias.resolve("first/missing/deep").toFile()); check(x[1].overlappingRoot) }
        test("missing mandatory path") { check(inspectLocalStorage(root.resolve("missing").toFile()).rootUnavailable) }
        test("entry budget not spent on overlap") { val x=inspectOptionalStorageBatch(listOf(0 to direct,1 to aliasFirst,2 to second.toFile()),5).map{it.second}; check(x[1].overlappingRoot && x[2].complete && x.sumOf{it.inspectedEntries}==5) }
        test("cancellation propagates") { val stop=CancellationException(); check(runCatching{inspectOptionalStorageBatch(listOf(0 to direct)){throw stop}}.exceptionOrNull()===stop) }
        test("overlap summary explicitly partial") { val x=summarizeStorageUsage(batch(direct,aliasFirst)); check(x==StorageUsageSummary(9,false,1)) }
        println("CYCLE094 PASS $passed")
    } finally { Files.walk(root).use { paths -> paths.sorted(Comparator.reverseOrder()).forEach { Files.deleteIfExists(it) } } }
}
