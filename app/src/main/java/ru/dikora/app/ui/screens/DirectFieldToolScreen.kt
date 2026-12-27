package ru.dikora.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.dikora.app.data.PlaceLoadResult
import ru.dikora.app.data.PlaceRepository
import ru.dikora.app.data.map.weatherMapPlaces
import ru.dikora.app.data.weather.WeatherLocation
import ru.dikora.app.ui.theme.DalveterVisualGrammar
import ru.dikora.app.ui.theme.DalveterSwissTokens
import ru.dikora.app.ui.theme.DikoraAssetImage
import ru.dikora.app.ui.theme.DikoraModuleHeader
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.LocalDalveterVisualGrammar
import ru.dikora.app.ui.theme.dvTestTag
import ru.dikora.app.ui.theme.resolveDalveterSwissPresentation
import java.util.Locale

/** Direct, local field calculation screens. No GPS, network, or repository mutation. */
@Composable
internal fun DirectFieldToolScreen(
    tool: DalveterDirectFieldTool,
    placeRepository: PlaceRepository,
    onBack: () -> Unit,
) {
    val (title, subtitle, icon) = when (tool) {
        DalveterDirectFieldTool.COMPASS -> Triple("Компас", "Направление", Icons.Rounded.Explore)
        DalveterDirectFieldTool.ALTITUDE -> Triple("Высота", "Барометрическая оценка", Icons.Rounded.Terrain)
        DalveterDirectFieldTool.DISTANCE -> Triple("Расстояние", "По прямой и азимут", Icons.Rounded.Straighten)
        DalveterDirectFieldTool.SUN -> Triple("Солнце", "Восход / закат", Icons.Rounded.WbSunny)
        DalveterDirectFieldTool.MOON -> Triple("Луна", "Фазы", Icons.Rounded.DarkMode)
    }
    val swiss = if (LocalDalveterVisualGrammar.current == DalveterVisualGrammar.SWISS)
        resolveDalveterSwissPresentation(MaterialTheme.colorScheme, LocalDalveterAppearanceSettings.current) else null
    val shell = "swiss-direct-tool-" + tool.name.lowercase(Locale.ROOT)
    val config = LocalConfiguration.current
    val font = LocalDensity.current.fontScale
    // Approved original decorative illustration only; never represents where the user is or a measurement.
    val artPath = if (swiss != null && config.screenWidthDp >= 360 && config.screenHeightDp >= 640 &&
        font.isFinite() && font > 0f && font <= 1.15f) {
        "images/dalveter/themes-v2/" + when (tool) {
            DalveterDirectFieldTool.COMPASS -> "taiga.webp"
            DalveterDirectFieldTool.ALTITUDE -> "stone.webp"
            DalveterDirectFieldTool.DISTANCE, DalveterDirectFieldTool.SUN -> "lake.webp"
            DalveterDirectFieldTool.MOON -> "aurora.webp"
        }
    } else null
    Column(Modifier.fillMaxSize()
        .background(swiss?.canvas ?: MaterialTheme.colorScheme.background)
        .dvTestTag(shell)) {
        if (swiss != null) {
            BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)) {
                SwissHubMasthead(shell, swiss, maxWidth.value, font)
            }
            SwissDirectToolHeading(title, subtitle, icon, onBack, swiss, font)
        } else {
            DikoraModuleHeader(title = title, subtitle = subtitle, icon = icon, onBack = onBack)
        }
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (artPath != null && swiss != null) {
                DikoraAssetImage(
                    assetPath = artPath,
                    contentDescription = null,
                    modifier = Modifier.fillMaxWidth().height(144.dp).background(swiss.panel)
                        .dvTestTag("$shell-swiss-photo"),
                    contentScale = ContentScale.Crop,
                    shape = RectangleShape,
                    maxEdge = 384,
                )
                Text("Иллюстрация · не текущие условия", style = MaterialTheme.typography.labelSmall,
                    color = swiss.mutedInk)
            }
            when (tool) {
                DalveterDirectFieldTool.COMPASS -> if (swiss != null) {
                    // Round3 Swiss readout owns the actual state and unique tag, while this screen owns the header.
                    FieldCompassPanel(embeddedInDirectTool = true)
                } else Box(Modifier.fillMaxWidth().dvTestTag("field-swiss-compass")) {
                    FieldCompassPanel()
                }
                DalveterDirectFieldTool.ALTITUDE -> FieldBarometerPanel()
                DalveterDirectFieldTool.DISTANCE -> FieldBearingCalculator()
                DalveterDirectFieldTool.SUN -> DirectSunPanel(placeRepository)
                DalveterDirectFieldTool.MOON -> OfflineAstronomyPanel(null, AstronomyPanelMode.MOON)
            }
        }
    }
}

/** Same editorial title proportions as the Swiss hub; keep back a real 48dp target and let titles wrap. */
@Composable
private fun SwissDirectToolHeading(
    title: String, subtitle: String, icon: ImageVector, onBack: () -> Unit,
    swiss: DalveterSwissTokens, font: Float,
) {
    val large = !font.isFinite() || font >= 1.3f
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад", tint = swiss.ink)
        }
        Column(Modifier.weight(1f).padding(start = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, modifier = Modifier.semantics { heading() }, color = swiss.ink,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = if (large) 22.sp else 31.sp,
                    lineHeight = if (large) 28.sp else 36.sp,
                    fontWeight = FontWeight(780),
                    letterSpacing = if (large) 0.sp else (-1.2).sp,
                ))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp, lineHeight = 16.sp),
                color = swiss.mutedInk)
        }
        if (!large) Icon(icon, contentDescription = null, modifier = Modifier.padding(start = 6.dp).size(24.dp),
            tint = swiss.accent)
    }
}

/** Select only a confirmed saved MAP place. Coordinates are passed in memory, never saved to WEATHER. */
@Composable
private fun DirectSunPanel(placeRepository: PlaceRepository) {
    val loaded by produceState<PlaceLoadResult?>(null, placeRepository) {
        value = withContext(Dispatchers.IO) {
            try {
                placeRepository.loadPlaces()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                PlaceLoadResult.Failure("Не удалось прочитать сохранённые места.")
            }
        }
    }
    val places = remember(loaded) {
        weatherMapPlaces((loaded as? PlaceLoadResult.Success)?.places.orEmpty())
    }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var choosing by remember { mutableStateOf(false) }
    val selected = places.singleOrNull { it.id == selectedId }
    val location = selected?.let { place ->
        WeatherLocation(
            id = place.id,
            name = place.name,
            mapPlaceId = place.id,
            latitude = place.latitude,
            longitude = place.longitude,
        )
    }
    when (loaded) {
        null -> Text("Читаем сохранённые места…", style = MaterialTheme.typography.bodySmall)
        is PlaceLoadResult.Failure -> Text("Не удалось прочитать сохранённые места.", style = MaterialTheme.typography.bodySmall)
        is PlaceLoadResult.Success -> if (places.isNotEmpty()) {
            Box(Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = { choosing = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(selected?.name ?: "Выбрать сохранённое место")
                }
                DropdownMenu(expanded = choosing, onDismissRequest = { choosing = false }) {
                    places.forEach { place ->
                        DropdownMenuItem(text = { Text(place.name) }, onClick = {
                            selectedId = place.id
                            choosing = false
                        })
                    }
                }
            }
        }
    }
    // The existing astronomy panel handles absent, invalid, and polar coordinates truthfully.
    OfflineAstronomyPanel(location, AstronomyPanelMode.SUN)
}
