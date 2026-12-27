package ru.dikora.app.ui.screens

import ru.dikora.app.R
import androidx.compose.ui.res.painterResource
import ru.dikora.app.ui.theme.DikoraStateKind
import ru.dikora.app.ui.theme.DikoraStateView
import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.data.appearance.AppearanceCardShape
import ru.dikora.app.data.appearance.AppearanceDensity
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.isDalveterPremiumAppearance
import ru.dikora.app.ui.theme.DikoraPageHeading
import ru.dikora.app.ui.theme.DikoraScenicHeading
import ru.dikora.app.ui.theme.DikoraSecondaryButton
import ru.dikora.app.ui.theme.DikoraAssetImage

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Image
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Water
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dikora.app.data.PlaceCategory
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.PlaceLinkChange
import ru.dikora.app.data.PlaceLoadResult
import ru.dikora.app.data.PlaceRepository
import ru.dikora.app.data.PlaceVisitLoadResult
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.data.gear.GearLoadResult
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.journal.HuntOutcome
import ru.dikora.app.data.journal.InternalJournalPhotoStore
import ru.dikora.app.data.journal.JournalEventDraft
import ru.dikora.app.data.journal.JournalDashboardPeriod
import ru.dikora.app.data.journal.selectJournalDashboard
import ru.dikora.app.data.journal.journalDurationSummary
import ru.dikora.app.data.journal.JournalCalendarEntry
import ru.dikora.app.data.journal.journalCalendarAnalytics
import ru.dikora.app.data.journal.journalPlanCoverage
import ru.dikora.app.data.planner.PlannerOutingSummary
import ru.dikora.app.data.planner.summarizeTripDurations
import ru.dikora.app.data.journal.personalActivitySummary
import ru.dikora.app.data.journal.recentJournalCalendarMonths
import ru.dikora.app.data.journal.calculateJournalStatistics
import ru.dikora.app.data.journal.JournalActivityPeriod
import ru.dikora.app.data.journal.compareJournalActivity
import ru.dikora.app.data.journal.journalActivitySource
import ru.dikora.app.data.journal.calculateHuntingJournalSummary
import ru.dikora.app.data.journal.selectJournalEvents
import ru.dikora.app.data.journal.unambiguousJournalOutings
import ru.dikora.app.data.journal.calculateFishingAnalytics
import ru.dikora.app.data.journal.JournalEventEntity
import ru.dikora.app.data.journal.JournalEventType
import ru.dikora.app.data.journal.JournalEventWithPhotos
import ru.dikora.app.data.journal.JournalGearListResult
import ru.dikora.app.data.journal.JournalGearRepository
import ru.dikora.app.data.journal.JournalHistoryPeriod
import ru.dikora.app.data.journal.sortJournalHistory
import ru.dikora.app.data.journal.JournalDateRangeResolution
import ru.dikora.app.data.journal.JournalHistoryIndex
import ru.dikora.app.data.journal.resolveJournalDateRange
import ru.dikora.app.data.journal.JournalGearExpectation
import ru.dikora.app.data.journal.summarizeJournalGearUsage
import ru.dikora.app.data.core.LocalTextQuery
import ru.dikora.app.data.journal.JournalGearSelection
import ru.dikora.app.data.journal.JournalFavoriteStore
import ru.dikora.app.data.journal.JournalPhotoEntity
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.PlannerPlan
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.weather.WeatherLoadResult
import ru.dikora.app.data.weather.WeatherObservation
import ru.dikora.app.data.weather.WeatherRepository
import ru.dikora.app.data.journal.JournalRepository
import ru.dikora.app.data.export.prepareJournalExport
import ru.dikora.app.ui.components.LocalExportButton
import ru.dikora.app.data.journal.OutingEntity
import ru.dikora.app.data.journal.OutingKind
import ru.dikora.app.data.journal.OutingStatus
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.knowledge.KnowledgeCollectionRepository
import ru.dikora.app.data.planner.PlannerJournalLaunch
import ru.dikora.app.ui.PlannerJournalLaunchSaver
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

internal typealias JournalAction = suspend () -> Unit


