package ru.dikora.app.data.backup

import java.io.IOException

/** Strict, bounded syntax check before allocating a recursive org.json object tree.
 * Depth counts the root as zero, like the existing backup nesting policy.
 * Only decoded object keys are retained (one set per open object). No user values
 * are included in errors. This is a format check, not a schema or authenticity check.
 */
internal fun guardBackupJson(
    text: String,
    root: Char,
    maxDepth: Int = 32,
    maxStringLength: Int = 10 * 1024 * 1024,
    maxKeyLength: Int = 1024,
    maxObjectKeys: Int = 100_000,
    maxTextLength: Int = 32 * 1024 * 1024,
    maxValues: Int = 500_000,
    maxNumberLength: Int = 128
) {
    require(root == '{' || root == '[')
    require(maxDepth in 0..64 && maxStringLength >= 0 && maxKeyLength >= 0 && maxObjectKeys > 0 && maxTextLength > 0 && maxValues > 0 && maxNumberLength > 0)
    if (text.length > maxTextLength) throw IOException("JSON exceeds text limit")
    BackupJsonScanner(text, maxDepth, maxStringLength, maxKeyLength, maxObjectKeys, maxValues, maxNumberLength).check(root)
}

private class BackupJsonScanner(
    private val text: String,
    private val maxDepth: Int,
    private val maxStringLength: Int,
    private val maxKeyLength: Int,
    private val maxObjectKeys: Int,
    private val maxValues: Int,
    private val maxNumberLength: Int
) {
    private var pos = 0
    private var values = 0
    private fun fail(reason: String): Nothing = throw IOException("Invalid backup JSON: $reason (offset $pos)")
    private fun peek(): Char? = text.getOrNull(pos)
    private fun skipSpace() { while (true) when (peek()) { ' ', '\t', '\r', '\n' -> pos++; else -> return } }
    private fun take(c: Char): Boolean = if (peek() == c) { pos++; true } else false
    private fun expect(c: Char) { if (!take(c)) fail("unexpected token") }

    fun check(root: Char) {
        skipSpace()
        if (peek() != root) fail("incorrect root type")
        value(0)
        skipSpace()
        if (pos != text.length) fail("trailing content")
    }

    private fun value(depth: Int) {
        if (depth > maxDepth) fail("nesting limit")
        if (values >= maxValues) fail("total value count limit")
        values++
        skipSpace()
        when (peek() ?: fail("expected value")) {
            '{' -> obj(depth)
            '[' -> array(depth)
            '"' -> string(false, maxStringLength)
            't' -> literal("true")
            'f' -> literal("false")
            'n' -> literal("null")
            '-', in '0'..'9' -> number()
            else -> fail("expected value")
        }
    }

    private fun obj(depth: Int) {
        expect('{'); skipSpace()
        if (take('}')) return
        val keys = HashSet<String>()
        while (true) {
            skipSpace()
            val key = checkNotNull(string(true, maxKeyLength))
            if (!keys.add(key)) fail("duplicate object key")
            if (keys.size > maxObjectKeys) fail("object key count limit")
            skipSpace(); expect(':'); value(depth + 1); skipSpace()
            if (take('}')) return
            expect(',')
        }
    }

    private fun array(depth: Int) {
        expect('['); skipSpace()
        if (take(']')) return
        while (true) {
            value(depth + 1); skipSpace()
            if (take(']')) return
            expect(',')
        }
    }

    private fun string(keep: Boolean, limit: Int): String? {
        expect('"')
        val key = if (keep) StringBuilder() else null
        var length = 0
        var pendingHigh = false
        while (true) {
            val raw = peek() ?: fail("unterminated string")
            pos++
            if (raw == '"') {
                if (pendingHigh) fail("unpaired Unicode surrogate")
                return key?.toString()
            }
            val decoded = when {
                raw < ' ' -> fail("unescaped control character")
                raw != '\\' -> raw
                else -> {
                    val escape = peek() ?: fail("unterminated escape")
                    pos++
                    when (escape) {
                        '"', '\\', '/' -> escape
                        'b' -> '\b'; 'f' -> '\u000c'; 'n' -> '\n'; 'r' -> '\r'; 't' -> '\t'
                        'u' -> {
                            var code = 0
                            repeat(4) {
                                val c = peek() ?: fail("incomplete Unicode escape")
                                val digit = when (c) {
                                    in '0'..'9' -> c - '0'
                                    in 'a'..'f' -> c - 'a' + 10
                                    in 'A'..'F' -> c - 'A' + 10
                                    else -> fail("invalid Unicode escape")
                                }
                                pos++; code = code * 16 + digit
                            }
                            code.toChar()
                        }
                        else -> fail("invalid escape")
                    }
                }
            }
            if (pendingHigh) {
                if (!decoded.isLowSurrogate()) fail("unpaired Unicode surrogate")
                pendingHigh = false
            } else if (decoded.isHighSurrogate()) {
                pendingHigh = true
            } else if (decoded.isLowSurrogate()) fail("unpaired Unicode surrogate")
            if (++length > limit) fail("string length limit")
            key?.append(decoded)
        }
    }

    private fun literal(expected: String) {
        if (!text.startsWith(expected, pos)) fail("invalid literal")
        pos += expected.length
    }

    private fun digits(numberStart: Int) {
        val start = pos
        while ((peek() ?: '\u0000') in '0'..'9') {
            pos++
            if (pos - numberStart > maxNumberLength) fail("number length limit")
        }
        if (start == pos) fail("expected digit")
    }

    private fun number() {
        val start = pos
        take('-')
        if (!take('0')) {
            if ((peek() ?: '\u0000') !in '1'..'9') fail("invalid integer")
            digits(start)
        }
        if (take('.')) digits(start)
        if (take('e') || take('E')) {
            if (!take('+')) take('-')
            digits(start)
        }
        if (pos - start > maxNumberLength) fail("number length limit")
    }
}
