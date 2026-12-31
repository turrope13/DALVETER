package ru.dikora.app.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.appearance.AppearanceSettings
import kotlin.math.ceil

/**
 * DALVETER V106 — Editorial Outdoor-Tech Design System Tokens.
 * Built on a strict 4/8 dp spatial grid, unified corner geometry, dark-mode elevation drop
 * (hairline-first in dark theme, soft tactile lift in light theme), and full compatibility
 * with all 7 owner-defined V2 palettes.
 */
internal object DalveterSpacing {
    val xxs: Dp = 4.dp
    val xs: Dp = 8.dp
    val sm: Dp = 12.dp
    val md: Dp = 16.dp
    val lg: Dp = 20.dp
    val xl: Dp = 24.dp
    val xxl: Dp = 24.dp
    val screenHorizontal: Dp = 16.dp
    val sectionGap: Dp = 16.dp
    val cardPadding: Dp = 16.dp
}

internal object DalveterRadius {
    val chip: Dp = 10.dp
    val control: Dp = 14.dp
    val iconWell: Dp = 14.dp
    val card: Dp = 20.dp
    val hero: Dp = 20.dp
}

internal object DalveterStroke {
    val hairline: Dp = 1.dp
    val contour: Dp = 1.25.dp
    val active: Dp = 1.5.dp
    val accentRail: Dp = 3.dp
}

internal object DalveterElevation {
    val flat: Dp = 0.dp
    val card: Dp = 2.dp
    val raised: Dp = 4.dp
    val dock: Dp = 6.dp
}

@Immutable
internal data class DalveterSurfaceTokens(
    val swiss: DalveterSwissTokens,
    val isLight: Boolean,
    val canvas: Color,
    val cardElevated: Color,
    val cardSubtle: Color,
    val accentSoft: Color,
    val accentBorder: Color,
    val dockSurface: Color,
    val statusFill: Color,
    val cardShadow: Dp,
    val raisedShadow: Dp,
    val dockShadow: Dp,
) {
    val isDark: Boolean get() = !isLight
    val statusInk: Color get() = swiss.ink
    val cardContour: Color get() = lerp(swiss.hairline, swiss.ink, if (isLight) 0.10f else 0.16f)
}

@Composable
internal fun rememberDalveterSurfaces(
    colors: ColorScheme = MaterialTheme.colorScheme,
    appearance: AppearanceSettings = LocalDalveterAppearanceSettings.current,
): DalveterSurfaceTokens {
    val swiss = resolveDalveterSwissPresentation(colors, appearance)
    val isLight = colors.background.luminance() > 0.5f
    val canvas = colors.background
    val cardElevated = if (isLight) swiss.panel else lerp(swiss.panel, Color.White, 0.03f)
    val cardSubtle = if (isLight) lerp(swiss.panel, colors.surfaceVariant, 0.62f) else lerp(swiss.panel, Color.White, 0.07f)
    val accentSoft = swiss.accent.copy(alpha = if (isLight) 0.09f else 0.18f)
    val accentBorder = swiss.accent.copy(alpha = if (isLight) 0.24f else 0.42f)
    val dockSurface = if (isLight) swiss.panel else lerp(canvas, Color.White, 0.05f)
    val statusFill = if (isLight) lerp(colors.surfaceVariant, swiss.panel, 0.35f) else lerp(swiss.panel, Color.White, 0.09f)
    // Wikipedia Android pattern: drop shadow elevation to 0dp in dark mode, rely on tonal contrast + hairlines
    return DalveterSurfaceTokens(
        swiss = swiss,
        isLight = isLight,
        canvas = canvas,
        cardElevated = cardElevated,
        cardSubtle = cardSubtle,
        accentSoft = accentSoft,
        accentBorder = accentBorder,
        dockSurface = dockSurface,
        statusFill = statusFill,
        cardShadow = if (isLight) DalveterElevation.card else DalveterElevation.flat,
        raisedShadow = if (isLight) DalveterElevation.raised else DalveterElevation.flat,
        dockShadow = if (isLight) DalveterElevation.dock else DalveterElevation.flat,
    )
}

/**
 * Clean editorial container card with uniform 16 dp padding, subtle hairline outline,
 * and dark-mode elevation drop. Never forces a fixed height so 200% fontScale flows naturally.
 */
