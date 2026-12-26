package ru.dikora.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.resolveDalveterSwissPresentation

/** Native editorial masthead, separate from the existing overview and navigation state. */
@Composable
internal fun SwissHomeMasthead(onOpenMenu: () -> Unit, onOpenOverview: () -> Unit) {
    val tokens = resolveDalveterSwissPresentation(MaterialTheme.colorScheme, LocalDalveterAppearanceSettings.current)
    BoxWithConstraints(Modifier.fillMaxWidth().background(tokens.canvas).testTag("home-header-chrome")) {
        val compact = maxWidth < 390.dp || LocalDensity.current.fontScale > 1.05f
        val reference=LocalHomeSwissExactReference.current && !compact
        Column(Modifier.fillMaxWidth().testTag("home-swiss-masthead").padding(horizontal = 16.dp, vertical = if(reference)17.dp else 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)) {
            if (compact) {
                Text("DALVETER", Modifier.fillMaxWidth().testTag("home-header-title"),
                    fontSize = 28.sp, lineHeight = 32.sp, fontWeight = FontWeight.Black, color = tokens.ink)
                Text("АУТДОР · ПУТЕШЕСТВИЯ · МАРШРУТЫ", fontSize = 11.sp, lineHeight = 15.sp, color = tokens.ink)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    SwissMastheadActions(onOpenMenu, onOpenOverview, tokens.iconInk, tokens.accent)
                }
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("DALVETER", Modifier.testTag("home-header-title"),
                        fontSize = if(reference)37.sp else 32.sp, lineHeight = if(reference)42.sp else 36.sp, fontWeight = FontWeight.Black, color = tokens.ink)
                    Canvas(Modifier.size(43.dp, 32.dp).testTag("home-swiss-brand-mark")) {
                        val p = Path().apply {
                            moveTo(0f, size.height); lineTo(size.width*.25f, size.height*.33f)
                            lineTo(size.width*.39f, size.height*.55f); lineTo(size.width*.59f, 0f)
                            lineTo(size.width, size.height); lineTo(size.width*.71f, size.height)
                            lineTo(size.width*.49f, size.height*.45f); lineTo(size.width*.36f, size.height*.68f)
                            lineTo(size.width*.26f, size.height*.49f); lineTo(size.width*.13f, size.height); close()
                        }
                        drawPath(p, tokens.accent)
                    }
                    Spacer(Modifier.weight(1f))
                    SwissMastheadActions(onOpenMenu, onOpenOverview, tokens.iconInk, tokens.accent)
                }
                Text("АУТДОР · ПУТЕШЕСТВИЯ · МАРШРУТЫ", fontSize = 11.sp,
                    lineHeight = 15.sp, letterSpacing = 0.8.sp, color = tokens.ink)
            }
        }
    }
}

@Composable
private fun SwissMastheadActions(
    onOpenMenu: () -> Unit, onOpenOverview: () -> Unit,
    ink: androidx.compose.ui.graphics.Color, accent: androidx.compose.ui.graphics.Color,
) {
    IconButton(onClick = onOpenOverview, modifier = Modifier.size(48.dp).testTag("home-header-overview")) {
        Icon(Icons.Outlined.Notifications, contentDescription = "Уведомления и обзор", tint = ink, modifier = Modifier.size(22.dp))
    }
    IconButton(onClick = onOpenMenu, modifier = Modifier.size(48.dp).testTag("home-header-menu")
        .semantics { contentDescription = "Открыть меню" }) {
        Box(Modifier.size(31.dp, 4.dp).background(accent))
    }
}
