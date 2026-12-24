package ru.dikora.app.ui.map

import ru.dikora.app.data.PlaceCoordinates
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.drawable.BitmapDrawable
import android.os.Handler
import android.os.Looper
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.mapsforge.core.model.LatLong
import org.mapsforge.core.model.Point
import org.mapsforge.core.model.Rotation
import org.mapsforge.map.android.graphics.AndroidGraphicFactory
import org.mapsforge.map.android.util.AndroidUtil
import org.mapsforge.map.android.view.MapView
import org.mapsforge.map.layer.Layer
import org.mapsforge.map.layer.overlay.Marker
import org.mapsforge.map.layer.renderer.TileRendererLayer
import org.mapsforge.map.reader.MapFile
import org.mapsforge.map.rendertheme.internal.MapsforgeThemes
import ru.dikora.app.data.map.OfflineMapCatalogEntry
import ru.dikora.app.data.map.OfflineMapCoverage
import ru.dikora.app.data.map.offlineCoverageFromHeaderAndTiles
import ru.dikora.app.data.map.rendererCoordinates
import ru.dikora.app.data.map.offlineInitialCamera
import java.io.File
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sqrt

class MapsforgeBasemapProvider private constructor(
    private val entry: OfflineMapCatalogEntry?,
    private val mapFile: File?,
    private val attachmentObserver: ((Any, Boolean) -> Unit)?,
) : MapBasemapProvider {
    constructor(entry: OfflineMapCatalogEntry?, mapFile: File?) : this(entry, mapFile, null)

    companion object {
        // Only the bundled preview opts in. The token is an opaque view/layer owner, not a render result.
        internal fun withAttachmentObserver(
            entry: OfflineMapCatalogEntry,
            mapFile: File,
            observer: (Any, Boolean) -> Unit,
        ): MapsforgeBasemapProvider = MapsforgeBasemapProvider(entry, mapFile, observer)
    }

    override val availability: MapBasemapAvailability = when {
        entry == null || mapFile == null -> MapBasemapAvailability.Unavailable("Сначала импортируйте, проверьте и активируйте локальный файл Mapsforge .map.")
        entry.stateMessage?.contains("не смог", ignoreCase = true) == true -> MapBasemapAvailability.Unavailable(entry.stateMessage)
        else -> MapBasemapAvailability.Available(
            attribution = entry.attribution ?: entry.sourceComment ?: "Автор/источник/атрибуция не указаны в метаданных файла",
            offlineCapable = true
        )
    }

    @Composable
    override fun Content(
        request: MapViewRequest,
        modifier: Modifier,
        onPlaceSelected: (String) -> Unit,
        onMeasureTap: (PlaceCoordinates) -> Unit,
        onViewportChanged: (MapViewport) -> Unit,
        onRendererError: (String) -> Unit,
    ) {
        val file = mapFile
        val selectedEntry = entry
        if (file == null || selectedEntry == null) {
            Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                Text((availability as? MapBasemapAvailability.Unavailable)?.explanation.orEmpty(), textAlign = TextAlign.Center)
            }
        } else {
            MapsforgeMapSurface(
                file = file,
                entry = selectedEntry,
                request = request,
                modifier = modifier,
                onPlaceSelected = onPlaceSelected,
                onViewportChanged = onViewportChanged,
                onRendererError = onRendererError,
                onMeasureTap = onMeasureTap,
                attachmentObserver = attachmentObserver,
            )
        }
    }
}

private class PresentationLayer(val view: MapView, val layer: TileRendererLayer)

