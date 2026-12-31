package ru.dikora.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.ui.theme.DalveterElevation
import ru.dikora.app.ui.theme.DalveterSpacing
import ru.dikora.app.ui.theme.DalveterStroke
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.dalveterSwissActionShape
import ru.dikora.app.ui.theme.rememberDalveterSurfaces
import ru.dikora.app.ui.theme.resolveDalveterSwissPresentation

/**
 * V106 responsive Swiss Outdoor-Tech masthead.
 * Guarantees zero overlap between wordmark, alpine emblem, and tagline on 320..412dp and 100..200% fontScale.
 */
@Composable
internal fun ReleaseV103Masthead(denseWeather: Boolean = false) {
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss
    val reference = LocalDalveterAppearanceSettings.current.basePalette in
        setOf(AppearanceBasePalette.NEUTRAL, AppearanceBasePalette.SWISS)
    val mastheadColor = if (reference && surfaces.isLight) Color(0xFFFAF1E9) else tokens.panel
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("v103-brand-masthead"),
        color = mastheadColor,
        shadowElevation = DalveterElevation.flat,
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = DalveterSpacing.screenHorizontal),
        ) {
            val fontScale = LocalDensity.current.fontScale
            val compact = maxWidth < 340.dp || fontScale > 1.15f
            val weatherTight = denseWeather && reference && !compact
            val showTagline = !reference && maxWidth >= 376.dp && fontScale <= 1.05f
            Column(Modifier.fillMaxWidth().padding(top = if (weatherTight) 4.dp else if (compact) 8.dp else 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "DALVETER",
                        fontSize = if (weatherTight) 22.sp else if (compact) 20.sp else if (reference) 27.sp else 24.sp,
                        lineHeight = if (weatherTight) 27.sp else if (compact) 26.sp else if (reference) 33.sp else 30.sp,
                        letterSpacing = if (compact) 0.5.sp else 0.9.sp,
                        fontWeight = FontWeight.Black,
                        color = tokens.ink,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Canvas(Modifier.size(if (weatherTight) 25.dp else if (compact) 22.dp else if (reference) 31.dp else 28.dp, if (weatherTight) 18.dp else if (compact) 16.dp else if (reference) 22.dp else 20.dp)) {
                        val mark = Path().apply {
                            moveTo(0f, size.height)
                            lineTo(size.width * .25f, size.height * .33f)
                            lineTo(size.width * .39f, size.height * .55f)
                            lineTo(size.width * .59f, 0f)
                            lineTo(size.width, size.height)
                            lineTo(size.width * .71f, size.height)
                            lineTo(size.width * .49f, size.height * .45f)
                            lineTo(size.width * .36f, size.height * .68f)
                            lineTo(size.width * .26f, size.height * .49f)
                            lineTo(size.width * .13f, size.height)
                            close()
                        }
                        drawPath(mark, tokens.accent)
                    }
                    if (showTagline) {
                        Spacer(Modifier.weight(1f).widthIn(min = 12.dp))
                        Text(
                            text = "ПОЛЕВОЙ АТЛАС",
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            letterSpacing = 1.2.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.mutedInk,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                        )
                    }
                }
                Spacer(Modifier.height(if (weatherTight) 5.dp else if (compact) 7.dp else 9.dp))
                if (reference) {
                    Box(Modifier.width(36.dp).height(3.dp).background(tokens.accent, RoundedCornerShape(2.dp)))
                } else Row(Modifier.fillMaxWidth().height(DalveterStroke.hairline)) {
                    Box(Modifier.width(36.dp).fillMaxHeight().background(tokens.accent))
                    Box(Modifier.weight(1f).fillMaxHeight().background(tokens.hairline))
                }
            }
        }
    }
}

/**
 * V106 Editorial Outdoor-Tech surface & typography ladder.
 * Explicit sp line-heights + LineHeightStyle prevent Cyrillic line collisions at 200% fontScale,
 * while preserving all 7 owner palettes and system font scaling.
 */
@Composable
internal fun ReleaseV103PageTheme(content: @Composable () -> Unit) {
    val t = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    val appearance = LocalDalveterAppearanceSettings.current
    val isLight = colors.background.luminance() > 0.5f
    val refined = when {
        appearance.basePalette == AppearanceBasePalette.SWISS && isLight -> colors.copy(
            background = Color(0xFFF4F6F8),
            surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFEAEFF3),
            outlineVariant = Color(0xFFD6DDE4),
        )
        appearance.basePalette == AppearanceBasePalette.SWISS && !isLight -> colors.copy(
            background = Color(0xFF0F1317),
            surface = Color(0xFF171D23),
            surfaceVariant = Color(0xFF212932),
            outlineVariant = Color(0xFF2E3843),
        )
        else -> colors
    }
    val lhs = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Proportional,
        trim = LineHeightStyle.Trim.None,
    )
    MaterialTheme(
        colorScheme = refined,
        typography = t.copy(
            headlineMedium = t.headlineMedium.copy(
                fontSize = 26.sp, lineHeight = 34.sp, fontWeight = FontWeight.ExtraBold, lineHeightStyle = lhs,
            ),
            headlineSmall = t.headlineSmall.copy(
                fontSize = 22.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold, lineHeightStyle = lhs,
            ),
            titleLarge = t.titleLarge.copy(
                fontSize = 18.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold, lineHeightStyle = lhs,
            ),
            titleMedium = t.titleMedium.copy(
                fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, lineHeightStyle = lhs,
            ),
            bodyMedium = t.bodyMedium.copy(
                fontSize = 14.sp, lineHeight = 21.sp, lineHeightStyle = lhs,
            ),
            bodySmall = t.bodySmall.copy(
                fontSize = 13.sp, lineHeight = 19.sp, lineHeightStyle = lhs,
            ),
            labelLarge = t.labelLarge.copy(
                fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold, lineHeightStyle = lhs,
            ),
            labelMedium = t.labelMedium.copy(
                fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, lineHeightStyle = lhs,
            ),
            labelSmall = t.labelSmall.copy(
                fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium, lineHeightStyle = lhs,
            ),
        ),
        content = content,
    )
}

/** Primary tactile action button with >=52dp touch target and accessible contrast. */
@Composable
internal fun ReleaseV103PrimaryAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val tokens = resolveDalveterSwissPresentation(MaterialTheme.colorScheme, LocalDalveterAppearanceSettings.current)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val font = LocalDensity.current.fontScale
        Button(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier.fillMaxWidth().heightIn(min = 52.dp),
            shape = dalveterSwissActionShape(maxWidth.value, font),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 1.dp, pressedElevation = 0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = tokens.actionFill,
                contentColor = tokens.actionInk,
                disabledContainerColor = tokens.hairline,
                disabledContentColor = tokens.mutedInk,
            ),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        ) {
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
            )
            if (font <= 1.4f) {
                Spacer(Modifier.width(10.dp))
                Box(
                    Modifier
                        .size(30.dp)
                        .background(tokens.actionInk.copy(alpha = 0.16f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
        }
    }
}

/** Unified circular trailing direction cue used across cards and directory rows. */
@Composable
internal fun ReleaseV103Chevron() {
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss
    Surface(
        modifier = Modifier.size(32.dp),
        shape = CircleShape,
        color = surfaces.cardSubtle,
        border = BorderStroke(DalveterStroke.hairline, tokens.hairline),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = tokens.ink,
            )
        }
    }
}
