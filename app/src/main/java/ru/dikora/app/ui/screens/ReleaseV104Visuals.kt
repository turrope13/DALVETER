package ru.dikora.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dikora.app.data.knowledge.KnowledgeArticle
import ru.dikora.app.ui.theme.DikoraAssetImage
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.resolveDalveterSwissPresentation

private const val V104_ASSET_ROOT = "images/dalveter/v104"

/** Local original Blender-rendered objects, not a font or network download. */
@Composable
internal fun ReleaseV104RenderedIcon(name: String, modifier: Modifier = Modifier) {
    DikoraAssetImage(assetPath = "$V104_ASSET_ROOT/$name.webp", contentDescription = null,
        modifier = modifier, shape = RoundedCornerShape(5.dp), maxEdge = 192)
}

@Composable
internal fun ReleaseV104WeatherHero(onOpenWeather: (() -> Unit)?) {
    val tokens = resolveDalveterSwissPresentation(MaterialTheme.colorScheme, LocalDalveterAppearanceSettings.current)
    val frame = RoundedCornerShape(20.dp)
    Surface(Modifier.fillMaxWidth().testTag("release-v2-weather"),
        shape = frame, color = tokens.panel, shadowElevation = 4.dp) {
        Column(Modifier.fillMaxWidth().testTag("v104-editorial-weather-hero")) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val compact = maxWidth < 300.dp || LocalDensity.current.fontScale > 1.3f
                if (compact) {
                    Column {
                        DikoraAssetImage("$V104_ASSET_ROOT/field-hero.webp", contentDescription = null,
                            modifier = Modifier.fillMaxWidth().height(100.dp).testTag("v103-home-outdoor-photo"),
                            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp), maxEdge = 1024)
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            WeatherStatusText(tokens.ink, tokens.mutedInk)
                            Text("Иллюстрация · не прогноз", style = MaterialTheme.typography.labelSmall, color = tokens.mutedInk)
                        }
                    }
                } else {
                    Box(Modifier.fillMaxWidth().heightIn(min = 154.dp)) {
                        DikoraAssetImage("$V104_ASSET_ROOT/field-hero.webp", contentDescription = null,
                            modifier = Modifier.matchParentSize().testTag("v103-home-outdoor-photo"),
                            shape = frame, maxEdge = 1024)
                        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
                            0f to Color(0xD90C161D), .70f to Color(0x900C161D), 1f to Color(0x220C161D)), frame))
                        Column(Modifier.fillMaxWidth(.78f).padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            WeatherStatusText(Color.White, Color(0xFFF0F4F5))
                            Text("Иллюстрация · не прогноз", style = MaterialTheme.typography.labelSmall,
                                color = Color.White, modifier = Modifier.background(Color(0xCC0B151B),
                                    RoundedCornerShape(6.dp)).padding(horizontal = 7.dp, vertical = 3.dp))
                        }
                    }
                }
            }
            onOpenWeather?.let { open -> TextButton(onClick = open,
                modifier = Modifier.heightIn(min = 48.dp)) { Text("Погодные записи") } }
        }
    }
}

@Composable
private fun WeatherStatusText(ink: Color, secondary: Color) {
    Text("Погода", style = MaterialTheme.typography.headlineSmall.copy(fontSize = 25.sp),
        fontWeight = FontWeight.Black, color = ink)
    Text("Источник прогноза не подключён", style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold, color = ink, modifier = Modifier.testTag("release-v2-weather-status"))
    Text("Температура, ветер, осадки: нет данных.", style = MaterialTheme.typography.bodySmall, color = secondary)
}

/** A compact, fully clickable card with a real 3-D backpack rather than another large photo banner. */
@Composable
internal fun ReleaseV104TripCard(onClick: () -> Unit) {
    val tokens = resolveDalveterSwissPresentation(MaterialTheme.colorScheme, LocalDalveterAppearanceSettings.current)
    Surface(Modifier.fillMaxWidth().heightIn(min = 66.dp)
        .clickable(role = Role.Button, onClick = onClick).testTag("v102-open-preparation"),
        shape = RoundedCornerShape(18.dp), color = tokens.panel, shadowElevation = 3.dp,
        border = BorderStroke(1.dp, tokens.hairline)) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (LocalDensity.current.fontScale <= 1.4f) {
                Box(Modifier.size(52.dp).background(tokens.canvas, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center) {
                    ReleaseV104RenderedIcon("preparation", Modifier.size(49.dp))
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Подготовка к выезду", style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold, color = tokens.ink)
                Text("Список снаряжения", style = MaterialTheme.typography.bodySmall, color = tokens.mutedInk)
            }
            if (LocalDensity.current.fontScale <= 1.4f) {
                Box(Modifier.size(34.dp).background(tokens.actionFill, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = tokens.actionInk, modifier = Modifier.size(21.dp))
                }
            }
        }
    }
}

/** Real article photography stays in the existing knowledge image pipeline. Never fabricate species photos. */
@Composable
internal fun ReleaseV104SpeciesPhotoCard(article: KnowledgeArticle, hasRegionalNotice: Boolean, onClick: () -> Unit) {
    val tokens = resolveDalveterSwissPresentation(MaterialTheme.colorScheme, LocalDalveterAppearanceSettings.current)
    Surface(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)
        .testTag("release-v1-species-" + article.id), shape = RoundedCornerShape(17.dp),
        color = tokens.panel, shadowElevation = 3.dp, border = BorderStroke(1.dp, tokens.hairline)) {
        Column {
            Box(Modifier.fillMaxWidth().height(102.dp).background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center) {
                val asset = article.imageAssetPath?.takeIf { it.isNotBlank() }
                if (asset != null) KnowledgeAssetImage(article.id, asset, Modifier.fillMaxSize())
                else Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.MenuBook, null, tint = tokens.mutedInk, modifier = Modifier.size(26.dp))
                    Text("Фото уточняется", style = MaterialTheme.typography.labelSmall, color = tokens.mutedInk)
                }
            }
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(article.title, minLines = 2, style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold, color = tokens.ink)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(article.category.label, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium,
                        color = tokens.mutedInk)
                    ReleaseV103Chevron()
                }
                if (hasRegionalNotice) Text("Региональная справка", style = MaterialTheme.typography.labelMedium,
                    color = tokens.accentText, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
