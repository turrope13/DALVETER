package ru.dikora.app.ui.screens

import ru.dikora.app.R
import ru.dikora.app.ui.theme.DalveterAssetIcon
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.runtime.saveable.rememberSaveable
import ru.dikora.app.ui.theme.DikoraSecondaryButton
import ru.dikora.app.ui.theme.DikoraClickableCard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import ru.dikora.app.data.core.balancedPreview
import ru.dikora.app.data.core.reviewOfflineRecords
import ru.dikora.app.data.core.reviewFavoriteReferences
import ru.dikora.app.data.core.uniqueActiveRecord
import ru.dikora.app.data.core.OfflineIndex
import ru.dikora.app.data.core.OfflinePage
import ru.dikora.app.data.core.offlinePage
import kotlinx.coroutines.ensureActive
import ru.dikora.app.data.core.LocalTextQuery
import ru.dikora.app.data.gear.GearItem
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.PlaceLoadResult
import ru.dikora.app.data.PlaceRepository
import ru.dikora.app.data.PlaceVisitLoadResult
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.data.ai.AiLoadResult
import ru.dikora.app.data.ai.AiMessageRole
import ru.dikora.app.data.ai.AiRepository
import ru.dikora.app.data.community.CommunityDraftStatus
import ru.dikora.app.data.community.CommunityLoadResult
import ru.dikora.app.data.community.CommunityPhotoStore
import ru.dikora.app.data.community.CommunityRepository
import ru.dikora.app.data.gear.GearFavoriteStore
import ru.dikora.app.data.gear.GearLoadResult
import ru.dikora.app.data.gear.GearMaintenanceLoadResult
import ru.dikora.app.data.gear.GearMaintenanceStore
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.journal.JournalFavoriteStore
import ru.dikora.app.data.journal.JournalRepository
import ru.dikora.app.data.journal.OutingEntity
import ru.dikora.app.data.journal.OutingStatus
import ru.dikora.app.data.knowledge.AssetKnowledgeCatalogProvider
import ru.dikora.app.data.knowledge.KnowledgeArticle
import ru.dikora.app.data.knowledge.KnowledgeEntry
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.knowledge.KnowledgePersonalRecord
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus
import ru.dikora.app.data.planner.PlannerFavoriteStore
import ru.dikora.app.data.planner.PlannerGearPreparationLoadResult
import ru.dikora.app.data.planner.PlannerGearPreparationStore
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.planner.PlannerStatus
import ru.dikora.app.data.safety.SafetyLoadResult
import ru.dikora.app.data.safety.SafetyPlanStatus
import ru.dikora.app.data.safety.SafetyReminderScheduler
import ru.dikora.app.data.safety.SafetyRepository
import ru.dikora.app.data.weather.NotConfiguredWeatherProvider
import ru.dikora.app.data.weather.WeatherLoadResult
import ru.dikora.app.data.weather.WeatherRepository
import ru.dikora.app.data.map.OfflineMapCatalog
import ru.dikora.app.data.map.RouteStore
import ru.dikora.app.data.map.personalRouteStatistics
import ru.dikora.app.data.map.reviewRouteLinks
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal enum class OfflineAvailability(val label: String) {
    AVAILABLE("Доступно офлайн"),
    PARTIAL("Доступно частично"),
    REQUIRES_CONNECTION("Требует подключения"),
    NOT_CONFIGURED("Не настроено"),
    ERROR("Ошибка чтения"),
    NOT_CHECKED("Не проверено")
}

internal data class OfflineModuleState(
    val module: ControlCenterModule,
    val availability: OfflineAvailability,
    val summary: String,
    val detail: String
)

internal data class OfflineCenterEntry(
    val id: String,
    val title: String,
    val detail: String,
    val module: ControlCenterModule,
    val occurredAt: Long,
    val favorite: Boolean = false
)

internal data class OfflineSavedPlace(
    val id: String,
    val title: String,
    val coordinates: String?,
    val detail: String,
    val favorite: Boolean
)

internal data class OfflinePhotoReference(
    val title: String,
    val module: ControlCenterModule,
    val recordId: String,
    val fileAvailable: Boolean,
    val thumbnail: ImageBitmap?,
    val previewFailed: Boolean = false
)

private data class OfflineCenterData(
    val modules: List<OfflineModuleState>,
    val recent: OfflineIndex<OfflineCenterEntry>,
    val favorites: OfflineIndex<OfflineCenterEntry>,
    val savedPlaces: OfflineIndex<OfflineSavedPlace>,
    val photos: List<OfflinePhotoReference>,
    val activeOutingId: String?,
    val localInsight: String?,
    val insightEvidence: String?,
    val insightSources: List<String>,
    val generatedAt: Long
)

private data class OverviewMatches(
    val recent: List<OfflineCenterEntry>,
    val favorites: List<OfflineCenterEntry>,
    val places: List<OfflineSavedPlace>
)

private fun entryIndex(entries: List<OfflineCenterEntry>, checkBuildActive: () -> Unit) =
    OfflineIndex(entries, checkBuildActive = checkBuildActive) { sequenceOf(it.title, it.detail, it.module.title) }

@Composable
internal fun OverviewPager(label: String, page: OfflinePage<*>, change: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text("$label · ${page.total}", modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        if (page.count > 1) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(
                    enabled = page.hasPrevious,
                    onClick = { change(page.number - 1) },
                    modifier = Modifier.semantics { contentDescription = "$label: предыдущая страница" }
                ) { Text("Назад", Modifier.clearAndSetSemantics {}) }
                Text(
                    "${page.number + 1} из ${page.count}",
                    modifier = Modifier.clearAndSetSemantics {
                        contentDescription = "$label: страница ${page.number + 1} из ${page.count}"
                        liveRegion = LiveRegionMode.Polite
                    },
                    style = MaterialTheme.typography.labelLarge
                )
                TextButton(
                    enabled = page.hasNext,
                    onClick = { change(page.number + 1) },
                    modifier = Modifier.semantics { contentDescription = "$label: следующая страница" }
                ) { Text("Далее", Modifier.clearAndSetSemantics {}) }
            }
        }
    }
}