@Composable
private fun MapsforgeMapSurface(
    file: File,
    entry: OfflineMapCatalogEntry,
    request: MapViewRequest,
    modifier: Modifier,
    onPlaceSelected: (String) -> Unit,
    onViewportChanged: (MapViewport) -> Unit,
    onRendererError: (String) -> Unit,
    onMeasureTap: (PlaceCoordinates) -> Unit,
    attachmentObserver: ((Any, Boolean) -> Unit)?,
) {
    val viewContext = LocalContext.current
    val context = viewContext.applicationContext
    val currentRequest by rememberUpdatedState(request)
    val currentOnPlaceSelected by rememberUpdatedState(onPlaceSelected)
    val currentOnMeasureTap by rememberUpdatedState(onMeasureTap)
    val currentOnViewportChanged by rememberUpdatedState(onViewportChanged)
    val currentOnRendererError by rememberUpdatedState(onRendererError)
    var mapView by remember(entry.id) { mutableStateOf<MapView?>(null) }
    var presentationLayer by remember(entry.id, file.absolutePath, attachmentObserver) {
        mutableStateOf<PresentationLayer?>(null)
    }
    var coverage by remember(entry.id) { mutableStateOf<OfflineMapCoverage?>(entry.coverage) }
    var renderMessage by remember(entry.id) { mutableStateOf<String?>("Открываем карту движком Mapsforge…") }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    Box(modifier = modifier.fillMaxSize()) {
      androidx.compose.runtime.key(entry.id) {
        AndroidView(
          modifier = Modifier.fillMaxSize(),
          factory = { viewContext ->
              MapsforgeRuntime.initialize(context)
              MapView(viewContext).also { view ->
                  view.setBuiltInZoomControls(false)
                  mapView = view
              }
          },
          // An observer-key change does not release this AndroidView or its bitmap resources.
          onReset = null,
          onRelease = { released ->
              if (presentationLayer?.view === released) presentationLayer = null
              if (mapView === released) mapView = null
              runCatching { released.destroyAll() }
          },
          update = { view ->
              val command = currentRequest.cameraCommand
              val state = view.tag as? RendererViewState ?: RendererViewState()
              val requestedViewport = currentRequest.viewport
              val commandIsNew = command != null && state.lastCommandId != command.commandId
              val viewportIsNew = requestedViewport != null && requestedViewport != state.lastRequestedViewport
              val targetViewport = when {
                  commandIsNew -> command?.viewport
                  viewportIsNew -> requestedViewport
                  else -> null
              }
              if (targetViewport != null) {
                  val currentBounds = coverage
                  val target = targetViewport.center
                  if (currentBounds == null || currentBounds.contains(target.latitude, target.longitude)) {
                      val projected = currentBounds?.rendererCoordinates(target) ?: target
                      view.setCenter(LatLong(projected.latitude, projected.longitude))
                      view.setZoomLevel(targetViewport.zoom.coerceIn(0, 22).toByte())
                      view.rotate(Rotation(targetViewport.rotationDegrees, view.width / 2f, view.height / 2f))
                      renderMessage = null
                  } else {
                      renderMessage = "Выбранная точка находится вне покрытия этой карты."
                  }
                  view.tag = state.copy(
                      lastCommandId = if (commandIsNew) command?.commandId else state.lastCommandId,
                      lastRequestedViewport = requestedViewport
                  )
              }
              syncPlaceMarkers(view, currentRequest, coverage, currentOnPlaceSelected, context, currentOnMeasureTap)
          }
        )
      }
      if (renderMessage != null) {
          androidx.compose.material3.Surface(
              modifier = Modifier.align(Alignment.TopCenter),
              color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
              contentColor = MaterialTheme.colorScheme.onSurface
          ) {
              Text(renderMessage.orEmpty(), style = MaterialTheme.typography.bodySmall)
          }
      }
    }

    LaunchedEffect(mapView, entry.id, file.absolutePath) {
        val view = mapView ?: return@LaunchedEffect
        renderMessage = "Открываем заголовок карты…"
        var candidate: MapFile? = null
        try {
            // Retain the handle even if cancellation occurs while returning from IO.
            val (opened, metadata, bounds) = withContext(Dispatchers.IO) {
                val opened = MapFile(file).also { candidate = it }
                Triple(opened, opened.getMapFileInfo(), opened.offlineCoverageFromHeaderAndTiles())
            }
            coverage = bounds
            withContext(Dispatchers.Main.immediate) {
                val tileCache = AndroidUtil.createTileCache(
                    context,
                    "dikora-map-${entry.id}",
                    view.model.displayModel.tileSize,
                    0.72f,
                    view.model.frameBufferModel.overdrawFactor,
                    false
                )
                val layer = AndroidUtil.createTileRendererLayer(
                    tileCache,
                    view.model.mapViewPosition,
                    opened,
                    MapsforgeThemes.DEFAULT,
                    false,
                    true,
                    false
                )
                view.setZoomLevelMin(metadata.zoomLevelMin)
                view.setZoomLevelMax(metadata.zoomLevelMax)
                // Mapsforge BoundingBox is linear; a wrapping Pacific header must not clamp the camera to 0°.
                if (!bounds.wrapsDateline) {
                    view.model.mapViewPosition.setMapLimit(opened.boundingBox())
                }
                view.layerManager.layers.add(0, layer)
                candidate = null // TileRendererLayer.onDestroy owns this store after attachment.
                offlineInitialCamera(
                    bounds,
                    currentRequest.cameraCommand?.viewport,
                    currentRequest.initialCenter,
                    currentRequest.viewport,
                    metadata.startPosition?.let { ru.dikora.app.data.PlaceCoordinates(it.latitude, it.longitude) },
                    metadata.startZoomLevel?.toInt(),
                )?.let { camera ->
                    view.setCenter(LatLong(camera.center.latitude, camera.center.longitude))
                    camera.zoom?.let { zoom ->
                        view.setZoomLevel(zoom.coerceIn(metadata.zoomLevelMin.toInt(), metadata.zoomLevelMax.toInt()).toByte())
                    }
                    view.rotate(Rotation(camera.rotationDegrees, view.width / 2f, view.height / 2f))
                }
                renderMessage = null
                if (attachmentObserver != null && mapView === view) {
                    presentationLayer = PresentationLayer(view, layer)
                }
            }
        } catch (cancelled: CancellationException) {
            candidate?.close()
            throw cancelled
        } catch (error: OutOfMemoryError) {
            candidate?.close()
            renderMessage = "Недостаточно памяти для открытия карты. Закройте другие приложения и повторите попытку."
            currentOnRendererError(renderMessage.orEmpty())
        } catch (error: Exception) {
            candidate?.close()
            renderMessage = error.message?.let { "Mapsforge не открыл карту: $it" } ?: "Mapsforge не смог открыть выбранную карту."
            currentOnRendererError(renderMessage.orEmpty())
        }
    }

    val owned = presentationLayer
    if (attachmentObserver != null && owned != null && owned.view === mapView) {
        DisposableEffect(owned, attachmentObserver) {
            var reported = false
            fun publish(attached: Boolean) {
                if (reported != attached) {
                    reported = attached
                    attachmentObserver(owned, attached)
                }
            }
            fun publishIfAttached() {
                publish(presentationLayer === owned && mapView === owned.view &&
                    owned.view.isAttachedToWindow && owned.layer.isVisible &&
                    owned.view.layerManager.layers.any { it === owned.layer })
            }
            val listener = object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(view: View) = publishIfAttached()
                override fun onViewDetachedFromWindow(view: View) = publish(false)
            }
            owned.view.addOnAttachStateChangeListener(listener)
            publishIfAttached()
            onDispose {
                owned.view.removeOnAttachStateChangeListener(listener)
                publish(false)
            }
        }
    }

    // Capture the same view for the effect key and its observer. Factory can change mapView during apply.
    val observedView = mapView
    DisposableEffect(observedView, entry.id) {
        val position = observedView?.model?.mapViewPosition
        val pendingUpdate = Runnable {
            val current = observedView ?: return@Runnable
            if (mapView !== current) return@Runnable
            val center = current.model.mapViewPosition.center
            val update = MapViewport(
                center = ru.dikora.app.data.PlaceCoordinates(center.latitude, center.longitude),
                zoom = current.model.mapViewPosition.zoomLevel.toInt(),
                rotationDegrees = current.mapRotation.degrees
            )
            currentOnViewportChanged(update)
            val bounds = coverage
            if (bounds != null && !bounds.contains(center.latitude, center.longitude)) {
                renderMessage = "Текущая область просмотра вне покрытия этой карты."
            } else if (renderMessage?.startsWith("Текущая область") == true) {
                renderMessage = null
            }
        }
        val observer = object : org.mapsforge.map.model.common.Observer {
            override fun onChange() {
                mainHandler.removeCallbacks(pendingUpdate)
                mainHandler.postDelayed(pendingUpdate, 350L)
            }
        }
        position?.addObserver(observer)
        onDispose {
            mainHandler.removeCallbacks(pendingUpdate)
            stopMapsforgeViewportObservation(observedView, observer)
        }
    }

}

