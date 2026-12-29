package ru.dikora.app.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.appearance.AppearanceSettings

/**
 * DALVETER V105 — Unified Outdoor-Tech Swiss Editorial Design System.
 * Single source of truth for spacing, radii, strokes, elevations, and semantic surfaces
 * across all light/dark and custom appearance themes.
 */
internal object DalveterSpacing {
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 20.dp
    val xxl: Dp = 24.dp
}

internal object DalveterRadius {
    val chip: Dp = 10.dp
    val control: Dp = 14.dp
    val card: Dp = 18.dp
    val hero: Dp = 22.dp
}

internal object DalveterStroke {
    val hairline: Dp = 1.dp
    val active: Dp = 1.5.dp
    val accentRail: Dp = 3.dp
}

internal object DalveterElevation {
    val flat: Dp = 0.dp
    val card: Dp = 2.dp
    val raised: Dp = 4.dp
    val dock: Dp = 6.dp
}

internal data class DalveterSurfaceTokens(
    val swiss: DalveterSwissTokens,
    val isDark: Boolean,
    val cardSubtle: Color,
    val cardElevated: Color,
    val accentSoft: Color,
    val accentBorder: Color,
    val statusFill: Color,
    val statusInk: Color,
    val dockSurface: Color,
)

@Composable
internal fun rememberDalveterSurfaces(
    colors: ColorScheme = MaterialTheme.colorScheme,
    appearance: AppearanceSettings = LocalDalveterAppearanceSettings.current,
): DalveterSurfaceTokens {
    val swiss = resolveDalveterSwissPresentation(colors, appearance)
    val isDark = swiss.canvas.luminance() < 0.5f
    val cardSubtle = if (isDark) {
        colors.surfaceVariant.copy(alpha = 0.65f).compositeOver(swiss.panel)
    } else {
        swiss.ink.copy(alpha = 0.04f).compositeOver(swiss.panel)
    }
    val cardElevated = if (isDark) {
        Color.White.copy(alpha = 0.04f).compositeOver(swiss.panel)
    } else {
        swiss.panel
    }
    val accentSoft = swiss.accent.copy(alpha = if (isDark) 0.18f else 0.09f).compositeOver(swiss.panel)
    val accentBorder = swiss.accent.copy(alpha = if (isDark) 0.45f else 0.28f).compositeOver(swiss.panel)
    val statusFill = if (isDark) {
        Color.White.copy(alpha = 0.08f).compositeOver(swiss.panel)
    } else {
        swiss.ink.copy(alpha = 0.06f).compositeOver(swiss.panel)
    }
    val statusInk = swiss.ink
    return DalveterSurfaceTokens(
        swiss = swiss,
        isDark = isDark,
        cardSubtle = cardSubtle,
        cardElevated = cardElevated,
        accentSoft = accentSoft,
        accentBorder = accentBorder,
        statusFill = statusFill,
        statusInk = statusInk,
        dockSurface = swiss.panel,
    )
}

@Composable
internal fun DalveterStatusChip(
    text: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
) {
    val surfaces = rememberDalveterSurfaces()
    val bg = if (accent) surfaces.accentSoft else surfaces.statusFill
    val fg = if (accent) surfaces.swiss.accentText else surfaces.statusInk
    val borderColor = if (accent) surfaces.accentBorder else surfaces.swiss.hairline
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(DalveterRadius.chip),
        color = bg,
        border = BorderStroke(DalveterStroke.hairline, borderColor),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = fg,
        )
    }
}

@Composable
internal fun DalveterEditorialCard(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    accentRailColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val surfaces = rememberDalveterSurfaces()
    val shape = RoundedCornerShape(DalveterRadius.card)
    val cardModifier = if (onClick != null) {
        modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)
    } else {
        modifier.fillMaxWidth()
    }
    Surface(
        modifier = cardModifier,
        shape = shape,
        color = if (elevated) surfaces.cardElevated else surfaces.swiss.panel,
        shadowElevation = if (elevated) DalveterElevation.raised else DalveterElevation.card,
        border = BorderStroke(DalveterStroke.hairline, surfaces.swiss.hairline),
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
                    Modifier.weight(1f).padding(DalveterSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(DalveterSpacing.sm),
                    content = content,
                )
            }
        } else {
            Column(
                Modifier.fillMaxWidth().padding(DalveterSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(DalveterSpacing.sm),
                content = content,
            )
        }
    }
}

@Composable
internal fun DalveterNoticeCard(
    text: String,
    modifier: Modifier = Modifier,
    title: String? = null,
) {
    val surfaces = rememberDalveterSurfaces()
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(DalveterRadius.control),
        color = surfaces.cardSubtle,
        border = BorderStroke(DalveterStroke.hairline, surfaces.swiss.hairline),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = surfaces.swiss.mutedInk,
                modifier = Modifier.padding(top = 2.dp).size(18.dp),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                if (title != null) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = surfaces.swiss.ink,
                    )
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    color = surfaces.swiss.mutedInk,
                )
            }
        }
    }
}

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
        label = { Text(label) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = surfaces.swiss.mutedInk,
                modifier = Modifier.size(20.dp),
            )
        },
        singleLine = true,
        shape = RoundedCornerShape(DalveterRadius.control),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = surfaces.swiss.panel,
            unfocusedContainerColor = surfaces.swiss.panel,
            focusedBorderColor = surfaces.swiss.accent,
            unfocusedBorderColor = surfaces.swiss.hairline,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}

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
        color = surfaces.swiss.panel,
        border = BorderStroke(DalveterStroke.hairline, surfaces.swiss.hairline),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                Modifier
                    .size(26.dp)
                    .background(surfaces.accentSoft, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = null,
                    tint = surfaces.swiss.accentText,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = surfaces.swiss.ink,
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
