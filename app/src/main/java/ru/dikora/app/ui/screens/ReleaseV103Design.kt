package ru.dikora.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.ui.theme.DalveterElevation
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.dalveterSwissActionShape
import ru.dikora.app.ui.theme.rememberDalveterSurfaces
import ru.dikora.app.ui.theme.resolveDalveterSwissPresentation

/** One responsive Swiss Alpine identity; the established community masthead owns its own back route. */
@Composable
internal fun ReleaseV103Masthead() {
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("v103-brand-masthead"),
        color = tokens.panel,
        shadowElevation = DalveterElevation.flat,
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp),
        ) {
            val compact = maxWidth < 324.dp || LocalDensity.current.fontScale > 1.15f
            Column(Modifier.fillMaxWidth().padding(top = if (compact) 6.dp else 7.dp, bottom = 0.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "DALVETER",
                        fontSize = if (compact) 19.sp else 28.sp,
                        lineHeight = if (compact) 24.sp else 32.sp,
                        letterSpacing = if (compact) 0.4.sp else 0.8.sp,
                        fontWeight = FontWeight.Black,
                        color = tokens.ink,
                    )
                    Canvas(Modifier.size(if (compact) 24.dp else 38.dp, if (compact) 18.dp else 28.dp)) {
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
                    if (!compact) {
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "АУТДОР · ПУТЕШЕСТВИЯ",
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            letterSpacing = 1.1.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.mutedInk,
                        )
                    }
                }
                Spacer(Modifier.height(if (compact) 5.dp else 7.dp))
                // Precision Swiss alpine dual-tone baseline rule
                Row(Modifier.fillMaxWidth().height(1.5.dp)) {
                    Box(Modifier.width(34.dp).fillMaxHeight().background(tokens.accent))
                    Box(Modifier.weight(1f).fillMaxHeight().background(tokens.hairline))
                }
            }
        }
    }
}

/** Existing font families and accessibility scaling are retained; only surface ladder & hierarchy are unified. */
@Composable
internal fun ReleaseV103PageTheme(content: @Composable () -> Unit) {
    val t = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    val appearance = LocalDalveterAppearanceSettings.current
    val isLight = colors.background.luminance() > 0.5f
    val refined = when {
        appearance.basePalette == AppearanceBasePalette.SWISS && isLight -> colors.copy(
            background = Color(0xFFF3F5F7),
            surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFE7ECF0),
            outlineVariant = Color(0xFFD4DBE1),
        )
        appearance.basePalette == AppearanceBasePalette.SWISS && !isLight -> colors.copy(
            background = Color(0xFF101418),
            surface = Color(0xFF181E24),
            surfaceVariant = Color(0xFF222A32),
            outlineVariant = Color(0xFF313B46),
        )
        else -> colors
    }
    MaterialTheme(
        colorScheme = refined,
        typography = t.copy(
            headlineMedium = t.headlineMedium.copy(fontSize = 28.sp, lineHeight = 35.sp, fontWeight = FontWeight.ExtraBold),
            headlineSmall = t.headlineSmall.copy(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold),
            titleLarge = t.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
            titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            labelLarge = t.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        ),
        content = content,
    )
}

/** A real click target and signature angled shape shared by editorial primary actions. */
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
            modifier = modifier.fillMaxWidth().heightIn(min = 54.dp),
            shape = dalveterSwissActionShape(maxWidth.value, font),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp, pressedElevation = 0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = tokens.actionFill,
                contentColor = tokens.actionInk,
                disabledContainerColor = tokens.hairline,
                disabledContentColor = tokens.mutedInk,
            ),
            contentPadding = PaddingValues(start = 18.dp, end = 22.dp, top = 10.dp, bottom = 10.dp),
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
                        .size(32.dp)
                        .background(tokens.actionInk.copy(alpha = 0.18f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

/** Decorative direction cue; the containing species or directory card owns the click and accessibility label. */
@Composable
internal fun ReleaseV103Chevron() {
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss
    Surface(
        modifier = Modifier.size(30.dp),
        shape = CircleShape,
        color = surfaces.accentSoft,
        border = BorderStroke(1.dp, surfaces.accentBorder),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = tokens.accentText,
            )
        }
    }
}
