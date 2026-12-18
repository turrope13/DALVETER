package ru.dikora.app.data.weather

import java.io.IOException

/** Strict, bounded JSON reader for untrusted MET responses; no Android or network dependency. */
internal object MetJsonDocument {
    private const val STRING_CANCELLATION_INTERVAL = 1024

    fun parse(text: String, checkCancellation: () -> Unit = {}): Map<String, Any?> =
        Reader(text, checkCancellation).document()

    private class Reader(private val text: String, private val cancel: () -> Unit) {
        private var pos = 0
        private var nodes = 0
        private fun invalid(): Nothing = throw IOException("Некорректный или слишком сложный JSON MET")
        private fun space() { while (pos < text.length && text[pos] in " \t\r\n") { if (pos % 4096 == 0) cancel(); pos++ } }
        private fun take(c: Char): Boolean { space(); if (pos < text.length && text[pos] == c) { pos++; return true }; return false }
        private fun expect(c: Char) { if (!take(c)) invalid() }
        fun document(): Map<String, Any?> {
            cancel()
            if (text.isEmpty() || text.length > 2 * 1024 * 1024) invalid()
            val result = value(0)
            space(); if (pos != text.length || result !is Map<*, *>) invalid()
            cancel()
            @Suppress("UNCHECKED_CAST")
            return result as Map<String, Any?>
        }
        private fun value(depth: Int): Any? {
            cancel(); if (depth > 32 || ++nodes > 100_000) invalid()
            space(); if (pos >= text.length) invalid()
            return when (text[pos]) {
                '{' -> obj(depth)
                '[' -> array(depth)
                '"' -> string()
                't' -> literal("true", true)
                'f' -> literal("false", false)
                'n' -> literal("null", null)
                '-', in '0'..'9' -> number()
                else -> invalid()
            }
        }
        private fun obj(depth: Int): Map<String, Any?> {
            expect('{'); val result = linkedMapOf<String, Any?>()
            if (take('}')) return result
            do {
                cancel(); if (result.size >= 4096) invalid()
                val key = string(); if (result.containsKey(key)) invalid()
                expect(':'); result[key] = value(depth + 1)
            } while (take(','))
            expect('}'); return result
        }
        private fun array(depth: Int): List<Any?> {
            expect('['); val result = arrayListOf<Any?>()
            if (take(']')) return result
            do { if (result.size >= 4096) invalid(); result.add(value(depth + 1)) } while (take(','))
            expect(']'); return result
        }
        private fun string(): String {
            expect('"')
            val result = StringBuilder()
            var nextCancellationCheck = pos + STRING_CANCELLATION_INTERVAL
            while (pos < text.length) {
                // Escape sequences advance by several characters and may skip a modulo boundary.
                if (pos >= nextCancellationCheck) {
                    cancel()
                    nextCancellationCheck = pos + STRING_CANCELLATION_INTERVAL
                }
                val c = text[pos++]
                if (c == '"') {
                    var i = 0
                    while (i < result.length) {
                        val ch = result[i++]
                        if (ch.isHighSurrogate()) {
                            if (i >= result.length || !result[i++].isLowSurrogate()) invalid()
                        } else if (ch.isLowSurrogate()) {
                            invalid()
                        }
                    }
                    return result.toString()
                }
                if (c < ' ') invalid()
                result.append(if (c != '\\') c else {
                    if (pos >= text.length) invalid()
                    when (val e = text[pos++]) {
                        '"', '\\', '/' -> e
                        'b' -> '\b'; 'f' -> '\u000c'; 'n' -> '\n'; 'r' -> '\r'; 't' -> '\t'
                        'u' -> {
                            if (pos + 4 > text.length) invalid()
                            val hex = text.substring(pos, pos + 4)
                            if (!hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) invalid()
                            pos += 4; hex.toInt(16).toChar()
                        }
                        else -> invalid()
                    }
                })
                if (result.length > 16_384) invalid()
            }
            invalid()
        }
        private fun literal(token: String, value: Any?): Any? {
            if (!text.startsWith(token, pos)) invalid(); pos += token.length; return value
        }
        private fun number(): Number {
            val start = pos
            fun digit() = pos < text.length && text[pos] in '0'..'9'
            fun consumeDigits() { if (!digit()) invalid(); while (digit()) { pos++; if (pos - start > 128) invalid() } }
            if (text[pos] == '-') pos++
            if (pos >= text.length) invalid()
            if (text[pos] == '0') pos++ else consumeDigits()
            if (pos < text.length && text[pos] == '.') { pos++; consumeDigits() }
            if (pos < text.length && text[pos] in "eE") {
                pos++; if (pos < text.length && text[pos] in "+-") pos++
                consumeDigits()
            }
            val raw = text.substring(start, pos)
            return raw.toLongOrNull() ?: raw.toDoubleOrNull()?.takeIf { it.isFinite() } ?: invalid()
        }
    }
}
