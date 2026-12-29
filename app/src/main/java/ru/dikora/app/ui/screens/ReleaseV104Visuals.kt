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
import ru.dikora.app.ui.theme.DalveterElevation
import ru.dikora.app.ui.theme.DalveterRadius
import ru.dikora.app.ui.theme.DalveterStroke
import ru.dikora.app.ui.theme.DikoraAssetImage
import ru.dikora.app.ui.theme.rememberDalveterSurfaces

private const val V105_ASSET_ROOT = "images/dalveter/v105"

/** Local original studio-rendered 3-D outdoor-tech icons, not a font or network download. */
@Composable
internal fun ReleaseV104RenderedIcon(name: String, modifier: Modifier = Modifier) {
    DikoraAssetImage(
        assetPath = "$V105_ASSET_ROOT/$name.webp",
        contentDescription = null,
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        maxEdge = 192,
    )
}

@Composable
internal fun ReleaseV104WeatherHero(onOpenWeather: (() -> Unit)?) {
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss
    val frame = RoundedCornerShape(DalveterRadius.hero)
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("release-v2-weather"),
        shape = frame,
        color = tokens.panel,
        shadowElevation = DalveterElevation.raised,
        border = BorderStroke(DalveterStroke.hairline, tokens.hairline),
    ) {
        Column(Modifier.fillMaxWidth().testTag("v104-editorial-weather-hero")) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val compact = maxWidth < 300.dp || LocalDensity.current.fontScale > 1.3f
                if (compact) {
                    Column {
                        DikoraAssetImage(
                            assetPath = "$V105_ASSET_ROOT/field-hero.webp",
                            contentDescription = null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(96.dp)
                                .testTag("v103-home-outdoor-photo"),
                            shape = RoundedCornerShape(topStart = DalveterRadius.hero, topEnd = DalveterRadius.hero),
                            maxEdge = 1024,
                        )
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            WeatherStatusText(tokens.ink, tokens.mutedInk)
                            Text(
                                text = "Иллюстрация · не прогноз",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.mutedInk,
                            )
                        }
                    }
                } else {
                    Box(Modifier.fillMaxWidth().heightIn(min = 148.dp)) {
                        DikoraAssetImage(
                            assetPath = "$V105_ASSET_ROOT/field-hero.webp",
                            contentDescription = null,
                            modifier = Modifier.matchParentSize().testTag("v103-home-outdoor-photo"),
                            shape = frame,
                            maxEdge = 1024,
                        )
                        // Layered dual-stop editorial scrim preserving high-contrast readability on the left
                        Box(
                            Modifier
                                .matchParentSize()
                                .background(
                                    Brush.horizontalGradient(
                                        0f to Color(0xE60A131A),
                                        0.58f to Color(0xBD0D1821),
                                        0.85f to Color(0x520D1821),
                                        1f to Color(0x1A0D1821),
                                    ),
                                    frame,
                                ),
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth(0.84f)
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    Modifier
                                        .size(7.dp)
                                        .background(Color(0xFFFF6B72), CircleShape),
                                )
                                Text(
                                    text = "Иллюстрация · не прогноз",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFFE6EEF2),
                                    modifier = Modifier
                                        .background(Color(0x990A131A), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                            WeatherStatusText(Color.White, Color(0xFFDCE6EC))
                        }
                    }
                }
                onOpenWeather?.let { open ->
                    IconButton(
                        onClick = open,
                        modifier = Modifier.align(Alignment.TopEnd).padding(5.dp).size(48.dp)
                            .background(tokens.actionFill, CircleShape)
                            .testTag("v105-open-weather"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Открыть погоду", tint = tokens.actionInk)
                    }
                }
            }
        }
    }
}

@Composable
private fun WeatherStatusText(ink: Color, secondary: Color) {
    Text(
        text = "Погода",
        style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp),
        fontWeight = FontWeight.Black,
        color = ink,
    )
    Text(
        text = "Источник прогноза не подключён",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = ink,
        modifier = Modifier.testTag("release-v2-weather-status"),
    )
    Text(
        text = "Температура, ветер, осадки: нет данных.",
        style = MaterialTheme.typography.bodySmall,
        color = secondary,
    )
}

/** Compact, elevated expedition-gear command card with 3-D backpack emblem and tactile CTA arrow. */
@Composable
internal fun ReleaseV104TripCard(onClick: () -> Unit) {
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss
    val shape = RoundedCornerShape(DalveterRadius.card)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("v102-open-preparation"),
        shape = shape,
        color = surfaces.cardElevated,
        shadowElevation = DalveterElevation.card,
        border = BorderStroke(DalveterStroke.hairline, tokens.hairline),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .width(DalveterStroke.accentRail)
                    .fillMaxHeight()
                    .background(tokens.accent),
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (LocalDensity.current.fontScale <= 1.4f) {
                    Surface(
                        modifier = Modifier.size(48.dp),
                        shape = RoundedCornerShape(13.dp),
                        color = surfaces.cardSubtle,
                        border = BorderStroke(DalveterStroke.hairline, tokens.hairline),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            ReleaseV104RenderedIcon("preparation", Modifier.size(42.dp))
                        }
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Подготовка к выезду",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.ink,
                    )
                    Text(
                        text = "Список снаряжения · офлайн чек-лист",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.mutedInk,
                    )
                }
                if (LocalDensity.current.fontScale <= 1.4f) {
                    Box(
                        Modifier.size(34.dp).background(tokens.actionFill, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = tokens.actionInk,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Real article photography stays in the existing knowledge image pipeline. Never fabricate species photos. */
@Composable
internal fun ReleaseV104SpeciesPhotoCard(
    article: KnowledgeArticle,
    hasRegionalNotice: Boolean,
    onClick: () -> Unit,
) {
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss
    val shape = RoundedCornerShape(DalveterRadius.card)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("release-v1-species-" + article.id),
        shape = shape,
        color = surfaces.cardElevated,
        shadowElevation = DalveterElevation.card,
        border = BorderStroke(DalveterStroke.hairline, tokens.hairline),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(114.dp)
                    .background(surfaces.cardSubtle),
                contentAlignment = Alignment.Center,
            ) {
                val asset = article.imageAssetPath?.takeIf { it.isNotBlank() }
                if (asset != null) {
                    KnowledgeAssetImage(article.id, asset, Modifier.fillMaxSize())
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Surface(
                            modifier = Modifier.size(38.dp),
                            shape = CircleShape,
                            color = tokens.panel,
                            border = BorderStroke(DalveterStroke.hairline, tokens.hairline),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                    contentDescription = null,
                                    tint = tokens.mutedInk,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Text(
                            text = "Фото уточняется",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.mutedInk,
                        )
                    }
                }
            }
            Column(
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = article.title,
                    minLines = 2,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = tokens.ink,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        modifier = Modifier.weight(1f, fill = false),
                        shape = RoundedCornerShape(8.dp),
                        color = surfaces.statusFill,
                    ) {
                        Text(
                            text = article.category.label,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = tokens.mutedInk,
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    ReleaseV103Chevron()
                }
                if (hasRegionalNotice) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = surfaces.accentSoft,
                        border = BorderStroke(DalveterStroke.hairline, surfaces.accentBorder),
                    ) {
                        Text(
                            text = "Региональная справка",
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.accentText,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}
