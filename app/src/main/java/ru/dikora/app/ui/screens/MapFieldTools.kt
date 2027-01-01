package ru.dikora.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import ru.dikora.app.data.InternalPlacePhotoStorage
import ru.dikora.app.data.JournalPlaceVisitHistorySource
import ru.dikora.app.data.LocalPlaceRepository
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.data.journal.InternalJournalPhotoStore
import ru.dikora.app.data.journal.JournalDatabase
import ru.dikora.app.data.journal.JournalRepository
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ru.dikora.app.ui.theme.DalveterBackAction
import ru.dikora.app.ui.theme.DalveterRadius
import ru.dikora.app.ui.theme.DalveterStroke
import ru.dikora.app.ui.theme.rememberDalveterSurfaces

@Composable
internal fun MapToolsCard(open: () -> Unit) {
    val surfaces = rememberDalveterSurfaces()
    Surface(
        modifier = Modifier.fillMaxWidth()
            .testTag("map-tools-open").clickable(role = Role.Button, onClick = open),
        color = surfaces.cardElevated,
        shape = RoundedCornerShape(DalveterRadius.control),
        border = BorderStroke(DalveterStroke.contour, surfaces.cardContour),
    ) {
        Row(
            Modifier.heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Explore, null, tint = surfaces.swiss.accentText)
            Text(MapToolPage.MENU.title, style = MaterialTheme.typography.titleSmall, color = surfaces.swiss.ink)
        }
    }
}

@Composable
internal fun MapFieldTools(page: MapToolPage, navigate: (MapToolPage?) -> Unit) =
    MapFieldTools(page, navigate, null)

@Composable
internal fun MapFieldTools(page: MapToolPage, navigate: (MapToolPage?) -> Unit, onOpenPreparation: (() -> Unit)?) {
    if (page == MapToolPage.PLACES) {
        // PlacesScreen owns its LazyColumn. Never nest it in the scrolling tool menu.
        val app = LocalContext.current.applicationContext
        val visits = remember(app) { PlaceVisitStore(app) }
        val places = remember(app) { LocalPlaceRepository(LocalStore(app), InternalPlacePhotoStorage(app)) }
        val history = remember(visits) {
            JournalPlaceVisitHistorySource(JournalRepository(JournalDatabase.get(app), InternalJournalPhotoStore(app), visits))
        }
        Column(Modifier.fillMaxSize()) {
            DalveterBackAction(label = "К инструментам", onClick = { navigate(page.parent()) },
                modifier = Modifier.fillMaxWidth().testTag("map-tools-back"))
            PlacesScreen(repository = places, historySource = history, placeVisitStore = visits,
                onOpenOuting = {}, mapOnly = true, networkMapsEnabled = false)
        }
        return
    }
    key(page) {
        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp)
                .semantics { paneTitle = page.title },
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DalveterBackAction(
                label = if (page == MapToolPage.MENU) "К карте" else "К инструментам",
                onClick = { navigate(page.parent()) },
                modifier = Modifier.fillMaxWidth().testTag("map-tools-back"),
            )
            ru.dikora.app.ui.theme.DalveterSectionHeader(page.title)
            when (page) {
                MapToolPage.MENU -> {
                    ru.dikora.app.ui.theme.DalveterActionGrid(
                        actions = MapToolPage.entries.filter { it != MapToolPage.MENU }.map { child ->
                            ru.dikora.app.ui.theme.DalveterAction(child.title, "map-tools-${child.name}") {
                                navigate(child)
                            }
                        },
                        enabled = true,
                    )
                    onOpenPreparation?.let { ReleaseV104TripCard(it) }
                    Text("Компас и барометр зависят от датчиков устройства. Координаты вводятся вручную.",
                        style = MaterialTheme.typography.bodyMedium)
                }
                MapToolPage.PLACES -> Unit
                MapToolPage.TRACK -> TrackRecordingPanel()
                MapToolPage.GPX -> TrackGpxPreviewPanel()
                MapToolPage.COMPASS -> FieldCompassPanel(embeddedInDirectTool = true)
                MapToolPage.PRESSURE -> FieldBarometerPanel(compactLabels = true)
                MapToolPage.COORDINATES -> FieldCoordinateConverter(compactLabels = true)
            }
        }
    }
}
