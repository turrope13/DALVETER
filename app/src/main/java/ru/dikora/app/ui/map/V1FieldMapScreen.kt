package ru.dikora.app.ui.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import ru.dikora.app.R
import ru.dikora.app.data.CoordinateValidator
import ru.dikora.app.data.PlaceCategory
import ru.dikora.app.data.PlaceCoordinates

/** The directory supplies only a sourced point, never a boundary or permission to hunt. */
internal data class V1MapGroundSelection(
    val name: String,
    val coordinates: PlaceCoordinates,
    val kind: String,
) {
    init {
        require(name.isNotBlank())
        require(CoordinateValidator.isValid(coordinates.latitude, coordinates.longitude))
        require(kind in setOf("office", "entrance", "approximate_center"))
    }

    val description: String
        get() = when (kind) {
            "office" -> "Офис · не границы угодья"
            "entrance" -> "Точка въезда · не границы угодья"
            else -> "Приблизительный центр · не границы угодья"
        }
}

/** Fixed Natural Earth equirectangular extent used by the bundled starter image. */
internal fun v1OverviewFraction(coordinates: PlaceCoordinates): Pair<Float, Float>? {
    if (!CoordinateValidator.isValid(coordinates.latitude, coordinates.longitude)) return null
    val longitude = if (coordinates.longitude < 15) coordinates.longitude + 360 else coordinates.longitude
    val x = ((longitude - 15) / 186).toFloat()
    val y = ((86 - coordinates.latitude) / 47).toFloat()
    return if (x in 0f..1f && y in 0f..1f) x to y else null
}

/**
 * Release-v1 map: bundled overview is ready on first entry, no file import or network access.
 * Detailed raster tiles are on-demand only after an explicit disclosure/choice. The renderer,
 * tile client, cache and retry policy are the existing map components, not another engine.
 */
@Composable
internal fun V1FieldMapScreen(
    selectedGround: V1MapGroundSelection? = null,
    onOpenGrounds: () -> Unit,
    onlineProvider: MapBasemapProvider = remember { OnlineRasterBasemapProvider() },
) {
    // Network consent applies only while this map view is open.
    var online by remember { mutableStateOf(false) }
    var rendererError by remember(selectedGround, online) { mutableStateOf("") }
    val attribution = LocalUriHandler.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Карта", style = MaterialTheme.typography.headlineSmall)
        selectedGround?.let { ground ->
            Text(ground.name, style = MaterialTheme.typography.titleMedium)
            Text(ground.description, style = MaterialTheme.typography.bodySmall)
        }
        OutlinedButton(
            onClick = onOpenGrounds,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) { Text("Выбрать хозяйство или угодье") }

        val availability = onlineProvider.availability as? MapBasemapAvailability.Available
        val canShowOnline = online && availability?.offlineCapable == false
        if (canShowOnline) {
            val center = selectedGround?.coordinates ?: PlaceCoordinates(61.0, 96.0)
            val points = selectedGround?.let {
                listOf(MapPlacePoint("v1-directory-point", it.name, it.coordinates, PlaceCategory.OTHER))
            }.orEmpty()
            key(selectedGround) {
                onlineProvider.Content(
                    request = MapViewRequest(
                        points = points,
                        initialCenter = center,
                        viewport = MapViewport(center, if (selectedGround == null) 3 else 10),
                    ),
                    modifier = Modifier.fillMaxWidth().height(360.dp),
                    onRendererError = { rendererError = it },
                )
            }
            TextButton(
                onClick = { attribution.openUri("https://www.openstreetmap.org/copyright") },
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("© OpenStreetMap contributors · лицензия") }
            if (rendererError.isNotBlank()) Text(
                "Подробная карта недоступна или неполна. Отключите интернет-карту, чтобы вернуться к обзору.",
                style = MaterialTheme.typography.bodySmall,
            )
            TextButton(
                onClick = { online = false },
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Отключить онлайн-карту") }
        } else {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.fillMaxWidth().aspectRatio(2f).clip(RoundedCornerShape(8.dp))) {
                        Image(
                            painter = painterResource(R.drawable.dv_starter_basemap),
                            contentDescription = "Обзор Северной Евразии",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.matchParentSize(),
                        )
                        selectedGround?.coordinates?.let(::v1OverviewFraction)?.let { (x, y) ->
                            val halo = MaterialTheme.colorScheme.onPrimary
                            val dot = MaterialTheme.colorScheme.primary
                            Canvas(Modifier.matchParentSize()) {
                                val center = Offset(size.width * x, size.height * y)
                                drawCircle(halo, 7.dp.toPx(), center)
                                drawCircle(dot, 5.dp.toPx(), center)
                            }
                        }
                    }
                    Text("Офлайн-обзор · Natural Earth · не для навигации", style = MaterialTheme.typography.bodySmall)
                }
            }
            Text("Подробная карта загружает только видимую область. Сервер получает IP-адрес и область просмотра. Доступность не гарантируется.",
                style = MaterialTheme.typography.bodySmall)
            Button(
                onClick = { online = true },
                enabled = availability?.offlineCapable == false,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text("Подробная карта по интернету") }
        }
        Text("Точки хозяйств справочные. Уточняйте границы, режим территории и разрешения по официальным источникам.",
            style = MaterialTheme.typography.bodySmall)
    }
}
