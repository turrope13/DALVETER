package ru.dikora.app.data.core

import java.text.Normalizer
import java.util.Locale

private val separators = Regex("[^\\p{L}\\p{N}\\p{M}]+")

/** A bounded, read-only local query. Each term must occur in the same record,
 * but terms may occur in different fields and in any order. */
internal class LocalTextQuery(raw: String) {
    private val normalized = if (raw.length <= MAX_LENGTH) normalize(raw) else ""
    internal val valid = raw.length <= MAX_LENGTH && (raw.isBlank() || normalized.isNotEmpty())
    private val terms = normalized.split(' ').filter(String::isNotEmpty).distinct()
    internal val matchesAll: Boolean get() = valid && terms.isEmpty()
    fun matches(fields: Sequence<String>): Boolean = matchesNormalized(fields.map(::normalize))

    /** For a short-lived in-memory index; inputs must have been normalized with normalize. */
    internal fun matchesNormalized(fields: Sequence<String>, checkActive: () -> Unit = {}): Boolean =
        matchesNormalizedUsing(fields, checkActive, ::BooleanArray)

    /** Allocate at most once for this scan. The provider belongs to one query invocation. */
    internal fun reuseMatchState(allocate: (Int) -> BooleanArray): (Int) -> BooleanArray {
        if (terms.size <= 1) return allocate
        val matched = allocate(terms.size)
        return { matched.apply { fill(false) } }
    }

    internal fun matchesNormalizedUsing(
        fields: Sequence<String>,
        checkActive: () -> Unit,
        matchState: (Int) -> BooleanArray
    ): Boolean {
        if (!valid) return false
        if (terms.isEmpty()) return true
        // Common one-term queries do not allocate a per-row set.
        if (terms.size == 1) {
            for (field in fields) {
                checkActive()
                if (field.contains(terms[0])) return true
            }
            return false
        }
        val matched = matchState(terms.size)
        var remaining = terms.size
        for (field in fields) {
            checkActive()
            for (i in terms.indices) {
                if (!matched[i] && field.contains(terms[i])) {
                    matched[i] = true
                    if (--remaining == 0) return true
                }
            }
        }
        return false
    }
    companion object {
        const val MAX_LENGTH = 256
        internal fun normalize(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFC)
            .lowercase(Locale.ROOT).replace('ё', 'е').replace(separators, " ").trim()
    }
}