@Composable
internal fun OfflineCenterScreen(
    journalRepository: JournalRepository,
    journalFavoriteStore: JournalFavoriteStore,
    placeRepository: PlaceRepository,
    placeVisitStore: PlaceVisitStore,
    gearRepository: GearRepository,
    gearFavoriteStore: GearFavoriteStore,
    gearMaintenanceStore: GearMaintenanceStore,
    plannerRepository: PlannerRepository,
    plannerFavoriteStore: PlannerFavoriteStore,
    plannerGearPreparationStore: PlannerGearPreparationStore,
    knowledgeRepository: KnowledgeRepository,
    weatherRepository: WeatherRepository,
    safetyRepository: SafetyRepository,
    safetyReminderScheduler: SafetyReminderScheduler,
    communityRepository: CommunityRepository,
    aiRepository: AiRepository,
    onOpenModule: (ControlCenterModule, String?) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current.applicationContext
    val catalogProvider = remember(context) { AssetKnowledgeCatalogProvider(context) }
    val offlineMapCatalog = remember(context) { OfflineMapCatalog(context) }
    val routeStore = remember(context) { RouteStore(context) }
    val communityPhotoStore = remember(context) { CommunityPhotoStore(context) }
    var report by remember { mutableStateOf<OfflineCenterData?>(null) }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }

    var refresh by remember { mutableStateOf(0) }
    var onlyLimited by rememberSaveable { mutableStateOf(false) }
    var entryQuery by remember { mutableStateOf("") }

    LaunchedEffect(
        refresh, journalRepository, journalFavoriteStore, placeRepository, placeVisitStore,
        gearRepository, gearFavoriteStore, gearMaintenanceStore, plannerRepository,
        plannerFavoriteStore, plannerGearPreparationStore, knowledgeRepository,
        offlineMapCatalog, routeStore, weatherRepository, safetyRepository, safetyReminderScheduler,
        communityRepository, aiRepository
    ) {
        loading = true
        report = null
        loadError = null
        try {
            report = withContext(Dispatchers.IO) {
                loadOfflineCenterData(
                    journalRepository, journalFavoriteStore, placeRepository, placeVisitStore,
                    gearRepository, gearFavoriteStore, gearMaintenanceStore, plannerRepository,
                    plannerFavoriteStore, plannerGearPreparationStore, knowledgeRepository,
                    catalogProvider, offlineMapCatalog, routeStore, weatherRepository, safetyRepository, safetyReminderScheduler,
                    communityRepository, communityPhotoStore, aiRepository
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            report = null
            loadError = error.message ?: "Не удалось подготовить обзор локальных данных."
        } finally {
            loading = false
        }
    }

    val snapshot = report
    val query = entryQuery
    var matches by remember(snapshot?.generatedAt, refresh, query) { mutableStateOf<OverviewMatches?>(null) }
    var favoritePage by remember(snapshot?.generatedAt, refresh, query) { mutableStateOf(0) }
    var placePage by remember(snapshot?.generatedAt, refresh, query) { mutableStateOf(0) }
    LaunchedEffect(snapshot?.generatedAt, refresh, query) {
        if (snapshot == null) return@LaunchedEffect
        if (query.isNotBlank()) kotlinx.coroutines.delay(120)
        matches = withContext(Dispatchers.Default) {
            val checkActive = { ensureActive() }
            OverviewMatches(snapshot.recent.search(query, checkActive),
                snapshot.favorites.search(query, checkActive), snapshot.savedPlaces.search(query, checkActive))
        }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 24.dp)
    ) {
        item {
            ru.dikora.app.ui.theme.DikoraModuleHeader(
                title = "Офлайн-центр",
                subtitle = "Данные на устройстве и доступность модулей",
                icon = androidx.compose.material.icons.Icons.Rounded.CloudOff,
                onBack = onBack
            )
            Spacer(Modifier.height(8.dp))
            val currentReport = report
            when {
                loading -> OfflineOverallCard("Проверяем локальные хранилища…", "Чтение выполняется при открытии; постоянной проверки нет.", OfflineAvailability.NOT_CHECKED)
                currentReport != null -> {
                    val errors = currentReport.modules.count { it.availability == OfflineAvailability.ERROR }
                    val partial = currentReport.modules.count { it.availability == OfflineAvailability.PARTIAL || it.availability == OfflineAvailability.NOT_CONFIGURED || it.availability == OfflineAvailability.REQUIRES_CONNECTION }
                    val available = currentReport.modules.count { it.availability == OfflineAvailability.AVAILABLE }
                    val unchecked = currentReport.modules.count { it.availability == OfflineAvailability.NOT_CHECKED }
                    val overall = when {
                        errors > 0 -> OfflineAvailability.ERROR
                        unchecked > 0 || currentReport.modules.isEmpty() -> OfflineAvailability.NOT_CHECKED
                        partial > 0 || available != currentReport.modules.size -> OfflineAvailability.PARTIAL
                        else -> OfflineAvailability.AVAILABLE
                    }
                    OfflineOverallCard(
                        when (overall) {
                            OfflineAvailability.AVAILABLE -> "Локальные данные доступны офлайн"
                            OfflineAvailability.ERROR -> "Есть ошибки чтения локальных данных"
                            OfflineAvailability.NOT_CHECKED -> "Не все данные проверены"
                            else -> "Часть функций ограничена"
                        },
                        "$available модулей офлайн · $partial с ограничениями · $errors ошибок чтения · $unchecked не проверено. Проверено ${formatOfflineDate(currentReport.generatedAt)}.",
                        overall
                    )
                }
            }
        }
        item(key = "offline-refresh") {
            DikoraSecondaryButton(onClick = { refresh++ }, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                Text(if (loading) "Проверяем…" else "Обновить локальные данные")
            }
        }
        item(key = "offline-storage-usage") { OfflineStorageUsagePanel(context) }
        item(key = "offline-performance") { OfflinePerformancePanel() }
        if (report == null && !loading) {
            item { OfflineNotice("${loadError ?: "Не удалось подготовить обзор локальных данных."} Повтори открытие раздела.", error = true) }
        }
        report?.let { data ->
            item { OfflineModuleAvailabilityHeading() }
            item { OfflineModuleAvailabilityFilter(onlyLimited, onToggle = { onlyLimited = !onlyLimited }) }
            val visibleModules = data.modules.filter { !onlyLimited || it.availability != OfflineAvailability.AVAILABLE }
            if (visibleModules.isEmpty()) item { OfflineNotice("В этой проверке ограничений не отмечено.") }
            items(visibleModules, key = { "offline-module-${it.module.name}" }) { state ->
                OfflineModuleCard(state) { onOpenModule(state.module, null) }
            }
            item(key = "offline-query") {
                OfflineSectionTitle("Поиск на устройстве", "Последние 10 записей сводки, всё доступное избранное и сохранённые места. Для места введите широту и долготу как на экране, до 5 знаков после запятой.")
                OutlinedTextField(value = entryQuery, onValueChange = { entryQuery = it.take(LocalTextQuery.MAX_LENGTH) },
                    label = { Text("Название, раздел или координаты") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (entryQuery.isNotEmpty()) TextButton(onClick = { entryQuery = "" }) { Text("Очистить") }
            }
            val result = matches
            if (result == null) {
                item { OfflineNotice("Ищем в локальных данных…") }
            } else {
                val visibleRecent = result.recent
                val favorites = offlinePage(result.favorites, favoritePage)
                val places = offlinePage(result.places, placePage)
                val visibleFavorites = favorites.rows
                val visiblePlaces = places.rows
                item { OfflineSectionTitle("Недавние записи", "В сводке найдено · ${visibleRecent.size}") }
                if (visibleRecent.isEmpty()) {
                    item { OfflineNotice(if (entryQuery.isNotBlank()) "Совпадений в недавних записях нет." else "Локальных записей для показа не найдено. Если чтение модуля завершилось ошибкой, причина указана в его статусе.") }
                } else {
                    items(visibleRecent, key = { "offline-recent-${it.module.name}-${it.id}" }) { entry ->
                        OfflineEntryCard(entry) { onOpenModule(entry.module, entry.id) }
                    }
                }
                item(key = "offline-fav-pages") { OverviewPager("Избранное", favorites) { favoritePage = it } }
                if (visibleFavorites.isEmpty()) {
                    item { OfflineNotice(if (entryQuery.isNotBlank()) "Совпадений в избранном нет." else "Избранных записей нет или хранилище избранного не прочитано; смотри ошибки модулей выше.") }
                } else {
                    items(visibleFavorites, key = { "offline-favorite-${it.module.name}-${it.id}" }) { entry ->
                        OfflineEntryCard(entry) { onOpenModule(entry.module, entry.id) }
                    }
                }
                item(key = "offline-place-pages") { OverviewPager("Сохранённые места", places) { placePage = it } }
                if (visiblePlaces.isEmpty()) {
                    item { OfflineNotice(if (entryQuery.isNotBlank()) "Совпадений в сохранённых местах нет." else "Сохранённых мест для показа нет или хранилище MAP не прочитано.") }
                } else {
                    items(visiblePlaces, key = { "offline-place-${it.id}" }) { place ->
                        Card(
                            onClick = { onOpenModule(ControlCenterModule.MAP, place.id) },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    DalveterAssetIcon(R.drawable.dv_action_location_target, tint = MaterialTheme.colorScheme.primary)
                                    Text(place.title, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(start = 8.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (place.favorite) DalveterAssetIcon(R.drawable.dv_action_heart, contentDescription = "Избранное", tint = MaterialTheme.colorScheme.primary)
                                }
                                Text(place.coordinates ?: "Координаты не сохранены", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 5.dp))
                                Text(place.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp))
                            }
                        }
                    }
                }
            }
            item { OfflineSectionTitle("Локальные фотографии", "Проверены только файлы из недавних/избранных записей") }
            if (data.photos.isEmpty()) {
                item { OfflineNotice("В выбранных недавних и избранных записях фотографий нет.") }
            } else {
                items(data.photos, key = { "offline-photo-${it.module.name}-${it.recordId}-${it.title}" }) { photo ->
                    Card(
                        onClick = { onOpenModule(photo.module, photo.recordId) },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (photo.thumbnail != null) {
                                Image(
                                    bitmap = photo.thumbnail,
                                    contentDescription = photo.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(8.dp))
                                )
                            } else {
                                DalveterAssetIcon(if (photo.fileAvailable) R.drawable.dv_action_wifi_off else R.drawable.dv_action_error, tint = if (photo.fileAvailable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                            }
                            Column(Modifier.padding(start = 10.dp).weight(1f)) {
                                Text(photo.title, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val info = when {
                                    !photo.fileAvailable -> "файл не найден"
                                    photo.previewFailed -> "файл найден, миниатюра недоступна"
                                    photo.thumbnail == null -> "файл найден, миниатюра не проверялась"
                                    else -> "миниатюра открыта"
                                }
                                Text("${photo.module.title} · $info", style = MaterialTheme.typography.bodySmall,
                                    color = if (photo.fileAvailable && !photo.previewFailed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
            data.localInsight?.let { insight ->
                item { OfflineSectionTitle("Последний сохранённый вывод", "DALVETER INTELLIGENCE · источники и пояснение берутся из локальной истории") }
                item {
                    OfflineInsightCard(insight, data.insightEvidence, data.insightSources) { onOpenModule(ControlCenterModule.INTELLIGENCE, null) }
                }
            }
            item {
                Spacer(Modifier.height(4.dp))
                Button(onClick = { onOpenModule(ControlCenterModule.JOURNAL, data.activeOutingId) }, modifier = Modifier.fillMaxWidth()) {
                    DalveterAssetIcon(R.drawable.dv_action_clock)
                    Text(if (data.activeOutingId != null) "  Продолжить сохранённый выезд" else "  Открыть JOURNAL")
                }
                OutlinedButton(onClick = { onOpenModule(ControlCenterModule.KNOWLEDGE, null) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null)
                    Text("  Открыть офлайн-библиотеку")
                }
            }
        }
        item { BackupCenterSection() }
    }
}

@Composable
private fun OfflineOverallCard(title: String, detail: String, status: OfflineAvailability) {
    val (container, content) = offlineStatusColors(status)
    Card(modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = container, contentColor = content)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DalveterAssetIcon(offlineStatusIcon(status), tint = content)
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = content, modifier = Modifier.weight(1f).padding(start = 9.dp).semantics { heading() })
            }
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = content, modifier = Modifier.padding(top = 7.dp))
        }
    }
}

@Composable
private fun OfflineModuleCard(state: OfflineModuleState, onClick: () -> Unit) {
    val (container, content) = offlineStatusColors(state.availability)
    DikoraClickableCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(state.module.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(state.module.title, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            }
            Surface(modifier = Modifier.padding(top = 6.dp), shape = RoundedCornerShape(12.dp), color = container) {
                Text(state.availability.label, color = content, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
            }
            Text(state.summary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 7.dp))
            Text(state.detail, style = MaterialTheme.typography.bodySmall, color = if (state.availability == OfflineAvailability.ERROR) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp))
            Text("Открыть →", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 7.dp))
        }
    }
}

