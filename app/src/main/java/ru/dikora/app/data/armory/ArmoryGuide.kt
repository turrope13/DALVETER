package ru.dikora.app.data.armory

import java.util.Locale

internal enum class ArmoryGuideTopic(val label: String) {
    ALL("Все"), SAFETY("Безопасность"), DOCUMENTS("Документы"), PRIVACY("Конфиденциальность"), EDUCATION("Обучение")
}
internal data class ArmoryGuideArticle(val id: String, val topic: ArmoryGuideTopic, val title: String, val text: String, val source: String? = null)
internal val armoryGuide = listOf(
    ArmoryGuideArticle("access", ArmoryGuideTopic.SAFETY, "Исключение доступа посторонних",
        "Не допускайте доступа детей и посторонних к оружию и патронам. Проверяйте, что место хранения закрыто, а ключи и коды недоступны посторонним. Сверяйте требования с действующими официальными правилами.",
        "https://rosguard.gov.ru/page/index/oruzhejnaya-gramotnost"),
    ArmoryGuideArticle("storage", ArmoryGuideTopic.SAFETY, "Безопасное хранение",
        "Ответственность за безопасное хранение несёт владелец. Проверяйте состояние запирающего устройства и следуйте официальным требованиям. При сомнениях обращайтесь в уполномоченный орган.",
        "https://36.rosguard.gov.ru/Page/Index/pravila-xraneniya-nosheniya-i-transportirovki-oruzhiya"),
    ArmoryGuideArticle("emergency", ArmoryGuideTopic.SAFETY, "Нештатная ситуация",
        "При обнаружении неизвестного оружия или подозрительного предмета не трогайте его. Отойдите в безопасное место, не допускайте приближения окружающих и сообщите экстренным службам. В России единый номер — 112.",
        "https://mchs.gov.ru/"),
    ArmoryGuideArticle("official", ArmoryGuideTopic.DOCUMENTS, "Официальная сверка документов",
        "Личные даты в DALVETER не являются государственными сведениями. Проверяйте записи в официальных сервисах и обращайтесь в подразделение Росгвардии, если сведения расходятся.",
        "https://fpko.rosguard.gov.ru/"),
    ArmoryGuideArticle("law", ArmoryGuideTopic.DOCUMENTS, "Актуальность требований",
        "Нормативные требования могут меняться. Проверяйте действующую редакцию федеральных и региональных актов. Приложение не определяет автоматически право на владение или охоту.",
        "https://pravo.gov.ru/"),
    ArmoryGuideArticle("records", ArmoryGuideTopic.PRIVACY, "Минимум личных данных",
        "В текущей версии ARMORY хранит только типы документов, даты и технические идентификаторы. Не добавляйте чувствительные данные в общие заметки или публичные сообщения."),
    ArmoryGuideArticle("password", ArmoryGuideTopic.PRIVACY, "Резервная копия",
        "Используйте длинный уникальный пароль. Храните его отдельно от зашифрованного файла. Перед удалением приложения убедитесь, что резервная копия записана и пароль доступен."),
    ArmoryGuideArticle("physics", ArmoryGuideTopic.EDUCATION, "Что изучает баллистика",
        "Баллистика — область механики, изучающая движение тел и взаимодействие с окружающей средой. В образовательных задачах важно различать идеализированную модель и реальные наблюдения. Модели имеют ограниченную область применимости."),
    ArmoryGuideArticle("uncertainty", ArmoryGuideTopic.EDUCATION, "Модель и измерение",
        "Измерения имеют погрешность, а математические модели содержат допущения. Точное число на экране не доказывает точность результата. Проверяйте источники и не используйте учебные модели для принятия решений о безопасности.")
)
internal fun searchArmoryGuide(query: String, topic: ArmoryGuideTopic): List<ArmoryGuideArticle> {
    if (query.length > 120) return emptyList()
    fun normalized(text: String) = text.lowercase(Locale.ROOT).replace('ё','е')
    val words = normalized(query).trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return armoryGuide.filter { article ->
        (topic == ArmoryGuideTopic.ALL || topic == article.topic) &&
            words.all { it in normalized(article.title + " " + article.text + " " + article.topic.label) }
    }
}

internal enum class ArmorySafetyCheck(val label: String) {
    ACCESS("Дети и посторонние не имеют доступа"),
    STORAGE("Запирающее устройство исправно"),
    KEYS("Ключи и коды защищены от посторонних"),
    DOCUMENTS("Сведения сверены с официальными документами"),
    EMERGENCY("Известны контакты уполномоченных и экстренных служб")
}
internal fun armorySafetyReview(checked: Set<ArmorySafetyCheck>): Pair<Int, Int> =
    ArmorySafetyCheck.entries.count { it in checked } to ArmorySafetyCheck.entries.size