@Composable
internal fun DalveterEditorialCard(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    accentRailColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(DalveterSpacing.cardPadding),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val surfaces = rememberDalveterSurfaces()
    val shape = RoundedCornerShape(DalveterRadius.card)
    val baseModifier = if (onClick != null) {
        modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)
    } else {
        modifier.fillMaxWidth()
    }
    Surface(
        modifier = baseModifier,
        shape = shape,
        color = if (elevated) surfaces.cardElevated else surfaces.swiss.panel,
        shadowElevation = if (elevated) surfaces.raisedShadow else surfaces.cardShadow,
        border = BorderStroke(DalveterStroke.contour, surfaces.cardContour),
    ) {
        if (accentRailColor != null) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                Box(
                    Modifier
                        .width(DalveterStroke.accentRail)
                        .fillMaxHeight()
                        .background(accentRailColor),
                )
                Column(
                    modifier = Modifier.weight(1f).padding(contentPadding),
                    verticalArrangement = Arrangement.spacedBy(DalveterSpacing.xs),
                    content = content,
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth().padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(DalveterSpacing.xs),
                content = content,
            )
        }
    }
}

/**
 * Full-width vertical category card for the V106 Reference Hub (Animals, Fish, Ballistics).
 * Guarantees identical left/right margins, symmetric 64dp 3D icon medallion, crisp typography,
 * circular trailing arrow, subtle graphicsLayer press feedback, and >=48dp touch area.
 */
@Composable
internal fun DalveterCategoryStackCard(
    title: String,
    subtitle: String,
    iconAssetPath: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss
    val fontScale = LocalDensity.current.fontScale
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "category-card-press",
    )
    val shape = RoundedCornerShape(DalveterRadius.card)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 96.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            ),
        shape = shape,
        color = surfaces.cardElevated,
        shadowElevation = surfaces.raisedShadow,
        border = BorderStroke(
            if (pressed) DalveterStroke.active else DalveterStroke.contour,
            if (pressed) surfaces.accentBorder else surfaces.cardContour,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = DalveterSpacing.md, vertical = DalveterSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DalveterSpacing.md),
        ) {
            if (fontScale <= 1.75f) {
                val wellSize = if (fontScale > 1.35f) 56.dp else 68.dp
                val iconSize = if (fontScale > 1.35f) 48.dp else 58.dp
                Surface(
                    modifier = Modifier.size(wellSize),
                    shape = RoundedCornerShape(DalveterRadius.iconWell),
                    color = surfaces.cardSubtle,
                    border = BorderStroke(DalveterStroke.hairline, tokens.hairline),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        DikoraAssetImage(
                            assetPath = iconAssetPath,
                            contentDescription = null,
                            modifier = Modifier.size(iconSize).let {
                                if (iconAssetPath.endsWith("/animals.webp")) it.testTag("v144-art-$iconAssetPath") else it
                            },
                            shape = RoundedCornerShape(10.dp),
                            maxEdge = 192,
                        )
                    }
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(DalveterSpacing.xxs),
            ) {
                if (fontScale >= 1.5f) {
                    // Measure full wrapped text at the real user density before laying it out.
                    // A fractional paragraph bottom must not be rounded down by the container.
                    DalveterMeasuredCardText(title, MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), tokens.ink)
                    DalveterMeasuredCardText(subtitle, MaterialTheme.typography.bodyMedium, tokens.mutedInk)
                } else {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = tokens.ink,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.mutedInk,
                    )
                }
            }
            if (fontScale <= 1.55f) {
                Surface(
                    modifier = Modifier.size(36.dp),
                    shape = CircleShape,
                    color = surfaces.cardSubtle,
                    border = BorderStroke(DalveterStroke.hairline, tokens.hairline),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = tokens.ink,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Reserve the measured paragraph bounds at actual font scale, without reducing text size. */
@Composable
private fun DalveterMeasuredCardText(text: String, style: TextStyle, color: Color) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val widthPx = with(density) { maxWidth.roundToPx() }.coerceAtLeast(1)
        val measured = measurer.measure(
            AnnotatedString(text),
            style = style,
            constraints = Constraints(maxWidth = widthPx),
        )
        val lastBottom = if (measured.lineCount > 0) measured.getLineBottom(measured.lineCount - 1) else 0f
        val required = with(density) {
            ceil(maxOf(measured.size.height.toFloat(), measured.multiParagraph.height, lastBottom)).toInt().toDp()
        } + 2.dp
        Text(text = text, color = color, style = style, modifier = Modifier.fillMaxWidth().heightIn(min = required))
    }
}

