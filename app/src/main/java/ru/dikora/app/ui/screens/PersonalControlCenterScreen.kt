package ru.dikora.app.ui.screens

import ru.dikora.app.R
import androidx.compose.ui.res.painterResource
import androidx.compose.material.icons.rounded.Settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import ru.dikora.app.data.journal.JournalMilestone
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.FilterChip
import ru.dikora.app.data.core.ControlSection
import ru.dikora.app.data.core.controlSectionFromKey
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dikora.app.data.core.IntegrityLevel
import ru.dikora.app.data.core.IntegritySummary
import ru.dikora.app.data.core.integrityLevel
import ru.dikora.app.data.map.RouteStore
import ru.dikora.app.data.map.SavedRoute
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalDensity
import ru.dikora.app.ui.theme.stackDikoraSection
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import ru.dikora.app.data.appearance.AppearanceCardShape
import ru.dikora.app.data.appearance.AppearanceDensity
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.resolveDalveterV2Presentation
import ru.dikora.app.ui.theme.dalveterV2PanelChrome
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import ru.dikora.app.ui.theme.isDalveterPremiumAppearance
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import kotlin.math.ceil

internal enum class ControlCenterModule(val title: String, val description: String, val icon: ImageVector) {
    JOURNAL("JOURNAL", "Личный дневник выездов и событий", Icons.AutoMirrored.Rounded.EventNote),
    MAP("MAP", "Сохранённые места и их личные заметки", Icons.Rounded.Place),
    GEAR("GEAR", "Снаряжение и комплекты", Icons.Rounded.Inventory2),
    PLANNER("PLANNER", "Планы поездок и подготовка", Icons.Rounded.Timeline),
    KNOWLEDGE("KNOWLEDGE", "Материалы и личные отметки", Icons.AutoMirrored.Rounded.MenuBook),
    WEATHER("WEATHER", "Личные наблюдения и прогнозы", Icons.Rounded.WbSunny),
    SAFETY("SAFETY", "Планы безопасности и чек-листы", Icons.Rounded.Shield),
    COMMUNITY("COMMUNITY", "Локальные черновики и подготовка публикаций", Icons.Rounded.Favorite),
    INTELLIGENCE("DALVETER INTELLIGENCE", "Локальные ответы и история", Icons.Rounded.AutoAwesome)
}

internal data class ControlCenterModuleInfo(
    val module: ControlCenterModule,
    val countLabel: String? = null,
    val state: String,
    val detail: String? = null
)

internal data class ControlCenterStoreState(val title: String, val state: String, val detail: String? = null)

