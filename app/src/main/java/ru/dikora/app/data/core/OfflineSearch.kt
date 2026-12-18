package ru.dikora.app.data.core

// Pair mode only. A negative longitude must never match an eastern point by token stripping.
private const val DECIMAL = """[+-]?[0-9]{1,3}(?:[.,][0-9]{1,5})?"""
private const val DOT_NUMBER = """[+-]?[0-9]{1,3}(?:\.[0-9]{1,5})?"""
// Pasted Russian coordinates may contain non-breaking or narrow non-breaking spaces.
private const val SPACE = """[\s\p{Zs}]"""
private val pair = Regex("""^($DECIMAL)(?:$SPACE*;$SPACE*|$SPACE+)($DECIMAL)$""")
private val commaPair = Regex("""^($DOT_NUMBER)$SPACE*,$SPACE*($DOT_NUMBER)$""")

private fun parseLocation(raw: String): Pair<Double, Double>? {
    val value = raw.trim().replace('−', '-')
    val result = commaPair.matchEntire(value) ?: pair.matchEntire(value) ?: return null
    fun number(i: Int) = result.groupValues[i].replace(',', '.').toDouble()
    val lat = number(1)
    val lon = number(2)
    if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
    // +180 and -180 name the same meridian. Normalize both the indexed point and the query.
    val canonicalLon = when (lon) {
        180.0 -> -180.0
        0.0 -> 0.0
        else -> lon
    }
    return (if (lat == 0.0) 0.0 else lat) to canonicalLon
}

/** Built on an IO worker for one local snapshot. Deliberately excludes hidden notes. */
internal class OfflineIndex<T>(
    rows: List<T>,
    coordinates: ((T) -> String?)? = null,
    private val checkBuildActive: () -> Unit = {},
    fields: (T) -> Sequence<String>
) {
    init {
        // Even an empty snapshot should not let already-cancelled work proceed.
        checkBuildActive()
    }

    // Index creation can include every locally saved place. Check cancellation while
    // copying and deriving records so a refresh does not pin an IO worker on stale data.
    private val records = buildList {
        rows.forEachIndexed { index, row ->
            if (index % 64 == 0) checkBuildActive()
            add(row)
        }
    }
    private val positions = coordinates?.let { get ->
        records.mapIndexed { index, row ->
            if (index % 64 == 0) checkBuildActive()
            get(row)?.let(::parseLocation)
        }
    }
    private val tokens = records.mapIndexed { index, row ->
        if (index % 64 == 0) checkBuildActive()
        fields(row).mapIndexed { fieldIndex, field ->
            if (fieldIndex % 64 == 0) checkBuildActive()
            LocalTextQuery.normalize(field)
        }.filter(String::isNotEmpty).toList()
    }

    init {
        checkBuildActive()
    }

    fun search(query: String, checkActive: () -> Unit = {}): List<T> =
        searchWithMatchAllocation(query, ::BooleanArray, checkActive)

    internal fun searchWithMatchAllocation(
        query: String,
        allocate: (Int) -> BooleanArray,
        checkActive: () -> Unit = {}
    ): List<T> {
        checkActive()
        if (query.length > LocalTextQuery.MAX_LENGTH) return emptyList()
        if (query.isBlank()) return records
        val numeric = query.any { it.isDigit() } && query.none { it.isLetter() } &&
            query.trim().any { it in "+−-;," || it.isWhitespace() }
        if (numeric && positions == null) return emptyList()
        val point = if (numeric) parseLocation(query) ?: return emptyList() else null
        val matcher = LocalTextQuery(query)
        if (point == null && !matcher.valid) return emptyList()
        if (point != null) {
            return records.filterIndexed { index, _ ->
                if (index % 64 == 0) checkActive()
                positions?.get(index) == point
            }
        }
        val needle = LocalTextQuery.normalize(query)
        val buckets = List(4) { ArrayList<T>() }
        val matchState = if (records.isEmpty()) allocate else matcher.reuseMatchState(allocate)
        records.forEachIndexed { index, record ->
            if (index % 64 == 0) checkActive()
            val fields = tokens[index]
            if (matcher.matchesNormalizedUsing(fields.asSequence(), checkActive, matchState)) {
                buckets[offlineMatchRank(fields, needle, checkActive)].add(record)
            }
        }
        checkActive()
        return buckets.flatten()
    }
}

/** Rank accepted matches only. Lower is better; the best visible field wins. */
private fun offlineMatchRank(fields: List<String>, needle: String, checkActive: () -> Unit): Int {
    if (needle.isEmpty()) return 3
    var best = 3
    fields.forEachIndexed { index, field ->
        if (index % 64 == 0) checkActive()
        if (field == needle) return 0
        if (field.startsWith(needle)) {
            best = 1
        } else if (best > 2) {
            var offset = field.indexOf(needle, startIndex = 1)
            while (offset >= 0) {
                if (field[offset - 1] == ' ') {
                    best = 2
                    break
                }
                checkActive()
                offset = field.indexOf(needle, startIndex = offset + 1)
            }
        }
    }
    return best
}

internal data class OfflinePage<T>(val rows: List<T>, val total: Int, val number: Int, val count: Int) {
    val hasPrevious get() = number > 0
    val hasNext get() = number + 1 < count
}

internal fun <T> offlinePage(matches: List<T>, requested: Int, size: Int = 8): OfflinePage<T> {
    require(size in 1..50)
    if (matches.isEmpty()) return OfflinePage(emptyList(), 0, 0, 0)
    val last = matches.lastIndex / size
    val number = requested.coerceIn(0, last)
    val start = number * size
    val end = start + minOf(size, matches.size - start)
    return OfflinePage(matches.subList(start, end), matches.size, number, last + 1)
}
