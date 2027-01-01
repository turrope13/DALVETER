package ru.dikora.app.ui.screens

import ru.dikora.app.ui.theme.DikoraBottomSheet
import ru.dikora.app.ui.theme.DikoraSwipeCommit
import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.stackDikoraSection
import ru.dikora.app.ui.theme.DikoraNatureMark
import ru.dikora.app.ui.theme.DikoraPalette
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.foundation.BorderStroke
import ru.dikora.app.ui.theme.DikoraSearchField
import ru.dikora.app.ui.theme.DikoraPageHeading
import ru.dikora.app.ui.theme.DikoraErrorState
import ru.dikora.app.ui.theme.DikoraLoadingState
import ru.dikora.app.ui.theme.DikoraAssetImage

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ru.dikora.app.data.PreferenceWriteResult
import ru.dikora.app.R
import androidx.compose.ui.res.painterResource
import ru.dikora.app.data.CoordinateDisplayFormat
import ru.dikora.app.data.CoordinateInputResult
import ru.dikora.app.data.CoordinateValidator
import ru.dikora.app.data.map.OfflineGeodesy
import ru.dikora.app.data.PlaceCoordinateFormatter
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.GpsFixPolicy
import ru.dikora.app.data.GpsLocationProvider
import ru.dikora.app.data.PlaceCategory
import ru.dikora.app.data.PlaceDraft
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.PlaceLoadResult
import ru.dikora.app.data.PlaceRepository
import ru.dikora.app.data.PlaceSaveOutcome
import ru.dikora.app.data.PlaceDeleteOutcome
import ru.dikora.app.data.PlaceVisitHistoryOuting
import ru.dikora.app.data.PlaceVisitHistorySource
import ru.dikora.app.data.PlaceVisitLoadResult
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.data.export.mapExportRecord
import ru.dikora.app.data.map.OfflineMapCatalog
import ru.dikora.app.data.map.OfflineMapCatalogEntry
import ru.dikora.app.data.map.OfflineMapImportResult
import ru.dikora.app.data.map.OfflineMapCatalogSnapshot
import ru.dikora.app.data.map.OfflineMapState
import ru.dikora.app.data.map.OfflineMapVerificationResult
import ru.dikora.app.data.map.MapViewportStore
import ru.dikora.app.data.map.mapViewportStorageKey
import ru.dikora.app.ui.components.LocalExportButton
import ru.dikora.app.ui.map.MapBasemapAvailability
import ru.dikora.app.ui.map.selectMapBasemapProvider
import ru.dikora.app.ui.map.MapSourceReadState
import ru.dikora.app.ui.map.mapSourceBlockReason
import ru.dikora.app.ui.map.mapSourceSummary
import ru.dikora.app.ui.map.MapBasemapProvider
import ru.dikora.app.ui.map.MapPlacePoint
import ru.dikora.app.ui.map.MapHistoricalDogPoint
import ru.dikora.app.ui.map.MapLiveDogPoint
import ru.dikora.app.ui.map.dogTrailColor
import ru.dikora.app.data.connect.*
import ru.dikora.app.ui.map.MapViewRequest
import ru.dikora.app.ui.map.MapCameraCommand
import ru.dikora.app.ui.map.MapUserPosition
import ru.dikora.app.ui.map.MapViewport
import ru.dikora.app.ui.map.OnlineRasterBasemapProvider
import ru.dikora.app.ui.map.MapsforgeBasemapProvider
import ru.dikora.app.ui.map.StarterBasemapOverview
import ru.dikora.app.ui.map.BundledPlace
import ru.dikora.app.ui.map.BundledChukotkaDetail
import ru.dikora.app.ui.map.BundledPilotPresentation
import ru.dikora.app.ui.map.BundledPlaceSearchPanel
import ru.dikora.app.ui.map.MapOnlinePrivacyNotice
import ru.dikora.app.ui.map.MapScaleBar
import ru.dikora.app.ui.map.MapCompass
import ru.dikora.app.ui.map.PlaceOverlayProvider
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale


