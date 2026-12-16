import ru.dikora.app.data.core.*
import java.util.concurrent.CancellationException
import kotlin.random.Random
private fun test(name: String, run: () -> Unit) { run(); println("PASS $name") }
private fun reference(query: String, fields: List<String>): Boolean {
    if (query.length > LocalTextQuery.MAX_LENGTH) return false
    val normalized = LocalTextQuery.normalize(query)
    if (query.isNotBlank() && normalized.isEmpty()) return false
    return normalized.split(' ').filter(String::isNotEmpty).distinct().all { term ->
        fields.any { LocalTextQuery.normalize(it).contains(term) }
    }
}
fun main() {
    test("invalid overview does not access fields") { check(filterOfflineOverview(listOf(1,2), "???") { error("unexpected fields") }.isEmpty()) }
    test("overlong overview does not access fields") { check(filterOfflineOverview(listOf(1,2), "x".repeat(257)) { error("unexpected fields") }.isEmpty()) }
    test("blank overview returns snapshot without accessing fields") {
        val source = mutableListOf(1,2)
        val result = filterOfflineOverview(source, "  ") { error("unexpected fields") }
        source.clear(); check(result == listOf(1,2))
    }
    test("invalid index avoids row scanning") {
        val index = OfflineIndex((1..10000).toList()) { sequenceOf(it.toString()) }
        var calls = 0
        check(index.search("???") { calls++ }.isEmpty()); check(calls == 1)
    }
    test("cancellation between fields of a single record") {
        val index = OfflineIndex(listOf(1)) { (1..500).asSequence().map { "поле $it" } }
        var calls = 0
        check(runCatching { index.search("неизвестное") { if (++calls == 5) throw CancellationException() } }.exceptionOrNull() is CancellationException)
    }
    test("cancellation while building a large local index") {
        var checks = 0
        val failure = runCatching {
            OfflineIndex((1..1024).toList(), checkBuildActive = {
                if (++checks == 5) throw CancellationException("superseded")
            }) { sequenceOf("saved record $it") }
        }.exceptionOrNull()
        check(failure is CancellationException)
        check(checks == 5) // Initial check, then bounded copy checks at rows 0, 64, 128, and 192.
    }
    test("index stops during one record with many fields") {
        var consumed = 0
        val cancellation = CancellationException("superseded during fields")
        val failure = runCatching {
            OfflineIndex(listOf(1), checkBuildActive = {
                if (consumed >= 65) throw cancellation
            }) { (1..1024).asSequence().map { consumed++; "field $it" } }
        }.exceptionOrNull()
        check(failure === cancellation && consumed == 65)
    }
    test("index does not return a snapshot cancelled during final field") {
        var cancelled = false
        val cancellation = CancellationException("superseded before publication")
        val failure = runCatching {
            OfflineIndex(listOf(1), checkBuildActive = {
                if (cancelled) throw cancellation
            }) { sequence { yield("field"); cancelled = true } }
        }.exceptionOrNull()
        check(failure === cancellation)
    }
    test("empty index still observes cancellation") {
        var checks = 0
        val failure = runCatching {
            OfflineIndex(emptyList<Int>(), checkBuildActive = {
                checks++
                throw CancellationException("already cancelled")
            }) { sequenceOf(it.toString()) }
        }.exceptionOrNull()
        check(failure is CancellationException)
        check(checks == 1)
    }
    test("single term lazy short circuit") { check(LocalTextQuery("ёлка").matches(sequence { yield("Елка"); error("unneeded field") })) }
    test("multi term lazy short circuit") { check(LocalTextQuery("ель берег ель").matches(sequence { yield("Берег"); yield("Ель"); error("unneeded field") })) }
    test("multi-term across fields") { check(LocalTextQuery("река лодка").matches(sequenceOf("РЕКА", "моя лодка"))) }
    test("missing term") { check(!LocalTextQuery("река лодка").matches(sequenceOf("РЕКА", "моя палатка"))) }
    test("unicode normalization") { check(LocalTextQuery("й ё").matches(sequenceOf("и\u0306", "Е"))) }
    test("rank exact field prefix word prefix embedded and preserve ties") {
        val fields = listOf("подсосна", "горная сосна", "сосна лесная", "СОСНА", "сосна северная")
        val index = OfflineIndex(fields.indices.toList()) { sequenceOf(fields[it]) }
        check(index.search("сосна") == listOf(3, 2, 4, 1, 0))
        check(index.search(" ") == fields.indices.toList())
    }
    test("multi term ranking preserves membership across visible fields") {
        val rows = listOf(listOf("река", "лодка"), listOf("моя река лодка"),
            listOf("река-лодка сегодня"), listOf("РЕКА ЛОДКА"), listOf("река"))
        val index = OfflineIndex(rows.indices.toList()) { rows[it].asSequence() }
        val query = " РЕКА,   лодка "
        check(index.search(query) == listOf(3, 2, 1, 0))
        check(index.search(query).toSet() == rows.indices.filter { reference(query, rows[it]) }.toSet())
    }
    test("ranking is cancellable during repeated embedded occurrences") {
        val index = OfflineIndex(listOf(1)) { sequenceOf("xсосна".repeat(1000)) }
        var calls = 0
        check(runCatching { index.search("сосна") { if (++calls == 20) throw CancellationException() } }.exceptionOrNull() is CancellationException)
    }
    test("rank before pagination and keep signed coordinate matching") {
        val rows = (1..9).map { "сосна $it" } + "Сосна"
        val index = OfflineIndex(rows) { sequenceOf(it) }
        check(offlinePage(index.search("сосна"), 0).rows.first() == "Сосна")
        val points = OfflineIndex(listOf("55;37", "55;-37"), coordinates = { it }) { sequenceOf(it) }
        check(points.search("55;−37") == listOf("55;-37"))
        check(OfflineIndex(listOf("55 -37")) { sequenceOf(it) }.search("55 -37").isEmpty())
    }
    for (seed in 1..8) test("differential random seed $seed") {
        val r = Random(seed)
        val vocab = listOf("река", "ЛОДКА", "ёлка", "123", "лес", "море", "A", "сопка", "???", "и\u0306", "")
        repeat(1500) {
            val q = List(r.nextInt(0,7)) { vocab.random(r) }.joinToString(" ")
            val f = List(r.nextInt(0,9)) { List(r.nextInt(0,5)) { vocab.random(r) }.joinToString("-") }
            check(LocalTextQuery(q).matches(f.asSequence()) == reference(q,f)) { "$q / $f" }
        }
    }
}