@Composable
internal fun PersonalControlCenterScreen(
    darkTheme: Boolean,
    onDarkThemeChange: (Boolean) -> Unit,
    version: String?,
    moduleInfo: List<ControlCenterModuleInfo>,
    storeStates: List<ControlCenterStoreState>,
    onOpenModule: (ControlCenterModule) -> Unit,
    onOpenCommunityPrivacy: () -> Unit,
    onBack: () -> Unit,
    journalRepository: ru.dikora.app.data.journal.JournalRepository? = null
) {
    var sectionKey by rememberControlCenterSectionKey()
    val section = controlSectionFromKey(sectionKey)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(8.dp))
            ru.dikora.app.ui.theme.DikoraModuleHeader(
                title = "Центр управления",
                subtitle = "Настройки, данные и состояние функций",
                icon = androidx.compose.material.icons.Icons.Rounded.Settings,
                onBack = onBack
            )
        Spacer(Modifier.height(20.dp))
        ControlCenterSectionMenu(section, onSelect = { sectionKey = it.name })
        Spacer(Modifier.height(12.dp))
        if (section.includes(ControlSection.OVERVIEW)) CenterSection("Личный обзор") {
            if (journalRepository != null) {
                val outingFlow = remember(journalRepository) { journalRepository.observeOutings() }
                val outings by outingFlow.collectAsState(initial = null)
                val snapshot = outings
                if (snapshot == null) CenterRow("Выезды", "Загрузка", null)
                else {
                    val stats = remember(snapshot) { ru.dikora.app.data.journal.calculateJournalStatistics(snapshot, emptyList(), java.time.ZoneId.systemDefault()) }
                    CenterRow("Всего выездов", stats.totalOutings.toString(), null)
                    CenterRow("Завершённые выезды", stats.completedOutings.toString(), null)
                    if (stats.totalOutings > 0) {
                        val fraction = (stats.completedOutings.toFloat() / stats.totalOutings).coerceIn(0f, 1f)
                        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Доля завершённых выездов: ${(fraction * 100).toInt()}%", style = MaterialTheme.typography.titleSmall)
                            androidx.compose.material3.LinearProgressIndicator(
                                progress = { fraction }, modifier = Modifier.fillMaxWidth()
                            )
                            Text("Показатель истории, не оценка успешности или безопасности", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (stats.totalOutings > 0) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Виды активности", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            stats.outingsByKind.entries.sortedWith(compareByDescending<Map.Entry<ru.dikora.app.data.journal.OutingKind, Int>> { it.value }.thenBy { it.key.name }).forEach { (kind, count) ->
                                val share = (count.toFloat() / stats.totalOutings).coerceIn(0f, 1f)
                                Text("${kind.label} · $count (${(share * 100).toInt()}%)", style = MaterialTheme.typography.bodyMedium)
                                androidx.compose.material3.LinearProgressIndicator(
                                    progress = { share }, modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                    CenterRow("Месяцев с выездами", stats.outingsByMonth.size.toString(), "По локальному календарю")
                    if (stats.outingsByMonth.isNotEmpty()) {
                        val currentMonth = java.time.YearMonth.now()
                        val months = (5 downTo 0).map { currentMonth.minusMonths(it.toLong()) }
                        val maximum = months.maxOf { stats.outingsByMonth[it] ?: 0 }.coerceAtLeast(1)
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Активность за последние 6 месяцев", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            months.forEach { month ->
                                val count = stats.outingsByMonth[month] ?: 0
                                Text("${month.format(java.time.format.DateTimeFormatter.ofPattern("LLLL yyyy", java.util.Locale.forLanguageTag("ru")))} · $count", style = MaterialTheme.typography.bodyMedium)
                                androidx.compose.material3.LinearProgressIndicator(
                                    progress = { count.toFloat() / maximum }, modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Text("По датам начала выездов; шкала относительно самого активного месяца периода.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (stats.totalOutings > 0) {
                        val seasons = listOf("Зима" to setOf(12, 1, 2), "Весна" to setOf(3, 4, 5), "Лето" to setOf(6, 7, 8), "Осень" to setOf(9, 10, 11))
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Сезонная активность", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            seasons.forEach { (label, months) ->
                                val count = stats.outingsByMonth.entries.filter { it.key.monthValue in months }.sumOf { it.value }
                                Text("$label · $count", style = MaterialTheme.typography.bodyMedium)
                                androidx.compose.material3.LinearProgressIndicator(
                                    progress = { (count.toFloat() / stats.totalOutings).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Text("Все годы истории, календарные сезоны Северного полушария.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    val today = java.time.LocalDate.now()
                    val activity = remember(snapshot, today) {
                        ru.dikora.app.data.journal.personalActivitySummary(snapshot, today, java.time.ZoneId.systemDefault())
                    }
                    val activityDays = activity.dailyCounts
                    CenterRow("Выезды за 28 дней", activity.currentOutings.toString(), "Предыдущие 28 дней: ${activity.previousOutings}")
                    CenterRow("Активных дней", "${activity.activeDays} из 28", "Начало хотя бы одного выезда")
                    CenterRow("Завершённые выезды периода", activity.currentCompleted.toString(), "По выездам, начатым в этом периоде")
                    if (activity.excludedIdentities > 0) CenterParagraph("Неоднозначные или пустые ID исключены: ${activity.excludedIdentities}.")
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Календарь активности · 28 дней", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        val days = (27 downTo 0).map { today.minusDays(it.toLong()) }
                        days.chunked(7).forEach { week ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                week.forEach { day ->
                                    val count = activityDays[day] ?: 0
                                    androidx.compose.material3.Surface(
                                        modifier = Modifier.weight(1f),
                                        shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                                        color = if (count > 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Column(Modifier.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(day.dayOfMonth.toString(), style = MaterialTheme.typography.labelMedium)
                                            Text(count.toString(), style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                        Text("С ${days.first()} по $today · верхнее число — день месяца, нижнее — число начатых выездов.", style = MaterialTheme.typography.bodySmall)
                    }
                    val milestones = remember(stats) { ru.dikora.app.data.journal.journalMilestones(stats) }
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Личные достижения · ${milestones.count { it.achieved }} из ${milestones.size}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        milestones.forEach { entry ->
                            if (entry.achieved) {
                                val badge = when (entry.milestone) {
                                    JournalMilestone.FIRST_OUTING -> "visual/dv_badge_route_bronze.webp"
                                    JournalMilestone.FIVE_OUTINGS -> "visual/dv_badge_route_silver.webp"
                                    JournalMilestone.TWENTY_OUTINGS -> "visual/dv_badge_route_gold.webp"
                                    JournalMilestone.THREE_MONTHS -> "visual/dv_badge_diary_silver.webp"
                                    JournalMilestone.TWELVE_MONTHS -> "visual/dv_badge_diary_gold.webp"
                                }
                                ru.dikora.app.ui.theme.DikoraAssetImage(badge, "Достигнуто", Modifier.size(48.dp), androidx.compose.ui.layout.ContentScale.Fit, maxEdge = 192)
                            }
                            Text("${entry.milestone.label} · ${entry.count.coerceAtMost(entry.milestone.target)}/${entry.milestone.target}", style = MaterialTheme.typography.bodyMedium)
                            androidx.compose.material3.LinearProgressIndicator(progress = { entry.fraction }, modifier = Modifier.fillMaxWidth())
                        }
                        Text("По текущей истории дневника; удаление записей меняет показатели.", style = MaterialTheme.typography.bodySmall)
                    }
                    val unfinished = snapshot.count { it.status == ru.dikora.app.data.journal.OutingStatus.ACTIVE || it.status == ru.dikora.app.data.journal.OutingStatus.PAUSED }
                    if (unfinished > 0) {
                        CenterRow("Незавершённые выезды", unfinished.toString(), "Проверь журнал перед началом новой поездки")
                        OutlinedButton(onClick = { onOpenModule(ControlCenterModule.JOURNAL) }, modifier = Modifier.fillMaxWidth()) { Text("Проверить выезды") }
                    }
                    var events by remember(snapshot, journalRepository) { mutableStateOf<Result<ru.dikora.app.data.journal.JournalReadSnapshot>?>(null) }
                    LaunchedEffect(journalRepository, snapshot) {
                        try {
                            journalRepository.observeReadSnapshot().collect { rows -> events = Result.success(rows) }
                        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                        catch (e: Exception) { events = Result.failure(e) }
                    }
                    val analyticsSnapshot = events?.getOrNull()
                    val eventSnapshot = analyticsSnapshot?.events
                    val reviewOutings = analyticsSnapshot?.outings ?: snapshot
                    val zone = java.time.ZoneId.systemDefault()
                    val years = remember(reviewOutings, zone) { ru.dikora.app.data.journal.availableReviewYears(reviewOutings, zone) }
                    var selectedYear by remember { mutableStateOf<Int?>(null) }
                    val year = selectedYear?.takeIf { it in years } ?: years.firstOrNull()
                    if (year != null) {
                        val review = remember(year, reviewOutings, eventSnapshot, zone) {
                            ru.dikora.app.data.journal.calculateYearReview(year, reviewOutings, eventSnapshot.orEmpty(), zone)
                        }
                        val index = years.indexOf(year)
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Мой год с DALVETER", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                OutlinedButton(onClick = { selectedYear = years[index + 1] }, enabled = index + 1 < years.size) { Text("Ранее") }
                                Text(year.toString(), style = MaterialTheme.typography.titleLarge)
                                OutlinedButton(onClick = { selectedYear = years[index - 1] }, enabled = index > 0) { Text("Позже") }
                            }
                            Text("Выезды: ${review.statistics.totalOutings} · Завершено: ${review.statistics.completedOutings}")
                            val maximum = review.monthlyCounts.maxOrNull()?.coerceAtLeast(1) ?: 1
                            review.monthlyCounts.forEachIndexed { monthIndex, count ->
                                val label = java.time.Month.of(monthIndex + 1).getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, java.util.Locale.forLanguageTag("ru"))
                                Text("$label · $count", style = MaterialTheme.typography.bodySmall)
                                androidx.compose.material3.LinearProgressIndicator(progress = { count.toFloat() / maximum }, modifier = Modifier.fillMaxWidth())
                            }
                            if (eventSnapshot != null) {
                                Text("Записанный улов: ${review.statistics.recordedFishCountOrNull?.toString() ?: "неизвестно"}")
                                if (review.statistics.catchPartial) Text("Данные улова неполные.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                            else Text("Данные улова пока недоступны")
                            YearReviewExportButton(review, eventSnapshot != null)

                        }
                    }
                    if (eventSnapshot != null) {
                        val fishing = remember(reviewOutings, eventSnapshot, zone) { ru.dikora.app.data.journal.calculateJournalStatistics(reviewOutings, eventSnapshot, zone) }
                        CenterRow("Записанный улов", fishing.recordedFishCountOrNull?.toString() ?: "Неизвестно", if (fishing.catchPartial) "Неполные данные; сумма корректных записей" else "Сумма указанных количеств")
                        if (fishing.fishingResultsWithoutValidCount > 0) CenterRow("Записи без корректного количества", fishing.fishingResultsWithoutValidCount.toString(), "Не считаются подтверждённым нулевым уловом")
                    } else CenterRow("Статистика улова", if (events == null) "Загрузка" else "Недоступно", null)
                }
            }
            val context = LocalContext.current
            var routes by remember { mutableStateOf<Result<List<SavedRoute>>?>(null) }
            LaunchedEffect(context) { routes = withContext(Dispatchers.IO) { RouteStore(context).load() } }
            val result = routes
            val saved = result?.getOrNull()
            val stats = remember(saved) { saved?.let { ru.dikora.app.data.map.personalRouteStatistics(it) } }
            CenterRow("Маршруты", when {
                result == null -> "Загрузка"
                stats == null -> "Недоступно"
                else -> stats.routes.toString()
            }, "Подтверждённые локальные маршруты")
            if (stats != null) {
                if (stats.excludedRouteCount > 0) CenterRow("Исключённые записи", stats.excludedRouteCount.toString(), "Повторяющиеся или некорректные ID/названия; статистика неполная")
                CenterRow("Остановки", stats.stops.toString(), "Сумма остановок подтверждённых маршрутов")
                CenterRow("Маршруты с полной геометрией", stats.completeRoutes.toString(), "Расстояния по прямой, не фактически пройденный путь")
                if (stats.incompleteRoutes > 0) CenterRow("Без полной геометрии", stats.incompleteRoutes.toString(), "Длина не подтверждена")
                CenterRow("Запланировано по прямой", if (stats.completeRoutes == 0) "Нет подтверждённой длины" else String.format(java.util.Locale.ROOT, "%.1f км", stats.plannedDirectMeters / 1000), "Только маршруты с полной геометрией")
                Text("Личные отметки", modifier = Modifier.padding(14.dp), fontWeight = FontWeight.Bold)
                ru.dikora.app.data.map.RouteMilestone.entries.forEach { milestone ->
                    val label = when (milestone) {
                        ru.dikora.app.data.map.RouteMilestone.FIRST_ROUTE -> "Первый маршрут"
                        ru.dikora.app.data.map.RouteMilestone.FIVE_ROUTES -> "Пять маршрутов"
                        ru.dikora.app.data.map.RouteMilestone.FIRST_COMPLETE_ROUTE -> "Полная геометрия"
                        ru.dikora.app.data.map.RouteMilestone.FIRST_COMPLETE_LOOP -> "Первый кольцевой маршрут"
                    }
                    CenterRow(label, if (milestone in stats.milestones) "Выполнено" else if (stats.excludedRouteCount > 0) "Не подтверждено" else "Не выполнено", null)
                }
                CenterParagraph("Отметки отражают текущую библиотеку, а не фактически пройденные маршруты.")
            }
            OutlinedButton(onClick = { onOpenModule(ControlCenterModule.MAP) }, modifier = Modifier.fillMaxWidth()) { Text("Мои места и маршруты") }
            OutlinedButton(onClick = { onOpenModule(ControlCenterModule.JOURNAL) }, modifier = Modifier.fillMaxWidth()) { Text("История выездов") }
            OutlinedButton(onClick = { onOpenModule(ControlCenterModule.PLANNER) }, modifier = Modifier.fillMaxWidth()) { Text("Мои планы") }
        }
        Spacer(Modifier.height(18.dp))
        if (section.includes(ControlSection.DIAGNOSTICS)) CenterSection("Производительность") {
            val monitor = ru.dikora.app.data.core.PerformanceMonitor.session
            var samples by remember { mutableStateOf(monitor.snapshot()) }
            val runtime = Runtime.getRuntime()
            CenterRow("Память JVM", "${(runtime.totalMemory() - runtime.freeMemory()) / 1048576} МБ", "Приблизительно, без нативной памяти")
            CenterRow("Лимит JVM", "${runtime.maxMemory() / 1048576} МБ", null)
            if (samples.isEmpty()) CenterParagraph("Пока нет замеров операций.")
            val summaries = remember(samples) { ru.dikora.app.data.core.summarizePerformance(samples) }
            summaries.forEach { row ->
                CenterRow(row.operation, "${row.lastMillis} мс", "Последний замер · всего ${row.count}")
                CenterRow("Медиана / P95", row.medianMillis?.let { "$it / ${row.p95Millis} мс" } ?: "Нет успешных замеров",
                    row.maxMillis?.let { "Максимум: $it мс · только успешные операции" })
                if (row.failures > 0 || row.cancelled > 0) CenterRow("Исключения / отмены", "${row.failures} / ${row.cancelled}",
                    "Ошибки, возвращённые как данные, сюда не входят")
            }
            TextButton(onClick = { samples = monitor.snapshot() }) { Text("Обновить замеры") }
            TextButton(onClick = { monitor.clear(); samples = emptyList() }) { Text("Очистить замеры") }
            CenterParagraph("До 64 последних замеров хранятся только в памяти текущего процесса.")
        }
        if (section.includes(ControlSection.DIAGNOSTICS)) CenterSection("Диагностика данных") {
            val context = LocalContext.current
            var refresh by remember { mutableStateOf(0) }
            var report by remember { mutableStateOf<Result<ru.dikora.app.data.map.RouteIntegrityReport>?>(null) }
            LaunchedEffect(context, refresh) {
                report = null
                report = withContext(Dispatchers.IO) {
                    val plans = ru.dikora.app.data.planner.SharedPreferencesPlannerStorage(context).load()
                    val ids = (plans as? ru.dikora.app.data.planner.PlannerLoadResult.Success)?.plans?.map { it.id }
                    RouteStore(context).inspectIntegrity(ids)
                }
            }
            var repairSelection by remember { mutableStateOf<ru.dikora.app.data.map.RouteLinkRepairCandidate?>(null) }
            var repairBusy by remember { mutableStateOf(false) }
            var repairMessage by remember { mutableStateOf<String?>(null) }
            val repairScope = rememberCoroutineScope()
            val current = report
            val data = current?.getOrNull()
            CenterRow("Хранилище маршрутов", if (current == null) "Проверка" else if (data == null) "Ошибка чтения" else "Чтение успешно", null)
            if (data != null) {
                CenterRow("Маршруты", data.routes.toString(), null)
                CenterRow("Неполная геометрия", data.incompleteRoutes.toString(), "Не обязательно повреждение: могут отсутствовать координаты")
                CenterRow("Связи с планами", data.links.toString(), null)
                CenterRow("Связи без маршрута", data.danglingRouteLinks.toString(), null)
                CenterRow("Связи без экспедиции", data.missingPlanLinks?.toString() ?: "Не проверено", "При ошибке чтения PLANNER результат неизвестен")
                CenterRow("Неоднозначные экспедиции", data.ambiguousPlanLinks?.toString() ?: "Не проверено", "Повторяющийся ID не считается подтверждённой связью")
                CenterRow("Общие маршруты", data.sharedRoutes.toString(), "Один маршрут может использоваться в нескольких планах")
                if (data.repairCandidates.isNotEmpty()) {
                    CenterParagraph("Можно убрать ${data.repairCandidates.size} повреждённых связей. Сами маршруты и экспедиции сохраняются. Исправление выполняется по одной связи после подтверждения.")
                    data.repairCandidates.take(10).forEach { candidate ->
                        CenterRow(candidate.reason.label, "План: ${candidate.planId}", "Маршрут: ${candidate.routeId}")
                        OutlinedButton(onClick = { repairSelection = candidate }, enabled = !repairBusy,
                            modifier = Modifier.fillMaxWidth()) { Text("Убрать эту связь") }
                    }
                    if (data.repairCandidates.size > 10) CenterParagraph("Показаны первые 10 связей. После исправления список обновится.")
                }
            }
            repairMessage?.let { CenterParagraph(it) }
            repairSelection?.let { candidate ->
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { if (!repairBusy) repairSelection = null },
                    title = { Text("Убрать повреждённую связь?") },
                    text = { Text("${candidate.reason.label}. План: ${candidate.planId}. Маршрут: ${candidate.routeId}. Удаляется только ссылка. Перед записью данные будут проверены повторно.") },
                    confirmButton = {
                        TextButton(enabled = !repairBusy, onClick = {
                            if (!repairBusy) {
                                repairBusy = true
                                repairScope.launch {
                                    try {
                                        val result = withContext(Dispatchers.IO) {
                                            RouteStore(context).repairMissingLink(ru.dikora.app.data.planner.SharedPreferencesPlannerStorage(context), candidate)
                                        }
                                        repairMessage = if (result.isSuccess) "Повреждённая связь удалена." else
                                            "Исправление не подтверждено. Проверь актуальные данные перед повтором."
                                    } finally {
                                        repairSelection = null
                                        repairBusy = false
                                        refresh++
                                    }
                                }
                            }
                        }) { Text("Убрать связь") }
                    },
                    dismissButton = { TextButton(enabled = !repairBusy, onClick = { repairSelection = null }) { Text("Отмена") } }
                )
            }
            var gearReport by remember { mutableStateOf<Result<ru.dikora.app.data.core.GearPlanIntegrity>?>(null) }
            LaunchedEffect(context, refresh) {
                gearReport = null
                gearReport = withContext(Dispatchers.IO) {
                    val gear = ru.dikora.app.data.gear.SharedPreferencesGearStorage(context).load()
                    val plans = ru.dikora.app.data.planner.SharedPreferencesPlannerStorage(context).load()
                    if (gear is ru.dikora.app.data.gear.GearLoadResult.Success) {
                        Result.success(ru.dikora.app.data.core.inspectGearPlanRows(
                            gear.snapshot.items.map { it.id },
                            gear.snapshot.kits.map { it.id to it.itemIds },
                            (plans as? ru.dikora.app.data.planner.PlannerLoadResult.Success)?.plans?.map { it.id to it.gearKitIds }
                        ))
                    } else Result.failure(IllegalStateException("GEAR недоступен"))
                }
            }
            val gearData = gearReport?.getOrNull()
            CenterRow("Хранилище снаряжения", if (gearReport == null) "Проверка" else if (gearData == null) "Ошибка чтения" else "Чтение успешно", null)
            if (gearData != null) {
                CenterRow("Отсутствующие предметы в комплектах", gearData.missingItemReferences.toString(), "Количество ссылок")
                CenterRow("Пустые комплекты", gearData.emptyKits.toString(), null)
                CenterRow("Отсутствующие комплекты в планах", gearData.missingKitReferences?.toString() ?: "Не проверено", null)
                CenterRow("Затронутые однозначные планы", gearData.affectedPlans?.toString() ?: "Не проверено", null)
                CenterRow("Неоднозначные ID предметов / комплектов", "${gearData.ambiguousItemIds} / ${gearData.ambiguousKitIds}", null)
                CenterRow("Неоднозначные ID планов", gearData.ambiguousPlanIds?.toString() ?: "Не проверено", null)
                CenterRow("Неоднозначные ссылки на предметы", gearData.ambiguousItemReferences.toString(), null)
                CenterRow("Неоднозначные ссылки на комплекты", gearData.ambiguousKitReferences?.toString() ?: "Не проверено", null)
                CenterRow("Пустые ID владельцев / повторные ссылки", "${gearData.invalidOwnerRows} / ${gearData.repeatedReferences}", if (gearData.missingKitReferences == null) "Только доступный GEAR" else null)
            }
            var journalReport by remember { mutableStateOf<Result<ru.dikora.app.data.journal.JournalIntegrityReport>?>(null) }
            LaunchedEffect(context, refresh) {
                journalReport = null
                journalReport = withContext(Dispatchers.IO) {
                    try {
                        Result.success(ru.dikora.app.data.journal.inspectJournalIntegrity(context))
                    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (e: Exception) { Result.failure(e) }
                }
            }
            val journalData = journalReport?.getOrNull()
            CenterRow("Журнал", if (journalReport == null) "Проверка" else if (journalData == null) "Ошибка чтения" else "Чтение успешно", null)
            if (journalData != null) {
                CenterRow("События без выезда", journalData.orphanEvents.toString(), null)
                CenterRow("Неверные связи фотографий", journalData.invalidPhotoLinks.toString(), null)
                CenterRow("Некорректные или повторяющиеся ID", journalData.invalidIdentities.toString(), null)
                CenterRow("События с неверным типом выезда", journalData.incompatibleEvents.toString(), null)
                CenterRow("Недоступные или пустые фотофайлы", journalData.missingPhotoFiles.toString(), null)
                CenterRow("Фотографии в журнале", journalData.photos.toString(), null)
                val plannerLinks = journalData.plannerLinks
                CenterRow("Связи планов с дневником", plannerLinks?.links?.toString() ?: "Не проверено", "Снимки хранилищ читаются последовательно")
                plannerLinks?.let {
                    CenterRow("Отсутствующие / неоднозначные выезды", "${it.missingOutings ?: "?"} / ${it.ambiguousOutings ?: "?"}", null)
                    CenterRow("Повторные / неверные ссылки", "${it.repeatedReferences} / ${it.invalidReferences}", null)
                    CenterRow("Пустые или неоднозначные ID планов", it.ambiguousPlanIds.toString(), null)
                    CenterRow("Выезды в нескольких планах", it.sharedOutings.toString(), "Проверьте, намеренно ли созданы связи")
                }
            }
            var safetyReport by remember { mutableStateOf<Result<ru.dikora.app.data.safety.SafetyIntegrityReport>?>(null) }
            LaunchedEffect(context, refresh) {
                safetyReport = null
                safetyReport = withContext(Dispatchers.IO) {
                    when (val loaded = ru.dikora.app.data.safety.SharedPreferencesSafetyStorage(context).load()) {
                        is ru.dikora.app.data.safety.SafetyLoadResult.Success -> Result.success(
                            ru.dikora.app.data.safety.inspectSafetyIntegrity(loaded.snapshot, System.currentTimeMillis()))
                        is ru.dikora.app.data.safety.SafetyLoadResult.Failure -> Result.failure(IllegalStateException(loaded.message))
                    }
                }
            }
            val safetyData = safetyReport?.getOrNull()
            CenterRow("Безопасность", if (safetyReport == null) "Проверка" else if (safetyData == null) "Ошибка чтения" else "Чтение успешно", null)
            if (safetyData != null) {
                CenterRow("Активные планы безопасности", safetyData.activePlans.toString(), null)
                CenterRow("Без контрольного времени", safetyData.missingDeadlines.toString(), null)
                CenterRow("Без доверенного лица", safetyData.missingContacts.toString(), null)
                CenterRow("Без места", safetyData.missingPlaces.toString(), null)
                CenterRow("Неоднозначные планы", safetyData.ambiguousPlanRows.toString(), null)
                CenterRow("Срок приближается", safetyData.approachingDeadlines.toString(), null)
                CenterRow("Срок наступил", safetyData.dueDeadlines.toString(), null)
                CenterRow("Неотмеченные пункты", safetyData.uncheckedItems.toString(), null)
                CenterParagraph("Состояние на момент проверки. Не подтверждает безопасность людей или доставку напоминаний.")
            }
            var knowledgeReport by remember { mutableStateOf<Result<ru.dikora.app.data.knowledge.KnowledgeIntegrityReport>?>(null) }
            LaunchedEffect(context, refresh) {
                knowledgeReport = null
                knowledgeReport = withContext(Dispatchers.IO) { ru.dikora.app.data.knowledge.inspectKnowledgeIntegrity(context) }
            }
            val knowledgeData = knowledgeReport?.getOrNull()
            CenterRow("Энциклопедия", if (knowledgeReport == null) "Проверка" else if (knowledgeData == null) "Ошибка чтения" else if (knowledgeData.catalogFromBundle) "Встроенный каталог" else "Локальный каталог", null)
            if (knowledgeData != null) {
                CenterRow("Материалы", knowledgeData.articles.toString(), null)
                CenterRow("Личные записи без материала", knowledgeData.personalRecordsWithoutArticle?.toString() ?: "Не проверено", "Возможны записи прежних версий каталога")
                CenterRow("Ссылки подборок без материала", knowledgeData.collectionReferencesWithoutArticle?.toString() ?: "Не проверено", null)
                CenterRow("Личные ссылки требуют проверки", knowledgeData.personalReferencesNeedingReview?.toString() ?: "Не проверено", "Устаревшие, архивные, неоднозначные или недоступные офлайн материалы")
                CenterRow("Ссылки подборок требуют проверки", knowledgeData.collectionReferencesNeedingReview?.toString() ?: "Не проверено", null)
                CenterParagraph("Сверка с доступным каталогом без его обновления. Отсутствие материала не означает потерю личной записи.")
            }
            TripLinkIntegrityPanel(context, refresh)
            var backupReport by remember { mutableStateOf<ru.dikora.app.data.backup.BackupValidationReport?>(null) }
            var backupBusy by remember { mutableStateOf(false) }
            var backupError by remember { mutableStateOf<String?>(null) }
            val backupScope = rememberCoroutineScope()
            val backupPicker = androidx.activity.compose.rememberLauncherForActivityResult(
                androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    backupBusy = true
                    backupReport = null
                    backupError = null
                    backupScope.launch {
                        try {
                            backupReport = ru.dikora.app.data.backup.BackupArchiveManager(context).validate(uri)
                        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                        catch (e: Exception) { backupError = "Не удалось проверить архив" }
                        finally { backupBusy = false }
                    }
                }
            }
            CenterRow("Резервный архив", if (backupBusy) "Проверка" else backupReport?.status?.name ?: if (backupError != null) "Ошибка чтения" else "Не выбран", null)
            backupReport?.let { archive ->
                CenterRow("Структура ZIP", archive.archiveStructure.name, null)
                CenterRow("Контроль CRC", archive.crcIntegrity.name, null)
                CenterRow("Контроль SHA-256", archive.sha256Integrity.name, null)
                CenterRow("Связи записей", archive.relationshipValidation.name, null)
                CenterRow("Медиафайлы", archive.mediaValidation.name, null)
                CenterRow("Готовность восстановления", archive.restoreReadiness.name, null)
                CenterRow("Предупреждения", archive.warnings.size.toString(), null)
                CenterRow("Ошибки", archive.errors.size.toString(), null)
            }
            OutlinedButton(onClick = { backupPicker.launch(arrayOf("application/zip", "application/octet-stream")) }, enabled = !backupBusy, modifier = Modifier.fillMaxWidth()) { Text("Проверить резервный архив") }
            CenterParagraph("Проверяется только выбранный файл. Восстановление не запускается.")
            val levels = listOf(
                ControlCenterModule.MAP to integrityLevel(current != null, current?.isFailure == true, data?.missingPlanLinks == null, data?.let { it.danglingRouteLinks > 0 || (it.missingPlanLinks ?: 0) > 0 || (it.ambiguousPlanLinks ?: 0) > 0 || it.ambiguousRouteLinks > 0 || it.invalidLinks > 0 || it.incompleteRoutes > 0 } == true),
                ControlCenterModule.GEAR to integrityLevel(gearReport != null, gearReport?.isFailure == true, gearData?.missingKitReferences == null, gearData?.let { it.missingItemReferences > 0 || (it.missingKitReferences ?: 0) > 0 || it.emptyKits > 0 || it.ambiguousItemIds > 0 || it.ambiguousKitIds > 0 || (it.ambiguousPlanIds ?: 0) > 0 || it.ambiguousItemReferences > 0 || (it.ambiguousKitReferences ?: 0) > 0 || it.invalidOwnerRows > 0 || it.repeatedReferences > 0 } == true),
                ControlCenterModule.JOURNAL to integrityLevel(journalReport != null, journalReport?.isFailure == true, journalData?.plannerLinks == null, journalData?.let { it.orphanEvents > 0 || it.invalidPhotoLinks > 0 || it.invalidIdentities > 0 || it.incompatibleEvents > 0 || it.missingPhotoFiles > 0 || it.plannerLinks?.needsAttention == true } == true),
                ControlCenterModule.SAFETY to integrityLevel(safetyReport != null, safetyReport?.isFailure == true, false, safetyData?.let { it.missingDeadlines > 0 || it.approachingDeadlines > 0 || it.missingContacts > 0 || it.missingPlaces > 0 || it.ambiguousPlanRows > 0 } == true, (safetyData?.dueDeadlines ?: 0) > 0),
                ControlCenterModule.KNOWLEDGE to integrityLevel(knowledgeReport != null, knowledgeReport?.isFailure == true, knowledgeData?.let { it.catalogFromBundle || it.personalRecordsWithoutArticle == null || it.collectionReferencesWithoutArticle == null } == true, knowledgeData?.let { (it.personalRecordsWithoutArticle ?: 0) > 0 || (it.collectionReferencesWithoutArticle ?: 0) > 0 || (it.personalReferencesNeedingReview ?: 0) > 0 || (it.collectionReferencesNeedingReview ?: 0) > 0 } == true)
            )
            val summary = IntegritySummary(levels.map { it.second })
            CenterRow("Сводка локальных проверок", "${summary.clearCount} из ${levels.size} без замечаний", "Требуют внимания: ${summary.attentionCount}; неизвестно или проверяется: ${summary.unknownCount}")
            levels.sortedBy { when (it.second) {
                IntegrityLevel.URGENT -> 0
                IntegrityLevel.UNAVAILABLE -> 1
                IntegrityLevel.ATTENTION -> 2
                IntegrityLevel.PARTIAL -> 3
                IntegrityLevel.CHECKING -> 4
                IntegrityLevel.CLEAR -> 5
            } }.forEach { (module, level) ->
                TextButton(onClick = { onOpenModule(module) }, modifier = Modifier.fillMaxWidth()) {
                    Text(module.title + " · " + when (level) {
                        IntegrityLevel.URGENT -> "Проверить срок"
                        IntegrityLevel.UNAVAILABLE -> "Недоступно"
                        IntegrityLevel.ATTENTION -> "Требует внимания"
                        IntegrityLevel.PARTIAL -> "Неполная проверка"
                        IntegrityLevel.CHECKING -> "Проверяется"
                        IntegrityLevel.CLEAR -> "Без замечаний"
                    })
                }
            }
            CenterParagraph("Сводка не включает выбранный архив и не является гарантией целостности всех данных.")
            CenterParagraph("Проверка только для чтения. Планы и маршруты читаются последовательно.")
            OutlinedButton(onClick = { refresh++ }, enabled = current != null, modifier = Modifier.fillMaxWidth()) { Text("Повторить диагностику") }
        }
        Spacer(Modifier.height(18.dp))
        if (section.includes(ControlSection.SETTINGS)) CenterSection("Настройки приложения") {
            val themeName = "Тема оформления"
            val themeLabel = if (darkTheme) "Тёмная" else "Светлая"
            Row(
                modifier = Modifier.fillMaxWidth()
                    .toggleable(value = darkTheme, onValueChange = onDarkThemeChange)
                    .clearAndSetSemantics {
                        // Publish one toggle; merging alone can export an Android description child.
                        contentDescription = themeName
                        stateDescription = themeLabel
                        toggleableState = ToggleableState(darkTheme)
                        role = Role.Switch
                    }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(themeName, fontWeight = FontWeight.SemiBold)
                    Text(
                        themeLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = darkTheme, onCheckedChange = null)
            }
            CenterRow("Версия приложения", version ?: "Не удалось определить", null)
        }
        Spacer(Modifier.height(18.dp))
        if (section.includes(ControlSection.PRIVACY)) CenterSection("Приватность") {
            SystemPermissionsPanel()
            CenterParagraph("MAP хранит созданные пользователем места и координаты локально в хранилище приложения. WEATHER может сохранять выбранное место и координаты в личных погодных записях; GPS используется только в отдельных действиях по запросу пользователя.")
            CenterParagraph("JOURNAL и прикреплённые к записям фотографии хранятся в локальной базе/файлах приложения. COMMUNITY содержит личный профиль и черновики на устройстве. В этой версии черновик можно подготовить только локально; серверная публикация не подключена. Перед локальной подготовкой отдельно проверь текст, фотографии и координаты.")
            CenterParagraph("Сетевой обмен личными записями и публикация COMMUNITY на сервер здесь не настроены. Подтверждённой облачной синхронизации или резервной копии нет. Отдельных настроек приватности для MAP и WEATHER в интерфейсе не найдено: кнопки ниже открывают сами модули, а не выдуманные переключатели.")
            OutlinedButton(onClick = onOpenCommunityPrivacy, modifier = Modifier.fillMaxWidth()) { Text("Открыть COMMUNITY и проверить публикации") }
            OutlinedButton(onClick = { onOpenModule(ControlCenterModule.MAP) }, modifier = Modifier.fillMaxWidth()) { Text("Перейти к приватным местам MAP") }
            OutlinedButton(onClick = { onOpenModule(ControlCenterModule.WEATHER) }, modifier = Modifier.fillMaxWidth()) { Text("Открыть WEATHER и его места") }
        }
        Spacer(Modifier.height(18.dp))
        if (section.includes(ControlSection.DATA)) CenterSection("Мои данные") {
            CenterParagraph("Количество указано только там, где экран получил успешный результат чтения локального хранилища. Неуспешное чтение не считается нулём; журнальный список не подсчитывается в этом обзоре, пока его загрузка не подтверждена отдельно.")
            moduleInfo.forEach { info ->
                Card(
                    onClick = { onOpenModule(info.module) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(painterResource(controlCenterDrawable(info.module)), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(info.module.title, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text(info.state, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(info.module.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp))
                        if (info.countLabel != null) Text(info.countLabel, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
                        if (info.detail != null) Text(info.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                        Text("Открыть модуль →", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        if (section.includes(ControlSection.DIAGNOSTICS)) CenterSection("Состояние приложения") {
            CenterParagraph("Состояние отражает чтение при открытии этого экрана; постоянного мониторинга или фоновых проверок нет.")
            storeStates.forEach { CenterRow(it.title, it.state, it.detail) }
            CenterRow("Офлайн", "Локальные записи доступны на устройстве", "Встроенные материалы KNOWLEDGE доступны из каталога приложения; карты и прогнозы зависят от подключённых источников и локального кэша.")
            CenterRow("DALVETER INTELLIGENCE", "Локальный модуль", "Ответы могут строиться по доступным локальным данным. Это не облачная синхронизация и не гарантия полноты.")
        }
        Spacer(Modifier.height(18.dp))
        if (section.includes(ControlSection.HELP)) CenterSection("Помощь и информация") {
            CenterParagraph("DALVETER можно использовать как гостевой локальный профиль: регистрация не требуется. Данные модулей и фотографии находятся в хранилище приложения; удаление приложения или потеря устройства могут привести к потере данных. Подтверждённой облачной копии нет.")
            CenterParagraph("Координаты добавляются для отдельных мест MAP/действий GPS. Перед локальной подготовкой COMMUNITY-материала приложение показывает проверку фотографий, текста и координат; серверная публикация в этой версии не подключена.")
            Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Назад в профиль") }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
internal fun CenterSection(title: String, cardModifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val appearance = LocalDalveterAppearanceSettings.current
    val rounded = appearance.cardShape == AppearanceCardShape.ROUNDED
    val premium = isDalveterPremiumAppearance(appearance)
    val colors = MaterialTheme.colorScheme
    val panelColor = if (premium && colors.background.luminance() < 0.5f) colors.surfaceContainerHigh else colors.surface
    val v2 = resolveDalveterV2Presentation(appearance, colors)?.takeIf { it.strength > 0f }
    val shape = RoundedCornerShape(if (rounded) 24.dp else 18.dp)
    val headingText: @Composable (Modifier) -> Unit = { modifier ->
        Text(title, style = MaterialTheme.typography.titleMedium,
            fontWeight = if (premium) FontWeight.SemiBold else FontWeight.Bold,
            modifier = modifier.semantics { heading() })
    }
    Column {
        // Only the passive Help section gets decorative art; never imply that
        // a photograph represents someone's records, backup or security status.
        if (v2 != null && title == "Помощь и информация" && LocalDensity.current.fontScale < 1.3f) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (maxWidth.value >= 320f) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        headingText(Modifier.weight(1f))
                        ProfileCenterV2Decoration("center", appearance, colors)
                    }
                } else headingText(Modifier.padding(bottom = 8.dp))
            }
        } else headingText(Modifier.padding(bottom = 8.dp))
        Card(modifier = cardModifier, shape = shape,
            colors = CardDefaults.cardColors(containerColor = panelColor, contentColor = colors.onSurface),
            elevation = CardDefaults.cardElevation(defaultElevation = if (premium) 2.dp else 0.dp)) {
            Column(Modifier.fillMaxWidth().then(Modifier.dalveterV2PanelChrome(v2, shape)).padding(4.dp)) { content() }
        }
    }
}

@Composable
private fun CenterParagraph(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
}

@Composable
internal fun CenterRow(title: String, value: String, detail: String?, modifier: Modifier = Modifier) {
    val appearance = LocalDalveterAppearanceSettings.current
    val compact = appearance.density == AppearanceDensity.COMPACT
    val premium = isDalveterPremiumAppearance(appearance)
    val colors = MaterialTheme.colorScheme
    val valueColor = if (premium) colors.onSurface else colors.primary
    val valueStyle = if (premium) MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium)
        else MaterialTheme.typography.bodySmall
    // Opaque tonal grouping of read-only information, not a clickable or status-color badge.
    // Use real measured inner width and preserve the legacy row exactly for old palettes.
    val frame = if (premium) Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
        .background(colors.surfaceContainer, RoundedCornerShape(if (appearance.cardShape == AppearanceCardShape.ROUNDED) 14.dp else 10.dp))
        else Modifier
    // Status text is never interactive; keep all text/warnings and only trim decorative padding.
    Column(modifier.fillMaxWidth().then(frame).padding(horizontal = 14.dp, vertical = if (compact) 8.dp else 10.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val density = LocalDensity.current
            val availableWidth = maxWidth
            val stacked = stackDikoraSection(availableWidth.value, density.fontScale)
            Column(Modifier.fillMaxWidth()) {
                if (stacked) {
                    val widthPx = with(density) { availableWidth.roundToPx() }.coerceAtLeast(1)
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        CenterCompleteText(title, MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), widthPx)
                        CenterCompleteText(value, valueStyle, widthPx, valueColor)
                    }
                    if (detail != null) CenterCompleteText(detail, MaterialTheme.typography.bodySmall, widthPx,
                        MaterialTheme.colorScheme.onSurfaceVariant, Modifier.padding(top = 4.dp))
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        Text(value, style = valueStyle, color = valueColor, modifier = Modifier.weight(1f))
                    }
                    if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

/** Respect actual paragraph extents for the existing stacked large-text layout.
 * Measure at the exact text width after row padding, reserve a small raster margin,
 * and set only a minimum height. Text/roles and the ordinary two-column row remain intact. */
@Composable
private fun CenterCompleteText(
    text: String,
    style: TextStyle,
    widthPx: Int,
    color: Color = Color.Unspecified,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val measured = measurer.measure(AnnotatedString(text), style = style,
        constraints = Constraints(maxWidth = widthPx))
    val lastLineBottom = if (measured.lineCount > 0) measured.getLineBottom(measured.lineCount - 1) else 0f
    val contentHeightPx = ceil(maxOf(measured.size.height.toFloat(), measured.multiParagraph.height, lastLineBottom)).toInt()
    val minimumHeight = with(density) { contentHeightPx.toDp() + 2.dp }
    Text(text = text, style = style, color = color, modifier = modifier.fillMaxWidth().heightIn(min = minimumHeight))
}

@Composable
private fun YearReviewExportButton(review: ru.dikora.app.data.journal.YearReview, catchAvailable: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        val report = pending
        pending = null
        if (uri != null && report != null) {
            busy = true
            scope.launch {
                try {
                    val outcome = ru.dikora.app.data.journal.transferYearReview(
                        report = report,
                        writeOnIo = { write -> withContext(Dispatchers.IO) { write() } },
                        openDestination = {
                            context.contentResolver.openOutputStream(uri, "wt") ?: error("Output unavailable")
                        },
                        removeIncompleteDocument = {
                            withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) {
                                ru.dikora.app.ui.components.deleteCurrentDocument(context, uri)
                            }
                        },
                        reopenDestination = { context.contentResolver.openInputStream(uri) },
                    )
                    message = when (outcome) {
                        ru.dikora.app.data.journal.YearReviewTransfer.Verified ->
                            "Содержимое сохранённого отчёта проверено."
                        ru.dikora.app.data.journal.YearReviewTransfer.ContentMismatch ->
                            "Содержимое файла отличается от отчёта. Возможно, он неполный. Файл не удалён."
                        ru.dikora.app.data.journal.YearReviewTransfer.Transferred ->
                            "Данные отчёта переданы, но содержимое файла проверить не удалось."
                        is ru.dikora.app.data.journal.YearReviewTransfer.Failed ->
                            if (outcome.incompleteDocumentDeleted) "Не удалось сохранить отчёт; неполный файл удалён"
                            else "Не удалось сохранить отчёт; проверь и удали неполный файл вручную"
                    }
                } finally { busy = false }
            }
        }
    }
    OutlinedButton(enabled = !busy && pending == null, modifier = Modifier.fillMaxWidth(), onClick = {
        pending = ru.dikora.app.data.journal.formatYearReviewReport(review, catchAvailable)
        message = null
        try { launcher.launch("DALVETER-${review.year}.txt") }
        catch (e: Exception) { pending = null; message = "Не удалось открыть выбор файла" }
    }) { Text("Сохранить отчёт TXT") }
    Text("Файл содержит сводную личную статистику без координат и заметок.", style = MaterialTheme.typography.bodySmall)
    message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
}

private fun controlCenterDrawable(module: ControlCenterModule): Int = when (module) {
    ControlCenterModule.JOURNAL -> R.drawable.dv_outdoor_fishing_catch_log
    ControlCenterModule.MAP -> R.drawable.dv_outdoor_hiking_signpost
    ControlCenterModule.GEAR -> R.drawable.dv_outdoor_gear_backpack
    ControlCenterModule.PLANNER -> R.drawable.dv_action_calendar
    ControlCenterModule.KNOWLEDGE -> R.drawable.dv_outdoor_knowledge_book
    ControlCenterModule.WEATHER -> R.drawable.dv_weather_condition_clear_day
    ControlCenterModule.SAFETY -> R.drawable.dv_outdoor_first_aid_kit
    ControlCenterModule.COMMUNITY -> R.drawable.dv_action_heart
    ControlCenterModule.INTELLIGENCE -> R.drawable.dv_outdoor_knowledge_microscope
}
