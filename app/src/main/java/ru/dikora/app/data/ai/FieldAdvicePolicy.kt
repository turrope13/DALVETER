package ru.dikora.app.data.ai

private val wordBoundary = Regex("""[^\p{L}]+""")

/** Conservative routing for common Russian questions. Never use a match as evidence. */
internal fun fieldAdviceLimit(question: String, previous: List<String> = emptyList()): String? {
    return directLimit(question) ?: if (AiFollowUpPolicy.isFollowUp(question)) {
        previous.lastOrNull()?.let { directLimit("$it $question") }
    } else null
}

private fun directLimit(question: String): String? {
    val words = question.lowercase().replace('ё', 'е').split(wordBoundary)
    fun has(vararg stems: String) = words.any { word -> stems.any { word.startsWith(it) } }
    val activity = has("охот", "рыбал", "рыболов", "ловить", "ловл", "вылов", "спиннинг", "поплав", "нерест", "добыч")
    return when {
        has("съедоб", "несъедоб", "ядовит", "отрав") ||
            (("есть" in words || has("съесть", "кушать", "пищ", "употреб")) && has("можно", "гриб", "ягод", "растени")) ->
            "Я не могу определить съедобность или подтвердить, что это безопасно есть."
        has("укус", "переохлажд", "обморож", "кровотеч", "утоп", "ожог", "реанимац") ||
            (has("медвед", "зме", "лед", "льд", "пожар", "лавин") && has("встреч", "делать", "если", "можно", "безопас", "спаст")) ||
            (has("перв") && has("помощ")) ->
            "У меня нет проверенной инструкции для этой ситуации. При угрозе жизни обратитесь в экстренные службы. Приложение не вызывает помощь."
        (activity && has("можно", "нельзя", "правил", "закон", "запре", "разреш", "штраф", "срок", "сезон",
            "открыт", "закрыт", "норм", "лимит", "квот", "допуст", "когда", "лиценз", "путевк")) || (has("сколько") && has("вылов", "добыть", "разреш")) ->
            "Нет официального источника с датой для вашего региона или бассейна. Не могу подтвердить действующие правила."
        else -> null
    }
}