@Composable
private fun OfflineEntryCard(entry: OfflineCenterEntry, onClick: () -> Unit) {
    Card(onClick = onClick, shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(entry.module.title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.weight(1f))
                if (entry.favorite) DalveterAssetIcon(R.drawable.dv_action_heart, contentDescription = "Избранное", tint = MaterialTheme.colorScheme.primary)
                Text(if (entry.occurredAt > 0) formatOfflineDate(entry.occurredAt) else "Дата не указана", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp))
            }
            Text(entry.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 3.dp))
            if (entry.detail.isNotBlank()) Text(entry.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp))
        }
    }
}

@Composable
private fun OfflineInsightCard(text: String, evidence: String?, sources: List<String>, onClick: () -> Unit) {
    Card(onClick = onClick, shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Text(text, style = MaterialTheme.typography.bodyMedium, maxLines = 12, overflow = TextOverflow.Ellipsis)
            if (!evidence.isNullOrBlank()) Text("Основание: $evidence", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 7.dp))
            if (sources.isNotEmpty()) Text("Источники: ${sources.distinct().joinToString(" · ")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 7.dp))
            Text("Сохранённый вывод может быть неполным; открой INTELLIGENCE для ограничений и полного контекста →", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 7.dp))
        }
    }
}

/** Passive presentation only; no repository, scan, query or navigation. */
@Composable
internal fun OfflineModuleAvailabilityHeading() {
    OfflineSectionTitle("Доступность модулей", "Статус локального чтения, не интернет-мониторинг")
}

@Composable
internal fun OfflineModuleAvailabilityFilter(onlyLimited: Boolean, onToggle: () -> Unit) {
    DikoraSecondaryButton(onClick = onToggle, modifier = Modifier.fillMaxWidth()) {
        Text(if (onlyLimited) "Показать все модули" else "Только ограничения и ошибки")
    }
}

