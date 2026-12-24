package ru.dikora.app.ui.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dikora.app.data.PlaceCategory
import ru.dikora.app.data.PlaceCoordinates
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt

/** Stable-ID point sent to a renderer; the place repository remains authoritative. */
data class MapPlacePoint(
    val placeId: String,
    val title: String,
    val coordinates: PlaceCoordinates,
    val category: PlaceCategory = PlaceCategory.OTHER,
    val favorite: Boolean = false
)

/** Historical dog overlay, separate from persisted places and never sent to an online provider. */
data class MapHistoricalDogPoint(val dogId: String, val number: Int, val coordinates: PlaceCoordinates)

data class MapDogTrail(val dogId: String, val number: Int, val segments: List<List<PlaceCoordinates>>)

fun dogTrailColor(number: Int): Int = listOf(0xff2196f3,0xffff9800,0xff9c27b0,0xff009688,0xffe91e63,0xff795548,0xff607d8b,0xff8bc34a)[(number-1).coerceAtLeast(0)%8].toInt()

data class MapLiveDogPoint(val dogId: String, val coordinates: PlaceCoordinates, val fresh: Boolean, val number: Int = 1)

data class MapUserPosition(
    val coordinates: PlaceCoordinates,
    val accuracyMeters: Float,
    val capturedAtEpochMillis: Long
)

// Compatibility alias for existing renderer clients; storage owns no UI dependency.
typealias MapViewport = ru.dikora.app.data.map.MapViewport

data class MapCameraCommand(
    val commandId: Long,
    val viewport: MapViewport
)

/** Payload for a map surface. Persisted place points and local historical dog markers are separate. */
data class MapViewRequest(
    val points: List<MapPlacePoint>,
    val selectedPlaceId: String? = null,
    val initialCenter: PlaceCoordinates? = null,
    val userPosition: MapUserPosition? = null,
    val viewport: MapViewport? = null,
    val cameraCommand: MapCameraCommand? = null,
    val historicalDogs: List<MapHistoricalDogPoint> = emptyList(),
    val liveDogs: List<MapLiveDogPoint> = emptyList(),
    val dogTrails: List<MapDogTrail> = emptyList(),
    val externalZoomControls: Boolean = false,
    val measureActive: Boolean = false,
    val measurePoints: List<PlaceCoordinates> = emptyList(),
)

/** Renderer boundary; renderer types must not become place or JOURNAL persistence models. */
interface MapBasemapProvider {
    val availability: MapBasemapAvailability

    @Composable
    fun Content(
        request: MapViewRequest,
        modifier: Modifier = Modifier,
        onPlaceSelected: (String) -> Unit = {},
        onMeasureTap: (PlaceCoordinates) -> Unit = {},
        onViewportChanged: (MapViewport) -> Unit = {},
        onRendererError: (String) -> Unit = {}
    )
}

/** A blocked/unavailable provider never creates a renderer or a network client. */
private class UnavailableMapBasemapProvider(explanation: String) : MapBasemapProvider {
    override val availability = MapBasemapAvailability.Unavailable(explanation)
    @Composable
    override fun Content(
        request: MapViewRequest,
        modifier: Modifier,
        onPlaceSelected: (String) -> Unit,
        onMeasureTap: (PlaceCoordinates) -> Unit,
        onViewportChanged: (MapViewport) -> Unit,
        onRendererError: (String) -> Unit
    ) { Text(availability.explanation, modifier = modifier) }
}

/** Prefer a usable offline map. Neither a misclassified provider nor a pending restore permits network access. */
internal fun selectMapBasemapProvider(
    offline: MapBasemapProvider,
    online: MapBasemapProvider?,
    networkEnabled: Boolean,
    blockedReason: String? = null,
    hasSelectedOffline: Boolean = false
): MapBasemapProvider = when (selectMapSource(offline.availability, online?.availability, networkEnabled, blockedReason, hasSelectedOffline)) {
    MapSourceSlot.OFFLINE -> offline
    MapSourceSlot.ONLINE -> requireNotNull(online)
    MapSourceSlot.UNAVAILABLE -> if (blockedReason == null && offline.availability is MapBasemapAvailability.Unavailable) offline
        else UnavailableMapBasemapProvider(blockedReason ?: "Подходящий источник карты недоступен.")
}

/** Scale bar overlay computing ground resolution from viewport latitude and zoom. */
@Composable
fun MapScaleBar(
    viewport: MapViewport?,
    modifier: Modifier = Modifier
) {
    if (viewport == null) return
    val density = LocalDensity.current
    val lat = viewport.center.latitude.coerceIn(-85.0511, 85.0511)
    val zoom = viewport.zoom.coerceIn(0, 22)

    val cosLat = cos(Math.toRadians(lat)).coerceAtLeast(0.01)
    // Meters per pixel at equator is 40_075_016.686 / (256 * 2^zoom)
    val metersPerPixel = (40_075_016.686 * cosLat) / (256.0 * (1 shl zoom))

    val targetWidthPixels = with(density) { 72.dp.toPx() }
    val targetMeters = targetWidthPixels * metersPerPixel

    val steps = listOf(
        1.0, 2.0, 5.0, 10.0, 20.0, 50.0, 100.0, 200.0, 500.0,
        1_000.0, 2_000.0, 5_000.0, 10_000.0, 20_000.0, 50_000.0,
        100_000.0, 200_000.0, 500_000.0
    )
    val minWidthPixels = with(density) { 36.dp.toPx() }.toDouble()
    val maxWidthPixels = with(density) { 120.dp.toPx() }.toDouble()
    val chosenMeters = steps.filter { it / metersPerPixel in minWidthPixels..maxWidthPixels }.minByOrNull { kotlin.math.abs(it - targetMeters) } ?: return
    val barWidthPx = (chosenMeters / metersPerPixel).toFloat()
    val barWidthDp = with(density) { barWidthPx.toDp() }
    val label = if (chosenMeters >= 1000.0) "${(chosenMeters / 1000.0).toInt()} км" else "${chosenMeters.toInt()} м"

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(4.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(2.dp))
            val lineColor = MaterialTheme.colorScheme.onSurface
            Canvas(
                modifier = Modifier
                    .width(barWidthDp)
                    .height(6.dp)
            ) {
                val strokeWidth = 2.dp.toPx()
                val h = size.height
                val w = size.width
                drawLine(color = lineColor, start = Offset(0f, h), end = Offset(w, h), strokeWidth = strokeWidth)
                drawLine(color = lineColor, start = Offset(0f, 0f), end = Offset(0f, h), strokeWidth = strokeWidth)
                drawLine(color = lineColor, start = Offset(w, 0f), end = Offset(w, h), strokeWidth = strokeWidth)
            }
        }
    }
}

/** Compass indicator showing map orientation and resetting to North on click. */
@Composable
fun MapCompass(
    rotationDegrees: Float,
    onResetNorth: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Surface(
        modifier = modifier
            .size(48.dp)
            .clickable(enabled = enabled, role = androidx.compose.ui.semantics.Role.Button, onClick = onResetNorth)
            .semantics {
                // Describe the camera angle, not the counter-rotated arrow or a compass bearing.
                if (enabled && rotationDegrees.isFinite()) {
                    val normalized = (rotationDegrees.toDouble() % 360.0 + 360.0) % 360.0
                    stateDescription = "Поворот карты: ${normalized.roundToInt() % 360}°"
                }
            },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
        shadowElevation = 2.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.Navigation,
                contentDescription = "Сброс на север",
                modifier = Modifier
                    .size(24.dp)
                    .rotate(-rotationDegrees),
                tint = if (abs(rotationDegrees) > 1f) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}
