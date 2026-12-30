package ru.dikora.app.research.profilelab

import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

// Test-only consumer. No transport, session storage, backend or Android dependencies.
internal typealias LabObject = Map<String, Any?>

internal object ProfileLab8 {
    const val VERSION = "dv-profile-lab/8"
    const val MAX_BYTES = 8192
    private val token = Regex("[A-Za-z0-9_-]{43}")
    private val login = Regex("[a-z0-9]+(?:[._+-][a-z0-9]+)*@example[.]org")
    private val routes = setOf("/lab/request", "/lab/confirm", "/v1/login", "/v1/read", "/v1/save", "/v1/logout")
    private val protectedRoutes = setOf("/v1/read", "/v1/save", "/v1/logout")

    class Rejected : IllegalArgumentException("invalid frame")
    private fun need(ok: Boolean) { if (!ok) throw Rejected() }
    private fun reject(): Nothing = throw Rejected()

    @Suppress("UNCHECKED_CAST")
    fun obj(v: Any?): LabObject {
        need(v is Map<*, *> && v.keys.all { it is String })
        return v as LabObject
    }

    private fun fields(v: Any?, vararg keys: String): LabObject =
        obj(v).also { need(it.keys == keys.toSet()) }

    private fun text(v: Any?, min: Int = 0, max: Int): String {
        if (v !is String) reject()
        need(v.length <= max && Character.codePointCount(v, 0, v.length) >= min && '\u0000' !in v)
        return v
    }

    private fun token(v: Any?) { need(v is String && token.matches(v)) }
    private fun login(v: Any?) { need(v is String && v.length in 13..76 && login.matches(v)) }
    // Python str.isspace/re \s includes NEL and information separators.
    private fun pythonSpace(c: Char) = Character.isWhitespace(c) || Character.isSpaceChar(c) || c == '\u0085'
    private fun password(v: Any?) {
        val s = text(v, 15, 128)
        need(s.any { !pythonSpace(it) })
    }

    private fun revision(v: Any?): Long {
        if (v !is Long) reject()
        need(v >= 0)
        return v
    }

    private fun profile(v: Any?): LabObject {
        val p = fields(v, "rev", "displayName", "bio")
        revision(p["rev"])
        text(p["displayName"], max = 80)
        text(p["bio"], max = 500)
        return p
    }

    fun request(raw: ByteArray): LabObject {
        val q = fields(parse(raw), "version", "route", "op", "consent", "bearer", "body")
        val route = q["route"] as? String ?: reject()
        need(q["version"] == VERSION && route in routes && q["consent"] == true)
        token(q["op"])
        if (route in protectedRoutes) token(q["bearer"]) else need(q["bearer"] == null)
        when (route) {
            "/lab/request" -> login(fields(q["body"], "login")["login"])
            "/lab/confirm" -> fields(q["body"], "login", "password", "token").also {
                login(it["login"]); password(it["password"]); token(it["token"])
            }
            "/v1/login" -> fields(q["body"], "login", "password").also {
                login(it["login"]); password(it["password"])
            }
            "/v1/save" -> need(revision(profile(q["body"])["rev"]) < Long.MAX_VALUE)
            "/v1/read", "/v1/logout" -> fields(q["body"])
            else -> reject()
        }
        return q
    }

    fun response(raw: ByteArray, requestBytes: ByteArray, now: Long): LabObject {
        val q = request(requestBytes)
        val r = fields(parse(raw), "version", "route", "status", "data")
        need(r["version"] == VERSION)
        val route = r["route"]
        val status = r["status"]
        if (route == null) {
            need(status == "invalid")
            fields(r["data"])
            return r
        }
        need(route == q["route"] && route is String)
        val statusString = status as? String ?: reject()
        val allowed = mutableSetOf("invalid", "busy", "unavailable", "protocol_error", "conflict")
        if (route != "/v1/read") allowed.addAll(listOf("pending", "unknown"))
        if (route != "/lab/request") allowed.add("denied")
        if (route == "/v1/save") allowed.add("already_applied")
        if (route == "/lab/request" || route == "/lab/confirm") allowed.add("accepted")
        else allowed.add("ok")
        need(statusString in allowed)
        if (status != "ok" || route == "/v1/logout") fields(r["data"])
        else if (route == "/v1/login") {
            val d = fields(r["data"], "token", "expires")
            token(d["token"])
            val expiry = revision(d["expires"])
            need(now >= 0 && expiry > now && expiry - now <= 960)
        } else {
            val p = profile(r["data"])
            if (route == "/v1/save") {
                val body = obj(q["body"])
                need(p == body + ("rev" to (revision(body["rev"]) + 1L)))
            }
        }
        return r
    }

