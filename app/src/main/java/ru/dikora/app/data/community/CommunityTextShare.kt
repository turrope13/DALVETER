package ru.dikora.app.data.community

/** Only explicitly authored title and body are included; no linked records or media. */
fun communityTextShare(draft: CommunityDraft): String? {
    val title = draft.title.trim()
    val body = draft.body.trim()
    if (title.isEmpty() || body.isEmpty()) return null
    return "$title\n\n$body"
}

enum class ShareTextWarning { COORDINATES, CONTACT, LINK, CREDENTIAL }

internal val communityCoordinatePattern = ru.dikora.app.data.core.sensitiveCoordinatePattern
private val link = Regex("(?i)\\b(?:https?://|www\\.)")

internal fun communityDraftContainsCoordinates(draft: CommunityDraft): Boolean =
    communityCoordinatePattern.containsMatchIn(listOf(draft.title, draft.body, draft.tags.joinToString(" "), draft.region).joinToString(" "))

/** Heuristic warnings only, not a guarantee of anonymization. */
fun communityShareWarnings(text: String): Set<ShareTextWarning> = buildSet {
    if (communityCoordinatePattern.containsMatchIn(text)) add(ShareTextWarning.COORDINATES)
    if (ru.dikora.app.data.core.containsSensitiveContact(text)) add(ShareTextWarning.CONTACT)
    if (ru.dikora.app.data.core.containsExplicitSecret(text)) add(ShareTextWarning.CREDENTIAL)
    if (link.containsMatchIn(text)) add(ShareTextWarning.LINK)
}