internal fun formatArea(squareMeters: Double): String = when {
    squareMeters >= 1_000_000.0 -> String.format(java.util.Locale.US, "%.2f км²", squareMeters / 1_000_000.0)
    else -> String.format(java.util.Locale.US, "%.0f м²", squareMeters)
}

internal fun formatMapDistance(meters: Double): String =
    if (meters < 1000.0) "%.0f м".format(Locale.ROOT, meters)
    else "%.2f км".format(Locale.ROOT, meters / 1000.0)

@Composable
internal fun PlaceQuickChip(place: PlaceEntry, hint: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier.width(176.dp).clickable(role = Role.Button, onClick = onClick),
        shape = DikoraTokens.controlRadius,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.fillMaxWidth().padding(11.dp)) {
            Text(place.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(hint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun PlaceCard(
    place: PlaceEntry,
    photoFile: java.io.File?,
    repository: PlaceRepository,
    compact: Boolean,
    lastVisitedAt: Long?,
    onOpen: () -> Unit,
    onFavorite: () -> Unit
) {
    Card(shape = DikoraTokens.cardRadiusLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column {
            if (!compact) {
                PlacePhoto(photoFile, Modifier.fillMaxWidth().height(196.dp).clickable(role = Role.Button, onClick = onOpen))
                Row(Modifier.fillMaxWidth().padding(start = 15.dp, end = 8.dp, top = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clickable(role = Role.Button, onClick = onOpen)) {
                        Text(place.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(place.category.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    FavoritePlaceButton(place, onFavorite)
                }
                Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpen).padding(horizontal = 15.dp, vertical = 5.dp)) {
                    Text(place.description.ifBlank { "Описание пока не добавлено." }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    PlaceMetadata(place, lastVisitedAt)
                }
            } else {
                Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpen).padding(start = 10.dp, end = 6.dp, top = 10.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    PlacePhoto(photoFile, Modifier.size(width = 70.dp, height = 64.dp))
                    Column(Modifier.padding(start = 10.dp).weight(1f)) {
                        Text(place.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(place.category.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text(place.description.ifBlank { if (place.latitude != null) "Координаты сохранены" else "Без описания" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FavoritePlaceButton(place, onFavorite)
                }
                Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpen).padding(horizontal = 12.dp, vertical = 4.dp)) {
                    PlaceMetadata(place, lastVisitedAt)
                }
            }
            LocalExportButton(
                request = ru.dikora.app.data.export.LocalExportRequest("MAP", "PLACE", place.id, "MAP-${place.name}")
            )
        }
    }
}

@Composable
private fun FavoritePlaceButton(place: PlaceEntry, onFavorite: () -> Unit) {
    IconButton(onClick = onFavorite) {
        Icon(
            if (place.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = if (place.isFavorite) "Убрать из избранного" else "Добавить в избранное",
            tint = if (place.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlaceMetadata(place: PlaceEntry, lastVisitedAt: Long?) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text("Создано ${formatPlaceDate(place.createdAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        lastVisitedAt?.let { Text("Посещено ${formatPlaceDate(it)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary) }
        if (place.latitude != null && place.longitude != null) {
            Icon(Icons.Rounded.LocationOn, contentDescription = "Координаты сохранены", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
internal fun PlacePhoto(file: java.io.File?, modifier: Modifier = Modifier) {
    val preview = localPreviewState(file, 512) { requireNotNull(file) }
    Box(
        modifier.clip(DikoraTokens.controlRadius).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        if (preview is LocalPreview.Ready) {
            Image(preview.bitmap.asImageBitmap(), contentDescription = "Фотография места", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Icon(Icons.Rounded.Place, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
internal fun EmptyPlacesState(onAdd: () -> Unit) {
    Card(shape = DikoraTokens.cardRadiusLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            DikoraAssetImage(
                assetPath = "visual/dv_state_empty_waypoints.webp",
                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                contentDescription = "Сохранённые места",
                modifier = Modifier.fillMaxWidth().height(110.dp),
                shape = DikoraTokens.cardRadius,
                fallbackIcon = Icons.Rounded.Place
            )
            Spacer(Modifier.height(12.dp))
            Text("Каталог мест пока пуст", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("Добавь первое место — название можно дополнить описанием, координатами и фотографиями.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = onAdd) { Text("Добавить первое место") }
        }
    }
}

@Composable
internal fun ErrorCard(message: String, onRetry: () -> Unit) {
    DikoraErrorState(message = message, retryLabel = "Повторить чтение", onRetry = onRetry)
}

@Composable
internal fun MapUnavailableCard(
    pointCount: Int,
    selectedPlaceName: String?,
    explanation: String? = null,
    onRetrySource: (() -> Unit)? = null,
) {
    Card(shape = DikoraTokens.cardRadiusLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Icon(Icons.Rounded.Place, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
            Text("Настоящая карта пока не подключена", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                explanation ?: "В проекте нет картографического источника. Мы не показываем фиктивную карту и не загружаем публичные тайлы. Сохранённые места и их координаты остаются в личной библиотеке.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                if (pointCount == 0) "Сохранённых мест с координатами: 0" else "Точек с сохранёнными координатами для будущей карты: $pointCount",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            selectedPlaceName?.let { Text("Выбрано место: $it", style = MaterialTheme.typography.bodySmall) }
            onRetrySource?.let { retry -> TextButton(onClick = retry) { Text("Повторить чтение офлайн-карты") } }
            Text("Координаты не отправляются внешним сервисам. Открыть внешнюю карту можно только вручную из карточки места.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun PlaceDetailSheetContent(
    place: PlaceEntry,
    repository: PlaceRepository,
    visitLinks: PlaceVisitLoadResult?,
    placeVisitStore: PlaceVisitStore,
    outings: List<PlaceVisitHistoryOuting>,
    livePlaceIds: Set<String>,
    mapOnly: Boolean = false,
    onOpenOuting: (String) -> Unit,
    onCreateOutingAtPlace: () -> Unit,
    onOpenWeather: () -> Unit,
    onOpenFieldMode: (String) -> Unit,
    onFavorite: () -> Unit,
    onDismiss: () -> Unit,
    onEdit: (PlaceEntry) -> Unit,
    onDeleted: (PlaceDeleteOutcome) -> Unit,
    onFailure: (String) -> Unit
) {
    var confirmDelete by remember(place.id) { mutableStateOf(false) }
    var coordinateFormat by remember(place.id) { mutableStateOf(CoordinateDisplayFormat.DECIMAL) }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val visitHistory = (visitLinks as? PlaceVisitLoadResult.Success)?.let { result ->
        val liveVersions = outings.associate { it.id to it.updatedAt }
        val linkedIds = placeVisitStore.linkedOutingIds(result.links, place.id, livePlaceIds, liveVersions).toSet()
        outings.filter { it.id in linkedIds }.sortedByDescending(PlaceVisitHistoryOuting::startedAt)
    }.orEmpty()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(place.name, modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
            IconButton(onClick = onFavorite) {
                Icon(if (place.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (place.isFavorite) "Убрать из избранного" else "Добавить в избранное",
                    tint = if (place.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { onEdit(place) }) { Icon(Icons.Rounded.Edit, contentDescription = "Редактировать место") }
        }
                Text("ОБЗОР", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                place.photoFileNames.firstOrNull()?.let { mainPhoto ->
                    PlacePhoto(repository.photoFile(mainPhoto), Modifier.fillMaxWidth().height(166.dp))
                }
                Text(place.category.label, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                Text(place.description.ifBlank { "Описание не добавлено." }, color = if (place.description.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    Text(" Создано ${formatPlaceDate(place.createdAt)}", style = MaterialTheme.typography.bodySmall)
                }
                when (val historyResult = visitLinks) {
                    null -> Text("Проверяем дату последнего посещения…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    is PlaceVisitLoadResult.Failure -> Text("Дата посещения недоступна: ${historyResult.message}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    is PlaceVisitLoadResult.Success -> visitHistory.firstOrNull()?.let { recent ->
                        Text("Последнее посещение · ${formatPlaceDate(recent.startedAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    } ?: Text("Посещения ещё не зарегистрированы.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text(" Личное · хранится на устройстве", style = MaterialTheme.typography.bodySmall)
                }

                if (place.latitude != null && place.longitude != null) {
                    Spacer(Modifier.height(4.dp))
                    Text("КООРДИНАТЫ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CoordinateDisplayFormat.entries.forEach { format ->
                            FilterChip(selected = coordinateFormat == format, onClick = { coordinateFormat = format }, label = {
                                Text(when (format) {
                                    CoordinateDisplayFormat.DECIMAL -> "DD"
                                    CoordinateDisplayFormat.DEGREES_MINUTES -> "DDM"
                                    CoordinateDisplayFormat.DEGREES_MINUTES_SECONDS -> "DMS"
                                })
                            })
                        }
                    }
                    Text(
                        PlaceCoordinateFormatter.format(place.latitude, place.longitude, coordinateFormat),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text("Широта ${place.latitude} · Долгота ${place.longitude}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = {
                            clipboard.setText(AnnotatedString("${place.latitude}, ${place.longitude}"))
                        }) { Icon(painterResource(R.drawable.dv_action_copy), contentDescription = null); Text("Копировать DD") }
                        TextButton(onClick = {
                            val lat = place.latitude
                            val lon = place.longitude
                            val uri = android.net.Uri.parse("geo:$lat,$lon?q=$lat,$lon(${android.net.Uri.encode(place.name)})")
                            val intent = Intent(Intent.ACTION_VIEW, uri)
                            if (intent.resolveActivity(context.packageManager) == null) {
                                onFailure("На устройстве не найдено приложение, которое может открыть координаты.")
                            } else {
                                runCatching { context.startActivity(Intent.createChooser(intent, "Открыть координаты")) }
                                    .onFailure { onFailure("Не удалось открыть внешнее картографическое приложение.") }
                            }
                        }) { Icon(Icons.Rounded.Place, contentDescription = null); Text("Открыть карту") }
                    }
                } else {
                    Text("Координаты не сохранены.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                Text("ЗАМЕТКИ И ФОТОГРАФИИ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                if (place.photoFileNames.isNotEmpty()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        place.photoFileNames.forEach { name ->
                            PlacePhoto(repository.photoFile(name), Modifier.size(width = 150.dp, height = 110.dp))
                        }
                    }
                } else Text("Фотографий нет. Добавь их через редактирование места.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!mapOnly) TextButton(onClick = onCreateOutingAtPlace, enabled = place.id in livePlaceIds, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Text("  Начать выезд с этим местом")
                }
                if (!mapOnly) TextButton(onClick = onOpenWeather, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Cloud, contentDescription = null)
                    Text("  Погодная история для этого места")
                }
                if (place.id !in livePlaceIds) {
                    Text("Связь с выездом недоступна: ID места неоднозначен.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(5.dp))
                Text("ИСТОРИЯ ПОСЕЩЕНИЙ", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                when (val result = visitLinks) {
                    null -> Text("Загружаем историю…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    is PlaceVisitLoadResult.Failure -> Text(
                        "${result.message} История временно недоступна; дневник и места не изменены.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    is PlaceVisitLoadResult.Success -> if (visitHistory.isEmpty()) {
                        Text(
                            "Связанных выездов пока нет.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        visitHistory.forEach { outing ->
                            Card(
                                onClick = { onOpenOuting(outing.id) }, enabled = !mapOnly,
                                modifier = Modifier.fillMaxWidth().padding(top = 7.dp),
                                shape = DikoraTokens.controlRadius,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                    Text(formatPlaceDate(outing.startedAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    Text(outing.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(outing.kindLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (!mapOnly) Text("Открыть выезд", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            if (!mapOnly) TextButton(onClick = { onOpenFieldMode(outing.id) }, modifier = Modifier.fillMaxWidth()) {
                                Text("Открыть связанную поездку в FIELD MODE")
                            }
                        }
                    }
                }
            }
        // §3.5 Swipe Commit: gesture path commits directly (66% threshold +
        // armed feedback), while the regular button keeps the confirmation
        // dialog — the gesture is never the only way to delete.
        DikoraSwipeCommit(
            label = "Удалить место",
            hint = "Свайпните вправо",
            commitButtonLabel = "Удалить…",
            onCommit = {
                scope.launch {
                    repository.deletePlace(place.id)
                        .onSuccess(onDeleted)
                        .onFailure { onFailure(it.message ?: "Не удалось удалить место.") }
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("place-detail-swipe-delete"),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            TextButton(onClick = { confirmDelete = true }) {
                Icon(Icons.Rounded.Delete, contentDescription = null)
                Text("Удалить")
            }
            TextButton(onClick = onDismiss) { Text("Закрыть") }
        }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Удалить место?") },
            text = { Text("Запись и её локальные фотографии будут удалены. Это действие нельзя отменить.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        repository.deletePlace(place.id)
                            .onSuccess(onDeleted)
                            .onFailure { onFailure(it.message ?: "Не удалось удалить место.") }
                    }
                }) { Text("Удалить") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Отмена") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlaceEditorDialog(
    repository: PlaceRepository,
    initial: PlaceEntry?,
    initialCoordinates: PlaceCoordinates?,
    onDismiss: () -> Unit,
    onSaved: (PlaceSaveOutcome) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gps = remember(context) { GpsLocationProvider(context) }
    val contentMaxHeight = dialogContentMaxHeight(510.dp)
    var name by remember(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var description by remember(initial?.id) { mutableStateOf(initial?.description.orEmpty()) }
    var category by remember(initial?.id) { mutableStateOf(initial?.category ?: PlaceCategory.OTHER) }
    var latitude by remember(initial?.id, initialCoordinates) { mutableStateOf(initial?.latitude?.toString() ?: initialCoordinates?.latitude?.toString().orEmpty()) }
    var longitude by remember(initial?.id, initialCoordinates) { mutableStateOf(initial?.longitude?.toString() ?: initialCoordinates?.longitude?.toString().orEmpty()) }
    var gpsAccuracyMeters by remember(initial?.id) { mutableStateOf<Float?>(null) }
    var favorite by remember(initial?.id) { mutableStateOf(initial?.isFavorite ?: false) }
    val creationPreview = remember(initial?.id) { initial?.createdAt ?: System.currentTimeMillis() }
    val retainedPhotos = remember(initial?.id) { mutableStateListOf<String>().apply { addAll(initial?.photoFileNames.orEmpty()) } }
    val newPhotoUris = remember { mutableStateListOf<Uri>() }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }

    var pendingMove by remember(initial?.id) { mutableStateOf<CoordinateInputResult.Valid?>(null) }
    fun saveConfirmed(coordinates: PlaceCoordinates?) {
        if (loading) return
        loading = true
        scope.launch {
            val result = repository.savePlace(
                PlaceDraft(
                    id = initial?.id,
                    name = name,
                    description = description,
                    category = category,
                    latitude = coordinates?.latitude,
                    longitude = coordinates?.longitude,
                    createdAt = initial?.createdAt,
                    photoFileNames = retainedPhotos.toList(),
                    isFavorite = favorite,
                    isPrivate = true
                ),
                newPhotoUris.toList()
            )
            loading = false
            result.onSuccess(onSaved).onFailure {
                errorMessage = it.message ?: "Не удалось сохранить место."
            }
        }
    }

    pendingMove?.let { change ->
        AlertDialog(
            onDismissRequest = { pendingMove = null },
            title = { Text("Изменить положение места?") },
            text = { Text(change.coordinates?.let { "Новые координаты: ${it.latitude}, ${it.longitude}" }
                ?: "Координаты будут удалены. Место останется в списке.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingMove = null
                    saveConfirmed(change.coordinates)
                }) { Text("Подтвердить") }
            },
            dismissButton = { TextButton(onClick = { pendingMove = null }) { Text("Отмена") } },
        )
    }

    fun requestGps() {
        if (loading) return
        loading = true
        scope.launch {
            errorMessage = null
            try {
                val fix: Location = withTimeout(30_000) { gps.requestSingleFix() }
                val parsed = CoordinateValidator.parse(fix.latitude.toString(), fix.longitude.toString())
                if (parsed !is CoordinateInputResult.Valid || parsed.coordinates == null) {
                    errorMessage = "GPS вернул некорректные координаты."
                } else if (!GpsFixPolicy.isAcceptableAccuracy(fix.accuracy.takeIf { fix.hasAccuracy() })) {
                    errorMessage = "GPS-сигнал недостаточно точный (предел ±${GpsFixPolicy.MAX_ACCEPTED_ACCURACY_METERS.toInt()} м). Координаты не подставлены."
                } else {
                    latitude = fix.latitude.toString()
                    longitude = fix.longitude.toString()
                    gpsAccuracyMeters = fix.accuracy
                }
            } catch (_: kotlinx.coroutines.TimeoutCancellationException) {
                errorMessage = "Не удалось получить GPS-координаты за 30 секунд. Попробуй на открытом месте."
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: SecurityException) {
                errorMessage = "Нет разрешения на точную геолокацию. Разреши доступ и повтори попытку."
            } catch (error: Throwable) {
                errorMessage = error.message ?: "Не удалось определить местоположение."
            } finally {
                loading = false
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        val fineGranted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (fineGranted) requestGps()
        else errorMessage = "Для получения координат требуется разрешение на точную геолокацию. Приблизительное местоположение не используется."
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        val room = 6 - retainedPhotos.size - newPhotoUris.size
        if (uris.size > room) errorMessage = "Для одного места можно сохранить не более 6 фотографий."
        else newPhotoUris.addAll(uris)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Новое место" else "Редактировать место", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = contentMaxHeight).verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Название *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Описание") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(DikoraTokens.spaceSmall))
                Text("Категория", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    PlaceCategory.entries.forEach { option ->
                        FilterChip(selected = category == option, onClick = { category = option }, label = { Text(option.label) })
                    }
                }
                OutlinedTextField(
                    value = latitude,
                    onValueChange = { latitude = it; gpsAccuracyMeters = null },
                    label = { Text("Широта") },
                    placeholder = { Text("−90 … 90") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = longitude,
                    onValueChange = { longitude = it; gpsAccuracyMeters = null },
                    label = { Text("Долгота") },
                    placeholder = { Text("−180 … 180") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(
                    onClick = {
                        val fineGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        if (fineGranted) requestGps()
                        else permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
                    },
                    enabled = !loading
                ) {
                    Icon(Icons.Rounded.MyLocation, contentDescription = null)
                    Text(if (loading) "Определяем GPS…" else "Определить моё местоположение")
                }
                Text("Разрешение запрашивается только после нажатия. Используется разовый GPS-запрос.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                gpsAccuracyMeters?.let { accuracy ->
                    Text("Точность последнего GPS-фикса: ±${accuracy.toInt()} м", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { photoPicker.launch("image/*") }, enabled = retainedPhotos.size + newPhotoUris.size < 6) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Text("Добавить фото (${retainedPhotos.size + newPhotoUris.size}/6)")
                }
                if (retainedPhotos.isNotEmpty()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        retainedPhotos.toList().forEach { fileName ->
                            Box {
                                PlacePhoto(repository.photoFile(fileName), Modifier.size(86.dp))
                                IconButton(
                                    onClick = { retainedPhotos.remove(fileName) },
                                    modifier = Modifier.align(Alignment.TopEnd).size(28.dp).background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f), CircleShape)
                                ) { Icon(Icons.Rounded.Close, contentDescription = "Убрать фото", modifier = Modifier.size(18.dp)) }
                            }
                        }
                    }
                }
                if (newPhotoUris.isNotEmpty()) {
                    Text("Выбрано новых фото: ${newPhotoUris.size}. Они будут скопированы в закрытый каталог приложения при сохранении.", style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(selected = favorite, onClick = { favorite = !favorite }, label = { Text("Избранное") }, leadingIcon = { Icon(Icons.Rounded.Favorite, null, modifier = Modifier.size(16.dp)) })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(" Личное · хранится на устройстве и не публикуется", style = MaterialTheme.typography.bodySmall)
                }
                Text("Создано: ${formatPlaceDate(creationPreview)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !loading && name.isNotBlank(),
                onClick = {
                    val coordinateResult = CoordinateValidator.parse(latitude, longitude)
                    if (coordinateResult is CoordinateInputResult.Invalid) {
                        errorMessage = coordinateResult.message
                    } else {
                        val coordinates = (coordinateResult as CoordinateInputResult.Valid).coordinates
                        if (initial != null && (initial.latitude != coordinates?.latitude ||
                                initial.longitude != coordinates?.longitude)) {
                            pendingMove = coordinateResult
                        } else saveConfirmed(coordinates)
                    }
                }
            ) { Text(if (loading) "Сохраняем…" else "Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !loading) { Text("Отмена") } }
    )
}

@Composable
internal fun dialogContentMaxHeight(preferred: Dp): Dp {
    val available = (LocalConfiguration.current.screenHeightDp.dp - 220.dp).coerceAtLeast(180.dp)
    return minOf(preferred, available)
}

@Composable
private fun ScreenHeading(title: String, subtitle: String) {
    DikoraPageHeading(title, subtitle)
}

private fun formatDirectDistance(from: PlaceCoordinates, to: PlaceCoordinates): String {
    val earthRadiusMeters = 6_371_008.8
    val lat1 = Math.toRadians(from.latitude)
    val lat2 = Math.toRadians(to.latitude)
    val deltaLat = lat2 - lat1
    val deltaLon = Math.toRadians(to.longitude - from.longitude)
    val a = kotlin.math.sin(deltaLat / 2).let { it * it } +
        kotlin.math.cos(lat1) * kotlin.math.cos(lat2) * kotlin.math.sin(deltaLon / 2).let { it * it }
    val distanceMeters = 2 * earthRadiusMeters * kotlin.math.asin(kotlin.math.sqrt(a.coerceIn(0.0, 1.0)))
    return if (distanceMeters < 1000) "${distanceMeters.toInt()} м" else "%.1f км".format(Locale.ROOT, distanceMeters / 1000)
}

internal fun mapStateLabel(state: OfflineMapState): String = when (state) {
    OfflineMapState.CANDIDATE -> "импортирован (ожидает проверки)"
    OfflineMapState.VERIFYING -> "проверяется…"
    OfflineMapState.HEADER_VALID -> "сигнатура проверена"
    OfflineMapState.RENDERER_OPENED -> "заголовок открыт"
    OfflineMapState.RENDER_VERIFIED -> "блоки данных проверены"
    OfflineMapState.OPEN_FAILED -> "ошибка открытия"
}

internal fun formatMapBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> "%.2f ГиБ".format(Locale.ROOT, bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L -> "%.1f МиБ".format(Locale.ROOT, bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> "%.1f КиБ".format(Locale.ROOT, bytes / 1024.0)
    else -> "$bytes Б"
}

internal fun formatPlaceDate(millis: Long): String = SimpleDateFormat("d MMM yyyy", Locale("ru")).format(Date(millis))

/**
 * Camera controls belong to the screen, not to the renderer. Keep them out of the map rectangle:
 * the provider can display status, attribution and retry UI at any edge. Only the map itself
 * has a fixed height; the outer list scrolls through a blocking card of any text height.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MapViewportPanel(
    showSurface: Boolean,
    viewportHeight: Dp,
    viewport: MapViewport?,
    gpsBusy: Boolean,
    onGps: () -> Unit,
    onLayers: () -> Unit,
    onZoom: (Int) -> Unit,
    onResetNorth: () -> Unit,
    measureActive: Boolean = false,
    measureSummary: String = "",
    onMeasureToggle: () -> Unit = {},
    onMeasureClear: () -> Unit = {},
    onMeasureUndo: () -> Unit = {},
    onMeasureClose: () -> Unit = {},
    onMeasurePinGps: () -> Unit = {},
    measureGpsReady: Boolean = false,
    measureCanClose: Boolean = false,
    measureClosed: Boolean = false,
    measureCanCopy: Boolean = false,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (showSurface) {
                MapCompass(
                    rotationDegrees = viewport?.rotationDegrees ?: 0f,
                    onResetNorth = onResetNorth, enabled = viewport != null,
                )
                Spacer(Modifier.width(8.dp))
            }
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                MapReferenceControl(Icons.Rounded.Layers, "Слои карты", true, onLayers)
                if (showSurface) {
                    MapReferenceControl(Icons.Rounded.Remove, "Отдалить", viewport != null) { onZoom(-1) }
                    MapReferenceControl(Icons.Rounded.Add, "Приблизить", viewport != null) { onZoom(1) }
                }
                MapReferenceControl(Icons.Rounded.MyLocation, if (gpsBusy) "GPS…" else "Моё местоположение", !gpsBusy, onGps)
                MapReferenceControl(
                    Icons.Rounded.Straighten,
                    if (measureActive) "Измерение включено" else "Измерить расстояние",
                    true,
                    onClick = onMeasureToggle,
                )
            }
        }
        if (measureActive) {
            Text(
                text = measureSummary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth(),
            )
            val measureClipboard = LocalClipboardManager.current
            val actions: @Composable (Boolean) -> Unit = { stacked ->
                if (measureCanClose) {
                    MapMeasureAction(
                        if (measureClosed) "Контур ✓" else "Замкнуть", stacked,
                        enabled = !measureClosed, onClick = onMeasureClose,
                    )
                }
                MapMeasureAction("1-я от GPS", stacked, enabled = measureGpsReady && !measureClosed, onClick = onMeasurePinGps)
                MapMeasureAction("− точка", stacked, onClick = onMeasureUndo)
                MapMeasureAction("Сбросить", stacked, onClick = onMeasureClear)
                MapMeasureAction(
                    "Копировать", stacked, enabled = measureCanCopy,
                    onClick = { measureClipboard.setText(AnnotatedString(measureSummary)) },
                )
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val fontScale = LocalDensity.current.fontScale
                if (fontScale >= 1.3f && stackDikoraSection(maxWidth.value, fontScale)) {
                    // Let every label wrap against the full available width; the outer list
                    // scrolls through the controls and the unchanged map rectangle.
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        actions(true)
                    }
                } else {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        actions(false)
                    }
                }
            }
        }
        if (showSurface) {
            Box(Modifier.fillMaxWidth().height(viewportHeight).clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)) { content() }
            MapScaleBar(viewport = viewport)
        } else {
            content()
        }
    }
}

@Composable
private fun MapMeasureAction(
    label: String,
    stacked: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val actionSize = Modifier.heightIn(min = 48.dp)
    TextButton(onClick = onClick, enabled = enabled, modifier = if (stacked) actionSize.fillMaxWidth() else actionSize) {
        if (stacked) {
            Text(label, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        } else {
            Text(label)
        }
    }
}

@Composable
private fun MapReferenceControl(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(48.dp)) { Icon(icon, contentDescription = label, modifier = Modifier.size(22.dp)) }
    }
}
