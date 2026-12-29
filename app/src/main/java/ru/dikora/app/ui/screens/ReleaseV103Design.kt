package ru.dikora.app.ui.screens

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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.resolveDalveterSwissPresentation
import ru.dikora.app.ui.theme.dalveterSwissActionShape

/** One responsive identity; the established community masthead owns its own back route. */
@Composable
internal fun ReleaseV103Masthead() {
    val tokens = resolveDalveterSwissPresentation(MaterialTheme.colorScheme, LocalDalveterAppearanceSettings.current)
    BoxWithConstraints(Modifier.fillMaxWidth().background(tokens.canvas).statusBarsPadding()
        .testTag("v103-brand-masthead").padding(horizontal = 18.dp)) {
        val compact = maxWidth < 324.dp || LocalDensity.current.fontScale > 1.15f
        Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("DALVETER", fontSize = if (compact) 19.sp else 32.sp,
                    lineHeight = if (compact) 25.sp else 36.sp, fontWeight = FontWeight.Black, color = tokens.ink)
                Canvas(Modifier.size(if (compact) 26.dp else 43.dp, if (compact) 19.dp else 32.dp)) {
                    val mark = Path().apply {
                        moveTo(0f,size.height);lineTo(size.width*.25f,size.height*.33f)
                        lineTo(size.width*.39f,size.height*.55f);lineTo(size.width*.59f,0f)
                        lineTo(size.width,size.height);lineTo(size.width*.71f,size.height)
                        lineTo(size.width*.49f,size.height*.45f);lineTo(size.width*.36f,size.height*.68f)
                        lineTo(size.width*.26f,size.height*.49f);lineTo(size.width*.13f,size.height);close()
                    }
                    drawPath(mark,tokens.accent)
                }
            }
            if (!compact) Text("АУТДОР · ПУТЕШЕСТВИЯ", fontSize = 11.sp,
                lineHeight = 15.sp, letterSpacing = 0.8.sp, color = tokens.ink)
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(tokens.hairline))
        }
    }
}

/** Existing font families and accessibility scaling are retained; only hierarchy is unified. */
@Composable
internal fun ReleaseV103PageTheme(content: @Composable () -> Unit) {
    val t = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    val appearance = LocalDalveterAppearanceSettings.current
    val refined = if (appearance.basePalette == AppearanceBasePalette.SWISS && colors.background.luminance() > .5f)
        colors.copy(background = Color(0xFFF2F4F5), surface = Color.White,
            surfaceVariant = Color(0xFFE9EDF0), outlineVariant = Color(0xFFD8DDE1))
        else colors
    MaterialTheme(colorScheme = refined, typography = t.copy(
        headlineMedium = t.headlineMedium.copy(fontSize = 30.sp, lineHeight = 37.sp, fontWeight = FontWeight.ExtraBold),
        headlineSmall = t.headlineSmall.copy(fontSize = 26.sp, lineHeight = 33.sp, fontWeight = FontWeight.Bold),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.Bold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = t.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    ), content = content)
}

/** A real click target and shape shared by editorial actions, not a decorative fake button. */
@Composable
internal fun ReleaseV103PrimaryAction(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val tokens = resolveDalveterSwissPresentation(MaterialTheme.colorScheme, LocalDalveterAppearanceSettings.current)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val font = LocalDensity.current.fontScale
        Button(onClick = onClick, enabled = enabled, modifier = modifier.fillMaxWidth().heightIn(min = 56.dp),
            shape = dalveterSwissActionShape(maxWidth.value, font),
            colors = ButtonDefaults.buttonColors(containerColor = tokens.actionFill, contentColor = tokens.actionInk),
            contentPadding = PaddingValues(start = 16.dp, end = 20.dp, top = 10.dp, bottom = 10.dp)) {
            Text(label, Modifier.weight(1f), fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium)
            if (font <= 1.4f) {
                Spacer(Modifier.width(10.dp))
                Box(Modifier.size(32.dp).background(tokens.actionInk.copy(alpha = 0.16f), CircleShape),
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(19.dp))
                }
            }
        }
    }
}

/** Decorative direction cue; the containing species card owns the click and accessibility label. */
@Composable
internal fun ReleaseV103Chevron() {
    val tokens = resolveDalveterSwissPresentation(MaterialTheme.colorScheme, LocalDalveterAppearanceSettings.current)
    Box(Modifier.size(30.dp).background(tokens.selectionFill, CircleShape), contentAlignment = Alignment.Center) {
        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null,
            modifier = Modifier.size(19.dp), tint = tokens.selectionInk)
    }
}
