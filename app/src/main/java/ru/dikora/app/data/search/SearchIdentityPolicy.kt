package ru.dikora.app.data.search

/** Reject every occurrence of ambiguous identities, even if the duplicate would not match the query. */
internal fun <T> uniqueSearchRecords(rows: List<T>, id: (T) -> String,
    checkCancellation: () -> Unit = {}): Map<String, T> {
    val result = linkedMapOf<String, T>()
    val ambiguous = hashSetOf<String>()
    for (row in rows) {
        checkCancellation()
        val key = id(row)
        if (key.isBlank() || key in ambiguous) continue
        if (result.containsKey(key)) {
            result.remove(key)
            ambiguous.add(key)
        } else result[key] = row
    }
    return result
}

/** Resolve inverse links from every raw claim, not just valid owners. An ambiguous or
 * blank owner must not disappear before the inverse index is built. Duplicate references
 * from the same unambiguous owner are harmless. */
internal fun <T> uniqueSearchOwners(owners: List<T>, validOwners: Map<String, T>,
    ownerId: (T) -> String, targets: (T) -> Iterable<String>,
    checkCancellation: () -> Unit = {}): Map<String, T> {
    val claims = linkedMapOf<String, String?>()
    for (owner in owners) {
        checkCancellation()
        val id = ownerId(owner).takeIf { it.isNotBlank() && it in validOwners }
        for (target in targets(owner)) {
            checkCancellation()
            if (target.isBlank()) continue
            if (!claims.containsKey(target)) claims[target] = id
            else if (claims[target] != id) claims[target] = null
        }
    }
    return claims.mapNotNull { (target, id) -> id?.let(validOwners::get)?.let { target to it } }.toMap()
}
