package ru.dikora.app.data.ai

private val wordBoundary = Regex("""[^\p{L}]+""")
private val distressWordBoundary = Regex("""[^\p{L}\p{M}\p{N}\p{Pc}]+""")
private const val emergencyRefusal = "У меня нет проверенной инструкции для этой ситуации. При угрозе жизни обратитесь в экстренные службы. Приложение не вызывает помощь."

/** Conservative routing for common Russian questions. Never use a match as evidence. */
internal fun fieldAdviceLimit(question: String, previous: List<String> = emptyList()): String? {
    return directLimit(question) ?: if (AiFollowUpPolicy.isFollowUp(question)) {
        previous.lastOrNull()?.let { prior ->
            // A standalone distress call must stay local when the user explicitly follows it up.
            directLimit(if (explicitDistress(prior)) prior else "$prior $question")
        }
    } else null
}

/** A small, conservative gate for explicit distress, not for button/feature names. */
private fun explicitDistress(question: String): Boolean {
    val words = question.lowercase().replace('ё', 'е').split(distressWordBoundary).filter(String::isNotBlank)
    val signal = setOf("sos", "сос")
    val dottedSignal = words.take(3) == listOf("s", "o", "s") || words.take(3) == listOf("с", "о", "с")
    val signalInput = if (dottedSignal) listOf("sos") + words.drop(3) else words
    // The repository redacts coordinates before this policy runs; this marker is not a new topic.
    val coordinateWords = if (question.contains("[координаты скрыты]")) setOf("координаты", "скрыты") else emptySet()
    val signalWords = signal + setOf("помогите", "помоги", "помощь", "нужна", "срочно", "спасите", "пожалуйста") + coordinateWords
    if (signalInput.any { it in signal } && signalInput.all { it in signalWords }) return true

    val interfaceAreas = setOf("меню", "настройках", "интерфейсе", "коде")
    // Do not suppress a separate real distress statement merely because it also mentions a menu.
    fun lostInInterface(index: Int) = words.getOrNull(index + 1) == "в" &&
        words.getOrNull(index + 2) in interfaceAreas
    if (words.indices.any { words[it] in setOf("заблудился", "заблудилась", "заблудились") && !lostInInterface(it) }) return true

    // "Потерялся сигнал GPS" describes equipment, not a missing person.
    val lost = setOf("потерялся", "потерялась", "потерялись")
    return words.indices.any { words[it] in lost && words.getOrNull(it - 1) in setOf("я", "мы") && !lostInInterface(it) } ||
        words.windowed(3).any { (a, b, c) ->
            a in lost && b in setOf("в", "на") && c in setOf("лесу", "тайге", "горах", "походе", "болоте", "тропе", "маршруте")
        }
}

private fun directLimit(question: String): String? {
    val words = question.lowercase().replace('ё', 'е').split(wordBoundary)
    fun has(vararg stems: String) = words.any { word -> stems.any { word.startsWith(it) } }
    val activity = has("охот", "рыбал", "рыболов", "ловить", "ловл", "вылов", "спиннинг", "поплав", "нерест", "добыч")
    return when {
        explicitDistress(question) -> emergencyRefusal
        has("съедоб", "несъедоб", "ядовит", "отрав") ||
            (("есть" in words || has("съесть", "кушать", "пищ", "употреб")) && has("можно", "гриб", "ягод", "растени")) ->
            "Я не могу определить съедобность или подтвердить, что это безопасно есть."
        has("укус", "переохлажд", "обморож", "кровотеч", "утоп", "ожог", "реанимац") ||
            (has("медвед", "зме", "лед", "льд", "пожар", "лавин") && has("встреч", "делать", "если", "можно", "безопас", "спаст")) ||
            (has("перв") && has("помощ")) ->
            emergencyRefusal
        (activity && has("можно", "нельзя", "правил", "закон", "запре", "разреш", "штраф", "срок", "сезон",
            "открыт", "закрыт", "норм", "лимит", "квот", "допуст", "когда", "лиценз", "путевк")) || (has("сколько") && has("вылов", "добыть", "разреш")) ->
            "Нет официального источника с датой для вашего региона или бассейна. Не могу подтвердить действующие правила."
        else -> null
    }
}