internal fun stopMapsforgeViewportObservation(view: MapView?, observer: org.mapsforge.map.model.common.Observer) {
    view?.model?.mapViewPosition?.removeObserver(observer)
}

private fun syncPlaceMarkers(
    mapView: MapView,
    request: MapViewRequest,
    coverage: OfflineMapCoverage?,
    onPlaceSelected: (String) -> Unit,
    context: Context,
    onMeasureTap: (PlaceCoordinates) -> Unit = {},
) {
    val clusters = PlaceOverlayProvider.clusterPoints(request.points).map { cluster ->
        val projected = coverage?.rendererCoordinates(cluster.center) ?: cluster.center
        if (projected == cluster.center) cluster else cluster.copy(center = projected)
    }
    val markerKey = buildString {
        append(request.selectedPlaceId.orEmpty())
        request.userPosition?.let { append("|user:").append(it.coordinates.latitude).append(',').append(it.coordinates.longitude).append(':').append(it.accuracyMeters).append(':').append(it.capturedAtEpochMillis) }
        request.historicalDogs.forEach { dog -> append("|dog:").append(dog.dogId).append(':').append(dog.number).append(':').append(dog.coordinates.latitude).append(',').append(dog.coordinates.longitude) }
        request.liveDogs.forEach { dog -> append("|live:").append(dog.dogId).append(':').append(dog.fresh).append(':').append(dog.number).append(':').append(dog.coordinates.latitude).append(',').append(dog.coordinates.longitude) }
        if (request.measureActive) {
            append("|measure:")
            request.measurePoints.forEach { p -> append(p.latitude).append(',').append(p.longitude).append(';') }
        }
        clusters.forEach { cluster ->
            append('|').append(cluster.id).append(':').append(cluster.center.latitude).append(',').append(cluster.center.longitude)
            cluster.points.forEach { append(':').append(it.placeId).append(':').append(it.title).append(':').append(it.category.name).append(':').append(it.favorite) }
        }
    }
    val markerState = mapView.tag as? RendererViewState ?: RendererViewState()
    val markersChanged=markerState.markerKey!=markerKey
    val trailsChanged=markerState.dogTrails!=request.dogTrails
    if(!markersChanged && !trailsChanged) return
    val layers=mapView.layerManager.layers
    if(trailsChanged) {
        layers.filter { it is DogTrailLayer }.forEach { layer -> layers.remove(layer);layer.onDestroy() }
        // Insert below point overlays but after the basemap; the basemap may be loading.
        var insertAt=layers.takeWhile { it !is RendererOwnedLayer }.size
        request.dogTrails.forEach { trail -> trail.segments.filter { it.size>=2 }.forEach { segment ->
            val paint=AndroidGraphicFactory.INSTANCE.createPaint().apply { setColor(dogTrailColor(trail.number)); setStyle(org.mapsforge.core.graphics.Style.STROKE); setStrokeWidth(3f * context.resources.displayMetrics.density) }
            val line=DogTrailLayer(paint);line.addPoints(segment.map { LatLong(it.latitude,it.longitude) });layers.add(insertAt++,line)
        } }
    }
    layers.filter { it is MeasureLayer }.forEach { layer -> layers.remove(layer); layer.onDestroy() }
    if (request.measurePoints.size >= 2) {
        val measureAt = layers.takeWhile { it !is RendererOwnedLayer }.size
        val measurePaint = AndroidGraphicFactory.INSTANCE.createPaint().apply {
            setColor(android.graphics.Color.argb(220, 0, 121, 107))
            setStyle(org.mapsforge.core.graphics.Style.STROKE)
            setStrokeWidth(4f * context.resources.displayMetrics.density)
        }
        val measureLine = MeasureLayer(measurePaint)
        measureLine.addPoints(request.measurePoints.map { LatLong(it.latitude, it.longitude) })
        layers.add(measureAt, measureLine)
    }
    if(!markersChanged) { mapView.tag=markerState.copy(dogTrails=request.dogTrails); return }
    layers.filter { it is RendererOwnedLayer && it !is DogTrailLayer }.forEach { layer -> layers.remove(layer);layer.onDestroy() }
    clusters.forEach { cluster ->
        val selected = cluster.points.any { it.placeId == request.selectedPlaceId }
        val bitmap = createPlaceMarkerBitmap(context, cluster.points, selected)
        val marker = Marker(LatLong(cluster.center.latitude, cluster.center.longitude), bitmap, 0, -bitmap.height / 2)
        layers.add(DikoraOverlayLayer(marker))
    }
    request.historicalDogs.forEach { dog ->
        val bitmap = createHistoricalDogBitmap(context, dog.number)
        layers.add(DikoraOverlayLayer(Marker(LatLong(dog.coordinates.latitude, dog.coordinates.longitude), bitmap, 0, -bitmap.height / 2)))
    }
    request.liveDogs.forEach { dog ->
        val bitmap=createHistoricalDogBitmap(context,dog.number,if(dog.fresh) "Т${dog.number}" else "П${dog.number}",if(dog.fresh) android.graphics.Color.rgb(34,126,69) else android.graphics.Color.rgb(95,95,95))
        layers.add(DikoraOverlayLayer(Marker(LatLong(dog.coordinates.latitude,dog.coordinates.longitude),bitmap,0,-bitmap.height/2)))
    }
    request.userPosition?.let { user ->
        layers.add(LocationAccuracyLayer(mapView, user))
        val bitmap = createUserMarkerBitmap(context)
        val marker = Marker(LatLong(user.coordinates.latitude, user.coordinates.longitude), bitmap, 0, -bitmap.height / 2)
        layers.add(DikoraOverlayLayer(marker))
    }
    layers.add(PlaceTapLayer(mapView, clusters, request.selectedPlaceId, request.measureActive, onMeasureTap) { point ->
        onPlaceSelected(point.placeId)
    })
    mapView.tag = markerState.copy(markerKey = markerKey, dogTrails = request.dogTrails)
}

