package ru.dikora.app.data.core

/** Shared, deliberately conservative text heuristics. Not an anonymization guarantee. */
private const val DECIMAL = "[+-]?\\d{1,3}[.,]\\d{2,}"
private const val SEPARATOR = "(?:[\\s\\p{Z}]*[,;/][\\s\\p{Z}]*|[\\s\\p{Z}]+)"
private const val DMM = "\\d{1,3}°\\s*\\d{1,2}[.,]\\d+\\s*[′']"
private const val DMS = "\\d{1,3}°\\s*\\d{1,2}[′']\\s*\\d{1,2}(?:[.,]\\d+)?[″\"]?"
private const val LATITUDE = """(?:[NS]|[СсЮю]\.?[\s\p{Z}]*[Шш]\.?)"""
private const val LONGITUDE = """(?:[EW]|[ВвЗз]\.?[\s\p{Z}]*[Дд]\.?)"""
internal val sensitiveCoordinatePattern = Regex(
    "(?i)(?:$DMS\\s*$LATITUDE$SEPARATOR$DMS\\s*$LONGITUDE|" +
        "$DMM\\s*$LATITUDE$SEPARATOR$DMM\\s*$LONGITUDE|" +
        "$DECIMAL\\s*°?\\s*$LATITUDE$SEPARATOR$DECIMAL\\s*°?\\s*$LONGITUDE|" +
        """(?<!\d)$DECIMAL[\s\p{Z}]*°$SEPARATOR$DECIMAL[\s\p{Z}]*°|""" +
        "(?<!\\d)(?<!\\d\\.)$DECIMAL$SEPARATOR$DECIMAL(?!\\d|\\.\\d))"
)
private val emailPattern = Regex("[^\\s\\p{Z}@]+@[^\\s\\p{Z}@]+\\.[^\\s\\p{Z}@]+")
private val phonePattern = Regex("(?<!\\w)\\+?\\d[\\d\\p{Zs}\\s().-]{5,}\\d(?!\\w)")
private val datePattern = Regex("(?:\\d{4}-\\d{2}-\\d{2}|\\d{2}\\.\\d{2}\\.\\d{4})")
private fun isPhoneCandidate(value: String): Boolean = !datePattern.matches(value)

internal fun containsSensitiveContact(text: String): Boolean = emailPattern.containsMatchIn(text) ||
    phonePattern.findAll(text).any { isPhoneCandidate(it.value) }

internal fun redactSensitiveContacts(text: String): String = phonePattern.replace(
    emailPattern.replace(text, "[контакт скрыт]")
) { if (isPhoneCandidate(it.value)) "[контакт скрыт]" else it.value }

private const val LABEL = "пароль|password|токен|token|api[ _-]?key|ключ(?:[ \\t]+доступа)?"
// Quoted values can contain spaces and escaped quotes; an unclosed quote is masked to line end.
private const val VALUE = """(?:\[скрыто\]|"(?:\\.|[^"\\\r\n])*+"?|'(?:\\.|[^'\\\r\n])*+'?|[^\s,;]+)"""
private const val EXPLICIT_LABEL = "access[_ -]?token|refresh[_ -]?token|client[_ -]?secret|secret[_ -]?key|$LABEL"
private val explicitSecret = Regex("(?iu)(?<![\\p{L}\\p{N}_])($EXPLICIT_LABEL)(?![\\p{L}\\p{N}_])[\\s\\p{Z}]*[:=][\\s\\p{Z}]*$VALUE")
private val legacySecret = Regex("(?iu)(?<![\\p{L}\\p{N}_])($LABEL)(?![\\p{L}\\p{N}_])[\\s\\p{Z}]+$VALUE")
private val jsonSecret = Regex("""(?iu)"($EXPLICIT_LABEL)"\s*:\s*$VALUE""")
private val bearer = Regex("(?i)(?<![\\p{L}\\p{N}_])(Bearer)[\\s\\p{Z}]+(?:\\[скрыто\\]|[A-Za-z0-9._~+/-]+=*)")
// Recognize folded headers and quoted JSON header names. Preserve the label and scheme.
private val basic = Regex("(?i)(?<![\\p{L}\\p{N}_])((?:\"Authorization\"|Authorization)[\\s\\p{Z}]*:[\\s\\p{Z}]*\"?Basic)[\\s\\p{Z}]+(?:\\[скрыто\\]|[A-Za-z0-9+/]+={0,2})")
// Mask the complete userinfo field before contact redaction, including intranet hosts.
private val urlUserInfo = Regex("(?i)(\\bhttps?://)[^\\s\\p{Z}/?#@<>\"']+@")

// Query/fragment credentials use exact parameter names to avoid masking ordinary URL words.
// This is best-effort masking, not a URL sanitizer or an anonymization guarantee.
private val urlCredential = Regex("(?i)([?&#](?:api[_-]?key|x[_-]api[_-]key|access[_-]?token|refresh[_-]?token|token|key|password|client[_-]?secret|secret|signature|sig|x-amz-signature|x-goog-signature|code)=)[^&#\\s<>\"']+")
private val apiKeyHeader = Regex("(?i)(?<![\\p{L}\\p{N}_])((?:\"?x-api-key\"?)[\\s\\p{Z}]*:[\\s\\p{Z}]*)$VALUE")

internal fun containsExplicitSecret(text: String): Boolean =
    explicitSecret.containsMatchIn(text) || jsonSecret.containsMatchIn(text) || bearer.containsMatchIn(text) ||
        basic.containsMatchIn(text) || urlUserInfo.containsMatchIn(text) ||
        urlCredential.containsMatchIn(text) || apiKeyHeader.containsMatchIn(text)

internal fun redactSensitiveText(text: String, legacyLabels: Boolean = false): String {
    var result = urlUserInfo.replace(text) { "${it.groupValues[1]}[скрыто]@" }
    result = urlCredential.replace(result) { "${it.groupValues[1]}[скрыто]" }
    result = apiKeyHeader.replace(result) { "X-Api-Key: [скрыто]" }
    result = basic.replace(result) { "${it.groupValues[1]} [скрыто]" }
    result = bearer.replace(result) { "${it.groupValues[1]} [скрыто]" }
    result = jsonSecret.replace(result) { "\"${it.groupValues[1]}\": \"[скрыто]\"" }
    result = explicitSecret.replace(result) { "${it.groupValues[1]}: [скрыто]" }
    if (legacyLabels) result = legacySecret.replace(result) { "${it.groupValues[1]}: [скрыто]" }
    result = sensitiveCoordinatePattern.replace(result, "[координаты скрыты]")
    return redactSensitiveContacts(result)
}
