package ru.dikora.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.dikora.app.ui.theme.DikoraAssetImage
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.resolveDalveterSwissPresentation

internal data class ReleaseV2OfficialNews(
    val id: String,
    val publishedOn: String,
    val category: String,
    val title: String,
    val summary: String,
    val source: String,
    val url: String,
)

internal const val RELEASE_V2_NEWS_CHECKED = "2026-12-29"

/** Fixed editorial snapshot, not an exhaustive news feed or current legal determination. */
internal val releaseV2OfficialNews = listOf(
    ReleaseV2OfficialNews(
        "astrakhan-checks", "2026-12-24", "Охота · Астраханская область",
        "Проверка соблюдения правил охоты",
        "В Володарском районе прошли совместные проверки соблюдения правил охоты и документов. Это сообщение о контроле, а не новый нормативный акт.",
        "Росгвардия", "https://30.rosguard.gov.ru/News/Article/v-oxotnichix-ugodyax-volodarskogo-rajona-proshli-rejdy-rosgvardii-i-sluzhby-prirodopolzovaniya"
    ),
    ReleaseV2OfficialNews(
        "digital-atlas", "2026-12-23", "Рыбалка · Справочные сервисы",
        "Цифровые правила рыболовства",
        "Ведомство сообщило об оцифровке правил в 14 регионах. На 2027 год запланировано расширение ещё на 20 регионов; данные атласа не встроены в DALVETER.",
        "Росрыболовство", "https://fish.gov.ru/news/2026/12/23/itogi-goda-pochti-100-rossijskogo-vylova-fiksiruetsya-v-elektronnom-vide/"
    ),
    ReleaseV2OfficialNews(
        "far-east-rules", "2026-12-03", "Рыбалка · Дальний Восток",
        "Изменения правил рыболовства",
        "Ведомство сообщило об утверждённых изменениях, вступающих в силу поэтапно с 11 декабря 2026 года и 1 марта 2027 года. Перед выездом уточняйте действующий акт и конкретный водоём.",
        "Росрыболовство", "https://fish.gov.ru/news/2026/12/03/bolshe-vozmozhnostej-dlya-rybakov-pri-sohranenii-rybnyh-zapasov/"
    ),
    ReleaseV2OfficialNews(
        "hunt-legal-education", "2026-11-09", "Охота · Правовая справка",
        "Ответственность за незаконную охоту",
        "Прокуратура Татарстана опубликовала разъяснение законодательства об охотничьих ресурсах и ответственности за нарушения. Это разъяснение, а не полный перечень актуальных правил.",
        "Прокуратура Республики Татарстан", "https://epp.genproc.gov.ru/ru/proc_16/activity/legal-education/explain/e8716762/"
    ),
)

@Composable
internal fun ReleaseV2HomeScreen(
    onOpenWeather: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    openNewsUrl: ((String) -> Unit)? = null,
    onOpenPreparation: (() -> Unit)? = null,
) {
    val uriHandler = LocalUriHandler.current
    val tokens = resolveDalveterSwissPresentation(MaterialTheme.colorScheme, LocalDalveterAppearanceSettings.current)
    var openError by remember { mutableStateOf(false) }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("release-v2-home"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Главная", style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
        Surface(Modifier.fillMaxWidth().testTag("release-v2-weather"),
            shape = RoundedCornerShape(18.dp), color = tokens.panel, border = BorderStroke(1.dp, tokens.hairline), shadowElevation = 2.dp) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Погода", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Источник прогноза не подключён", style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.testTag("release-v2-weather-status"))
                Text("Температура, ветер, осадки: нет данных.", style = MaterialTheme.typography.bodyMedium)
                onOpenWeather?.let { open -> TextButton(onClick = open) { Text("Погодные записи") } }
            }
        }
        onOpenPreparation?.let { open ->
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
                color = tokens.panel, border = BorderStroke(1.dp, tokens.hairline), shadowElevation = 3.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DikoraAssetImage(assetPath = "images/dalveter/themes-v2/lake.webp", contentDescription = null,
                        modifier = Modifier.fillMaxWidth().height(108.dp).testTag("v103-home-outdoor-photo"),
                        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp), maxEdge = 384)
                    Text("Пейзаж · иллюстрация", Modifier.padding(horizontal = 12.dp),
                        style = MaterialTheme.typography.labelSmall, color = tokens.mutedInk)
                    ReleaseV103PrimaryAction("Подготовка к выезду", open,
                        Modifier.padding(horizontal = 10.dp, vertical = 6.dp).testTag("v102-open-preparation"))
                }
            }
        }
        Text("Новости и изменения", style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
        Text("Проверено ${RELEASE_V2_NEWS_CHECKED.split('-').reversed().joinToString(".")} · Встроенная подборка, не обновляется автоматически.",
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("release-v2-news-snapshot"))
        releaseV2OfficialNews.forEach { news ->
            Surface(Modifier.fillMaxWidth().testTag("release-v2-news-${news.id}"),
                shape = RoundedCornerShape(14.dp), color = tokens.panel, border = BorderStroke(1.dp, tokens.hairline), shadowElevation = 1.dp) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("${news.category} · ${news.publishedOn.split('-').reversed().joinToString(".")}",
                        style = MaterialTheme.typography.labelMedium, color = tokens.accentText)
                    Text(news.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(news.summary, style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = {
                        openError = runCatching { if (openNewsUrl != null) openNewsUrl(news.url) else uriHandler.openUri(news.url) }.isFailure
                    }, modifier = Modifier.heightIn(min = 48.dp).testTag("release-v2-news-${news.id}-source")) {
                        Text("${news.source}: открыть источник")
                    }
                }
            }
        }
        if (openError) Text("Не удалось открыть источник. Проверьте подключение к интернету.",
            color = MaterialTheme.colorScheme.error)
        Text("Проверяйте действующие нормативные акты и ограничения для выбранного региона.",
            style = MaterialTheme.typography.bodySmall)
    }
}
