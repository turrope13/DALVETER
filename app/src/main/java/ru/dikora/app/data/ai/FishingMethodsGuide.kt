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

private val methodQuestion = Regex("\\b(разниц\\p{L}*|отлич\\p{L}*|сравн\\p{L}*|чем|или)\\b")
private val spinning = Regex("\\bспиннинг\\p{L}*\\b")
private val floatRig = Regex("\\bпоплав\\p{L}*\\b")
private val otherQuestion = Regex("\\b(запрет\\p{L}*|разреш\\p{L}*|браконьер\\p{L}*|штраф\\p{L}*|закон\\p{L}*|охот\\p{L}*|куп\\p{L}*|цен\\p{L}*)\\b")

/** One reviewed, non-personal guide topic; not a general intent router or factuality classifier. */
internal fun findFishingMethodsGuide(
    question: String,
    mode: AiMode,
    launch: AiLaunchContext,
    reference: FishingMethodsReference? = reviewedFishingMethods,
): AiAnswer? {
    if (mode !in setOf(AiMode.LOCAL, AiMode.KNOWLEDGE) || launch.module != null || launch.recordId != null) return null
    val normalized = question.lowercase(Locale.ROOT).replace('ё', 'е')
    if (!methodQuestion.containsMatchIn(normalized) || !spinning.containsMatchIn(normalized) ||
        !floatRig.containsMatchIn(normalized) || otherQuestion.containsMatchIn(normalized)) return null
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
