package ru.dikora.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.dikora.app.ui.theme.DalveterEditorialCard
import ru.dikora.app.ui.theme.DalveterNoticeCard
import ru.dikora.app.ui.theme.DalveterRadius
import ru.dikora.app.ui.theme.DalveterSpacing
import ru.dikora.app.ui.theme.DalveterStatusChip
import ru.dikora.app.ui.theme.DalveterStroke
import ru.dikora.app.ui.theme.rememberDalveterSurfaces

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
        "Росгвардия", "https://30.rosguard.gov.ru/News/Article/v-oxotnichix-ugodyax-volodarskogo-rajona-proshli-rejdy-rosgvardii-i-sluzhby-prirodopolzovaniya",
    ),
    ReleaseV2OfficialNews(
        "digital-atlas", "2026-12-23", "Рыбалка · Справочные сервисы",
        "Цифровые правила рыболовства",
        "Ведомство сообщило об оцифровке правил в 14 регионах. На 2027 год запланировано расширение ещё на 20 регионов; данные атласа не встроены в DALVETER.",
        "Росрыболовство", "https://fish.gov.ru/news/2026/12/23/itogi-goda-pochti-100-rossijskogo-vylova-fiksiruetsya-v-elektronnom-vide/",
    ),
    ReleaseV2OfficialNews(
        "far-east-rules", "2026-12-03", "Рыбалка · Дальний Восток",
        "Изменения правил рыболовства",
        "Ведомство сообщило об утверждённых изменениях, вступающих в силу поэтапно с 11 декабря 2026 года и 1 марта 2027 года. Перед выездом уточняйте действующий акт и конкретный водоём.",
        "Росрыболовство", "https://fish.gov.ru/news/2026/12/03/bolshe-vozmozhnostej-dlya-rybakov-pri-sohranenii-rybnyh-zapasov/",
    ),
    ReleaseV2OfficialNews(
        "hunt-legal-education", "2026-11-09", "Охота · Правовая справка",
        "Ответственность за незаконную охоту",
        "Прокуратура Татарстана опубликовала разъяснение законодательства об охотничьих ресурсах и ответственности за нарушения. Это разъяснение, а не полный перечень актуальных правил.",
        "Прокуратура Республики Татарстан", "https://epp.genproc.gov.ru/ru/proc_16/activity/legal-education/explain/e8716762/",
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
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss
    var openError by remember { mutableStateOf(false) }

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = DalveterSpacing.lg, vertical = DalveterSpacing.sm)
            .testTag("release-v2-home"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Главная",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = tokens.ink,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            DalveterStatusChip(text = "Офлайн-режим")
        }

        ReleaseV104WeatherHero(onOpenWeather)

        onOpenPreparation?.let { open -> ReleaseV104TripCard(open) }

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Новости и изменения",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = tokens.ink,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                DalveterStatusChip(text = "${releaseV2OfficialNews.size} записи", accent = true)
            }
            Text(
                text = "Проверено ${RELEASE_V2_NEWS_CHECKED.split('-').reversed().joinToString(".")} · Встроенная подборка, не обновляется автоматически.",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.mutedInk,
                modifier = Modifier.testTag("release-v2-news-snapshot"),
            )
        }

        releaseV2OfficialNews.forEachIndexed { index, news ->
            DalveterEditorialCard(
                modifier = Modifier.testTag("release-v2-news-${news.id}"),
                elevated = index == 0,
                accentRailColor = if (index == 0) tokens.accent else null,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "${news.category} · ${news.publishedOn.split('-').reversed().joinToString(".")}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.accentText,
                        modifier = Modifier.weight(1f),
                    )
                }
                Text(
                    text = news.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = tokens.ink,
                )
                Text(
                    text = news.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.mutedInk,
                )
                Surface(
                    shape = RoundedCornerShape(DalveterRadius.control),
                    color = surfaces.cardSubtle,
                    border = BorderStroke(DalveterStroke.hairline, tokens.hairline),
                ) {
                    TextButton(
                        onClick = {
                            openError = runCatching {
                                if (openNewsUrl != null) openNewsUrl(news.url) else uriHandler.openUri(news.url)
                            }.isFailure
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("release-v2-news-${news.id}-source"),
                    ) {
                        Text(
                            text = "${news.source}: открыть источник",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.accentText,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = tokens.accentText,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        if (openError) {
            Text(
                text = "Не удалось открыть источник. Проверьте подключение к интернету.",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        DalveterNoticeCard(
            text = "Проверяйте действующие нормативные акты и ограничения для выбранного региона.",
        )
        Spacer(Modifier.height(DalveterSpacing.xs))
    }
}