/** Section heading row with optional trailing pill badge. Wraps cleanly on 320dp / 200% fontScale. */
@Composable
internal fun DalveterSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    badge: String? = null,
    subtitle: String? = null,
    accentBadge: Boolean = false,
) {
    val surfaces = rememberDalveterSurfaces()
    val fontScale = LocalDensity.current.fontScale
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (badge != null && fontScale >= 1.5f) {
            Text(
                text = title,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = surfaces.swiss.ink,
            )
            DalveterStatusChip(text = badge, accent = accentBadge)
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(DalveterSpacing.xs),
            ) {
                Text(
                    text = title,
                    modifier = Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = surfaces.swiss.ink,
                )
                if (badge != null) {
                    DalveterStatusChip(text = badge, accent = accentBadge)
                }
            }
        }
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = surfaces.swiss.mutedInk,
            )
        }
    }
}

/** Compact neutral or accent status pill with guaranteed readable contrast. */
@Composable
internal fun DalveterStatusChip(
    text: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
) {
    val surfaces = rememberDalveterSurfaces()
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(DalveterRadius.chip),
        color = if (accent) surfaces.accentSoft else surfaces.statusFill,
        border = BorderStroke(
            DalveterStroke.hairline,
            if (accent) surfaces.accentBorder else surfaces.swiss.hairline,
        ),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (accent) surfaces.swiss.accentText else surfaces.swiss.mutedInk,
        )
    }
}

/** Unified >=48dp back navigation button for sub-screens and Reference categories. */
@Composable
internal fun DalveterBackAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val surfaces = rememberDalveterSurfaces()
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(DalveterRadius.control),
        color = surfaces.cardElevated,
        shadowElevation = surfaces.cardShadow,
        border = BorderStroke(DalveterStroke.contour, surfaces.cardContour),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = null,
                tint = surfaces.swiss.ink,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = surfaces.swiss.ink,
            )
        }
    }
}

/** Unified rounded search bar with clear button and >=48dp touch height. */
@Composable
internal fun DalveterSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
) {
    val surfaces = rememberDalveterSurfaces()
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = surfaces.swiss.mutedInk) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = surfaces.swiss.mutedInk,
            )
        },
        trailingIcon = if (value.isNotEmpty()) {
            {
                IconButton(
                    onClick = { onValueChange("") },
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Очистить поиск",
                        tint = surfaces.swiss.mutedInk,
                    )
                }
            }
        } else null,
        singleLine = true,
        shape = RoundedCornerShape(DalveterRadius.control),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = surfaces.cardElevated,
            unfocusedContainerColor = surfaces.cardElevated,
            focusedBorderColor = surfaces.swiss.accent,
            unfocusedBorderColor = surfaces.swiss.hairline,
            focusedTextColor = surfaces.swiss.ink,
            unfocusedTextColor = surfaces.swiss.ink,
        ),
        modifier = modifier.fillMaxWidth().heightIn(min = 52.dp),
    )
}

/** Calm informational / empty-state / legal-disclaimer surface with soft neutral background. */
@Composable
internal fun DalveterNoticeCard(
    text: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    accent: Boolean = false,
) {
    val surfaces = rememberDalveterSurfaces()
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(DalveterRadius.control),
        color = if (accent) surfaces.accentSoft else surfaces.cardSubtle,
        border = BorderStroke(
            DalveterStroke.hairline,
            if (accent) surfaces.accentBorder else surfaces.cardContour,
        ),
        shadowElevation = surfaces.cardShadow,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (!title.isNullOrBlank()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (accent) surfaces.swiss.accentText else surfaces.swiss.ink,
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = if (accent) surfaces.swiss.accentText else surfaces.swiss.mutedInk,
            )
        }
    }
}

@Composable
internal fun DalveterSectionHeading(
    title: String,
    modifier: Modifier = Modifier,
    badge: String? = null,
    accentBadge: Boolean = false,
) {
    val surfaces = rememberDalveterSurfaces()
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            color = surfaces.swiss.ink,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (badge != null) {
            DalveterStatusChip(text = badge, accent = accentBadge)
        }
    }
}