private data class RendererViewState(
    val lastCommandId: Long? = null,
    val lastRequestedViewport: MapViewport? = null,
    val markerKey: String? = null,
    val dogTrails: List<MapDogTrail> = emptyList()
)

private interface RendererOwnedLayer

private class DogTrailLayer(paint: org.mapsforge.core.graphics.Paint) : org.mapsforge.map.layer.overlay.Polyline(paint,AndroidGraphicFactory.INSTANCE), RendererOwnedLayer

private class MeasureLayer(paint: org.mapsforge.core.graphics.Paint) : org.mapsforge.map.layer.overlay.Polyline(paint,AndroidGraphicFactory.INSTANCE), RendererOwnedLayer

private class DikoraOverlayLayer(private val marker: Marker) : Layer(), RendererOwnedLayer {
    override fun draw(
        boundingBox: org.mapsforge.core.model.BoundingBox,
        zoomLevel: Byte,
        canvas: org.mapsforge.core.graphics.Canvas,
        topLeftPoint: Point,
        rotation: Rotation
    ) = marker.draw(boundingBox, zoomLevel, canvas, topLeftPoint, rotation)

    override fun getPosition(): LatLong = marker.position
    override fun onDestroy() = marker.onDestroy()
}

private class PlaceTapLayer(
    private val mapView: MapView,
    private val clusters: List<MapPlaceCluster>,
    private val selectedPlaceId: String?,
    private val measureActive: Boolean = false,
    private val onMeasureTap: (PlaceCoordinates) -> Unit = {},
    private val onTapPlace: (MapPlacePoint) -> Unit
) : Layer(), RendererOwnedLayer {

    override fun draw(
        boundingBox: org.mapsforge.core.model.BoundingBox,
        zoomLevel: Byte,
        canvas: org.mapsforge.core.graphics.Canvas,
        topLeftPoint: Point,
        rotation: Rotation
    ) = Unit

    override fun onTap(tapLatLong: LatLong, layerXY: Point, tapXY: Point): Boolean {
        if (measureActive) {
            onMeasureTap(PlaceCoordinates(tapLatLong.latitude, tapLatLong.longitude))
            return true
        }
        val hitCluster = clusters.mapNotNull { cluster ->
            val projected = mapView.mapViewProjection.toPixels(LatLong(cluster.center.latitude, cluster.center.longitude), true)
                ?: return@mapNotNull null
            val dx = projected.x - tapXY.x
            val dy = projected.y - tapXY.y
            cluster to (dx * dx + dy * dy)
        }.filter { it.second <= (48.0 * mapView.resources.displayMetrics.density).pow(2) }
            .minByOrNull { it.second }
            ?.first ?: return false
        val selectedIndex = hitCluster.points.indexOfFirst { it.placeId == selectedPlaceId }
        val next = if (hitCluster.points.size > 1) {
            hitCluster.points[(selectedIndex + 1).mod(hitCluster.points.size)]
        } else {
            hitCluster.points.first()
        }
        onTapPlace(next)
        return true
    }
}

