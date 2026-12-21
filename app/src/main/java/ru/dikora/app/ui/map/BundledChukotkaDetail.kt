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
import androidx.compose.runtime.DisposableEffect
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
    presentation: BundledPilotPresentation = remember { BundledPilotPresentation() },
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
    var selected by remember(presentation, regionId, foundPlace?.id) {
        mutableStateOf<BundledPilotPresentation.Session?>(null)
    }
    var unavailable by remember(presentation, regionId, foundPlace?.id) { mutableStateOf(false) }
    val session = selected?.takeIf { it.sample in choices }
    if (session == null) {
        overview()
        Text("Тестовые участки Чукотки · не для навигации", style = MaterialTheme.typography.bodyMedium)
        if (unavailable) Text("Подробный слой недоступен", color = MaterialTheme.colorScheme.error)
        FlowRow {
            choices.forEach { sample ->
                TextButton(
                    onClick = {
                        unavailable = false
                        val next = BundledPilotPresentation.Session(sample)
                        presentation.begin(next)
                        selected = next
                    },
                    modifier = Modifier.heightIn(min = DikoraTokens.touchTarget),
                ) { Text("Дороги: ${sample.title}") }
            }
        }
        return
    }

    val active = session.sample
    DisposableEffect(presentation, session) {
        onDispose { presentation.end(session) }
    }
    var file by remember(session) { mutableStateOf<File?>(null) }
    fun endPreview(failed: Boolean = false) {
        if (selected !== session) return
        presentation.end(session)
        unavailable = failed
        selected = null
    }
    LaunchedEffect(context, session) {
        try {
            val materialized = withContext(Dispatchers.IO) {
                BundledChukotkaPilot.materialize(active, context.cacheDir.resolve("dv-chukotka-pilot")) {
                    context.assets.open("${BundledChukotkaPilot.ASSET_DIRECTORY}/${active.filename}")
                }
            }
            if (selected === session) file = materialized
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            endPreview(failed = true)
        }
    }

    Text("${active.title} · дороги на тестовом участке")
    Text("Не для навигации · ${BundledChukotkaPilot.ATTRIBUTION}", style = MaterialTheme.typography.bodyMedium)
    Text("openstreetmap.org/copyright", style = MaterialTheme.typography.bodyMedium)
    val mapFile = file
    if (mapFile == null) {
        Text("Открываем подробный слой…")
    } else {
        val provider = remember(session, mapFile) {
            val bounds = active.bounds
            val entry = OfflineMapCatalogEntry(
                id = "debug-chukotka-${active.id}-${active.sha256.take(12)}",
                displayName = active.title, byteCount = active.bytes.toLong(), sha256 = active.sha256,
                importedAtEpochMillis = 0, state = OfflineMapState.HEADER_VALID,
                coverage = OfflineMapCoverage(bounds.south, bounds.west, bounds.north, bounds.east),
                attribution = BundledChukotkaPilot.ATTRIBUTION,
            )
            MapsforgeBasemapProvider.withAttachmentObserver(entry, mapFile) { owner, attached ->
                presentation.onLayerAttachment(session, owner, attached)
            }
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
                if (viewport.zoom < 13 || !active.hasVerifiedTile(centerPoint)) endPreview(failed = true)
            },
            onRendererError = { if (it.isNotBlank()) endPreview(failed = true) },
        )
    }
    TextButton(onClick = { endPreview() }, modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)) {
        Text("Вернуться к обзорной карте")
    }
}
