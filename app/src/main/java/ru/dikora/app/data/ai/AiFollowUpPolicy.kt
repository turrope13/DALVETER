package ru.dikora.app.data.ai

import java.util.Locale

/** Only explicit references/continuation phrases can inherit a nearby user turn.
 * Do not interpret arbitrary substrings (e.g. «тихо», «карта») as pronouns. */
internal object AiFollowUpPolicy {
    private val separator = Regex("[^\\p{L}\\p{N}]+")
    private val references = setOf("нее", "него", "них", "туда", "там", "тогда", "этом", "ней", "нем", "его", "ее", "их", "они", "это")
    private val continuations = setOf("подробнее", "продолжай", "дальше", "почему", "еще")
    private fun words(text: String): List<String> = java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFC).lowercase(Locale.ROOT).replace('ё', 'е').split(separator).filter(String::isNotBlank)
    fun isFollowUp(text: String): Boolean {
        if (text.length > 150) return false
        val tokens = words(text)
        if (isReset(tokens)) return false
        return tokens.isNotEmpty() && (tokens.any { it in references } ||
            (tokens.size <= 4 && tokens.first() in continuations) ||
            (tokens.size <= 4 && tokens.first() in setOf("покажи", "расскажи", "объясни") && tokens.drop(1).any { it in continuations }) ||
            (tokens.size <= 4 && tokens.first() in setOf("а", "и") && tokens.drop(1).any { it in continuations || it in references || it == "что" }))
    }
    // A reset is not a new topic to inherit on the next turn either.
    private fun isReset(tokens: List<String>): Boolean {
        val command = tokens.dropWhile { it == "пожалуйста" }
        if (command.firstOrNull() in setOf("забудь", "забудьте", "отмена", "стоп")) return true
        if (command.firstOrNull() == "хватит" && (command.size == 1 ||
                command.drop(1).take(2) in listOf(listOf("об", "этом"), listOf("на", "этом")))) return true
        if (command.take(2) in listOf(listOf("новая", "тема"), listOf("другая", "тема"),
                listOf("не", "учитывай"), listOf("не", "продолжай"), listOf("сменим", "тему"),
                listOf("сменить", "тему"), listOf("начнем", "заново"), listOf("начни", "заново"))) return true
        if (command.take(3) == listOf("не", "об", "этом")) return true
        return command.take(2) in listOf(listOf("не", "надо"), listOf("не", "нужно")) &&
            (command.size == 2 || command.drop(2).take(2) in listOf(listOf("об", "этом"), listOf("это")))
    }

    fun hasObjectReference(text: String): Boolean = words(text).zipWithNext().any { (preposition, pronoun) ->
        preposition in setOf("для", "на", "к", "про", "о") && pronoun in setOf("нее", "него", "них", "ней", "нем")
    }
    /** Use only the immediate prior user turn, never concatenate an entire old conversation. */
    fun previousTopic(current: String, history: List<String>): String? {
        if (!isFollowUp(current)) return null
        val last = history.lastOrNull()?.trim() ?: return null
        if (last.isBlank() || last.equals(current.trim(), ignoreCase = true) || isFollowUp(last) || isReset(words(last))) return null
        return sanitizeAiText(last, 256).takeIf { it.isNotBlank() }
    }
}
