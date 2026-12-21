package ru.dikora.app.data.ai

import java.util.Locale

internal data class FishingMethodsReference(val text: String, val sourceLines: String)

private val reviewedFishingMethods = FishingMethodsReference(
    text = "Спиннингом обычно забрасывают искусственную приманку и ведут её проводкой. " +
        "Поплавок удерживает насадку на выбранной глубине и показывает поклёвку. " +
        "На течении поплавочную оснастку также можно отпускать в проплыв.",
    sourceLines = "NYSDEC, Fishing Basics: https://dec.ny.gov/things-to-do/freshwater-fishing/learn-to-fish/tips-skills/basics\n" +
        "Take Me Fishing, Cast and Retrieve Fishing: https://www.takemefishing.org/how-to-fish/fishing-with-lures/cast-and-retrieve-fishing/",
)

// Define word characters explicitly; the default \b behavior differs between runtimes.
private val guideWord = Regex("""[\p{L}\p{M}\p{N}\p{Pc}\u200C\u200D]+""")
private val methodQuestion = Regex("""(?:разниц\p{L}*|отлич\p{L}*|сравн\p{L}*|чем|или)""")
private val spinning = Regex("""спиннинг\p{L}*""")
private val floatRig = Regex("""поплав\p{L}*""")
private val otherQuestion = Regex("""(?:запрет\p{L}*|разреш\p{L}*|браконьер\p{L}*|штраф\p{L}*|закон\p{L}*|охот\p{L}*|куп\p{L}*|цен\p{L}*)""")

/** One reviewed, non-personal guide topic; not a general intent router or factuality classifier. */
internal fun findFishingMethodsGuide(
    question: String,
    mode: AiMode,
    launch: AiLaunchContext,
    reference: FishingMethodsReference? = reviewedFishingMethods,
): AiAnswer? {
    if (mode !in setOf(AiMode.LOCAL, AiMode.KNOWLEDGE) || launch.module != null || launch.recordId != null) return null
    val normalized = question.lowercase(Locale.ROOT).replace('ё', 'е')
    val words = guideWord.findAll(normalized).map { it.value }.toList()
    val asksPrice = "дешевле" in words || words.asSequence().zipWithNext().any { (first, second) ->
        first == "сколько" && second == "стоит"
    }
    if (asksPrice || words.none(methodQuestion::matches) || words.none(spinning::matches) ||
        words.none(floatRig::matches) || words.any(otherQuestion::matches)) return null
    return AiAnswer(
        text = reference?.let { it.text + "\n\nИсточники:\n" + it.sourceLines }
            ?: "Проверенной справки по этому сравнению нет. Не буду угадывать.",
        sources = emptyList(),
        evidenceSummary = if (reference == null) "Офлайн-справка DALVETER. Тема не подтверждена источниками."
            else "Офлайн-справка DALVETER. Сравнение способов, не региональные правила рыбалки.",
        insufficientData = reference == null,
        nextActions = emptyList(),
        mode = mode,
        providerAttribution = AiProviderType.DETERMINISTIC_CORE,
    )
}