@Composable
internal fun JournalDetailScreen(
    outingId: String,
    repository: JournalRepository,
    gearRepository: GearRepository,
    journalGearRepository: JournalGearRepository,
    gearRecordsResult: JournalGearListResult?,
    onReloadGear: () -> Unit,
    onGearSaved: (String, JournalGearSelection?) -> Unit,
    savedPlaces: List<PlaceEntry>,
    placeVisitStore: PlaceVisitStore,
    linkedPlans: List<PlannerPlan>,
    onOpenPlace: (String) -> Unit,
    onOpenPlan: (String) -> Unit,
    onOpenGearCatalog: () -> Unit,
    knowledgeAvailable: Boolean,
    knowledgeReferenceOpen: Boolean,
    onOpenKnowledge: () -> Unit,
    weatherRepository: WeatherRepository?,
    onOpenWeather: (String?) -> Unit,
    onOpenCommunity: (String) -> Unit,
    onOpenFieldMode: (String) -> Unit,
    onBack: () -> Unit,
    perform: (JournalAction, (() -> Unit)?) -> Unit
) {
    val detail by remember(repository, outingId) { repository.observeOutingWithEvents(outingId) }.collectAsState(initial = null)
    var editingOuting by rememberSaveable(outingId) { mutableStateOf(false) }
    var finishingComment by key(outingId) {
        rememberSaveable(stateSaver = FinishOutingDraftSaver) { mutableStateOf<String?>(null) }
    }
    var showDeleteOuting by remember { mutableStateOf(false) }
    val eventEditor = rememberJournalEventEditorSelection(outingId)
    var editingEvent by eventEditor.editingEvent
    var creatingEvent by eventEditor.creatingEvent
    var deletingEvent by remember { mutableStateOf<JournalEventWithPhotos?>(null) }
    var viewingPhoto by remember { mutableStateOf<JournalPhotoEntity?>(null) }
    var showGearPicker by remember(outingId) { mutableStateOf(false) }
    var gearExpected by remember(outingId) { mutableStateOf<JournalGearExpectation?>(null) }
    var gearCatalogResult by remember { mutableStateOf<GearLoadResult?>(null) }
    var gearCatalogLoading by remember { mutableStateOf(false) }
    var gearCatalogRetry by remember { mutableLongStateOf(0L) }
    var savingGear by remember { mutableStateOf(false) }
    val gearSelection = (gearRecordsResult as? JournalGearListResult.Success)?.records?.get(outingId)

    LaunchedEffect(showGearPicker, gearRepository, gearCatalogRetry) {
        if (showGearPicker) {
            gearCatalogLoading = true
            gearCatalogResult = try {
                withContext(Dispatchers.IO) { gearRepository.load() }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                GearLoadResult.Failure(error.message ?: "Не удалось открыть инвентарь DALVETER GEAR.")
            } finally {
                gearCatalogLoading = false
            }
        }
    }

    val outing = detail?.outing
    val weatherLoadResult = weatherRepository?.load()
    val weatherLoadError = (weatherLoadResult as? WeatherLoadResult.Failure)?.message
    val weatherRows = (weatherLoadResult as? WeatherLoadResult.Success)?.observations.orEmpty()
        .filter { it.outingId == outingId }
        .sortedByDescending(WeatherObservation::observedAt)
    val outingLinkResult = remember(outing?.id, outing?.updatedAt, placeVisitStore) {
        outing?.let { current ->
            when (val loaded = placeVisitStore.load()) {
                is PlaceVisitLoadResult.Success -> Pair(true, placeVisitStore.effectivePlaceId(loaded.links, current.id, current.updatedAt))
                is PlaceVisitLoadResult.Failure -> Pair(false, null)
            }
        }
    }
    val linkedPlace = outingLinkResult?.second?.let { id -> savedPlaces.firstOrNull { it.id == id } }
    if (outing == null) {
        Column(Modifier.fillMaxSize().padding(DikoraTokens.pageGutter)) {
            TextButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null); Text("  К дневнику") }
            Text("Запись не найдена.", style = MaterialTheme.typography.titleMedium)
        }
        return
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
        Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null); Text("  Дневник") }
            Spacer(Modifier.weight(1f))
            Text(outing.status.label.uppercase(Locale("ru")), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
        Text(outing.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("${outing.kind.label} · ${formatDateTime(outing.startedAt)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = { onOpenFieldMode(outing.id) }, modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.controlHeight).padding(top = 6.dp), shape = DikoraTokens.controlRadius) {
            Text("Открыть поездку в FIELD MODE")
        }
        if (knowledgeAvailable) TextButton(onClick = onOpenKnowledge, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null); Text("  Открыть офлайн-справочник, не закрывая выезд")
        }
        if (weatherRepository != null) TextButton(onClick = { onOpenWeather(outing.id) }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.Cloud, contentDescription = null)
            Text("  Погодные записи выезда · ${weatherRows.size}")
        }
        TextButton(onClick = { onOpenCommunity(outing.id) }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.Person, contentDescription = null)
            Text("  Подготовить личный черновик COMMUNITY из этого выезда")
        }
        val intervalEnd = when (outing.status) {
            OutingStatus.ACTIVE -> System.currentTimeMillis()
            OutingStatus.PAUSED -> outing.pausedAt ?: System.currentTimeMillis()
            OutingStatus.COMPLETED -> outing.completedAt ?: outing.updatedAt
        }
        DetailLine(Icons.Rounded.Timer, "Календарный интервал: ${formatJournalDuration(intervalEnd - outing.startedAt)} · паузы входят")
        LocalExportButton(
            request = ru.dikora.app.data.export.LocalExportRequest("JOURNAL", "OUTING", outing.id, "JOURNAL-${outing.title}")
        )
        outing.place?.let { DetailLine(Icons.Rounded.Place, it) }
        linkedPlace?.let { place ->
            if (outing.place != place.name) DetailLine(Icons.Rounded.Place, "Сохранённое место: ${place.name}")
            if (place.latitude != null && place.longitude != null) {
                DetailLine(Icons.Rounded.Place, "Координаты: ${place.latitude}, ${place.longitude} · только на устройстве")
            }
            TextButton(onClick = { onOpenPlace(place.id) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Place, contentDescription = null)
                Text("  Место и история посещений")
            }
        }
        outing.note?.let { DetailLine(Icons.Rounded.Edit, it) }
        if (weatherRepository != null) {
            Text("ПОГОДНЫЙ ДНЕВНИК", modifier = Modifier.padding(top = 12.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Text("Записи хранятся отдельно от JOURNAL и связаны стабильным ID выезда. Все показанные значения внесены пользователем.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (weatherLoadError != null) Text("Не удалось прочитать погодный дневник: $weatherLoadError", modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            else if (weatherRows.isEmpty()) Text("Погодных записей к этому выезду пока нет.", modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            weatherRows.forEach { row ->
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp), shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(11.dp)) {
                        Text("${formatDateTime(row.observedAt)} · ${row.locationName.ifBlank { "место не указано" }}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        val facts = listOfNotNull(
                            row.temperatureC?.let { "${it} °C" },
                            row.windSpeedMps?.let { "ветер ${it} м/с" },
                            row.precipitationMm?.let { "осадки ${it} мм" },
                            row.pressureHpa?.let { "${it} гПа" }
                        )
                        if (facts.isNotEmpty()) Text(facts.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                        if (row.comment.isNotBlank()) Text(row.comment, style = MaterialTheme.typography.bodySmall)
                        Text("${row.kind.label} · пользовательская запись, не официальный прогноз", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            TextButton(onClick = { onOpenWeather(outing.id) }, modifier = Modifier.fillMaxWidth()) { Text("Открыть погодные записи и дневник") }
        }
        outing.completedAt?.let { DetailLine(Icons.Rounded.CheckCircle, "Завершён ${formatDateTime(it)}") }
        outing.finalComment?.let {
            Spacer(Modifier.height(8.dp))
            Text("ИТОГ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.1.sp)
            Text(it, style = MaterialTheme.typography.bodyLarge)
        }
        Spacer(Modifier.height(14.dp))
        JournalGearSection(
            selection = gearSelection,
            loading = gearRecordsResult == null,
            loadError = (gearRecordsResult as? JournalGearListResult.Failure)?.message,
            editable = outing.status != OutingStatus.COMPLETED,
            onChoose = {
                if (gearRecordsResult is JournalGearListResult.Success) {
                    gearExpected = JournalGearExpectation(gearSelection)
                    gearCatalogResult = null
                    showGearPicker = true
                }
            },
            onRetry = onReloadGear,
            onOpenGearCatalog = onOpenGearCatalog
        )
        if (linkedPlans.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("СВЯЗАННЫЕ ПЛАНЫ · ${linkedPlans.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            linkedPlans.forEach { plan ->
                TextButton(onClick = { onOpenPlan(plan.id) }, modifier = Modifier.fillMaxWidth()) {
                    Text("${plan.title} · открыть PLANNER", modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Start)
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { editingOuting = true }, modifier = Modifier.weight(1f), shape = DikoraTokens.controlRadius) {
                Icon(painterResource(R.drawable.dv_action_edit), null); Spacer(Modifier.width(5.dp)); Text("Редактировать")
            }
            if (outing.status == OutingStatus.ACTIVE) {
                OutlinedButton(onClick = { perform({ repository.pauseOuting(outing.id) }, null) }, shape = DikoraTokens.controlRadius) { Icon(painterResource(R.drawable.dv_action_pause), null); Text("Пауза") }
            } else if (outing.status == OutingStatus.PAUSED) {
                OutlinedButton(onClick = { perform({ repository.resumeOuting(outing.id) }, null) }, shape = DikoraTokens.controlRadius) { Icon(painterResource(R.drawable.dv_action_play), null); Text("Продолжить") }
            }
        }
        if (outing.status != OutingStatus.COMPLETED) {
            Button(onClick = { creatingEvent = true }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(DikoraTokens.controlHeight), shape = DikoraTokens.controlRadius) {
                Icon(Icons.Rounded.Add, null); Spacer(Modifier.width(7.dp)); Text("Добавить событие")
            }
            DikoraSecondaryButton(onClick = {
                if (outing.id == outingId) finishingComment = outing.finalComment.orEmpty()
            }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Icon(painterResource(R.drawable.dv_action_success), null); Spacer(Modifier.width(7.dp)); Text("Завершить выезд")
            }
        }
        Spacer(Modifier.height(22.dp))
        Text("ХРОНОЛОГИЯ · ${detail?.events?.size ?: 0}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.1.sp)
        Spacer(Modifier.height(DikoraTokens.spaceSmall))
        if (detail?.events.isNullOrEmpty()) {
            Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Text("События выезда появятся здесь. Добавляй заметки, результаты и фотографии.", modifier = Modifier.padding(18.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            detail!!.events.sortedBy { it.event.occurredAt }.forEach { eventWithPhotos ->
                JournalEventCard(
                    item = eventWithPhotos,
                    onEdit = { editingEvent = eventWithPhotos.event },
                    onDelete = { deletingEvent = eventWithPhotos },
                    onPhotoClick = { viewingPhoto = it }
                )
                Spacer(Modifier.height(DikoraTokens.spaceSmall))
            }
        }
        Spacer(Modifier.height(DikoraTokens.pageGutter))
        TextButton(onClick = { showDeleteOuting = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(painterResource(R.drawable.dv_action_trash), null, tint = MaterialTheme.colorScheme.error)
            Text("  Удалить выезд", color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(DikoraTokens.pageGutter))
    }

    if (editingOuting) OutingFormDialog(
        initial = outing,
        defaultKind = outing.kind,
        savedPlaces = savedPlaces,
        initialPlaceId = outingLinkResult?.second,
        initialLinkKnown = outingLinkResult?.first == true,
        knowledgeAvailable = knowledgeAvailable,
        knowledgeReferenceOpen = knowledgeReferenceOpen,
        onOpenKnowledge = onOpenKnowledge,
        onDismiss = { editingOuting = false },
        onSave = { values ->
            perform({ repository.updateOuting(outing.id, values.kind, values.title, values.startedAt, values.place, values.note, values.finalComment, values.placeLinkChange) }) { editingOuting = false }
        },
        onAutoSave = { values ->
            perform({ repository.updateOuting(outing.id, values.kind, values.title, values.startedAt, values.place, values.note, values.finalComment, values.placeLinkChange) }, null)
        }
    )
    finishingComment?.takeIf { outing.id == outingId && outing.status != OutingStatus.COMPLETED }?.let { comment ->
        FinishOutingDialog(
            comment = comment,
            onCommentChange = { finishingComment = it },
            onDismiss = { finishingComment = null }
        ) {
            repository.completeOuting(outing.id, comment)
            finishingComment = null
        }
    }
    if (showDeleteOuting) ConfirmDeleteDialog(
        title = "Удалить выезд?",
        body = "Выезд, события и связанные фотографии будут удалены с устройства. Это действие нельзя отменить.",
        onDismiss = { showDeleteOuting = false }
    ) {
        perform({
            repository.deleteOuting(outing.id)
            journalGearRepository.removeOuting(outing.id).getOrElse { cleanupError ->
                throw IllegalStateException(
                    "Выезд удалён, но не удалось очистить его локальную связь со снаряжением: ${cleanupError.message}"
                )
            }
            onGearSaved(outing.id, null)
        }) { showDeleteOuting = false; onBack() }
    }
    if (creatingEvent || editingEvent != null) {
        EventEditorDialog(
            kind = outing.kind,
            event = editingEvent,
            existingPhotoCount = detail?.events?.firstOrNull { it.event.id == editingEvent?.id }?.photos?.size ?: 0,
            onDismiss = { creatingEvent = false; editingEvent = null }
        ) { draft, photoUris ->
            val existing = editingEvent
            if (existing == null) {
                perform({ repository.addEvent(outing.id, draft, photoUris) }) { creatingEvent = false }
            } else {
                val updated = draft.toEntity(existing)
                perform({ repository.updateEvent(updated, photoUris, expectedEvent = existing) }) { editingEvent = null }
            }
        }
    }
    deletingEvent?.let { observed ->
        ConfirmDeleteDialog(
            title = "Удалить событие?",
            body = "Событие и прикреплённые к нему фотографии будут удалены.",
            onDismiss = { deletingEvent = null }
        ) {
            deletingEvent = null
            perform({ repository.deleteEvent(observed.event.id, expected = observed) }, null)
        }
    }
    viewingPhoto?.let { photo ->
        val context = LocalContext.current
        val store = remember(context) { InternalJournalPhotoStore(context) }
        PhotoViewerDialog(store.file(photo.localFileName), onDismiss = { viewingPhoto = null })
    }
    if (showGearPicker) {
        JournalGearPickerDialog(
            current = gearExpected?.selection,
            catalogResult = gearCatalogResult,
            loading = gearCatalogLoading,
            saving = savingGear,
            onRetry = { gearCatalogRetry++ },
            onDismiss = { if (!savingGear) showGearPicker = false },
            onSave = { selectedItemIds, selectedKitId ->
                val catalog = (gearCatalogResult as? GearLoadResult.Success)?.snapshot
                val expected = gearExpected
                if (catalog != null && expected != null && !savingGear) {
                    savingGear = true
                    perform({
                        try {
                            val saved = journalGearRepository.saveSelection(
                                outingId = outing.id,
                                selectedItemIds = selectedItemIds,
                                selectedKitId = selectedKitId,
                                catalog = catalog,
                                expected = expected
                            ).getOrThrow()
                            onGearSaved(outing.id, saved)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            showGearPicker = false
                            onReloadGear()
                            throw error
                        } finally {
                            savingGear = false
                        }
                    }) { showGearPicker = false }
                }
            }
        )
    }
}

@Composable
private fun JournalGearSection(
    selection: JournalGearSelection?,
    loading: Boolean,
    loadError: String?,
    editable: Boolean,
    onChoose: () -> Unit,
    onRetry: () -> Unit,
    onOpenGearCatalog: () -> Unit
) {
    Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text("СНАРЯЖЕНИЕ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.1.sp)
            Spacer(Modifier.height(8.dp))
            when {
                loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text("  Загружаем историю снаряжения…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                loadError != null -> {
                    Text(loadError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = onRetry) { Text("Повторить загрузку") }
                }
                selection == null -> Text(
                    "Снаряжение не выбрано. Это необязательно — выезд можно продолжить без него.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                else -> {
                    selection.kit?.let { kit ->
                        Text("Комплект: ${kit.name}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        if (kit.items.isEmpty()) {
                            Text("В комплекте не было предметов.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            kit.items.forEach { item -> JournalGearItemLine(item, prefix = "В комплекте") }
                        }
                    }
                    val kitItemIds = selection.kit?.items?.mapTo(mutableSetOf()) { it.id }.orEmpty()
                    selection.items.filterNot { it.id in kitItemIds }
                        .forEach { item -> JournalGearItemLine(item, prefix = "Предмет") }
                }
            }
            if (editable && loadError == null && !loading) {
                OutlinedButton(
                    onClick = onChoose,
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    shape = DikoraTokens.controlRadius
                ) {
                    Text(if (selection == null) "Добавить снаряжение" else "Изменить снаряжение")
                }
            }
            if (selection != null) {
                TextButton(onClick = onOpenGearCatalog, modifier = Modifier.fillMaxWidth()) {
                    Text("Открыть текущий каталог GEAR")
                }
            }
        }
    }
}

@Composable
private fun JournalGearItemLine(item: ru.dikora.app.data.journal.JournalGearItemSnapshot, prefix: String) {
    Text(
        "$prefix · ${item.name} · ${item.category} · ${item.brandModel}",
        modifier = Modifier.padding(top = 4.dp),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun JournalGearPickerDialog(
    current: JournalGearSelection?,
    catalogResult: GearLoadResult?,
    loading: Boolean,
    saving: Boolean,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (Set<String>, String?) -> Unit
) {
    var selectedItemIds by remember(current) { mutableStateOf(current?.items?.map { it.id }?.toSet().orEmpty()) }
    var selectedKitId by remember(current) { mutableStateOf(current?.kit?.id) }
    var query by remember { mutableStateOf("") }
    val catalog = (catalogResult as? GearLoadResult.Success)?.snapshot
    val catalogValid = catalog != null && catalog.items.all { it.id.isNotBlank() } &&
        catalog.items.map { it.id }.distinct().size == catalog.items.size &&
        catalog.kits.all { it.id.isNotBlank() } && catalog.kits.map { it.id }.distinct().size == catalog.kits.size

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Снаряжение выезда") },
        text = {
            when {
                loading -> Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                catalogResult is GearLoadResult.Failure -> Column {
                    Text(catalogResult.message, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = onRetry) { Text("Повторить") }
                }
                catalog != null && !catalogValid -> Text("В каталоге неоднозначные идентификаторы. Обнови данные GEAR.", color = MaterialTheme.colorScheme.error)
                catalog != null -> {
                    val normalized = LocalTextQuery(query)
                    val visibleItems = catalog.items.filter { item ->
                        normalized.matches(sequenceOf(item.name, item.brand.orEmpty(), item.model.orEmpty(), item.category.label))
                    }.sortedBy { it.name.lowercase(Locale.ROOT) }
                    val liveIds = catalog.items.mapTo(mutableSetOf()) { it.id }
                    val archivedItems = current?.items.orEmpty().filter { it.id in selectedItemIds && it.id !in liveIds }
                        .filter { item ->
                            normalized.matches(sequenceOf(item.name, item.brand.orEmpty(), item.model.orEmpty(), item.category))
                        }
                    val archivedKit = current?.kit?.takeIf { kit -> catalog.kits.none { it.id == kit.id } && selectedKitId == kit.id }
                    Column(Modifier.fillMaxWidth().heightIn(max = 520.dp)) {
                        Text("Готовый комплект", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LazyColumn(Modifier.heightIn(max = 110.dp).selectableGroup()) {
                            item(key = "kit-none") {
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget).selectable(selected = selectedKitId == null, onClick = { selectedKitId = null }, role = Role.RadioButton).padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(selected = selectedKitId == null, onClick = null)
                                    Text("Без комплекта", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            items(catalog.kits, key = { "catalog-kit-${it.id}" }) { kit ->
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget).selectable(selected = selectedKitId == kit.id, onClick = { selectedKitId = kit.id }, role = Role.RadioButton).padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(selected = selectedKitId == kit.id, onClick = null)
                                    Column {
                                        Text(kit.name, style = MaterialTheme.typography.bodyMedium)
                                        Text("${kit.itemIds.size} предмет(ов)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            archivedKit?.let { kit ->
                                item(key = "saved-kit-${kit.id}") {
                                    Row(
                                        Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget).selectable(selected = true, onClick = { selectedKitId = kit.id }, role = Role.RadioButton).padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(selected = true, onClick = null)
                                        Column {
                                            Text(kit.name, style = MaterialTheme.typography.bodyMedium)
                                            Text("Сохранённый снимок · комплект удалён из GEAR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                        Text("Предметы инвентаря", modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it.take(LocalTextQuery.MAX_LENGTH) },
                            label = { Text("Поиск по инвентарю") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        LazyColumn(Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 220.dp)) {
                            if (visibleItems.isEmpty() && archivedItems.isEmpty()) {
                                item(key = "gear-empty") {
                                    Text(
                                        if (catalog.items.isEmpty()) "Инвентарь пуст. Можно сохранить выезд без снаряжения или выбрать комплект."
                                        else "По запросу ничего не найдено.",
                                        modifier = Modifier.padding(12.dp),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            items(visibleItems, key = { "item-${it.id}" }) { item ->
                                GearItemChoice(
                                    name = item.name,
                                    details = "${item.category.label} · ${listOfNotNull(item.brand, item.model).joinToString(" ").ifBlank { "Без бренда и модели" }}",
                                    checked = item.id in selectedItemIds,
                                    onCheckedChange = { checked ->
                                        selectedItemIds = if (checked) selectedItemIds + item.id else selectedItemIds - item.id
                                    }
                                )
                            }
                            items(archivedItems, key = { "archived-${it.id}" }) { item ->
                                GearItemChoice(
                                    name = item.name,
                                    details = "${item.category} · ${item.brandModel} · снимок из истории",
                                    checked = true,
                                    onCheckedChange = { checked -> if (!checked) selectedItemIds = selectedItemIds - item.id }
                                )
                            }
                        }
                    }
                }
                else -> Text("Каталог GEAR пока не загружен.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(selectedItemIds, selectedKitId) },
                enabled = catalogValid && !loading && !saving
            ) { Text(if (saving) "Сохраняем…" else "Сохранить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving) { Text("Отмена") }
        }
    )
}

@Composable
private fun GearItemChoice(name: String, details: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget).toggleable(value = checked, onValueChange = onCheckedChange, role = Role.Checkbox).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(details, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

internal fun gearSummary(selection: JournalGearSelection?): String? {
    if (selection == null) return null
    return buildList {
        selection.kit?.let { kit ->
            val memberNames = kit.items.joinToString { it.name }
            add(if (memberNames.isBlank()) "Комплект: ${kit.name}" else "Комплект: ${kit.name} ($memberNames)")
        }
        val kitItemIds = selection.kit?.items?.mapTo(mutableSetOf()) { it.id }.orEmpty()
        val extraItems = selection.items.filterNot { it.id in kitItemIds }
        if (extraItems.isNotEmpty()) add("Предметы: ${extraItems.joinToString { it.name }}")
    }.joinToString(" · ").ifBlank { "Снаряжение не выбрано" }
}

@Composable
private fun DetailLine(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
        Text("  $text", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun JournalEventCard(
    item: JournalEventWithPhotos,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onPhotoClick: (JournalPhotoEntity) -> Unit
) {
    val event = item.event
    Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(event.type.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(formatDateTime(event.occurredAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(5.dp))
            Text(event.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            eventSummary(event).forEach { line -> Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            event.comment?.let { Text(it, modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyMedium) }
            if (item.photos.isNotEmpty()) {
                Spacer(Modifier.height(9.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    item.photos.forEachIndexed { index, photo ->
                        Surface(
                            onClick = { onPhotoClick(photo) },
                            shape = DikoraTokens.subtleRadius,
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)
                        ) {
                            Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(painterResource(R.drawable.dv_action_gallery), null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                Text(" Фото ${index + 1}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onEdit) { Text("Изменить") }
                TextButton(onClick = onDelete) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

private fun eventSummary(event: JournalEventEntity): List<String> = buildList {
    event.fishSpecies?.let { add("Вид рыбы: $it") }
    event.fishCount?.let { add("Количество: $it") }
    event.fishWeight?.let { add("Вес: $it кг") }
    event.fishLength?.let { add("Длина: $it см") }
    event.lure?.let { add("Приманка: $it") }
    event.tackle?.let { add("Снасти: $it") }
    event.animalSpecies?.let { add("Вид животного: $it") }
    event.huntOutcome?.let { add("Тип: ${it.label}") }
    event.placeName?.let { add("Место: $it") }
}

private fun plannerLaunchJournalNote(launch: PlannerJournalLaunch): String = buildString {
    if (launch.goals.isNotBlank()) {
        append("Цели из плана:\n")
        append(launch.goals.trim())
    }
    if (launch.notes.isNotBlank()) {
        if (isNotEmpty()) append("\n\n")
        append("Заметки из плана:\n")
        append(launch.notes.trim())
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OutingFormDialog(
    initial: OutingEntity?,
    defaultKind: OutingKind,
    savedPlaces: List<PlaceEntry>,
    initialPlaceId: String?,
    initialLinkKnown: Boolean,
    initialPlaceName: String? = null,
    prefill: PlannerJournalLaunch? = null,
    onDismiss: () -> Unit,
    onSave: (OutingFormValues) -> Unit,
    onAutoSave: ((OutingFormValues) -> Unit)? = null,
    saving: Boolean = false,
    linkRetryMessage: String? = null,
    knowledgeAvailable: Boolean = false,
    knowledgeReferenceOpen: Boolean = false,
    onOpenKnowledge: () -> Unit = {}
) {
    var kind by rememberSaveable(initial?.id, prefill?.planId) { mutableStateOf(initial?.kind ?: prefill?.type?.toJournalKind() ?: defaultKind) }
    var title by rememberSaveable(initial?.id, prefill?.planId) { mutableStateOf(initial?.title ?: prefill?.title.orEmpty()) }
    var place by rememberSaveable(initial?.id, prefill?.planId, initialPlaceName) { mutableStateOf(initial?.place ?: prefill?.placeName ?: initialPlaceName.orEmpty()) }
    var note by rememberSaveable(initial?.id, prefill?.planId) { mutableStateOf(initial?.note ?: prefill?.let(::plannerLaunchJournalNote).orEmpty()) }
    var finalComment by rememberSaveable(initial?.id) { mutableStateOf(initial?.finalComment.orEmpty()) }
    var startedAt by rememberSaveable(initial?.id) { mutableLongStateOf(initial?.startedAt ?: System.currentTimeMillis()) }
    var selectedSavedPlaceId by rememberSaveable(initial?.id, initialPlaceId) { mutableStateOf(initialPlaceId) }
    var savedPlaceTouched by rememberSaveable(initial?.id) { mutableStateOf(false) }
    var showSavedPlaceMenu by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    fun currentValues() = OutingFormValues(
        kind, title.trim(), startedAt, place, note, finalComment, selectedSavedPlaceId,
        if (initial == null || savedPlaceTouched) PlaceLinkChange.Set(selectedSavedPlaceId) else PlaceLinkChange.Keep
    )
    fun openKnowledgeReference() {
        showDatePicker = false
        showTimePicker = false
        onOpenKnowledge()
    }

    LaunchedEffect(initial?.id, kind, title, startedAt, place, note, finalComment, selectedSavedPlaceId) {
        if (initial != null && initial.status != OutingStatus.COMPLETED && title.isNotBlank()) {
            delay(700)
            onAutoSave?.invoke(currentValues())
        }
    }

    if (!knowledgeReferenceOpen) AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(if (initial == null) "Начать выезд" else "Редактировать выезд", fontWeight = FontWeight.Bold) },
        text = {
            if (linkRetryMessage != null) Text(linkRetryMessage) else Column(Modifier.heightIn(max = 540.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutingKind.entries.forEach { option ->
                        FilterChip(selected = kind == option, onClick = { kind = option }, label = { Text(option.label) })
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Название выезда *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth(), shape = DikoraTokens.controlRadius) {
                    Icon(painterResource(R.drawable.dv_action_calendar), null); Spacer(Modifier.width(8.dp)); Text("Начало: ${formatDateTime(startedAt)}")
                }
                OutlinedButton(onClick = { showTimePicker = true }, modifier = Modifier.fillMaxWidth(), shape = DikoraTokens.controlRadius) {
                    Icon(painterResource(R.drawable.dv_action_clock), null); Spacer(Modifier.width(8.dp)); Text("Изменить время")
                }
                OutlinedTextField(value = place, onValueChange = { place = it }, label = { Text("Место (необязательно)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Box {
                    OutlinedButton(onClick = { showSavedPlaceMenu = true }, modifier = Modifier.fillMaxWidth(), shape = DikoraTokens.controlRadius) {
                        Text(
                            selectedSavedPlaceId?.let { id ->
                                savedPlaces.firstOrNull { it.id == id }?.name ?: "Сохранённое место недоступно"
                            } ?: "Без связи с сохранённым местом",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    DropdownMenu(expanded = showSavedPlaceMenu, onDismissRequest = { showSavedPlaceMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Без связи с сохранённым местом") },
                            onClick = {
                                selectedSavedPlaceId = null
                                savedPlaceTouched = true
                                showSavedPlaceMenu = false
                            }
                        )
                        savedPlaces.forEach { savedPlace ->
                            DropdownMenuItem(
                                text = { Text(savedPlace.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                onClick = {
                                    selectedSavedPlaceId = savedPlace.id
                                    savedPlaceTouched = true
                                    showSavedPlaceMenu = false
                                }
                            )
                        }
                    }
                }
                Text("Связь с местом хранится отдельно от дневника и остаётся на устройстве.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (initial != null && !initialLinkKnown) {
                    Text("Хранилище связей не читается. Текущая связь будет сохранена без изменений.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Заметка (необязательно)") }, modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 4)
                if (knowledgeAvailable) OutlinedButton(onClick = ::openKnowledgeReference, modifier = Modifier.fillMaxWidth(), shape = DikoraTokens.controlRadius) {
                    Icon(Icons.AutoMirrored.Rounded.MenuBook, null); Spacer(Modifier.width(7.dp)); Text("Открыть справочник, не закрывая форму")
                }
                if (initial?.status == OutingStatus.COMPLETED) {
                    OutlinedTextField(value = finalComment, onValueChange = { finalComment = it }, label = { Text("Итоговый комментарий") }, modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 4)
                }
            }
        },
        confirmButton = { TextButton(onClick = { if (!saving && title.isNotBlank()) onSave(currentValues()) }, enabled = !saving && title.isNotBlank()) { Text(if (saving) "Сохранение…" else if (linkRetryMessage != null) "Повторить связь" else "Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("Отмена") } }
    )

    if (showDatePicker) {
        val zone = ZoneId.systemDefault()
        val date = Instant.ofEpochMilli(startedAt).atZone(zone).toLocalDate()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { selected ->
                        val selectedDate = Instant.ofEpochMilli(selected).atZone(ZoneOffset.UTC).toLocalDate()
                        startedAt = ru.dikora.app.data.journal.applyJournalStartDate(startedAt, selectedDate, zone)
                    }
                    showDatePicker = false
                }) { Text("Готово") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Отмена") } }
        ) { DatePicker(state = pickerState) }
    }

    if (showTimePicker) {
        val zone = ZoneId.systemDefault()
        val localTime = Instant.ofEpochMilli(startedAt).atZone(zone).toLocalTime()
        val state = rememberTimePickerState(initialHour = localTime.hour, initialMinute = localTime.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Время начала") },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    startedAt = ru.dikora.app.data.journal.applyJournalStartMinute(startedAt, state.hour, state.minute, zone)
                    showTimePicker = false
                }) { Text("Готово") }
            },
            dismissButton = { TextButton(onClick = { showTimePicker = false }) { Text("Отмена") } }
        )
    }
}

internal data class OutingFormValues(
    val kind: OutingKind,
    val title: String,
    val startedAt: Long,
    val place: String,
    val note: String,
    val finalComment: String,
    val savedPlaceId: String?,
    val placeLinkChange: PlaceLinkChange
)

// Keep the saved-instance text bounded without changing what can be explicitly saved to Room.
private const val MAX_RESTORED_FINISH_COMMENT_CHARS = 16 * 1024
private val FinishOutingDraftSaver = Saver<String?, String>(
    save = { draft -> draft?.takeIf { it.length <= MAX_RESTORED_FINISH_COMMENT_CHARS } },
    restore = { it }
)

@Composable
private fun FinishOutingDialog(
    comment: String,
    onCommentChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onFinish: JournalAction
) {
    val scope = rememberCoroutineScope()
    var submitting by remember { mutableStateOf(false) }
    var submissionError by rememberSaveable { mutableStateOf<String?>(null) }
    val bodyScroll = rememberScrollState()
    val dismissIfIdle: () -> Unit = { if (!submitting) onDismiss() }
    LaunchedEffect(submissionError) {
        if (submissionError != null) bodyScroll.scrollTo(0)
    }
    AlertDialog(
        onDismissRequest = dismissIfIdle,
        title = { Text("Завершить выезд?", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(bodyScroll)) {
                submissionError?.let { message ->
                    Text(
                        text = message,
                        modifier = Modifier.padding(bottom = DikoraTokens.spaceSmall)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Text("Запись и события останутся в дневнике. Добавь итог, если хочешь.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(DikoraTokens.spaceSmall))
                OutlinedTextField(
                    value = comment, onValueChange = { if (!submitting) onCommentChange(it) }, enabled = !submitting,
                    label = { Text("Итоговый комментарий") },
                    modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 4,
                    supportingText = if (comment.length > MAX_RESTORED_FINISH_COMMENT_CHARS) {
                        { Text("Этот длинный черновик не восстановится при пересоздании экрана.") }
                    } else null
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !submitting,
                onClick = {
                    // The click can arrive again before the disabled state is recomposed.
                    if (!submitting) {
                        submitting = true
                        submissionError = null
                        scope.launch {
                            try {
                                onFinish()
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                submissionError = error.message ?: "Не удалось завершить выезд."
                            } finally {
                                submitting = false
                            }
                        }
                    }
                }
            ) { Text(if (submitting) "Сохраняем…" else "Завершить") }
        },
        dismissButton = { TextButton(enabled = !submitting, onClick = dismissIfIdle) { Text("Продолжить выезд") } }
    )
}

@Composable
private fun EventEditorDialog(
    kind: OutingKind,
    event: JournalEventEntity?,
    existingPhotoCount: Int,
    onDismiss: () -> Unit,
    onSave: (JournalEventDraft, List<Uri>) -> Unit
) {
    val options = when (kind) {
        OutingKind.FISHING -> listOf(JournalEventType.NOTE, JournalEventType.PHOTO, JournalEventType.FISHING_RESULT, JournalEventType.PLACE)
        OutingKind.HUNTING -> listOf(JournalEventType.NOTE, JournalEventType.PHOTO, JournalEventType.HUNT_OBSERVATION, JournalEventType.PLACE)
        OutingKind.REST -> listOf(JournalEventType.NOTE, JournalEventType.PHOTO, JournalEventType.PLACE)
    }
    val textDraft = rememberJournalEventTextDraft(event)
    var type by textDraft.type
    var title by textDraft.title
    var comment by textDraft.comment
    var fishSpecies by textDraft.fishSpecies
    var fishCount by textDraft.fishCount
    var fishWeight by textDraft.fishWeight
    var fishLength by textDraft.fishLength
    var lure by textDraft.lure
    var tackle by textDraft.tackle
    var animalSpecies by textDraft.animalSpecies
    var outcome by textDraft.outcome
    var placeName by textDraft.placeName
    var photoUris by remember(event?.id) { mutableStateOf(emptyList<Uri>()) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(5)) { selected ->
        // Picker cancellation returns an empty list; keep the form's current attachments unchanged.
        if (selected.isNotEmpty()) photoUris = (photoUris + selected).distinct().take(5)
    }
    val photoReady = type != JournalEventType.PHOTO || photoUris.isNotEmpty() || existingPhotoCount > 0
    val measurements = parseJournalFishMeasurements(fishCount, fishWeight, fishLength, event)
    val canSave = photoReady && (type != JournalEventType.FISHING_RESULT || measurements.isValid)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (event == null) "Добавить событие" else "Изменить событие", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { option ->
                    FilterChip(selected = type == option, onClick = { type = option }, label = { Text(option.label) })
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Название (необязательно)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                when (type) {
                    JournalEventType.FISHING_RESULT -> {
                        OutlinedTextField(value = fishSpecies, onValueChange = { fishSpecies = it }, label = { Text("Вид рыбы") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = fishCount, onValueChange = { fishCount = journalFishCountInput(it) }, label = { Text("Количество") },
                            isError = measurements.invalidCount,
                            supportingText = if (measurements.invalidCount) { { Text("Введите целое число от 0 до 2 147 483 647.") } } else null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = fishWeight, onValueChange = { fishWeight = journalFishMetricInput(it) }, label = { Text("Вес, кг") },
                            isError = measurements.invalidWeight,
                            supportingText = if (measurements.invalidWeight) { { Text("Введите неотрицательное число, например 2,5.") } } else null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = fishLength, onValueChange = { fishLength = journalFishMetricInput(it) }, label = { Text("Длина, см") },
                            isError = measurements.invalidLength,
                            supportingText = if (measurements.invalidLength) { { Text("Введите неотрицательное число, например 40,5.") } } else null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = lure, onValueChange = { lure = it }, label = { Text("Приманка") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = tackle, onValueChange = { tackle = it }, label = { Text("Снасти") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    JournalEventType.HUNT_OBSERVATION -> {
                        OutlinedTextField(value = animalSpecies, onValueChange = { animalSpecies = it }, label = { Text("Вид животного") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            HuntOutcome.entries.forEach { option -> FilterChip(selected = outcome == option, onClick = { outcome = option }, label = { Text(option.label) }) }
                        }
                    }
                    JournalEventType.PLACE -> OutlinedTextField(value = placeName, onValueChange = { placeName = it }, label = { Text("Место") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    else -> Unit
                }
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    label = {
                        Text(when {
                            kind == OutingKind.REST && type == JournalEventType.NOTE -> "Наблюдение природы / погода / заметка"
                            kind == OutingKind.HUNTING && type == JournalEventType.HUNT_OBSERVATION -> "Экипировка и комментарий"
                            else -> "Комментарий / заметка"
                        })
                    },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4
                )
                OutlinedButton(onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.fillMaxWidth(), shape = DikoraTokens.controlRadius) {
                    Icon(painterResource(R.drawable.dv_action_gallery), null); Spacer(Modifier.width(8.dp)); Text("Добавить фотографии")
                }
                val totalPhotos = existingPhotoCount + photoUris.size
                if (totalPhotos > 0) Text("Фотографий прикреплено: $totalPhotos", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                photoUris.forEach { uri ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(uri.lastPathSegment ?: "Изображение", modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = { photoUris = photoUris - uri }) { Text("Убрать") }
                    }
                }
                if (!photoReady) Text("Для события «Фотография» выбери хотя бы одно изображение.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = {
                    val draft = JournalEventDraft(
                        type = type,
                        title = title.trim(),
                        occurredAt = event?.occurredAt ?: System.currentTimeMillis(),
                        comment = comment,
                        fishSpecies = fishSpecies,
                        fishCount = measurements.count,
                        fishWeight = measurements.weight,
                        fishLength = measurements.length,
                        lure = lure,
                        tackle = tackle,
                        animalSpecies = animalSpecies,
                        huntOutcome = if (type == JournalEventType.HUNT_OBSERVATION) outcome else null,
                        placeName = placeName
                    )
                    onSave(draft, photoUris)
                }
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
private fun ConfirmDeleteDialog(title: String, body: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Text(body) },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Удалить", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
private fun PhotoViewerDialog(file: File, onDismiss: () -> Unit) {
    val preview = localPreviewState(file, 1800) { file }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxWidth(0.94f).heightIn(max = 680.dp), shape = DikoraTokens.cardRadius, color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Закрыть") }
                when (preview) {
                    is LocalPreview.Ready -> Image(bitmap = preview.bitmap.asImageBitmap(),
                        contentDescription = "Фотография выезда", modifier = Modifier.fillMaxWidth().weight(1f, fill = false))
                    LocalPreview.Loading -> Text("Открываем фотографию…", modifier = Modifier.padding(24.dp))
                    LocalPreview.Unavailable -> Text("Не удалось открыть фотографию выезда.", modifier = Modifier.padding(24.dp))
                }
            }
        }
    }
}

internal fun PlaceCategory.toJournalOutingKind(): OutingKind = when (this) {
    PlaceCategory.FISHING -> OutingKind.FISHING
    PlaceCategory.HUNTING -> OutingKind.HUNTING
    else -> OutingKind.REST
}

internal fun journalKindDrawable(kind: OutingKind) = when (kind) {
    OutingKind.FISHING -> R.drawable.dv_outdoor_fishing_catch_log
    OutingKind.HUNTING -> R.drawable.dv_outdoor_hunting_observation
    OutingKind.REST -> R.drawable.dv_outdoor_hiking_boots
}

internal fun kindIcon(kind: OutingKind) = when (kind) {
    OutingKind.FISHING -> Icons.Rounded.Water
    OutingKind.HUNTING -> Icons.Rounded.Terrain
    OutingKind.REST -> Icons.Rounded.Place
}
private val dateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale("ru"))
internal val historyDateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale("ru"))
internal fun formatDateTime(millis: Long): String = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(dateTimeFormatter)

private fun JournalEventDraft.toEntity(original: JournalEventEntity) = JournalEventEntity(
    id = original.id,
    outingId = original.outingId,
    type = type,
    title = title.ifBlank { type.label },
    occurredAt = occurredAt,
    comment = comment?.trim()?.takeIf(String::isNotEmpty),
    fishSpecies = fishSpecies?.trim()?.takeIf(String::isNotEmpty),
    fishCount = fishCount,
    fishWeight = fishWeight,
    fishLength = fishLength,
    lure = lure?.trim()?.takeIf(String::isNotEmpty),
    tackle = tackle?.trim()?.takeIf(String::isNotEmpty),
    animalSpecies = animalSpecies?.trim()?.takeIf(String::isNotEmpty),
    huntOutcome = huntOutcome,
    placeName = placeName?.trim()?.takeIf(String::isNotEmpty)
)

@Composable
internal fun JournalModeTabs(
    analyticsSelected: Boolean,
    onShowHistory: () -> Unit,
    onShowAnalytics: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (ru.dikora.app.ui.theme.LocalDalveterVisualGrammar.current ==
        ru.dikora.app.ui.theme.DalveterVisualGrammar.SWISS) {
        // Keep the real FilterChip style and callbacks. The Swiss mode pair uses
        // equal full-width cells; enlarged text gets a full-width stacked lane.
        val font = LocalDensity.current.fontScale
        val modeChip: @Composable (Boolean, () -> Unit, Modifier, String) -> Unit =
            { selected, onClick, slot, title ->
                FilterChip(
                    selected = selected,
                    onClick = onClick,
                    modifier = slot.heightIn(min = DikoraTokens.touchTarget).semantics { role = Role.Tab },
                    label = { Text(title) }
                )
            }
        BoxWithConstraints(Modifier.fillMaxWidth().then(modifier)) {
            val inline = font.isFinite() && font > 0f && font < 1.3f && maxWidth >= 280.dp
            if (inline) {
                Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min)
                    .selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    modeChip(!analyticsSelected, onShowHistory, Modifier.weight(1f).fillMaxHeight(), "История")
                    modeChip(analyticsSelected, onShowAnalytics, Modifier.weight(1f).fillMaxHeight(), "Аналитика")
                }
            } else {
                Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    modeChip(!analyticsSelected, onShowHistory, Modifier.fillMaxWidth(), "История")
                    modeChip(analyticsSelected, onShowAnalytics, Modifier.fillMaxWidth(), "Аналитика")
                }
            }
        }
        return
    }
    Row(
        Modifier.fillMaxWidth().then(modifier).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = !analyticsSelected,
            onClick = onShowHistory,
            modifier = Modifier.semantics { role = Role.Tab },
            label = { Text("История") }
        )
        FilterChip(
            selected = analyticsSelected,
            onClick = onShowAnalytics,
            modifier = Modifier.semantics { role = Role.Tab },
            label = { Text("Аналитика") }
        )
    }
}
