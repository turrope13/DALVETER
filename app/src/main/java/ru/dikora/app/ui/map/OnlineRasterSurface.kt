package ru.dikora.app.ui.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.imageResource
import ru.dikora.app.R
import ru.dikora.app.data.PlaceCategory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
internal fun OnlineRasterSurface(
    latitude: Double,
    longitude: Double,
    zoom: Int,
    modifier: Modifier = Modifier,
    points: List<MapPlacePoint> = emptyList(),
    userPosition: MapUserPosition? = null,
    local: MbTilesReader? = null,
    onZoomChanged: (Int) -> Unit = {},
    onPlaceSelected: (String) -> Unit = {},
    onRendererError: (String) -> Unit = {},
    showZoomControls: Boolean = true,
    onCenterChanged: (Double, Double) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current.applicationContext
    val client = remember(context, local) { if (local == null) OnlineTileClient(context) else null }
    val z = zoom.coerceIn(0, 19)
    val closer = nextRasterLevel(z, true, local?.levels)
    val farther = nextRasterLevel(z, false, local?.levels)
    var center by remember(z) {
        mutableStateOf(OnlineMapProjection.project(latitude, longitude, z))
    }
    LaunchedEffect(latitude, longitude, z) {
        val target = OnlineMapProjection.project(latitude, longitude, z)
        if (kotlin.math.abs(target.x - center.x) > 0.01 || kotlin.math.abs(target.y - center.y) > 0.01) center = target
    }
    val latestCallback by rememberUpdatedState(onCenterChanged)
    val latestZoom by rememberUpdatedState(onZoomChanged)
    val latestSelection by rememberUpdatedState(onPlaceSelected)
    var size by remember { mutableStateOf(IntSize.Zero) }
    val tiles = remember(center, z, size) {
        visibleOnlineTiles(center, z, size.width.coerceAtMost(8192), size.height.coerceAtMost(8192))
    }
    val selection = remember(tiles, size) {
        selectVisibleOnlineTiles(tiles, size.width, size.height)
    }
    val keys = selection.keys
    val keySet = remember(keys) { keys.toSet() }
    val projectedPoints = remember(points, z) {
        points.map { point ->
            point.placeId to OnlineMapProjection.project(point.coordinates.latitude, point.coordinates.longitude, z)
        }
    }
    val latestProjectedPoints by rememberUpdatedState(projectedPoints)
    val images = remember(local) { mutableStateMapOf<OnlineTileCoordinates, ImageBitmap>() }
    var failure by remember(local) { mutableStateOf("") }
    var retry by remember { mutableIntStateOf(0) }
    val latestError by rememberUpdatedState(onRendererError)
    LaunchedEffect(keySet, retry, local) {
        images.keys.toList().filterNot { it in keySet }.forEach { images.remove(it) }
        failure = ""
        val missing = keys.filterNot(images::containsKey)
        // Avoid starting new network batches during continuous tile-boundary changes.
        if (missing.isNotEmpty()) delay(120)
        var absent = 0
        val report = loadVisibleTiles(missing, localOnly = local != null) { tile ->
            val bytes = try {
                if (local != null) local.load(tile) else checkNotNull(client).load(tile)
            } catch (missingTile: OnlineTileMissingException) {
                absent++
                throw missingTile
            }
            val bitmap = withContext(Dispatchers.Default) { decodeRasterTile(bytes).asImageBitmap() }
            currentCoroutineContext().ensureActive()
            images[tile] = bitmap
        }
        failure = rasterFailureLabel(local != null, z, report.failed, absent)
        latestError(failure)
    }
    val background = MaterialTheme.colorScheme.surfaceVariant
    val markerColor = MaterialTheme.colorScheme.primary
    val pins = mapOf(
        PlaceCategory.FISHING to ImageBitmap.imageResource(R.drawable.dv_pin_fishing),
        PlaceCategory.HUNTING to ImageBitmap.imageResource(R.drawable.dv_pin_hunting),
        PlaceCategory.CAMP to ImageBitmap.imageResource(R.drawable.dv_pin_camp),
        PlaceCategory.PARKING to ImageBitmap.imageResource(R.drawable.dv_pin_parking),
        PlaceCategory.UNIVERSAL to ImageBitmap.imageResource(R.drawable.dv_pin_flag),
        PlaceCategory.OTHER to ImageBitmap.imageResource(R.drawable.dv_pin_location),
    )
    val favoritePin = ImageBitmap.imageResource(R.drawable.dv_pin_favorite)
    val userColor = MaterialTheme.colorScheme.tertiary
    Box(modifier.onSizeChanged { size = it }) {
        Canvas(Modifier.fillMaxSize().semantics {
            val source = if (local != null) "Офлайн-карта MBTiles" else "Онлайн-карта"
            contentDescription = "$source. Масштаб $z. Сохранённых точек в слое: ${points.size}"
        }.pointerInput(z) {
            detectTapGestures { tap ->
                val radius = 24.dp.toPx()
                var nearestId: String? = null
                var nearestDistance = (radius * radius).toDouble()
                for ((id, pixel) in latestProjectedPoints) {
                    val relative = OnlineMapProjection.relative(pixel, center, z)
                    val dx = this.size.width / 2.0 + relative.x - tap.x
                    val dy = this.size.height / 2.0 + relative.y - tap.y - (if (latestProjectedPoints.size <= 200) 14.dp.toPx() else 0f)
                    val distance = dx * dx + dy * dy
                    if (distance <= nearestDistance && (nearestId == null || distance < nearestDistance)) {
                        nearestId = id
                        nearestDistance = distance
                    }
                }
                nearestId?.let { latestSelection(it) }
            }
        }.pointerInput(z, local) {
            var accumulatedZoom = 1f
            detectTransformGestures(panZoomLock = true) { centroid, pan, zoomChange, _ ->
                val location = OnlineMapProjection.unproject(
                    OnlineMapProjection.Pixel(center.x - pan.x, center.y - pan.y), z)
                center = OnlineMapProjection.project(location.latitude, location.longitude, z)
                accumulatedZoom *= zoomChange
                if (accumulatedZoom >= 1.6f || accumulatedZoom <= 0.625f) {
                    val next = if (accumulatedZoom >= 1.6f) closer else farther
                    accumulatedZoom = 1f
                    if (next != z) {
                        val focus = rasterZoomCenter(center, z, next,
                            centroid.x + pan.x - this.size.width / 2.0,
                            centroid.y + pan.y - this.size.height / 2.0)
                        latestCallback(focus.latitude, focus.longitude)
                        latestZoom(next)
                        return@detectTransformGestures
                    }
                }
                latestCallback(location.latitude, location.longitude)
            }
        }) {
            drawRect(background)
            for (visible in tiles) {
                val image = images[visible.tile] ?: continue
                drawImage(image, dstOffset = IntOffset(visible.left.roundToInt(), visible.top.roundToInt()),
                    dstSize = IntSize(256, 256))
            }
            val pinHeight = 28.dp.toPx().roundToInt()
            for ((index, projected) in projectedPoints.withIndex()) {
                val relative = OnlineMapProjection.relative(projected.second, center, z)
                val x = size.width / 2f + relative.x.toFloat()
                val y = size.height / 2f + relative.y.toFloat()
                if (x < -pinHeight || y < 0f || x > size.width + pinHeight || y > size.height + pinHeight) continue
                val point = points[index]
                val pin = if (point.favorite) favoritePin else pins[point.category]
                if (pin == null || projectedPoints.size > 200) {
                    drawCircle(markerColor, radius = 6.dp.toPx(), center = androidx.compose.ui.geometry.Offset(x, y))
                } else {
                    val width = (pinHeight * pin.width / pin.height).coerceAtLeast(1)
                    drawImage(pin, dstOffset = IntOffset(x.roundToInt() - width / 2, y.roundToInt() - pinHeight),
                        dstSize = IntSize(width, pinHeight))
                }
            }
            userPosition?.let { position ->
                val pixel = OnlineMapProjection.project(position.coordinates.latitude, position.coordinates.longitude, z)
                val relative = OnlineMapProjection.relative(pixel, center, z)
                drawCircle(userColor, radius = 8.dp.toPx(), center = androidx.compose.ui.geometry.Offset(
                    size.width / 2f + relative.x.toFloat(), size.height / 2f + relative.y.toFloat()))
            }
        }
        if (showZoomControls) Column(Modifier.align(Alignment.CenterEnd).padding(8.dp)) {
            androidx.compose.material3.FilledTonalButton(onClick = { onZoomChanged(closer) }, enabled = closer != z, modifier = Modifier.semantics { contentDescription = "Приблизить карту" }) { Text("+") }
            androidx.compose.material3.FilledTonalButton(onClick = { onZoomChanged(farther) }, enabled = farther != z, modifier = Modifier.semantics { contentDescription = "Отдалить карту" }) { Text("−") }
        }
        Surface(Modifier.align(Alignment.BottomEnd)) {
            Text(local?.credit ?: "© OpenStreetMap contributors", Modifier.padding(4.dp),
                style = MaterialTheme.typography.labelSmall)
        }
        if (failure.isNotBlank() || selection.limited) Surface(Modifier.align(Alignment.TopCenter)) {
            Column(Modifier.padding(8.dp)) {
                if (selection.limited) Text("Часть карты ограничена для экономии памяти")
                if (failure.isNotBlank()) {
                    Text(failure)
                    androidx.compose.material3.TextButton(onClick = { retry++ }) { Text("Повторить") }
                }
            }
        }
    }
}
