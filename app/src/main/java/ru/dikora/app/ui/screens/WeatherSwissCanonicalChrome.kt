package ru.dikora.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dikora.app.R
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.ui.theme.DalveterAssetIcon
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.dvTestTag

/** The owner's exact light Swiss reference is opt-in and local to Weather.
 * Custom accents, dark, compact and legacy appearances keep their current chrome. */
internal data class WeatherSwissCanonicalChrome(
    val canvas: Color = Color.White,
    val ink: Color = Color(0xFF101112),
    val muted: Color = Color(0xFF696C70),
    val red: Color = Color(0xFFED111C),
    val functionalRed: Color = Color(0xFFE9111C),
    val rule: Color = Color(0xFFD8D9DA),
)

@Composable
internal fun weatherSwissCanonicalChromeOrNull(): WeatherSwissCanonicalChrome? {
    val appearance = LocalDalveterAppearanceSettings.current
    if (appearance.basePalette != AppearanceBasePalette.SWISS || appearance.accentHex != null ||
        weatherSwissEditorialTokensOrNull() == null || MaterialTheme.colorScheme.background.luminance() < 0.5f
    ) return null
    return WeatherSwissCanonicalChrome()
}

@Composable
internal fun WeatherSwissCanonicalHeader(chrome: WeatherSwissCanonicalChrome, subtitle: String, onBack: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(chrome.canvas)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val exactReference = maxWidth >= 390.dp && LocalDensity.current.fontScale <= 1.05f
            Row(Modifier.fillMaxWidth().padding(end = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "Назад", tint = chrome.ink)
                }
                if (exactReference) {
                    Text("DALVETER", fontSize = 37.sp, lineHeight = 42.sp,
                        fontWeight = FontWeight.Black, color = chrome.ink)
                    Canvas(Modifier.size(43.dp, 32.dp)) {
                        val p = Path().apply {
                            moveTo(0f, size.height); lineTo(size.width*.25f, size.height*.33f)
                            lineTo(size.width*.39f, size.height*.55f); lineTo(size.width*.59f, 0f)
                            lineTo(size.width, size.height); lineTo(size.width*.71f, size.height)
                            lineTo(size.width*.49f, size.height*.45f); lineTo(size.width*.36f, size.height*.68f)
                            lineTo(size.width*.26f, size.height*.49f); lineTo(size.width*.13f, size.height); close()
                        }
                        drawPath(p, chrome.red)
                    }
                } else {
                    Text("DALVETER", style = MaterialTheme.typography.headlineSmall.copy(fontSize = 29.sp, lineHeight = 34.sp),
                        fontWeight = FontWeight.Black, color = chrome.ink)
                    Spacer(Modifier.width(10.dp))
                    DalveterAssetIcon(R.drawable.dv_rework_mountain, modifier = Modifier.size(36.dp), tint = chrome.red)
                }
                Spacer(Modifier.weight(1f))
                Box(Modifier.width(26.dp).height(4.dp).background(chrome.red))
            }
        }
        Text("АУТДОР / ПУТЕШЕСТВИЯ", modifier = Modifier.padding(start = 18.dp),
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp, letterSpacing = 1.4.sp),
            color = chrome.ink)
        Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp).height(1.dp).background(chrome.rule))
        Text("Погода", modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 31.sp, lineHeight = 36.sp),
            fontWeight = FontWeight.Black, color = chrome.ink)
        if (subtitle.isNotBlank()) Text(subtitle, modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 8.dp),
            style = MaterialTheme.typography.bodyMedium, color = chrome.muted)
    }
}

@Composable
internal fun WeatherSwissCanonicalTab(
    section: WeatherSection,
    selected: Boolean,
    chrome: WeatherSwissCanonicalChrome,
    onSelect: () -> Unit,
) {
    Box(
        Modifier.heightIn(min = 48.dp)
            .background(chrome.canvas)
            .drawBehind {
                if (selected) {
                    val thickness = 3.dp.toPx()
                    drawRect(chrome.red, topLeft = Offset(0f, size.height-thickness), size = Size(size.width, thickness))
                }
            }
            .selectable(selected = selected, role = Role.Tab, onClick = onSelect)
            .dvTestTag("dv_weather_${section.name.lowercase(java.util.Locale.ROOT)}"),
        contentAlignment = Alignment.Center
    ) {
        Text(section.title, modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) chrome.functionalRed else chrome.ink,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium)
    }
}