    fun parse(raw: ByteArray, limit: Int = MAX_BYTES): Any? {
        need(raw.isNotEmpty() && raw.size <= limit)
        val decoded = try {
            StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(raw)).toString()
        } catch (_: java.nio.charset.CharacterCodingException) { reject() }
        return Parser(decoded).parse()
    }

    // Independent lexical parser; JSON object membership checked after escape decoding.
    private class Parser(private val s: String) {
        private var i = 0
        private fun ws() { while (i < s.length && s[i] in " \t\r\n") i++ }
        private fun eat(c: Char): Boolean {
            ws()
            if (i < s.length && s[i] == c) { i++; return true }
            return false
        }
        private fun expect(c: Char) { need(eat(c)) }
        private fun literal(t: String, v: Any?): Any? {
            need(s.startsWith(t, i)); i += t.length; return v
        }
        fun parse(): Any? { val v = value(0); ws(); need(i == s.length); return v }
        private fun value(depth: Int): Any? {
            need(depth <= 64)
            ws(); need(i < s.length)
            return when (s[i]) {
                '{' -> map(depth + 1)
                '[' -> array(depth + 1)
                '"' -> string()
                't' -> literal("true", true)
                'f' -> literal("false", false)
                'n' -> literal("null", null)
                '-', in '0'..'9' -> integer()
                else -> reject()
            }
        }
        private fun map(depth: Int): LabObject {
            expect('{')
            val out = linkedMapOf<String, Any?>()
            if (eat('}')) return out
            do {
                ws()
                val key = string()
                need(!out.containsKey(key))
                expect(':')
                out[key] = value(depth)
            } while (eat(','))
            expect('}')
            return out
        }
        private fun array(depth: Int): List<Any?> {
            expect('[')
            val out = mutableListOf<Any?>()
            if (eat(']')) return out
            do { out.add(value(depth)) } while (eat(','))
            expect(']')
            return out
        }
        private fun integer(): Long {
            val start = i
            if (s[i] == '-') i++
            need(i < s.length)
            if (s[i] == '0') i++
            else {
                need(s[i] in '1'..'9')
                while (i < s.length && s[i] in '0'..'9') i++
            }
            need(i == s.length || s[i] !in "0123456789.eE")
            return s.substring(start, i).toLongOrNull() ?: reject()
        }
        private fun string(): String {
            need(i < s.length && s[i++] == '"')
            val b = StringBuilder()
            while (i < s.length) {
                val c = s[i++]
                when {
                    c == '"' -> {
                        val t = b.toString()
                        var j = 0
                        while (j < t.length) {
                            val x = t[j++]
                            if (Character.isHighSurrogate(x)) {
                                need(j < t.length && Character.isLowSurrogate(t[j]))
                                j++
                            } else need(!Character.isLowSurrogate(x))
                        }
                        return t
                    }
                    c == '\\' -> {
                        need(i < s.length)
                        val e = s[i++]
                        b.append(when (e) {
                            '"', '\\', '/' -> e
                            'b' -> '\b'
                            'f' -> '\u000c'
                            'n' -> '\n'
                            'r' -> '\r'
                            't' -> '\t'
                            'u' -> {
                                need(i + 4 <= s.length)
                                val hex = s.substring(i, i + 4)
                                need(hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' })
                                i += 4
                                hex.toInt(16).toChar()
                            }
                            else -> reject()
                        })
                    }
                    c.code < 32 -> reject()
                    else -> b.append(c)
                }
            }
            reject()
        }
    }

    // Only canonicalizes the trusted golden objects into frame bytes for tests.
    fun encodeFixture(v: Any?): ByteArray = encode(v).toByteArray(StandardCharsets.UTF_8)
    private fun encode(v: Any?): String = when (v) {
        null -> "null"
        is Boolean, is Long -> v.toString()
        is String -> buildString {
            append('"')
            for (c in v) when (c) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                else -> if (c.code < 32) append("\\u%04x".format(c.code)) else append(c)
            }
            append('"')
        }
        is Map<*, *> -> v.entries.joinToString(",", "{", "}") { encode(it.key) + ":" + encode(it.value) }
        is List<*> -> v.joinToString(",", "[", "]") { encode(it) }
        else -> reject()
    }
}
