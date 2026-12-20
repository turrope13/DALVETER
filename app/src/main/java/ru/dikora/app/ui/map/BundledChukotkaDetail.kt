package ru.dikora.app.ui.map

import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.dikora.app.BuildConfig
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.map.BundledChukotkaPilot
import ru.dikora.app.data.map.OfflineMapCatalogEntry
import ru.dikora.app.data.map.OfflineMapCoverage
import ru.dikora.app.data.map.OfflineMapState
import ru.dikora.app.ui.theme.DikoraTokens
import java.io.File

/** An explicitly opened debug preview; does not become an active installed map. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BundledChukotkaDetail(
    regionId: String?,
    foundPlace: BundledPlace?,
    userMapRequested: Boolean,
    overview: @Composable () -> Unit,
) {
    val choices = BundledChukotkaPilot.choices(
        BuildConfig.DEBUG, BuildConfig.APPLICATION_ID, regionId, starterAvailable = true,
        userMapRequested = userMapRequested,
        foundPlace = foundPlace?.coordinates?.let { BundledChukotkaPilot.Point(it.latitude, it.longitude) },
    )
    if (choices.isEmpty()) {
        overview()
        return
    }
    val context = LocalContext.current.applicationContext
    var selected by remember(regionId, foundPlace?.id) { mutableStateOf<BundledChukotkaPilot.Sample?>(null) }
    var unavailable by remember(regionId, foundPlace?.id) { mutableStateOf(false) }
    val active = selected?.takeIf { it in choices }
    if (active == null) {
        overview()
        Text("Тестовые участки Чукотки · не для навигации", style = MaterialTheme.typography.bodyMedium)
        if (unavailable) Text("Подробный слой недоступен", color = MaterialTheme.colorScheme.error)
        FlowRow {
            choices.forEach { sample ->
                TextButton(
                    onClick = { unavailable = false; selected = sample },
                    modifier = Modifier.heightIn(min = DikoraTokens.touchTarget),
                ) { Text("Дороги: ${sample.title}") }
            }
        }
        return
    }

    var file by remember(active) { mutableStateOf<File?>(null) }
    fun fallback() {
        if (selected == active) { unavailable = true; selected = null }
    }
    LaunchedEffect(context, active) {
        try {
            file = withContext(Dispatchers.IO) {
                BundledChukotkaPilot.materialize(active, context.cacheDir.resolve("dv-chukotka-pilot")) {
                    context.assets.open("${BundledChukotkaPilot.ASSET_DIRECTORY}/${active.filename}")
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            fallback()
        }
    }

    Text("${active.title} · дороги на тестовом участке")
    Text("Не для навигации · ${BundledChukotkaPilot.ATTRIBUTION}", style = MaterialTheme.typography.bodyMedium)
    Text("openstreetmap.org/copyright", style = MaterialTheme.typography.bodyMedium)
    val mapFile = file
    if (mapFile == null) {
        Text("Открываем подробный слой…")
    } else {
        val provider = remember(active, mapFile) {
            val bounds = active.bounds
            val entry = OfflineMapCatalogEntry(
                id = "debug-chukotka-${active.id}-${active.sha256.take(12)}",
                displayName = active.title, byteCount = active.bytes.toLong(), sha256 = active.sha256,
                importedAtEpochMillis = 0, state = OfflineMapState.HEADER_VALID,
                coverage = OfflineMapCoverage(bounds.south, bounds.west, bounds.north, bounds.east),
                attribution = BundledChukotkaPilot.ATTRIBUTION,
            )
            MapsforgeBasemapProvider(entry, mapFile)
        }
        val center = active.center
        provider.Content(
            request = MapViewRequest(
                points = emptyList(),
                viewport = MapViewport(PlaceCoordinates(center.latitude, center.longitude), zoom = 16, rotationDegrees = 0f),
            ),
            modifier = Modifier.fillMaxWidth().height(300.dp),
            onViewportChanged = { viewport ->
                val centerPoint = BundledChukotkaPilot.Point(viewport.center.latitude, viewport.center.longitude)
                if (viewport.zoom < 13 || !active.hasVerifiedTile(centerPoint)) fallback()
            },
            onRendererError = { if (it.isNotBlank()) fallback() },
        )
    }
    TextButton(onClick = { selected = null }, modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)) {
        Text("Вернуться к обзорной карте")
    }
}