private class LocationAccuracyLayer(
    private val mapView: MapView,
    private val user: MapUserPosition
) : Layer(), RendererOwnedLayer {
    private val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(48, 26, 127, 255)
        style = AndroidPaint.Style.FILL
    }

    override fun draw(
        boundingBox: org.mapsforge.core.model.BoundingBox,
        zoomLevel: Byte,
        canvas: org.mapsforge.core.graphics.Canvas,
        topLeftPoint: Point,
        rotation: Rotation
    ) {
        val center = mapView.mapViewProjection.toPixels(LatLong(user.coordinates.latitude, user.coordinates.longitude), true) ?: return
        val zoom = mapView.model.mapViewPosition.zoom
        val tileSize = mapView.model.displayModel.tileSize
        val worldPixels = tileSize * 2.0.pow(zoom)
        val cosLatitude = cos(Math.toRadians(user.coordinates.latitude)).coerceAtLeast(0.01)
        val radiusPixels = (user.accuracyMeters * worldPixels / (40_075_016.686 * cosLatitude)).coerceIn(2.0, 500.0)
        AndroidGraphicFactory.getCanvas(canvas).drawCircle(center.x.toFloat(), center.y.toFloat(), radiusPixels.toFloat(), paint)
    }
}

private object MapsforgeRuntime {
    @Volatile private var initialized = false