@Composable
private fun OfflineSectionTitle(title: String, caption: String) {
    Column(Modifier.padding(top = 8.dp, bottom = 2.dp)) {
        Text(title, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (caption.isNotBlank()) Text(caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun OfflineNotice(text: String, error: Boolean = false) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
}

@Composable
private fun offlineStatusColors(status: OfflineAvailability): Pair<Color, Color> {
    val colors = MaterialTheme.colorScheme
    return when (status) {
        OfflineAvailability.AVAILABLE -> colors.primaryContainer to colors.onPrimaryContainer
        OfflineAvailability.PARTIAL, OfflineAvailability.REQUIRES_CONNECTION -> colors.tertiaryContainer to colors.onTertiaryContainer
        OfflineAvailability.NOT_CONFIGURED, OfflineAvailability.NOT_CHECKED -> colors.surfaceVariant to colors.onSurfaceVariant
        OfflineAvailability.ERROR -> colors.errorContainer to colors.onErrorContainer
    }
}

private fun offlineStatusIcon(status: OfflineAvailability): Int = when (status) {
    OfflineAvailability.AVAILABLE -> R.drawable.dv_material_offline_pin
    OfflineAvailability.PARTIAL -> R.drawable.dv_action_warning
    OfflineAvailability.REQUIRES_CONNECTION -> R.drawable.dv_material_signal_wifi_off
    OfflineAvailability.NOT_CONFIGURED -> R.drawable.dv_action_info
    OfflineAvailability.NOT_CHECKED -> R.drawable.dv_action_clock
    OfflineAvailability.ERROR -> R.drawable.dv_action_error
}

private fun formatOfflineDate(time: Long): String =
    SimpleDateFormat("d MMM yyyy", Locale("ru")).format(Date(time))

private fun formatOfflineBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> String.format(Locale.ROOT, "%.2f ГиБ", bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L -> String.format(Locale.ROOT, "%.1f МиБ", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> String.format(Locale.ROOT, "%.1f КиБ", bytes / 1024.0)
    else -> "$bytes Б"
}

private fun decodeOfflineThumbnail(file: File): ImageBitmap? =
    (readLocalPreview(256) { file } as? LocalPreview.Ready)?.bitmap?.asImageBitmap()

private suspend fun loadOfflineCenterData(
    journalRepository: JournalRepository,
    journalFavoriteStore: JournalFavoriteStore,
    placeRepository: PlaceRepository,
    placeVisitStore: PlaceVisitStore,
    gearRepository: GearRepository,
    gearFavoriteStore: GearFavoriteStore,
    gearMaintenanceStore: GearMaintenanceStore,
    plannerRepository: PlannerRepository,
    plannerFavoriteStore: PlannerFavoriteStore,
    plannerGearPreparationStore: PlannerGearPreparationStore,
    knowledgeRepository: KnowledgeRepository,
    catalogProvider: AssetKnowledgeCatalogProvider,
    offlineMapCatalog: OfflineMapCatalog,
    routeStore: RouteStore,
    weatherRepository: WeatherRepository,
    safetyRepository: SafetyRepository,
    safetyReminderScheduler: SafetyReminderScheduler,
    communityRepository: CommunityRepository,
    communityPhotoStore: CommunityPhotoStore,
    aiRepository: AiRepository
): OfflineCenterData {
    val buildContext = currentCoroutineContext()
    val checkBuildActive = { buildContext.ensureActive() }
    checkBuildActive()
    val now = System.currentTimeMillis()
    val journalRead = captureOfflineSuspend { journalRepository.observeOutings().first() }
    val journalFavorites = journalFavoriteStore.load()
    val placesRead = captureOfflineRead { placeRepository.loadPlaces() }
    val visitsRead = captureOfflineRead { placeVisitStore.load() }
    val gearRead = captureOfflineRead { gearRepository.load() }
    val gearFavorites = gearFavoriteStore.load()
    val maintenanceRead = captureOfflineRead { gearMaintenanceStore.load() }
    val plansRead = captureOfflineRead { plannerRepository.load() }
    val planFavorites = plannerFavoriteStore.load()
    val preparationRead = captureOfflineRead { plannerGearPreparationStore.load() }
    val personalKnowledgeRead = knowledgeRepository.loadPersonalRecords()
    val catalogRead = catalogProvider.load()
    val mapCatalogRead = captureOfflineSuspend { offlineMapCatalog.snapshot() }
    val routeLibraryRead = captureOfflineRead { routeStore.loadLibraryWithLinks().getOrThrow() }
    val weatherRead = captureOfflineRead { weatherRepository.load() }
    val safetyRead = captureOfflineRead { safetyRepository.load() }
    val reminderPermissionRead = captureOfflineRead { safetyReminderScheduler.notificationsAllowed() }
    val communityRead = captureOfflineRead { communityRepository.load() }
    val insightRead = captureOfflineRead { aiRepository.load() }

    val identityIssues = mutableMapOf<ControlCenterModule, Int>()
    fun <T> reviewed(module: ControlCenterModule, rows: List<T>, id: (T) -> String): List<T> {
        val review = reviewOfflineRecords(rows, id)
        if (review.hasIssues) identityIssues[module] = (identityIssues[module] ?: 0) + review.conflictCount + review.blankCount
        return review.records
    }
    val outings = reviewed(ControlCenterModule.JOURNAL, journalRead.getOrNull().orEmpty(), OutingEntity::id).sortedByDescending(OutingEntity::startedAt)
    val placesResult = placesRead.getOrNull()
    val places = reviewed(ControlCenterModule.MAP, (placesResult as? PlaceLoadResult.Success)?.places.orEmpty(), PlaceEntry::id)
    val visits = visitsRead.getOrNull()
    val visitLinks = (visits as? PlaceVisitLoadResult.Success)?.links.orEmpty()
    val gearResult = gearRead.getOrNull()
    val gearSnapshot = (gearResult as? GearLoadResult.Success)?.snapshot
    val gearItems = reviewed(ControlCenterModule.GEAR, gearSnapshot?.items.orEmpty(), GearItem::id)
    val gearKits = reviewed(ControlCenterModule.GEAR, gearSnapshot?.kits.orEmpty()) { it.id }
    val plansResult = plansRead.getOrNull()
    val plans = reviewed(ControlCenterModule.PLANNER, (plansResult as? PlannerLoadResult.Success)?.plans.orEmpty()) { it.id }
    val weatherResult = weatherRead.getOrNull()
    val weather = weatherResult as? WeatherLoadResult.Success
    val safetyResult = safetyRead.getOrNull()
    val safety = (safetyResult as? SafetyLoadResult.Success)?.snapshot
    val communityResult = communityRead.getOrNull()
    val community = (communityResult as? CommunityLoadResult.Success)?.snapshot
    val personalKnowledgeRecords = personalKnowledgeRead.getOrNull()
    val knowledge = reviewed(ControlCenterModule.KNOWLEDGE, personalKnowledgeRecords.orEmpty(), KnowledgePersonalRecord::articleId)
    val catalog = catalogRead.getOrNull()
    val articles = reviewed(ControlCenterModule.KNOWLEDGE, catalog?.articles.orEmpty()) { it.id }
    val observations = reviewed(ControlCenterModule.WEATHER, weather?.observations.orEmpty()) { it.id }
    val drafts = reviewed(ControlCenterModule.COMMUNITY, community?.drafts.orEmpty()) { it.id }
    val safetyPlans = reviewed(ControlCenterModule.SAFETY, safety?.plans.orEmpty()) { it.id }
    val aiResult = insightRead.getOrNull()
    val aiSnapshot = (aiResult as? AiLoadResult.Success)?.snapshot
    val conversations = reviewed(ControlCenterModule.INTELLIGENCE, aiSnapshot?.conversations.orEmpty()) { it.id }
    val lastAssistantMessage = reviewed(ControlCenterModule.INTELLIGENCE, conversations.flatMap { it.messages }) { it.id }
        .filter { it.role == AiMessageRole.ASSISTANT && it.createdAt > 0L && it.text.isNotBlank() }
        .maxByOrNull { it.createdAt }

    val modules = buildList {
        add(OfflineModuleState(
            ControlCenterModule.JOURNAL,
            when { journalRead.isFailure -> OfflineAvailability.ERROR; journalFavorites.isFailure -> OfflineAvailability.PARTIAL; else -> OfflineAvailability.AVAILABLE },
            if (journalRead.isSuccess) "${outings.size} выездов · ${outings.count { it.status != OutingStatus.COMPLETED }} активных/на паузе" else "Локальное чтение JOURNAL не подтверждено",
            journalRead.exceptionOrNull()?.message ?: journalFavorites.exceptionOrNull()?.message ?: "Room и избранное доступны локально; запись и продолжение выезда не требуют сети."
        ))
        val mapCatalog = mapCatalogRead.getOrNull()
        val mapStatus = when {
            placesRead.isFailure || placesResult is PlaceLoadResult.Failure -> OfflineAvailability.ERROR
            visitsRead.isFailure || visits is PlaceVisitLoadResult.Failure || mapCatalogRead.isFailure -> OfflineAvailability.PARTIAL
            else -> OfflineAvailability.PARTIAL // coverage and a successful on-device render are not established by catalog metadata
        }
        val routeLibrary = routeLibraryRead.getOrNull()
        val routeStats = routeLibrary?.let { personalRouteStatistics(it.routes) }
        val routeLinks = routeLibrary?.let { library -> library.planLinks.getOrNull()?.let { links ->
            reviewRouteLinks(links, library.routes.map { it.id }, (plansResult as? PlannerLoadResult.Success)?.plans?.map { it.id })
        } }
        val activeMap = mapCatalog?.activeMap
        val unavailableMapId = mapCatalog?.requestedActiveMapId?.takeIf { activeMap == null }
        val unavailableMap = unavailableMapId?.let { id -> mapCatalog?.entries?.singleOrNull { it.id == id } }
        val mapSummary = buildString {
            if (placesResult is PlaceLoadResult.Success) append("${places.size} личных мест · ${places.count(PlaceEntry::isFavorite)} избранных")
            else append("Места не прочитаны")
            if (routeStats != null) {
                append(" · ${routeStats.routes} маршрутов, ${routeStats.incompleteRoutes} без полной длины")
                if (routeLinks != null) append(" · ${routeLinks.links} связей с планами")
            } else append(" · маршруты не прочитаны")
            if (mapCatalog != null) {
                append(" · ${mapCatalog.entries.size} локальных карт · ${formatOfflineBytes(mapCatalog.totalBytes)}")
                when {
                    activeMap != null -> append(" · активна: ${activeMap.displayName}")
                    unavailableMapId != null -> {
                        append(" · выбранная карта недоступна")
                        unavailableMap?.let { append(": ${it.displayName}") }
                    }
                    else -> append(" · базовая карта не выбрана")
                }
            }
        }
        val mapDetail = placesRead.exceptionOrNull()?.message ?: (placesResult as? PlaceLoadResult.Failure)?.message
            ?: visitsRead.exceptionOrNull()?.message ?: (visits as? PlaceVisitLoadResult.Failure)?.message
            ?: mapCatalogRead.exceptionOrNull()?.message
            ?: if (activeMap == null) {
                if (unavailableMapId != null) "Места и координаты локальны."
                else "Места и координаты локальны. Офлайн-базовая карта не выбрана; сетевые тайлы не используются."
            } else {
                val coverage = ru.dikora.app.data.map.savedPlaceCoverage(
                    (placesResult as? PlaceLoadResult.Success)?.places.orEmpty(), activeMap.coverage)
                buildString {
                    if (activeMap.coverage?.valid != true) append("У активной карты нет корректных границ. ")
                    else {
                        append("В границах карты: ${coverage.inside} · вне: ${coverage.outside} · неизвестно: ${coverage.unknown}. ")
                        if (coverage.favoritesOutside > 0) append("За пределами карты избранных мест: ${coverage.favoritesOutside}. ")
                    }
                    append("Проверены только границы из заголовка. Наличие деталей карты нужно проверить при открытии.")
                }
            }
        val mapSelectionDetail = if (unavailableMapId == null) "" else buildString {
            unavailableMap?.stateMessage?.takeIf { it.isNotBlank() }?.let { append(" $it") }
            append(" Откройте раздел карт для проверки. Офлайн-центр не меняет выбор или файлы.")
        }
        val routeDetail = when {
            routeStats == null -> " Библиотека маршрутов недоступна для чтения."
            routeStats.excludedRouteCount > 0 -> " Исключены неоднозначные маршруты: ${routeStats.excludedRouteCount}."
            else -> " Маршруты доступны локально; полная длина означает сумму прямых участков, не подтверждение проходимости."
        }
        val routeLinkDetail = when {
            routeLinks == null -> " Связи с планами не проверены."
            else -> buildString {
                if (routeLinks.missingRoutes > 0) append(" Связей без маршрута: ${routeLinks.missingRoutes}.")
                if (routeLinks.missingPlans == null) append(" Источник планов не прочитан.")
                else if (routeLinks.missingPlans > 0) append(" Связей без плана: ${routeLinks.missingPlans}.")
                if ((routeLinks.ambiguousPlans ?: 0) > 0) append(" Неоднозначных связей с планами: ${routeLinks.ambiguousPlans}.")
            }
        }
        add(OfflineModuleState(ControlCenterModule.MAP, mapStatus, mapSummary, mapDetail + mapSelectionDetail + routeDetail + routeLinkDetail))
        val gearRepositoryError = gearRead.exceptionOrNull()?.message ?: (gearResult as? GearLoadResult.Failure)?.message
        val gearSidecarError = gearFavorites.exceptionOrNull()?.message ?: maintenanceRead.exceptionOrNull()?.message
            ?: (maintenanceRead.getOrNull() as? GearMaintenanceLoadResult.Failure)?.message
        add(OfflineModuleState(
            ControlCenterModule.GEAR,
            when { gearRepositoryError != null -> OfflineAvailability.ERROR; gearSidecarError != null -> OfflineAvailability.PARTIAL; gearSnapshot != null -> OfflineAvailability.AVAILABLE; else -> OfflineAvailability.ERROR },
            gearSnapshot?.let { "${gearItems.size} предметов · ${gearKits.size} комплектов" } ?: "Инвентарь не прочитан",
            gearRepositoryError ?: gearSidecarError ?: "Инвентарь, избранное, состояние и обслуживание хранятся локально. Подготовка в плане не считается фактическим использованием."
        ))
        val plannerRepositoryError = plansRead.exceptionOrNull()?.message ?: (plansResult as? PlannerLoadResult.Failure)?.message
        val plannerSidecarError = preparationRead.exceptionOrNull()?.message ?: (preparationRead.getOrNull() as? PlannerGearPreparationLoadResult.Failure)?.message
            ?: planFavorites.exceptionOrNull()?.message
        add(OfflineModuleState(
            ControlCenterModule.PLANNER,
            when { plannerRepositoryError != null -> OfflineAvailability.ERROR; plannerSidecarError != null -> OfflineAvailability.PARTIAL; plansResult is PlannerLoadResult.Success -> OfflineAvailability.AVAILABLE; else -> OfflineAvailability.ERROR },
            if (plansResult is PlannerLoadResult.Success) "${plans.size} локальных планов" else "Планы не прочитаны",
            plannerRepositoryError ?: plannerSidecarError ?: "Планы и чек-листы доступны офлайн; начало JOURNAL-выезда требует отдельного подтверждения пользователя."
        ))
        val knowledgeError = personalKnowledgeRead.exceptionOrNull()?.message
        val articleCount = catalog?.let { articles.size }
        val offlineArticles = catalog?.let { articles.count { it.isOfflineAvailable } }
        val activeKnowledge = articles.filter { !it.isArchived && it.sourceStatus != KnowledgeSourceStatus.WITHDRAWN }
        val needsVerification = catalog?.let { activeKnowledge.count { it.sourceStatus != KnowledgeSourceStatus.VERIFIED } }
        val coverReferences = activeKnowledge.count { !it.imageAssetPath.isNullOrBlank() }
        add(OfflineModuleState(
            ControlCenterModule.KNOWLEDGE,
            when {
                catalogRead.isFailure -> OfflineAvailability.ERROR
                knowledgeError != null -> OfflineAvailability.PARTIAL
                offlineArticles != null && articleCount != null && offlineArticles < articleCount -> OfflineAvailability.PARTIAL
                else -> OfflineAvailability.AVAILABLE
            },
            if (articleCount != null) "$offlineArticles из $articleCount статей встроены офлайн · ${personalKnowledgeRecords?.size?.let { "$it личных записей, ${knowledge.count(KnowledgePersonalRecord::isSavedOffline)} отмечено офлайн" } ?: "личные записи не прочитаны"}" else "Каталог не прочитан",
            catalogRead.exceptionOrNull()?.message ?: knowledgeError
                ?: "Каталог читается из включённого в приложение набора; $needsVerification активных материалов не имеют статуса полной проверки; ссылки на обложки: $coverReferences из ${activeKnowledge.size} (целостность фото проверяется при открытии). Личные заметки и сохранения читаются отдельно."
        ))
        val weatherError = weatherRead.exceptionOrNull()?.message ?: (weatherResult as? WeatherLoadResult.Failure)?.message
        val inspection = weather?.let { ru.dikora.app.data.weather.inspectWeatherCache(it, now) }
        val cacheReview = inspection?.review(now)
        val cacheDetail = buildString {
            if (inspection != null && inspection.excluded > 0) {
                if (inspection.ambiguous > 0) append(" Повторяющиеся записи или места: ${inspection.ambiguous}.")
                if (inspection.missingOwner > 0) append(" Нет места с названием: ${inspection.missingOwner}.")
                if (inspection.invalidPayload > 0) append(" Ошибка координат, даты, источника или значений: ${inspection.invalidPayload}.")
                append(" Исключённые записи сохранены.")
            }
        }
        val weatherProviderStatus = if (weatherRepository.forecastProvider is NotConfiguredWeatherProvider) "Не настроено: живой прогноз недоступен; для него потребуется источник и подключение" else "Провайдер задан, сетевой доступ и доступность не проверялись; живой прогноз требует подключения"
        add(OfflineModuleState(
            ControlCenterModule.WEATHER,
            when { weatherError != null -> OfflineAvailability.ERROR; weather != null -> OfflineAvailability.PARTIAL; else -> OfflineAvailability.ERROR },
            cacheReview?.let { "${observations.size} наблюдений · ${it.current} актуальных, ${it.stale} устаревших прогнозов · ${it.excluded} не подтверждено" } ?: "Погодные данные не прочитаны",
            weatherError ?: "$weatherProviderStatus. Наблюдения и кэш доступны без сети. Срок кэша и время расчёта проверяются отдельно.$cacheDetail"
        ))
        val safetyError = safetyRead.exceptionOrNull()?.message ?: (safetyResult as? SafetyLoadResult.Failure)?.message
        add(OfflineModuleState(
            ControlCenterModule.SAFETY,
            when { safetyError != null -> OfflineAvailability.ERROR; reminderPermissionRead.isFailure -> OfflineAvailability.PARTIAL; reminderPermissionRead.getOrNull() == false -> OfflineAvailability.PARTIAL; safety != null -> OfflineAvailability.AVAILABLE; else -> OfflineAvailability.ERROR },
            safety?.let { "${safetyPlans.count { plan -> plan.status == SafetyPlanStatus.ACTIVE }} активных планов · ${it.contacts.size} контактов" } ?: "План безопасности не прочитан",
            safetyError ?: reminderPermissionRead.exceptionOrNull()?.message ?: "Планы, контакты и чек-листы локальны. Разрешение уведомлений: ${if (reminderPermissionRead.getOrNull() == true) "доступно" else "не разрешено"}; фактическое расписание/доставка не проверяются."
        ))
        val communityError = communityRead.exceptionOrNull()?.message ?: (communityResult as? CommunityLoadResult.Failure)?.message
        add(OfflineModuleState(
            ControlCenterModule.COMMUNITY,
            when { communityError != null -> OfflineAvailability.ERROR; community != null -> OfflineAvailability.PARTIAL; else -> OfflineAvailability.ERROR },
            community?.let { "${drafts.count { draft -> draft.status != CommunityDraftStatus.PUBLISHED }} локальных черновиков" } ?: "Локальные материалы не прочитаны",
            communityError ?: "Профиль, черновики и выбранные фото локальны. Серверная публикация не реализована и не обещается."
        ))
        add(OfflineModuleState(
            ControlCenterModule.INTELLIGENCE,
            if (aiResult is AiLoadResult.Success) OfflineAvailability.AVAILABLE else OfflineAvailability.ERROR,
            if (lastAssistantMessage != null) "Сохранённый ответ доступен офлайн" else if (aiResult is AiLoadResult.Success) "Локальная история прочитана" else "История не прочитана",
            (aiResult as? AiLoadResult.Failure)?.message ?: "Показана только ранее сохранённая история; этот экран не запускает анализ или генерацию."
        ))
    }

    val recent = mutableListOf<OfflineCenterEntry>()
    outings.take(6).forEach { outing ->
        recent += OfflineCenterEntry(outing.id, outing.title, "${outing.kind.label} · ${outing.status.label}", ControlCenterModule.JOURNAL, outing.startedAt, outing.id in journalFavorites.getOrNull().orEmpty())
    }
    places.sortedByDescending(PlaceEntry::createdAt).take(4).forEach { place ->
        recent += OfflineCenterEntry(place.id, place.name, if (place.latitude != null && place.longitude != null) "Координаты сохранены · ${place.photoFileNames.size} фото" else "Без координат · ${place.photoFileNames.size} фото", ControlCenterModule.MAP, place.createdAt, place.isFavorite)
    }
    gearItems.sortedByDescending { it.updatedAt }.take(3).forEach { item ->
        recent += OfflineCenterEntry(item.id, item.name, "${item.condition.label} · количество ${item.quantity}", ControlCenterModule.GEAR, item.updatedAt, item.id in gearFavorites.getOrNull().orEmpty())
    }
    plans.filter { it.status !in setOf(PlannerStatus.COMPLETED, PlannerStatus.CANCELLED) }.sortedByDescending { it.updatedAt }.take(2).forEach { plan ->
        recent += OfflineCenterEntry(plan.id, plan.title, "План · ${plan.status.label} · чек-лист ${plan.checklist.count { it.isCompleted }}/${plan.checklist.size}", ControlCenterModule.PLANNER, plan.updatedAt, plan.id in planFavorites.getOrNull().orEmpty())
    }
    selectOfflineRecentKnowledge(articles, knowledge).forEach { (article, personal) ->
        recent += OfflineCenterEntry(personal.articleId, article.title, "Недавно открыто · ${article.sourceStatus.label}",
            ControlCenterModule.KNOWLEDGE, requireNotNull(personal.lastViewedAt), personal.isFavorite)
    }
    observations.sortedByDescending { it.observedAt }.take(3).forEach { observation ->
        recent += OfflineCenterEntry(observation.id, observation.locationName.ifBlank { "Погодное наблюдение" }, "Фактическая запись пользователя · не прогноз", ControlCenterModule.WEATHER, observation.observedAt, observation.isFavorite)
    }
    drafts.filter { it.status != CommunityDraftStatus.PUBLISHED }.sortedByDescending { it.updatedAt }.take(3).forEach { draft ->
        recent += OfflineCenterEntry(draft.id, draft.title.ifBlank { "Черновик COMMUNITY" }, "Локальный черновик · ${draft.status.label}", ControlCenterModule.COMMUNITY, draft.updatedAt)
    }
    safetyPlans.filter { it.status == SafetyPlanStatus.ACTIVE }.sortedBy { it.returnAt ?: Long.MAX_VALUE }.take(2).forEach { plan ->
        recent += OfflineCenterEntry(plan.id, plan.title, "SAFETY · ${plan.returnAt?.let(::formatOfflineDate) ?: "контрольное время не задано"}", ControlCenterModule.SAFETY, plan.updatedAt)
    }

    val favorites = buildList {
        outings.filter { it.id in journalFavorites.getOrNull().orEmpty() }.forEach { add(OfflineCenterEntry(it.id, it.title, "Избранный выезд · ${it.status.label}", ControlCenterModule.JOURNAL, it.startedAt, true)) }
        places.filter(PlaceEntry::isFavorite).forEach { add(OfflineCenterEntry(it.id, it.name, "Избранное место · ${if (it.latitude != null) "координаты сохранены" else "без координат"}", ControlCenterModule.MAP, it.createdAt, true)) }
        gearItems.filter { it.id in gearFavorites.getOrNull().orEmpty() }.forEach { add(OfflineCenterEntry(it.id, it.name, "Избранный предмет · ${it.condition.label}", ControlCenterModule.GEAR, it.updatedAt, true)) }
        plans.filter { it.id in planFavorites.getOrNull().orEmpty() }.forEach { add(OfflineCenterEntry(it.id, it.title, "Избранный план · ${it.status.label}", ControlCenterModule.PLANNER, it.updatedAt, true)) }
        articles.filter { it.isOfflineAvailable && !it.isArchived && it.sourceStatus != KnowledgeSourceStatus.WITHDRAWN }.associateBy { it.id }.let { byId ->
            knowledge.filter(KnowledgePersonalRecord::isFavorite).forEach { row -> byId[row.articleId]?.let { article -> add(OfflineCenterEntry(article.id, article.title, "Избранная офлайн-статья · ${article.sourceStatus.label}", ControlCenterModule.KNOWLEDGE, row.lastViewedAt ?: 0L, true)) } }
        }
        observations.filter { it.isFavorite }.forEach { add(OfflineCenterEntry(it.id, it.locationName.ifBlank { "Погодное наблюдение" }, "Избранная локальная запись · не прогноз", ControlCenterModule.WEATHER, it.observedAt, true)) }
    }

    val placeById = places.associateBy(PlaceEntry::id)
    val visitsByPlace = mutableMapOf<String, OutingEntity>()
    if (visits is PlaceVisitLoadResult.Success) {
        outings.filter { it.status == OutingStatus.COMPLETED }.sortedByDescending(OutingEntity::startedAt).forEach { outing ->
            val id = placeVisitStore.effectivePlaceId(visitLinks, outing.id, outing.updatedAt)
            if (id != null && id in placeById && id !in visitsByPlace) visitsByPlace[id] = outing
        }
    }
    val savedPlaces = places.sortedWith(
        compareByDescending<PlaceEntry> { it.isFavorite }
            .thenByDescending { visitsByPlace[it.id]?.startedAt ?: 0L }
            .thenByDescending(PlaceEntry::createdAt)
    ).map { place ->
        val visit = visitsByPlace[place.id]
        OfflineSavedPlace(
            place.id,
            place.name,
            if (place.latitude != null && place.longitude != null) String.format(Locale.ROOT, "%.5f, %.5f", place.latitude, place.longitude) else null,
            buildString {
                if (place.isFavorite) append("Избранное")
                if (visit != null) { if (isNotEmpty()) append(" · "); append("Посещение: ${formatOfflineDate(visit.startedAt)}") }
                if (isEmpty()) append("Личное место MAP")
                append(" · ${place.photoFileNames.size} фото").append(if (place.isPrivate) " · приватное" else "")
            },
            place.isFavorite
        )
    }

    data class PhotoCandidate(val title: String, val module: ControlCenterModule, val recordId: String, val file: File?)
    val candidates = mutableListOf<PhotoCandidate>()
    val photoReadIssues = mutableListOf<String>()
    fun addPhoto(title: String, module: ControlCenterModule, recordId: String, file: File?) {
        candidates += PhotoCandidate(title, module, recordId, file)
    }
    if (journalRead.isSuccess) {
        outings.take(4).forEach { outing ->
            val photoRead = captureOfflineSuspend { journalRepository.loadOutingPhotosForExport(outing.id) }
            if (photoRead.isFailure) photoReadIssues += "JOURNAL ${outing.title}: ${photoRead.exceptionOrNull()?.message ?: "не удалось прочитать фотографии"}"
            photoRead.getOrNull()?.take(3)?.forEachIndexed { index, photo ->
                addPhoto("${outing.title} · фото ${index + 1}", ControlCenterModule.JOURNAL, outing.id, runCatching { journalRepository.photoFile(photo.localFileName) }.getOrNull())
            }
        }
    }
    places.sortedWith(compareByDescending<PlaceEntry> { it.isFavorite }.thenByDescending(PlaceEntry::createdAt)).take(4).forEach { place ->
        place.photoFileNames.take(2).forEachIndexed { index, fileName -> addPhoto("${place.name} · фото ${index + 1}", ControlCenterModule.MAP, place.id, runCatching { placeRepository.photoFile(fileName) }.getOrNull()) }
    }
    gearItems.sortedWith(compareByDescending<GearItem> { it.id in gearFavorites.getOrNull().orEmpty() }.thenByDescending { it.updatedAt }).take(4).forEach { item ->
        item.photoFileName?.let { fileName -> addPhoto("${item.name} · фото", ControlCenterModule.GEAR, item.id, runCatching { gearRepository.photoFile(fileName) }.getOrNull()) }
    }
    observations.sortedByDescending { it.observedAt }.take(3).forEach { observation ->
        observation.photoFileName?.let { fileName -> addPhoto("${observation.locationName.ifBlank { "Погодная запись" }} · фото", ControlCenterModule.WEATHER, observation.id, runCatching { weatherRepository.photoFile(fileName) }.getOrNull()) }
    }
    drafts.filter { it.status != CommunityDraftStatus.PUBLISHED }.sortedByDescending { it.updatedAt }.take(2).forEach { draft ->
        draft.photoFileNames.take(2).forEachIndexed { index, fileName ->
            val file = runCatching { communityPhotoStore.file(fileName) }.getOrNull()
            addPhoto("${draft.title.ifBlank { "Черновик COMMUNITY" }} · фото ${index + 1}", ControlCenterModule.COMMUNITY, draft.id, file)
        }
    }

    var thumbnailAttempts = 0
    val photos = balancedPreview(candidates, 16) { it.module }.map { candidate ->
        val file = candidate.file
        val available = file != null && runCatching { file.isFile && file.length() > 0L }.getOrDefault(false)
        val tryPreview = available && thumbnailAttempts < 8
        val thumbnail = if (tryPreview) {
            thumbnailAttempts++
            decodeOfflineThumbnail(file)
        } else null
        OfflinePhotoReference(candidate.title, candidate.module, candidate.recordId, available, thumbnail,
            previewFailed = tryPreview && thumbnail == null)
    }

    val favoriteReviews = mapOf(
        ControlCenterModule.JOURNAL to reviewFavoriteReferences(journalFavorites.getOrNull(), journalRead.getOrNull(), OutingEntity::id),
        ControlCenterModule.GEAR to reviewFavoriteReferences(gearFavorites.getOrNull(), gearSnapshot?.items, GearItem::id),
        ControlCenterModule.PLANNER to reviewFavoriteReferences(planFavorites.getOrNull(), (plansResult as? PlannerLoadResult.Success)?.plans) { it.id }
    )
    val activeCount = outings.count { it.status == OutingStatus.ACTIVE || it.status == OutingStatus.PAUSED }
    val finalModules = if (photoReadIssues.isEmpty()) modules else modules.map { state ->
        if (state.module == ControlCenterModule.JOURNAL) state.copy(
            availability = if (state.availability == OfflineAvailability.AVAILABLE) OfflineAvailability.PARTIAL else state.availability,
            detail = state.detail + " Ошибка чтения фото: ${photoReadIssues.take(2).joinToString("; ")}."
        ) else state
    }
    val reviewedModules = finalModules.map { state ->
        val issues = identityIssues[state.module] ?: 0
        val multipleActive = state.module == ControlCenterModule.JOURNAL && activeCount > 1
        val favoritesReview = favoriteReviews[state.module]
        val favoriteWarning = favoritesReview?.takeIf { it.missing > 0 || it.ambiguous > 0 }?.let {
            " Ссылки избранного без записи: ${it.missing}; неоднозначные: ${it.ambiguous}. Ссылки сохранены."
        }.orEmpty()
        if (issues == 0 && !multipleActive && favoriteWarning.isEmpty()) state else state.copy(
            availability = if (state.availability == OfflineAvailability.AVAILABLE) OfflineAvailability.PARTIAL else state.availability,
            detail = state.detail + (if (issues > 0) " Исключены неоднозначные или пустые идентификаторы: $issues. Исходные данные не изменены." else "") +
                (if (multipleActive) " Найдено несколько активных выездов: выбери нужный в JOURNAL." else "") + favoriteWarning
        )
    }
    return OfflineCenterData(
        modules = reviewedModules,
        recent = entryIndex(recent.sortedByDescending(OfflineCenterEntry::occurredAt).take(10), checkBuildActive),
        favorites = entryIndex(favorites.sortedByDescending(OfflineCenterEntry::occurredAt), checkBuildActive),
        savedPlaces = OfflineIndex(savedPlaces, OfflineSavedPlace::coordinates, checkBuildActive) {
            sequenceOf(it.title, it.detail, ControlCenterModule.MAP.title)
        },
        photos = photos,
        activeOutingId = if ((identityIssues[ControlCenterModule.JOURNAL] ?: 0) > 0) null else uniqueActiveRecord(outings) { it.status == OutingStatus.ACTIVE || it.status == OutingStatus.PAUSED }?.id,
        localInsight = lastAssistantMessage?.text,
        insightEvidence = lastAssistantMessage?.evidenceSummary,
        insightSources = lastAssistantMessage?.sources.orEmpty().map { "${it.module.label}: ${it.title}" },
        generatedAt = now
    )
}

private inline fun <T> captureOfflineRead(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (error: Exception) {
    Result.failure(error)
}

private suspend fun <T> captureOfflineSuspend(block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (error: Exception) {
    Result.failure(error)
}


internal fun selectOfflineRecentKnowledge(
    articles: List<KnowledgeArticle>,
    personalRecords: List<KnowledgePersonalRecord>
): List<KnowledgeEntry> {
    val articlesById = articles.filter {
        it.isOfflineAvailable && !it.isArchived && it.sourceStatus != KnowledgeSourceStatus.WITHDRAWN
    }.associateBy { it.id }
    return personalRecords.asSequence()
        .mapNotNull { personal ->
            val article = articlesById[personal.articleId]
            if (article != null && personal.lastViewedAt != null) KnowledgeEntry(article, personal) else null
        }
        .sortedByDescending { it.personal.lastViewedAt }
        .take(3)
        .toList()
}
