package ru.dikora.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.knowledge.KnowledgeArticle
import ru.dikora.app.ui.theme.DalveterRadius
import ru.dikora.app.ui.theme.DalveterSpacing
import ru.dikora.app.ui.theme.DalveterStroke
import ru.dikora.app.ui.theme.DikoraAssetImage
import ru.dikora.app.ui.theme.rememberDalveterSurfaces

internal const val V106_ICON_ASSET_ROOT = "images/dalveter/v106"
private const val V105_HERO_ASSET = "images/dalveter/v105/field-hero.webp"

/** Local original V106 layered-3D outdoor-tech icons (lossless RGBA WebP, zero network calls). */
@Composable
internal fun ReleaseV104RenderedIcon(name: String, modifier: Modifier = Modifier) {
    DikoraAssetImage(
        assetPath = "$V106_ICON_ASSET_ROOT/$name.webp",
        contentDescription = null,
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        maxEdge = 192,
    )
}

/**
 * V106 Weather Hero Card: strict two-zone editorial composition.
 * Readable forecast/status text is NEVER overlaid on top of busy landscape photography.
 * Preserves exact weather contract ("Источник прогноза не подключён") and keeps compact height
 * so the first news item remains visible above the fold on 390x844 dp.
 */
@Composable
internal fun ReleaseV104WeatherHero(onOpenWeather: (() -> Unit)?) {
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss
    val frame = RoundedCornerShape(DalveterRadius.hero)
    val topShape = RoundedCornerShape(topStart = DalveterRadius.hero, topEnd = DalveterRadius.hero)
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("release-v2-weather"),
        shape = frame,
        color = surfaces.cardElevated,
        shadowElevation = surfaces.raisedShadow,
        border = BorderStroke(DalveterStroke.hairline, tokens.hairline),
    ) {
        Column(Modifier.fillMaxWidth().testTag("v104-editorial-weather-hero")) {
            // Zone 1: Clean atmospheric landscape banner (illustration only, no forecast text on photo)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp)
                    .background(surfaces.cardSubtle),
            ) {
                DikoraAssetImage(
                    assetPath = V105_HERO_ASSET,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().testTag("v103-home-outdoor-photo"),
                    shape = topShape,
                    maxEdge = 1024,
                )
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xCC0D141B),
                ) {
                    Text(
                        text = "Иллюстрация · не прогноз",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFF0F4F8),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            // Zone 2: High-contrast solid surface for readable weather status
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = DalveterSpacing.md, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Погода",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = tokens.ink,
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = surfaces.statusFill,
                        border = BorderStroke(DalveterStroke.hairline, tokens.hairline),
                    ) {
                        Text(
                            text = "Нет источника",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.mutedInk,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
                Text(
                    text = "Источник прогноза не подключён",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.ink,
                    modifier = Modifier.testTag("release-v2-weather-status"),
                )
                Text(
                    text = "Температура, ветер, осадки: нет данных.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.mutedInk,
                )
            }
            onOpenWeather?.let { open ->
                HorizontalDivider(color = tokens.hairline, thickness = DalveterStroke.hairline)
                TextButton(
                    onClick = open,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v105-open-weather"),
                ) {
                    Text("Открыть погоду", fontWeight = FontWeight.SemiBold, color = tokens.accentText)
                }
            }
        }
    }
}

/** Clean, symmetrical expedition preparation card with V106 3D backpack icon and unified chevron. */
@Composable
internal fun ReleaseV104TripCard(onClick: () -> Unit) {
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss
    val fontScale = LocalDensity.current.fontScale
    val shape = RoundedCornerShape(DalveterRadius.card)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("v102-open-preparation"),
        shape = shape,
        color = surfaces.cardElevated,
        shadowElevation = surfaces.cardShadow,
        border = BorderStroke(DalveterStroke.hairline, tokens.hairline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = DalveterSpacing.md, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DalveterSpacing.sm),
        ) {
            if (fontScale <= 1.45f) {
                Surface(
                    modifier = Modifier.size(46.dp),
                    shape = RoundedCornerShape(DalveterRadius.iconWell),
                    color = surfaces.cardSubtle,
                    border = BorderStroke(DalveterStroke.hairline, tokens.hairline),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        ReleaseV104RenderedIcon("preparation", Modifier.size(38.dp))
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
            if (fontScale <= 1.45f) {
                ReleaseV103Chevron()
            }
        }
    }
}

/** Shared single-column presentation for the reviewed species lists at large text sizes. */
@Composable
internal fun ReferenceSpeciesRow(
    article: KnowledgeArticle,
    tag: String,
    regionalNotice: Boolean = false,
    onClick: () -> Unit,
) {
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss
    Surface(
        modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp)
            .clickable(role = Role.Button, onClick = onClick).testTag(tag),
        color = surfaces.cardElevated,
        shape = RoundedCornerShape(DalveterRadius.card),
        border = BorderStroke(DalveterStroke.hairline, tokens.hairline),
        shadowElevation = surfaces.cardShadow,
    ) {
        Row(
            Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val preview = Modifier.size(80.dp, 60.dp).testTag("v107-species-preview-${article.id}")
            val path = article.imageAssetPath
            if (path.isNullOrBlank()) {
                Box(preview.background(surfaces.cardSubtle, RoundedCornerShape(DalveterRadius.control)),
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Rounded.MenuBook, "Фото уточняется", tint = tokens.mutedInk)
                }
            } else {
                KnowledgeAssetImage(article.id, path, preview, contentScale = ContentScale.Crop)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(article.title, modifier = Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = tokens.ink)
                Text(article.category.label, modifier = Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = tokens.mutedInk)
                if (regionalNotice) {
                    Text("Региональная справка", style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold, color = tokens.accentText)
                }
            }
            if (LocalDensity.current.fontScale <= 1.3f) ReleaseV103Chevron()
        }
    }
}

/**
 * Symmetrical species catalog card with safe 4:3 photo aspect ratio, honest placeholder,
 * balanced 2-line title rhythm (Pocket Casts NetworkCard pattern), and zero clipped badges.
 * Real species photography stays strictly in the existing verified knowledge pipeline.
 */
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
        shadowElevation = surfaces.cardShadow,
        border = BorderStroke(DalveterStroke.contour, surfaces.cardContour),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .testTag("v107-species-preview-${article.id}")
                    .background(surfaces.cardSubtle),
                contentAlignment = Alignment.Center,
            ) {
                val asset = article.imageAssetPath?.takeIf { it.isNotBlank() }
                if (asset != null) {
                    KnowledgeAssetImage(article.id, asset, Modifier.fillMaxSize(), shape = androidx.compose.ui.graphics.RectangleShape, contentScale = ContentScale.Crop)
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(12.dp),
                    ) {
                        Surface(
                            modifier = Modifier.size(38.dp),
                            shape = CircleShape,
                            color = surfaces.cardElevated,
                            border = BorderStroke(DalveterStroke.hairline, tokens.hairline),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                    contentDescription = null,
                                    tint = tokens.mutedInk,
                                    modifier = Modifier.size(18.dp),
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
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = article.title,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = tokens.ink,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = article.category.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.mutedInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    ReleaseV103Chevron()
                }
                if (hasRegionalNotice) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = surfaces.accentSoft,
                        border = BorderStroke(DalveterStroke.hairline, surfaces.accentBorder),
                    ) {
                        Text(
                            text = "Региональные сведения",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.accentText,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
