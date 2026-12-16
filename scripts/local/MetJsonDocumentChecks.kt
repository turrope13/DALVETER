import ru.dikora.app.data.weather.MetJsonDocument
import java.io.IOException
import java.util.concurrent.CancellationException

fun runMetJsonDocumentChecks() {
    var passed = 0
    fun test(name: String, block: () -> Unit) {
        block()
        passed++
        println("PASS MET JSON: $name")
    }
    fun reject(text: String) {
        check(runCatching { MetJsonDocument.parse(text) }.exceptionOrNull() is IOException)
    }

    test("standard values and numbers") {
        val result = MetJsonDocument.parse("""{"a":[true,false,null,-12,1.25,2e2]}""")
        check(result["a"] == listOf(true, false, null, -12L, 1.25, 200.0))
    }
    test("duplicate keys including escaped equivalent") {
        reject("""{"a":1,"\u0061":2}""")
    }
    test("no trailing content or non-object root") {
        listOf("[]", "null", "{}{}", "{}x", "").forEach(::reject)
    }
    test("strict number syntax") {
        listOf("01", "-01", "1.", "1e", "1e+", "+1", "1e9999", "NaN", "Infinity").forEach {
            reject("""{"n":$it}""")
        }
    }
    test("surrogate pair accepted and lone surrogates rejected") {
        check(MetJsonDocument.parse("""{"s":"\uD83D\uDE00"}""")["s"] == "\uD83D\uDE00")
        reject("""{"s":"\uD83D"}""")
        reject("""{"s":"\uDE00"}""")
        reject("""{"s":"\uD83D\u0041"}""")
    }
    test("invalid escapes and literal control character") {
        reject("""{"s":"\q"}""")
        reject("""{"s":"\u12x4"}""")
        reject("{\"s\":\"\n\"}")
    }
    test("bounded string length") {
        fun doc(n: Int) = "{\"s\":\"" + "a".repeat(n) + "\"}"
        check((MetJsonDocument.parse(doc(16_384))["s"] as String).length == 16_384)
        reject(doc(16_385))
    }
    test("bounded array and object size") {
        fun array(n: Int) = "{\"a\":[" + List(n) { "0" }.joinToString(",") + "]}"
        fun obj(n: Int) = (0 until n).joinToString(",", "{", "}") { "\"k$it\":0" }
        check((MetJsonDocument.parse(array(4096))["a"] as List<*>).size == 4096)
        check(MetJsonDocument.parse(obj(4096)).size == 4096)
        reject(array(4097))
        reject(obj(4097))
    }
    test("bounded nesting depth") {
        fun doc(n: Int) = "{\"a\":" + "[".repeat(n) + "0" + "]".repeat(n) + "}"
        check(MetJsonDocument.parse(doc(31)).containsKey("a"))
        reject(doc(32))
    }
    test("bounded total nodes and document length") {
        val chunk = "[" + List(4000) { "0" }.joinToString(",") + "]"
        reject("{\"a\":[" + List(26) { chunk }.joinToString(",") + "]}")
        reject(" ".repeat(2 * 1024 * 1024) + "{}")
    }
    test("cancellation during escaped string, before final document checkpoint") {
        val document = "{\"s\":\"x" + "\\u0061".repeat(2000) + "\"}"
        var checkpoints = 0
        val error = runCatching {
            MetJsonDocument.parse(document) {
                if (++checkpoints == 5) throw CancellationException("cancelled")
            }
        }.exceptionOrNull()
        check(error is CancellationException)
        check(checkpoints == 5)
    }
    test("whitespace and escaped punctuation") {
        check(MetJsonDocument.parse(" \r\n{\"s\":\"a\\/b\\\\c\\\"d\"}\t")["s"] == "a/b\\c\"d")
    }
    println("MET JSON: $passed scenarios")
}
