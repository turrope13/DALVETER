package ru.dikora.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.dikora.app.data.PlaceLoadResult
import ru.dikora.app.data.PlaceRepository
import ru.dikora.app.data.map.weatherMapPlaces
import ru.dikora.app.data.weather.WeatherLocation
import ru.dikora.app.ui.theme.DalveterVisualGrammar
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
    Column(Modifier.fillMaxSize()
        .background(swiss?.canvas ?: MaterialTheme.colorScheme.background)
        .dvTestTag("swiss-direct-tool-" + tool.name.lowercase(Locale.ROOT))) {
        DikoraModuleHeader(title = title, subtitle = subtitle, icon = icon, onBack = onBack)
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when (tool) {
                DalveterDirectFieldTool.COMPASS -> Box(Modifier.fillMaxWidth().dvTestTag("field-swiss-compass")) {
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
