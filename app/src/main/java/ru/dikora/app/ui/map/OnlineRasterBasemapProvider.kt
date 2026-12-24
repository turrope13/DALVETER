package ru.dikora.app.ui.map

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.map.initialOnlineMapViewport
import ru.dikora.app.data.map.onlineMapViewport

internal class OnlineRasterBasemapProvider : MapBasemapProvider {
    override val availability = MapBasemapAvailability.Available(
        attribution = "© OpenStreetMap contributors",
        offlineCapable = false
    )

    @Composable
    override fun Content(
        request: MapViewRequest,
        modifier: Modifier,
        onPlaceSelected: (String) -> Unit,
        onMeasureTap: (PlaceCoordinates) -> Unit,
        onViewportChanged: (MapViewport) -> Unit,
        onRendererError: (String) -> Unit
    ) {
        var viewport by remember {
            mutableStateOf(
                initialOnlineMapViewport(
                    commanded = request.cameraCommand?.viewport,
                    saved = request.viewport,
                    contextualCenter = request.initialCenter ?: request.userPosition?.coordinates
                        ?: request.points.firstOrNull()?.coordinates,
                )
            )
        }
        LaunchedEffect(request.cameraCommand?.commandId) {
            request.cameraCommand?.viewport?.let { viewport = onlineMapViewport(it) }
        }
        LaunchedEffect(viewport) { onViewportChanged(viewport) }
        OnlineRasterSurface(
            latitude = viewport.center.latitude,
            longitude = viewport.center.longitude,
            zoom = viewport.zoom,
            modifier = modifier,
            points = request.points,
            showZoomControls = !request.externalZoomControls,
            onPlaceSelected = onPlaceSelected,
            onRendererError = onRendererError,
            userPosition = request.userPosition,
            onZoomChanged = { viewport = viewport.copy(zoom = it) },
            onCenterChanged = { latitude, longitude ->
                viewport = viewport.copy(center = PlaceCoordinates(latitude, longitude))
            }
        )
    }
}