    fun initialize(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (!initialized) {
                AndroidGraphicFactory.createInstance(context.applicationContext)
                initialized = true
            }
        }
    }
}

private fun createPlaceMarkerBitmap(context: Context, points: List<MapPlacePoint>, selected: Boolean): org.mapsforge.core.graphics.Bitmap {
    val density = context.resources.displayMetrics.density
    val size = (48f * density).toInt().coerceAtLeast(48)
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    val fill = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = PlaceOverlayProvider.categoryColorRgb(points.first().category)
    }
    val center = size / 2f
    if (selected) {
        val outerGlow = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(120, 255, 255, 255)
            style = AndroidPaint.Style.STROKE
            strokeWidth = 6f * density
        }
        canvas.drawCircle(center, center, center * 0.46f, outerGlow)
    }
    canvas.drawCircle(center, center, center * 0.42f, fill)
    val ring = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = if (selected) android.graphics.Color.WHITE else android.graphics.Color.argb(220, 255, 255, 255)
        style = AndroidPaint.Style.STROKE
        strokeWidth = (if (selected) 4f else 2f) * density
    }
    canvas.drawCircle(center, center, center * 0.42f, ring)
    val text = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textAlign = AndroidPaint.Align.CENTER
        textSize = 13f * density
        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
    }
    val label = if (points.size > 1) points.size.toString() else points.first().title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "•"
    canvas.drawText(label, center, center - (text.ascent() + text.descent()) / 2f, text)
    if (points.any(MapPlacePoint::favorite)) {
        val star = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(255, 215, 0)
            textSize = 13f * density
        }
        canvas.drawText("★", size * 0.78f, size * 0.28f, star)
    }
    return AndroidGraphicFactory.convertToBitmap(BitmapDrawable(context.resources, bitmap))
}

private fun createHistoricalDogBitmap(context: Context, number: Int, label: String = "И$number", markerColor: Int = android.graphics.Color.rgb(166, 91, 24)): org.mapsforge.core.graphics.Bitmap {
    val size = (36f * context.resources.displayMetrics.density).toInt().coerceAtLeast(36)
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    val center = size / 2f
    val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply { color = markerColor }
    canvas.drawRect(size*.08f,size*.08f,size*.92f,size*.92f,paint)
    paint.color = android.graphics.Color.WHITE; paint.style = AndroidPaint.Style.STROKE; paint.strokeWidth = size*.045f
    canvas.drawRect(size*.08f,size*.08f,size*.92f,size*.92f,paint)
    paint.style = AndroidPaint.Style.FILL; paint.textAlign = AndroidPaint.Align.CENTER; paint.textSize = size*.36f
    canvas.drawText(label,center,center-(paint.ascent()+paint.descent())/2,paint)
    return AndroidGraphicFactory.convertToBitmap(BitmapDrawable(context.resources,bitmap))
}

private fun createUserMarkerBitmap(context: Context): org.mapsforge.core.graphics.Bitmap {
    val density = context.resources.displayMetrics.density
    val size = (28f * density).toInt().coerceAtLeast(28)
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    canvas.drawCircle(size / 2f, size / 2f, size * 0.42f, AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.BLUE })
    canvas.drawCircle(size / 2f, size / 2f, size * 0.42f, AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE; style = AndroidPaint.Style.STROKE; strokeWidth = 3f * density
    })
    return AndroidGraphicFactory.convertToBitmap(BitmapDrawable(context.resources, bitmap))
}



