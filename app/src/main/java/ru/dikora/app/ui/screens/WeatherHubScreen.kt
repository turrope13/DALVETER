package ru.dikora.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.ui.theme.rememberDalveterSurfaces
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dikora.app.data.weather.*
import ru.dikora.app.ui.theme.DikoraAssetImage
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.resolveDalveterSwissPresentation
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale

internal enum class WeatherHubTab(val title: String) {
    NOW("Сейчас"),
    HOURLY("По часам"),
    WEEKLY("На неделю"),
    PLACES("Места"),
    DIARY("Дневник"),
}

/**
 * Unified outdoor-tech Weather hub with 5 internal sections:
 * Сейчас / По часам / На неделю / Места / Дневник.
 * - Never adds a 6th bottom navigation tab.
 * - Supports Light & Dark themes, 200% fontScale and 320dp width (switches chart to accessible list).
 * - All active touch targets >= 48dp; TalkBack semantics and headings preserved.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WeatherHubScreen(
    uiState: WeatherUiState,
    selectedRegionId: String?,
    consentGranted: Boolean,
    nowMs: Long = System.currentTimeMillis(),
    onSelectRegion: (String) -> Unit,
    onToggleConsent: (Boolean) -> Unit,
    onRefresh: () -> Unit,
    onCancelRefresh: () -> Unit = {},
    onOpenDiary: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    gatewayConfigured: Boolean = false,
    gpsWeather: GpsWeatherPresentation? = null,
    gpsConfigured: Boolean = false,
    gpsConsent: Boolean = false,
    gpsLocating: Boolean = false,
    gpsDeviceReady: Boolean = false,
    directPublicSource: Boolean = false,
    onToggleGpsConsent: (Boolean) -> Unit = {},
) {
    val tokens = resolveDalveterSwissPresentation(
        MaterialTheme.colorScheme,
        LocalDalveterAppearanceSettings.current,
    )
    val surfaces = rememberDalveterSurfaces()
    val referenceLight = surfaces.isLight && LocalDalveterAppearanceSettings.current.basePalette in
        setOf(AppearanceBasePalette.NEUTRAL, AppearanceBasePalette.SWISS)
    val canvas = if (referenceLight) Color(0xFFFCF2EC) else tokens.canvas
    // At large system text sizes keep the original compact header and let the existing
    // Places tab provide region selection; doubling the masthead hides actual weather content.
    val showReferenceChrome = LocalDensity.current.fontScale < 1.5f
    val denseReferenceNow = showReferenceChrome && LocalConfiguration.current.screenWidthDp >= 360
    var activeTab by rememberSaveable { mutableStateOf(WeatherHubTab.NOW) }
    var regionSearch by rememberSaveable { mutableStateOf("") }
    var selectedTime by rememberSaveable(selectedRegionId, gpsWeather?.label) { mutableStateOf<Long?>(null) }
    var requestedHours by rememberSaveable { mutableIntStateOf(24) }
    var metric by rememberSaveable { mutableStateOf(HourMetric.TEMPERATURE) }
    val chartScroll = rememberScrollState()
    val resolvedZone = gpsWeather?.zone ?: remember(selectedRegionId) { WeatherRegionTimezones.resolve(selectedRegionId) }
    val center = remember(selectedRegionId) { selectedRegionId?.let(MetRegionCenters::find) }
    val displayState = remember(uiState, selectedRegionId, nowMs) {
        revalidateMountedWeatherState(uiState, selectedRegionId, nowMs)
    }

    val embedCurrentState = denseReferenceNow && activeTab == WeatherHubTab.NOW && gpsWeather == null && !gpsLocating &&
        (displayState is WeatherUiState.ValidCache || displayState is WeatherUiState.FreshOnline)
    val tabScroll = key(activeTab) { rememberScrollState() }
    var moonOpen by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = moonOpen) { moonOpen = false }
    if (moonOpen) {
        Column(
            modifier.fillMaxSize().background(canvas).safeDrawingPadding()
                .verticalScroll(rememberScrollState()).padding(16.dp).testTag("weather-hub-moon-screen"),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = { moonOpen = false },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("weather-hub-moon-back"),
            ) { Text("Назад к погоде") }
            Text("Фазы Луны", modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = tokens.ink)
            OfflineAstronomyPanel(null, AstronomyPanelMode.MOON,
                initialZone = resolvedZone.zoneId.takeIf { gpsWeather != null || center != null },
                nowProvider = { Instant.ofEpochMilli(nowMs) }, useWeatherCalendar = true)
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(canvas)
            .testTag("weather-hub-screen"),
    ) {
        if (showReferenceChrome) {
            val appearance = LocalDalveterAppearanceSettings.current
            if (referenceLight && appearance.accentHex == null) {
                CompositionLocalProvider(LocalDalveterAppearanceSettings provides
                    appearance.copy(basePalette = AppearanceBasePalette.SWISS)) {
                    ReleaseV103Masthead(denseWeather = denseReferenceNow)
                }
            } else ReleaseV103Masthead(denseWeather = denseReferenceNow)
        }
        // Header
        Row(
            Modifier
                .fillMaxWidth()
                .then(if (showReferenceChrome) Modifier else Modifier.statusBarsPadding())
                .padding(horizontal = if (denseReferenceNow) 10.dp else 8.dp, vertical = if (denseReferenceNow) 2.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = (if (denseReferenceNow) Modifier.size(48.dp) else Modifier.size(48.dp).background(tokens.panel, CircleShape)).testTag("weather-hub-back"),
            ) {
                if (denseReferenceNow) Surface(shape = CircleShape, color = if (referenceLight) Color(0xFFF0E3D7) else tokens.panel, modifier = Modifier.size(30.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад", tint = tokens.ink, modifier = Modifier.size(20.dp)) }
                } else Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад", tint = tokens.ink)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    "Погода",
                    style = if (showReferenceChrome) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    color = tokens.ink,
                    modifier = Modifier.semantics { heading() },
                )
                val fullLocation = gpsWeather?.label ?: center?.let { "${it.label} · опорный город (${resolvedZone.basis.label})" } ?: "Регион не выбран"
                Text(
                    if (denseReferenceNow && gpsWeather == null && center != null) "${center.label} · опорный город" else fullLocation,
                    modifier = if (denseReferenceNow) Modifier.clearAndSetSemantics { text = AnnotatedString(fullLocation) } else Modifier,
                    style = if (denseReferenceNow) MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 14.sp) else MaterialTheme.typography.labelMedium,
                    color = tokens.mutedInk,
                )
            }
            if (showReferenceChrome) {
                if (denseReferenceNow) Box(Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = "Выбрать регион") { activeTab = WeatherHubTab.PLACES }
                    .testTag("v158-weather-region-selector"), contentAlignment = Alignment.Center) {
                    Surface(shape = RoundedCornerShape(20.dp), color = canvas, border = BorderStroke(1.dp, tokens.strongRule)) {
                        Row(Modifier.heightIn(min = 30.dp).padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("Регион", color = tokens.ink, style = MaterialTheme.typography.labelMedium)
                            Icon(Icons.Rounded.KeyboardArrowDown, null, tint = tokens.ink, modifier = Modifier.size(15.dp))
                        }
                    }
                } else OutlinedButton(onClick = { activeTab = WeatherHubTab.PLACES },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("v158-weather-region-selector"),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(24.dp)) {
                    Text("Регион", color = tokens.accentText, fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.labelMedium)
                }
            }
            IconButton(
                onClick = onRefresh,
                enabled = (gpsConfigured && gpsConsent && !gpsLocating) || (center != null && displayState !is WeatherUiState.Loading),
                modifier = (if (denseReferenceNow) Modifier.size(48.dp) else Modifier.size(48.dp).background(tokens.panel, CircleShape)).testTag("weather-hub-refresh"),
            ) {
                if (denseReferenceNow) Surface(shape = CircleShape, color = if (referenceLight) Color(0xFFF0E3D7) else tokens.panel, modifier = Modifier.size(30.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Refresh, contentDescription = if (gatewayConfigured) "Обновить прогноз" else "Перечитать локальные данные", tint = tokens.accentText, modifier = Modifier.size(20.dp)) }
                } else Icon(Icons.Rounded.Refresh, contentDescription = if (gatewayConfigured) "Обновить прогноз" else "Перечитать локальные данные", tint = tokens.accentText)
            }
        }


        // All internal destinations must remain reachable at 320dp / 200% font.
        // On compact layouts wrap the labels instead of making off-screen chips clickable
        // through a horizontally scrolling semantics tree.
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val compactRail = maxWidth < 360.dp || LocalDensity.current.fontScale >= 1.3f
            val tabs: @Composable () -> Unit = {
                WeatherHubTab.entries.forEach { tab ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        modifier = Modifier.heightIn(min = 48.dp)
                            .testTag("weather-hub-tab-${tab.name.lowercase(Locale.ROOT)}"),
                        label = { Text(tab.title) },
                    )
                }
            }
            if (compactRail) {
                FlowRow(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("weather-hub-tabs"),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    maxItemsInEachRow = 2,
                ) { tabs() }
            } else {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).testTag("weather-hub-tabs"),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    WeatherHubTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        Box(
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).selectable(
                                selected = selected, role = Role.Tab, onClick = { activeTab = tab },
                            ).testTag("weather-hub-tab-${tab.name.lowercase(Locale.ROOT)}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(24.dp),
                                color = if (selected && referenceLight) Color(0xFFBDE5D7)
                                    else if (selected) tokens.selectionFill else canvas,
                                border = if (selected) null else BorderStroke(1.dp, tokens.strongRule),
                            ) {
                                Box(Modifier.fillMaxWidth().heightIn(min = 30.dp).padding(horizontal = 2.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
                                    Text(tab.title, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected && referenceLight) Color(0xFF0B3928)
                                            else if (selected) tokens.selectionInk else tokens.ink)
                                }
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = tokens.hairline)

        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(tabScroll)
                .padding(horizontal = if (denseReferenceNow && activeTab == WeatherHubTab.NOW) 10.dp else 16.dp,
                    vertical = if (denseReferenceNow && activeTab == WeatherHubTab.NOW) 6.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (denseReferenceNow && activeTab == WeatherHubTab.NOW) 5.dp else if (showReferenceChrome) 8.dp else 12.dp),
        ) {
            if (gpsLocating) {
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Определяем приблизительную геопозицию…", modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium, color = tokens.ink)
                    TextButton(onClick = onCancelRefresh, modifier = Modifier.heightIn(min = 48.dp).testTag("weather-gps-cancel")) { Text("Отмена") }
                }
            }
            if (gpsWeather != null) {
                val status = when {
                    gpsWeather.stale -> "Сохранённый прогноз устарел"
                    gpsWeather.savedOnly -> "Последние сохранённые данные"
                    else -> "Прогноз по приблизительной геопозиции"
                }
                Card(Modifier.fillMaxWidth().testTag("weather-gps-state-banner")) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(status, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Получено ${WeatherRegionTimezones.formatFull(gpsWeather.forecast.fetchedAt, resolvedZone)} · ${resolvedZone.basis.label}",
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            } else if (!embedCurrentState) WeatherStateBanner(
                state = displayState,
                resolvedZone = resolvedZone,
                gatewayConfigured = gatewayConfigured,
                onToggleConsent = onToggleConsent,
                onRefresh = onRefresh,
                onCancelRefresh = onCancelRefresh,
                onOpenPlaces = { activeTab = WeatherHubTab.PLACES },
                compactCurrent = showReferenceChrome,
                directPublicSource = directPublicSource,
            )

            val activeForecast: WeatherForecast? = if (gpsWeather != null) gpsWeather.forecast else when (displayState) {
                is WeatherUiState.FreshOnline -> displayState.forecast
                is WeatherUiState.ValidCache -> displayState.forecast
                is WeatherUiState.StaleOffline -> displayState.forecast
                is WeatherUiState.PartialForecast -> displayState.forecast
                else -> null
            }

            when (activeTab) {
                WeatherHubTab.NOW -> {
                    val sample: WeatherForecastPoint? = if (gpsWeather != null) gpsWeather.sample else when (displayState) {
                        is WeatherUiState.FreshOnline -> displayState.sample.point
                        is WeatherUiState.ValidCache -> displayState.sample.point
                        is WeatherUiState.StaleOffline -> displayState.forecast.hourly
                            .lastOrNull { it.time <= nowMs && forecastPointHasData(it) }
                        else -> null
                    }
                    if (sample != null) {
                        val isStale = if (gpsWeather != null) gpsWeather.stale else displayState is WeatherUiState.StaleOffline
                        val calculatedWindChill = remember(activeForecast, sample, isStale) {
                            if (isStale) null else gfsCalculatedWindChillC(activeForecast, sample)
                        }
                        if (!isStale && showReferenceChrome) WeatherHubNowCard(sample, resolvedZone, denseReference = denseReferenceNow, embeddedState = if (embedCurrentState) displayState else null, calculatedWindChill = calculatedWindChill)
                        if (!embedCurrentState) {
                            val caption = if (isStale) "Последние сохранённые значения (не текущая погода)"
                                else if (gpsWeather?.savedOnly == true) "Сохранённый прогноз по геопозиции (не новый GPS-фикс)"
                                else "Ближайший расчёт прогноза (не датчик)"
                            Text(if (isStale || gpsWeather?.savedOnly == true) caption
                                else "Прогноз на ${WeatherRegionTimezones.formatShort(sample.time, resolvedZone)}",
                                style = if (denseReferenceNow && !isStale) MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 14.sp)
                                else if (showReferenceChrome) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isStale) MaterialTheme.colorScheme.error else tokens.ink,
                                modifier = Modifier.testTag("weather-now-caption").clearAndSetSemantics { text = AnnotatedString(caption) },
                            )
                        }
                        if (!embedCurrentState) activeForecast?.let { WeatherHubForecastCredit(it, creditInBanner = gpsWeather == null && displayState is WeatherUiState.FreshOnline, inlineCompact = denseReferenceNow && !isStale) }
                        if (isStale || !showReferenceChrome) WeatherHubNowCard(sample, resolvedZone, calculatedWindChill = calculatedWindChill)
                        V146WeatherDetailLink("По часам", "v146-open-hourly") { activeTab = WeatherHubTab.HOURLY }
                        // A stale snapshot never becomes a future forecast preview.
                        val previewPoints = if (isStale) emptyList() else activeForecast?.hourly.orEmpty()
                            .filter { it.time >= nowMs && forecastPointHasData(it) }
                            .take(4)
                        if (previewPoints.isNotEmpty()) V155NowHourlyPreview(previewPoints, resolvedZone)
                    } else {
                        activeForecast?.let { WeatherHubForecastCredit(it, creditInBanner = gpsWeather == null && displayState is WeatherUiState.FreshOnline) }
                    }
                    if (sample != null) {
                        V146WeatherDetailLink("Прогноз на неделю", "v146-open-weekly") { activeTab = WeatherHubTab.WEEKLY }
                    }
                    V146WeatherDetailLink("Фазы Луны", "weather-hub-moon-open") { moonOpen = true }
                    if (sample != null) {
                        if (embedCurrentState) activeForecast?.let { WeatherHubForecastCredit(it, creditInBanner = displayState is WeatherUiState.FreshOnline, inlineCompact = true) }
                        if (denseReferenceNow && !(gpsWeather?.stale ?: (displayState is WeatherUiState.StaleOffline))) {
                            WeatherHubExtraMetrics(sample, resolvedZone)
                        }
                        val hints = WeatherConditionClassifier.neutralOutdoorHints(sample)
                        Surface(
                            Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = tokens.panel,
                            border = BorderStroke(1.dp, tokens.hairline),
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "Планирование выезда (справочно)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.ink,
                                )
                                hints.forEach { hint ->
                                    Text("• $hint", style = MaterialTheme.typography.bodySmall, color = tokens.mutedInk)
                                }
                            }
                        }
                    }
                }
                WeatherHubTab.HOURLY -> {
                    val historical = gpsWeather?.stale ?: (displayState is WeatherUiState.StaleOffline)
                    val available = activeForecast?.hourly.orEmpty()
                        .filter { forecastPointHasData(it) && (!historical || it.time <= nowMs) }
                        .sortedBy { it.time }
                    val periods = horizons(available.map { it.time })
                    val hours = periods.firstOrNull { it >= requestedHours } ?: periods.lastOrNull() ?: 0
                    val hourly = available.filter {
                        if (historical) inHorizon(available.last().time, it.time, hours)
                        else inHorizon(it.time, available.first().time, hours)
                    }
                    val selectedHourIndex = hourly.indexOfFirst { it.time == selectedTime }.coerceAtLeast(0)
                    val select: (Int) -> Unit = { selectedTime = hourly[it].time }
                    if (hourly.isEmpty()) {
                        activeForecast?.let { WeatherHubForecastCredit(it, creditInBanner = gpsWeather == null && displayState is WeatherUiState.FreshOnline) }
                        Text("Пока нет почасовых данных", color = tokens.mutedInk)
                    } else {
                        if (periods.size > 1) Row(Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            periods.forEach { period ->
                                FilterChip(selected = hours == period, onClick = { requestedHours = period },
                                    label = { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        Text("$period ч", maxLines = 1)
                                    } },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("weather-hourly-period-$period"))
                            }
                        }
                        val fontScale = LocalDensity.current.fontScale
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            val accessibleListMode = maxWidth < 340.dp || fontScale >= 1.5f
                            if (!accessibleListMode) {
                                Column(
                                    Modifier.fillMaxWidth().testTag("weather-hourly-chart-stack"),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    val metrics = HourMetric.entries.filter { option -> hourly.any { option.read(it) != null } }
                                    val shown = metric.takeIf { it in metrics } ?: metrics.firstOrNull()
                                    if (metrics.size > 1 && shown != null) {
                                        var metricMenuOpen by remember { mutableStateOf(false) }
                                        Box(Modifier.fillMaxWidth()) {
                                            OutlinedButton(
                                                onClick = { metricMenuOpen = true },
                                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                                    .testTag("weather-hourly-metric-selector"),
                                                shape = RoundedCornerShape(14.dp),
                                            ) {
                                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Text(shown.title, modifier = Modifier.weight(1f))
                                                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null)
                                                }
                                            }
                                            DropdownMenu(
                                                expanded = metricMenuOpen,
                                                onDismissRequest = { metricMenuOpen = false },
                                                modifier = Modifier.width(this@BoxWithConstraints.maxWidth),
                                            ) {
                                                metrics.forEach { option ->
                                                    DropdownMenuItem(
                                                        text = { Text(option.title) },
                                                        onClick = { metric = option; metricMenuOpen = false },
                                                        modifier = Modifier.heightIn(min = 48.dp)
                                                            .testTag("weather-hourly-metric-${option.name.lowercase(Locale.ROOT)}"),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    val viewport = this@BoxWithConstraints.maxWidth
                                    val plotWidth = maxOf(viewport, (hourly.size * 68).dp)
                                    // Keep period and units inside the viewport as both plots scroll together.
                                    val pinnedLabel = Modifier.width(viewport).offset {
                                        androidx.compose.ui.unit.IntOffset(chartScroll.value, 0)
                                    }
                                    Column(Modifier.horizontalScroll(chartScroll).width(plotWidth),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(Modifier.fillMaxWidth()) {
                                            hourly.forEachIndexed { index, pt ->
                                                Column(Modifier.weight(1f).heightIn(min = 48.dp)
                                                    .selectable(index == selectedHourIndex, role = Role.Button) { select(index) }
                                                    .padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                                    Text(Instant.ofEpochMilli(pt.time).atZone(resolvedZone.zoneId)
                                                        .format(DateTimeFormatter.ofPattern("dd.MM HH:mm")).replace(" ", "\n"),
                                                        textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
                                                    Text(shown?.read?.invoke(pt)?.let(::fmt) ?: "—", fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                        if (shown != null) InteractiveTemperatureChart(hourly, selectedHourIndex,
                                            onSelect = select, metric = shown, labelModifier = pinnedLabel)
                                        InteractivePrecipitationChart(hourly, selectedHourIndex, onSelect = select, labelModifier = pinnedLabel)
                                    }
                                    val chosen = hourly[selectedHourIndex]
                                    val value = shown?.let { option ->
                                        option.read(chosen)?.let { fmt(it) + " " + option.title.substringAfterLast(", ") }
                                    }
                                    Text("Выбрано: ${WeatherRegionTimezones.formatFull(chosen.time, resolvedZone)}" +
                                        (value?.let { " · $it" } ?: ""),
                                        style = MaterialTheme.typography.labelMedium, color = tokens.ink)
                                    if (shown == HourMetric.WIND && chosen.windSpeedMps != 0.0) {
                                        chosen.windDirectionDegrees?.let { degrees ->
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text("↑", Modifier.rotate(degrees + 180f).clearAndSetSemantics {}, fontSize = 24.sp)
                                                Text("Ветер откуда: $degrees°", color = tokens.ink)
                                            }
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    "Табличный режим для крупного шрифта / узкого экрана",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.mutedInk,
                                    modifier = Modifier.testTag("weather-hourly-accessible-table"),
                                )
                            }
                        }
                        activeForecast?.let { WeatherHubForecastCredit(it, creditInBanner = gpsWeather == null && displayState is WeatherUiState.FreshOnline) }
                        hourly.forEachIndexed { idx, pt ->
                            val timeLabel = WeatherRegionTimezones.formatFull(pt.time, resolvedZone)
                            Surface(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable(role = Role.Button) { select(idx) }
                                    .testTag("weather-hourly-row-$idx"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (idx == selectedHourIndex) tokens.selectionFill else tokens.panel,
                                border = BorderStroke(1.dp, tokens.hairline),
                            ) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(timeLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = tokens.ink)
                                    val line = buildList {
                                        pt.cloudCoverPercent?.let { add("облачность $it%") }
                                        pt.cloudCoverPreviousIntervalPercent?.let { add("средняя облачность за интервал ${fmt(it)}%") }
                                        pt.visibilityKm?.let { add("видимость ${fmt(it)} км") }
                                        pt.precipitationProbabilityPercent?.let { add("вероятность осадков за 1 ч $it%") }
                                        pt.temperatureC?.let { add("${fmt(it)} °C") }
                                        pt.windSpeedMps?.let { add("ветер ${fmt(it)} м/с") }
                                        pt.windDirectionDegrees?.let { add("ветер откуда $it°") }
                                        pt.windGustMps?.let { add("порывы ${fmt(it)} м/с") }
                                        pt.humidityPercent?.let { add("влажность $it%") }
                                        pt.pressureHpa?.let { add("давление на уровне моря ${fmt(it)} гПа") }
                                        pt.precipitationMm?.let { add("осадки за 1 ч: ${weatherSixHourPrecipitationAmount(it)} мм") }
                                        pt.precipitationNext6hMm?.let { add("осадки за следующие 6 ч: ${weatherSixHourPrecipitationAmount(it)} мм") }
                                    }.joinToString(" · ")
                                    Text(line.ifBlank { "Нет значений" }, style = MaterialTheme.typography.bodyMedium, color = tokens.ink)
                                }
                            }
                        }
                    }
                }
                WeatherHubTab.WEEKLY -> {
                    activeForecast?.let { WeatherHubForecastCredit(it, creditInBanner = gpsWeather == null && displayState is WeatherUiState.FreshOnline) }
                    val loc = if (gpsWeather != null) gpsWeather.cell.location(gpsWeather.forecast.fetchedAt) else center?.location()
                    val historical = gpsWeather?.stale ?: (displayState is WeatherUiState.StaleOffline)
                    val outlook = if (activeForecast != null && loc != null && !historical) {
                        activeForecast.outlook(loc, nowMs, resolvedZone.zoneId)
                    } else null
                    if (outlook == null) {
                        Text("Пока нет недельных данных", color = tokens.mutedInk)
                    } else {
                        val dayFmt = DateTimeFormatter.ofPattern("EEE, dd MMM", Locale("ru"))
                        val days = outlook.days.filter { it.samples.isNotEmpty() }
                        var expanded by rememberSaveable(activeForecast?.locationId) { mutableStateOf<String?>(null) }
                        if (days.isEmpty()) Text("Нет прогнозных точек по дням.", color = tokens.mutedInk)
                        days.forEach { day ->
                            val id = day.date.toString()
                            val open = expanded == id
                            val temperatures = day.samples.filter { it.temperatureC != null }
                            val representative = day.samples.minBy {
                                kotlin.math.abs(Instant.ofEpochMilli(it.time).atZone(resolvedZone.zoneId).hour - 12)
                            }
                            Surface(Modifier.fillMaxWidth().testTag("weather-weekly-day-$id"),
                                shape = RoundedCornerShape(14.dp), color = tokens.panel) {
                                Column(Modifier.padding(horizontal = 12.dp)) {
                                    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp)
                                        .clickable(role = Role.Button, onClickLabel = if (open) "Свернуть" else "Подробнее") {
                                            expanded = if (open) null else id
                                        }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ReferenceWeatherConditionGlyph(representative, Modifier.size(32.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(day.date.format(dayFmt).replaceFirstChar { it.titlecase(Locale("ru")) },
                                                fontWeight = FontWeight.Bold, color = tokens.ink)
                                            val range = when {
                                                day.lowC == null || day.highC == null -> "—"
                                                temperatures.size == 1 -> "${fmt(day.lowC)} °C · 1 точка"
                                                else -> "${fmt(day.lowC)} … ${fmt(day.highC)} °C"
                                            }
                                            Text(range, color = tokens.ink)
                                            if (!fullDay(temperatures.map { it.time }, day.date, resolvedZone.zoneId)) {
                                                Text("Неполное покрытие суток", style = MaterialTheme.typography.labelSmall,
                                                    color = tokens.mutedInk)
                                            }
                                        }
                                        Icon(Icons.Rounded.KeyboardArrowDown, if (open) "Свернуть" else "Подробнее",
                                            Modifier.rotate(if (open) 180f else 0f), tint = tokens.ink)
                                    }
                                    if (open) {
                                        HorizontalDivider(color = tokens.hairline)
                                        val solar = day.daylight
                                        val rise = solar?.sunrise
                                        val set = solar?.sunset
                                        val light = when {
                                            solar?.kind == DaylightKind.CONTINUOUS_DAY -> "Полярный день"
                                            solar?.kind == DaylightKind.CONTINUOUS_NIGHT -> "Полярная ночь"
                                            rise != null && set != null && set > rise -> {
                                                val minutes = java.time.Duration.between(rise, set).toMinutes()
                                                "Восход ${WeatherRegionTimezones.formatShort(rise.toEpochMilli(), resolvedZone)}" +
                                                    " · закат ${WeatherRegionTimezones.formatShort(set.toEpochMilli(), resolvedZone)}" +
                                                    " · день ${minutes / 60} ч ${minutes % 60} мин"
                                            }
                                            else -> "Для этих координат и даты нет полного расчёта восхода и заката"
                                        }
                                        Text("Локальный расчёт · $light", Modifier.padding(vertical = 8.dp),
                                            style = MaterialTheme.typography.bodySmall, color = tokens.mutedInk)
                                        day.samples.sortedBy { it.time }.forEach { pt ->
                                            Text(buildList {
                                                add(WeatherRegionTimezones.formatShort(pt.time, resolvedZone))
                                                pt.temperatureC?.let { add("${fmt(it)} °C") }
                                                pt.windSpeedMps?.let { add("ветер ${fmt(it)} м/с") }
                                                pt.windGustMps?.let { add("порывы ${fmt(it)} м/с") }
                                                pt.precipitationMm?.let { add("${weatherSixHourPrecipitationAmount(it)} мм за 1 ч") }
                                                    ?: pt.precipitationNext6hMm?.let { add("${weatherSixHourPrecipitationAmount(it)} мм за 6 ч") }
                                            }.joinToString(" · "), Modifier.padding(bottom = 8.dp), color = tokens.ink)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                WeatherHubTab.PLACES -> {
                    Text(
                        "Справочник 83 опорных городов (офлайн)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.ink,
                    )
                    OutlinedTextField(
                        value = regionSearch,
                        onValueChange = { regionSearch = it.take(80) },
                        label = { Text("Поиск региона или города") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("weather-region-search"),
                    )
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            if (gatewayConfigured && directPublicSource) "Онлайн-прогноз · публичные координаты опорного города и IP в dynamical.org · без GPS · на этот сеанс"
                            else if (gatewayConfigured) "Онлайн-прогноз по опорному городу · IP шлюзу DALVETER · без GPS · на этот сеанс" else "Онлайн-источник не подключён",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.ink,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = consentGranted && gatewayConfigured,
                            enabled = gatewayConfigured,
                            onCheckedChange = onToggleConsent,
                            modifier = Modifier.testTag("weather-consent-switch"),
                        )
                    }
                    if (gpsConfigured) {
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text("Погода по GPS", fontWeight = FontWeight.Bold, color = tokens.ink)
                                Text(if (directPublicSource) "Ячейка 0,25° (около 28 км по широте) и сетевой IP передаются dynamical.org на этот сеанс. Точные координаты не отправляются."
                                    else "Приблизительная ячейка около 1 км и сетевой IP передаются шлюзу DALVETER на время сеанса. Точные координаты не отправляются.",
                                    style = MaterialTheme.typography.bodySmall, color = tokens.mutedInk)
                                Text(if (gpsLocating) "Определяем геопозицию…" else if (gpsDeviceReady) "GPS доступен" else "GPS или точное разрешение недоступны; используется регион.",
                                    style = MaterialTheme.typography.labelSmall, color = tokens.mutedInk)
                            }
                            Switch(checked = gpsConsent, onCheckedChange = onToggleGpsConsent,
                                modifier = Modifier.testTag("weather-gps-consent-switch"))
                        }
                    }
                    val allCenters = remember {
                        MetRegionCenters.regionIds()
                            .mapNotNull(MetRegionCenters::find)
                            .sortedBy(MetRegionCenters.Center::label)
                    }
                    val filtered = remember(allCenters, regionSearch) {
                        val q = regionSearch.trim().lowercase(Locale("ru"))
                        if (q.isEmpty()) allCenters
                        else allCenters.filter {
                            it.label.lowercase(Locale("ru")).contains(q) ||
                                it.regionId.lowercase(Locale.ROOT).contains(q)
                        }
                    }
                    filtered.take(25).forEach { item ->
                        val selected = item.regionId == selectedRegionId
                        Surface(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable(role = Role.Button) {
                                    onSelectRegion(item.regionId)
                                    activeTab = WeatherHubTab.NOW
                                }
                                .testTag("weather-region-${item.regionId}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) tokens.selectionFill else tokens.panel,
                            border = BorderStroke(1.dp, if (selected) tokens.accent else tokens.hairline),
                        ) {
                            Row(
                                Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(item.label, fontWeight = FontWeight.Bold, color = tokens.ink)
                                    Text(
                                        "${item.regionId} · ${WeatherRegionTimezones.ianaIdFor(item.regionId) ?: "время устройства"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tokens.mutedInk,
                                    )
                                }
                                if (selected) Text("Выбран", style = MaterialTheme.typography.labelMedium, color = tokens.accentText, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                WeatherHubTab.DIARY -> {
                    Text(
                        "Дневник погоды и ручные наблюдения",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.ink,
                    )
                    Text(
                        "Ручные записи и фотографии хранятся только на устройстве, работают без сети и никогда не передаются внешним серверам.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.mutedInk,
                    )
                    Button(
                        onClick = onOpenDiary,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("weather-open-diary"),
                    ) {
                        Text("Открыть дневник наблюдений и фото")
                    }
                }
            }
        }
    }
}

/** Recognized model attribution is in Settings; retain the compact outdoor-safety notice. */
@Composable
private fun WeatherHubForecastCredit(forecast: WeatherForecast, creditInBanner: Boolean, inlineCompact: Boolean = false) {
    val tokens = resolveDalveterSwissPresentation(MaterialTheme.colorScheme, LocalDalveterAppearanceSettings.current)
    if (hasCentralWeatherCredit(forecast)) {
        Text(
            "Штормовые предупреждения не включены.",
            style = if (inlineCompact || LocalDensity.current.fontScale < 1.5f)
                MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 14.sp) else MaterialTheme.typography.labelSmall,
            color = tokens.mutedInk,
            modifier = Modifier.testTag("weather-forecast-warning").clearAndSetSemantics {
                text = AnnotatedString("Штормовые предупреждения этим источником не передаются.")
            },
        )
    } else {
        val fullText = listOf("Источник: ${forecast.sourceName}", forecast.attribution)
            .filter { it.isNotBlank() }.joinToString("\n")
        WeatherSourceDisclosure(summary = "Источник: ${forecast.sourceName} · подробнее", fullText = fullText,
            tag = "weather-forecast-credit", foreground = tokens.mutedInk, isMet = false)
    }
}

/** One explicit time basis for the selected reference city and every displayed metric. */
@Composable
private fun WeatherHubNowCard(point: WeatherForecastPoint, zone: WeatherRegionTimezones.ResolvedZone, denseReference: Boolean = false, embeddedState: WeatherUiState? = null, calculatedWindChill: Int? = null) {
    val panel = Color(0xFF0A2918)
    val ink = Color(0xFFF9F7F1)
    val muted = Color(0xFFD8E5DC)
    fun located(value: Double) = fmt(value).replace('.', ',')
    val meta = if (denseReference) MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 13.sp) else MaterialTheme.typography.labelSmall
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("v146-detail-current-panel"),
        shape = RoundedCornerShape(20.dp),
        color = panel,
    ) {
        Box(Modifier.fillMaxWidth()) {
            Box(Modifier.align(Alignment.TopEnd).fillMaxWidth(0.86f).height(146.dp)) {
                DikoraAssetImage("images/dalveter/v214/weather-hero-reference.webp", contentDescription = null,
                    modifier = Modifier.matchParentSize().testTag("v158-current-weather-photo"),
                    shape = RoundedCornerShape(topEnd = 20.dp), maxEdge = 1024)
                Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
                    0f to panel, 0.45f to panel.copy(alpha = 0.20f), 1f to Color.Transparent)))
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                    0f to Color.Transparent, 0.46f to Color.Transparent, 1f to panel)))
            }
            Column(Modifier.padding(if (denseReference) 10.dp else 14.dp), verticalArrangement = Arrangement.spacedBy(if (denseReference) 3.dp else 8.dp)) {
            if (denseReference) {
                val embeddedForecast = when (embeddedState) {
                    is WeatherUiState.ValidCache -> embeddedState.forecast
                    is WeatherUiState.FreshOnline -> embeddedState.forecast
                    else -> null
                }
                if (embeddedForecast != null) {
                    Surface(Modifier.testTag("weather-state-banner"), color = Color(0xFF315643), shape = RoundedCornerShape(18.dp)) {
                        Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(if (embeddedState is WeatherUiState.ValidCache) "Сохранено" else "Обновлено",
                                style = meta, color = ink, fontWeight = FontWeight.Bold)
                            Text("· ${WeatherRegionTimezones.formatFull(embeddedForecast.fetchedAt, zone)}", style = meta, color = muted,
                                modifier = Modifier.clearAndSetSemantics { text = AnnotatedString("Получено ${WeatherRegionTimezones.formatFull(embeddedForecast.fetchedAt, zone)}") })
                        }
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(WeatherRegionTimezones.formatFull(point.time, zone), style = meta, color = muted)
                    }
                }
            } else {
                Text(WeatherRegionTimezones.formatFull(point.time, zone), style = MaterialTheme.typography.labelLarge, color = muted)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (denseReference) 6.dp else 12.dp)) {
                Column(Modifier.weight(1f)) {
                    point.temperatureC?.let {
                        val spacious = LocalDensity.current.fontScale < 1.5f
                        val length = "${located(it)} °C".length
                        val larger = embeddedState != null && length <= 8
                        Text("${located(it)} °C", style = if (spacious) MaterialTheme.typography.displaySmall.copy(fontSize = if (larger && length <= 5) 60.sp else if (larger) 54.sp else 48.sp, lineHeight = if (larger && length <= 5) 64.sp else if (larger) 59.sp else 53.sp)
                            else MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Black, color = ink)
                    }
                    val condition = WeatherConditionClassifier.classify(point)
                    if (!denseReference && condition.confirmedByMetrics) Text(condition.label, style = MaterialTheme.typography.bodyMedium, color = muted)
                    if (denseReference) {
                        point.feelsLikeC?.let {
                            Text("Ощущается: ${located(it)} °C", modifier = Modifier.testTag("v146-detail-metric-feels"),
                                style = if (embeddedState != null) MaterialTheme.typography.titleSmall else meta, color = muted)
                        }
                        if (embeddedState != null && point.feelsLikeC == null && calculatedWindChill == null) {
                            Text("Ощущается —", style = MaterialTheme.typography.titleSmall, color = muted)
                        }
                    }
                    calculatedWindChill?.let {
                        Text("Ощущается ≈ $it °C", modifier = Modifier.testTag("v146-detail-calculated-windchill").semantics { contentDescription = "Ощущается примерно $it градусов, локальный расчёт охлаждения ветром" },
                            style = if (embeddedState != null) MaterialTheme.typography.titleSmall else meta, color = muted)
                    }
                }
                // Graphics only where actual measurements support the condition.
                val graphic = when (WeatherConditionClassifier.classify(point).icon) {
                    WeatherConditionIcon.WINDY -> "wind"
                    WeatherConditionIcon.CLOUDY -> "cloudy"
                    else -> null
                }
                val condition = WeatherConditionClassifier.classify(point)
                if (denseReference && condition.confirmedByMetrics) {
                    Row(Modifier.weight(0.7f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        ReferenceWeatherConditionGlyph(point, Modifier.size(if (embeddedState != null) 53.dp else 42.dp))
                        Text(condition.label, modifier = Modifier.weight(1f),
                            style = if (embeddedState != null) MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelMedium,
                            fontWeight = if (embeddedState != null) FontWeight.SemiBold else FontWeight.Normal, color = ink)
                    }
                } else if (graphic != null && LocalDensity.current.fontScale < 1.5f) {
                    DikoraAssetImage("images/dalveter/weather/v1/$graphic.webp", contentDescription = null,
                        modifier = Modifier.size(56.dp), shape = RoundedCornerShape(8.dp), maxEdge = 192)
                }
            }
            if (embeddedState != null) {
                Text("Прогноз на ${WeatherRegionTimezones.formatFull(point.time, zone)}", style = meta, color = muted,
                    modifier = Modifier.testTag("weather-now-caption").clearAndSetSemantics {
                        text = AnnotatedString("Ближайший расчёт прогноза (не датчик)")
                    })
            }
            val metrics = weatherNowMetrics(point, zone).filterNot { denseReference && it.first !in setOf("wind","pressure","precip1","humidity","gust") }
            /* V169: the remaining measured values are rendered in WeatherHubExtraMetrics after the hourly preview. */
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val compact = maxWidth < 285.dp || LocalDensity.current.fontScale >= 1.5f
                val primaryOrder = listOf("wind", "precip1", "pressure")
                val secondaryOrder = listOf("humidity", "gust")
                val primary = primaryOrder.mapNotNull { key ->
                    metrics.firstOrNull { it.first == key } ?: if (denseReference && !compact) {
                        key to when (key) {
                            "wind" -> "Ветер: —"
                            "pressure" -> "Давление на уровне моря: —"
                            else -> "Осадки за 1 ч: —"
                        }
                    } else null
                }
                val secondary = secondaryOrder.mapNotNull { key ->
                    metrics.firstOrNull { it.first == key } ?: if (embeddedState != null && !compact) {
                        key to if (key == "gust") "Порывы ветра: —" else "Влажность: —"
                    } else null
                }
                val other = metrics.filterNot { it.first in primaryOrder || it.first in secondaryOrder }
                val rows = if (compact) metrics.chunked(1) else buildList {
                    if (primary.isNotEmpty()) add(primary)
                    if (secondary.isNotEmpty()) add(secondary)
                    addAll(other.chunked(2))
                }
                Column(Modifier.fillMaxWidth().testTag(if (compact) "v146-detail-metrics-stack" else "v146-detail-metrics-grid"),
                    verticalArrangement = Arrangement.spacedBy(if (denseReference) 2.dp else 6.dp)) {
                    rows.forEachIndexed { index, row ->
                        if (index > 0) HorizontalDivider(color = muted.copy(alpha = 0.30f))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            row.forEachIndexed { column, (key, label) ->
                                if (column > 0) Box(Modifier.width(1.dp).height(if (denseReference) 30.dp else 40.dp).background(muted.copy(alpha = 0.30f)))
                                Box(Modifier.weight(1f).testTag("v146-detail-metric-$key")
                                    .then(if (embeddedState != null && key in secondaryOrder) Modifier.clearAndSetSemantics {
                                        text = AnnotatedString(label.replace(": —", ": нет данных"))
                                    } else Modifier)
                                    .padding(horizontal = if (denseReference) 4.dp else 6.dp, vertical = if (denseReference) 1.dp else if (compact) 8.dp else 4.dp)) {
                                    if (!compact && key in primaryOrder && label.contains(": ")) {
                                        Column(Modifier.fillMaxWidth().clearAndSetSemantics { text = AnnotatedString(label.replace(": —", ": нет данных")) },
                                            verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            val displayLabel = if (key == "pressure") "Давление" else label.substringBefore(": ")
                                            if (embeddedState != null) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                    ReferenceWeatherMetricIcon(if (key == "precip1") "precip" else key, ink, Modifier.size(22.dp))
                                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                        Text(displayLabel, style = meta, color = muted, minLines = 2)
                                                        Text(label.substringAfter(": "), color = ink, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                                    }
                                                }
                                            } else {
                                                Row(verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                    ReferenceWeatherMetricIcon(if (key == "precip1") "precip" else key, ink, Modifier.size(18.dp))
                                                    Text(displayLabel, style = meta, color = muted, minLines = 2)
                                                }
                                                Text(label.substringAfter(": "), color = ink, fontWeight = FontWeight.Bold,
                                                    style = if (denseReference) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium)
                                            }
                                        }
                                    } else if (denseReference && key in secondaryOrder) {
                                        Row(Modifier.fillMaxWidth().then(if (embeddedState != null) Modifier.clearAndSetSemantics { text = AnnotatedString(label.replace(": —", ": нет данных")) } else Modifier),
                                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                            ReferenceWeatherMetricIcon(if (key == "gust") "wind" else "humidity", ink, Modifier.size(20.dp))
                                            if (embeddedState != null && label.contains(": ")) {
                                                Column(Modifier.weight(1f)) {
                                                    Text(if (key == "gust") "Порывы ветра" else label.substringBefore(": "), style = meta, color = muted)
                                                    Text(label.substringAfter(": "), style = MaterialTheme.typography.titleSmall, color = ink, fontWeight = FontWeight.Bold)
                                                }
                                            } else Text(label, style = MaterialTheme.typography.labelMedium, color = ink, fontWeight = FontWeight.SemiBold)
                                        }
                                    } else Text(label, style = if (denseReference) MaterialTheme.typography.labelMedium else if (compact || key in secondaryOrder)
                                        MaterialTheme.typography.bodyMedium else MaterialTheme.typography.labelMedium,
                                        color = ink, fontWeight = if (key in secondaryOrder) FontWeight.SemiBold else FontWeight.Normal)
                                }
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

private fun weatherNowMetrics(point: WeatherForecastPoint, zone: WeatherRegionTimezones.ResolvedZone): List<Pair<String, String>> {
    fun located(value: Double) = fmt(value).replace('.', ',')
    return buildList {
        point.feelsLikeC?.let { add("feels" to "Ощущается: ${located(it)} °C") }
        point.windSpeedMps?.let { add("wind" to "Ветер: ${located(it)} м/с") }
        point.windDirectionDegrees?.let { add("direction" to "Направление, откуда дует: $it°") }
        point.windGustMps?.let { add("gust" to "Порывы: ${located(it)} м/с") }
        point.pressureHpa?.let { add("pressure" to "Давление на уровне моря: ${located(it)} гПа") }
        point.humidityPercent?.let { add("humidity" to "Влажность: $it%") }
        point.cloudCoverPercent?.let { add("cloud" to "Облачность: $it%") }
        point.cloudCoverPreviousIntervalPercent?.let { add("cloud_average" to "Средняя облачность за интервал: ${located(it)}%") }
        point.visibilityKm?.let { add("visibility" to "Видимость: ${located(it)} км") }
        point.precipitationProbabilityPercent?.let { add("probability" to "Вероятность осадков за 1 ч: $it%") }
        point.precipitationMm?.let { add("precip1" to "Осадки за 1 ч: ${weatherSixHourPrecipitationAmount(it)} мм") }
        point.precipitationNext6hMm?.let { add("precip6" to "Осадки за следующие 6 ч: ${weatherSixHourPrecipitationAmount(it)} мм") }
        point.sunriseAt?.let { add("sunrise" to "Восход: ${WeatherRegionTimezones.formatFull(it, zone)}") }
        point.sunsetAt?.let { add("sunset" to "Закат: ${WeatherRegionTimezones.formatFull(it, zone)}") }

    }
}

@Composable
private fun WeatherHubExtraMetrics(point: WeatherForecastPoint, zone: WeatherRegionTimezones.ResolvedZone) {
    val extras = weatherNowMetrics(point, zone).filterNot { it.first in setOf("feels","wind","pressure","precip1","humidity","gust") }
    if (extras.isEmpty()) return
    val tokens = resolveDalveterSwissPresentation(MaterialTheme.colorScheme, LocalDalveterAppearanceSettings.current)
    Surface(Modifier.fillMaxWidth().testTag("v169-extra-weather-metrics"),
        shape = RoundedCornerShape(14.dp), color = tokens.panel, border = BorderStroke(1.dp, tokens.hairline)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Другие показатели", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = tokens.ink)
            extras.forEach { (key, label) ->
                Text(label, modifier = Modifier.testTag("v146-detail-metric-$key"), style = MaterialTheme.typography.bodySmall, color = tokens.ink)
            }
        }
    }
}

@Composable
private fun V146WeatherDetailLink(title: String, tag: String, open: () -> Unit) {
    val tokens = resolveDalveterSwissPresentation(MaterialTheme.colorScheme, LocalDalveterAppearanceSettings.current)
    if (tag == "v146-open-hourly" && LocalDensity.current.fontScale < 1.5f) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(tag).clickable(role = Role.Button, onClick = open)
            .padding(horizontal = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, color = tokens.ink, modifier = Modifier.weight(1f))
            Surface(shape = CircleShape, color = if (rememberDalveterSurfaces().isLight) Color(0xFFF2E6D9) else tokens.canvas, modifier = Modifier.size(28.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.KeyboardArrowRight, null, tint = tokens.ink, modifier = Modifier.size(19.dp)) }
            }
        }
        return
    }
    val refLight = rememberDalveterSurfaces().isLight && LocalDalveterAppearanceSettings.current.basePalette in setOf(AppearanceBasePalette.NEUTRAL, AppearanceBasePalette.SWISS)
    Surface(Modifier.fillMaxWidth().testTag(tag).clickable(role = Role.Button, onClick = open),
        shape = RoundedCornerShape(16.dp), color = if (refLight) Color(0xFFFCF2EC) else tokens.panel, border = BorderStroke(1.dp, tokens.hairline)) {
        val denseLink = LocalDensity.current.fontScale < 1.5f
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 10.dp, vertical = if (denseLink) 3.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val artwork = when (tag) {
                "v146-open-weekly" -> "images/dalveter/v145/news/astrakhan-checks.webp"
                "weather-hub-moon-open" -> "images/dalveter/v158/moon-illustration.webp"
                else -> null
            }
            if (artwork != null && LocalDensity.current.fontScale < 1.5f) {
                DikoraAssetImage(artwork, contentDescription = null, modifier = Modifier.size(if (denseLink) 64.dp else 72.dp, if (denseLink) 44.dp else 52.dp),
                    shape = RoundedCornerShape(10.dp), maxEdge = 256)
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = tokens.ink)
                if (artwork != null) Text(if (tag == "v146-open-weekly") "Обзор погоды до 7 дней"
                    else "Текущая фаза и календарь", style = if (denseLink) MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 14.sp) else MaterialTheme.typography.bodySmall, color = tokens.mutedInk)
            }
            Surface(shape = CircleShape, color = if (refLight) Color(0xFFF2E6D9) else tokens.canvas, modifier = Modifier.size(32.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.KeyboardArrowRight, null, tint = tokens.ink, modifier = Modifier.size(20.dp)) }
            }
        }
    }
}

@Composable
private fun WeatherStateBanner(
    state: WeatherUiState,
    resolvedZone: WeatherRegionTimezones.ResolvedZone,
    gatewayConfigured: Boolean,
    onToggleConsent: (Boolean) -> Unit,
    onRefresh: () -> Unit,
    onCancelRefresh: () -> Unit,
    onOpenPlaces: () -> Unit,
    compactCurrent: Boolean = false,
    directPublicSource: Boolean = false,
) {
    val (title, body, isError) = when (state) {
        WeatherUiState.FirstEmpty -> Triple("Регион не выбран", "Выберите опорный город в разделе «Места». Данные не подставляются автоматически.", false)
        is WeatherUiState.Loading -> Triple("Чтение данных…", "Цифры появятся только после проверки прогноза.", false)
        is WeatherUiState.FreshOnline -> Triple("Обновлено", "Получено ${WeatherRegionTimezones.formatFull(state.forecast.fetchedAt, resolvedZone)}", false)
        is WeatherUiState.ValidCache -> Triple("Сохранено", "Получено ${WeatherRegionTimezones.formatFull(state.forecast.fetchedAt, resolvedZone)}.", false)
        is WeatherUiState.StaleOffline -> Triple("Данные устарели (офлайн)", "${state.reason} Получено ${WeatherRegionTimezones.formatFull(state.forecast.fetchedAt, resolvedZone)}.", true)
        is WeatherUiState.OfflineWithoutData -> if (gatewayConfigured) Triple("Нет сети и нет кэша", "Подключитесь к сети для загрузки прогноза или используйте офлайн-дневник.", true) else Triple("Нет сохранённого прогноза", "Онлайн-источник не подключён. Можно использовать офлайн-дневник.", true)
        is WeatherUiState.NoConsent -> if (gatewayConfigured) Triple("Онлайн-загрузка отключена",
            if (directPublicSource) "Разрешите передачу публичных координат опорного города и сетевого IP источнику dynamical.org на этот сеанс. GPS не передаётся."
            else "Разрешите передачу кода опорного города и сетевого IP шлюзу DALVETER на этот сеанс. GPS не передаётся.", false) else Triple("Онлайн-источник не подключён", "Доступны сохранённые данные и офлайн-дневник.", false)
        is WeatherUiState.DeniedGps -> Triple("Геопозиция не разрешена", "Вы можете использовать прогноз по опорному городу региона без GPS.", false)
        is WeatherUiState.UnknownLocation -> Triple("Место не поддерживается", state.message, true)
        is WeatherUiState.ChangedLocationPending -> Triple("Место изменено", "Предыдущий запрос отменён. Обновите прогноз для нового региона.", false)
        is WeatherUiState.ProviderUnavailable -> Triple("Источник недоступен", state.detail, true)
        is WeatherUiState.RateLimited -> Triple("Ограничение частоты (429/503)", "Повторите позже${state.retryAfterRaw?.let { " (Retry-After: $it)" }.orEmpty()}.", true)
        is WeatherUiState.InvalidSchema -> Triple("Некорректный ответ сервиса", "Данные отклонены проверкой целостности; старый кэш не повреждён.", true)
        is WeatherUiState.ClockError -> Triple("Ошибка системных часов", state.detail, true)
        is WeatherUiState.Cancelled -> Triple("Обновление отменено", "Запрос остановлен пользователем. Предыдущие данные сохранены.", false)
        is WeatherUiState.PartialForecast -> Triple("Частичный прогноз", "${state.detail} Получено ${WeatherRegionTimezones.formatFull(state.forecast.fetchedAt, resolvedZone)}.", false)
    }

    if (compactCurrent && (state is WeatherUiState.ValidCache || state is WeatherUiState.FreshOnline)) {
        val forecast = when(state) {
            is WeatherUiState.ValidCache -> state.forecast
            is WeatherUiState.FreshOnline -> state.forecast
            else -> null
        }
        Surface(Modifier.fillMaxWidth().testTag("weather-state-banner"), shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer) {
            Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                forecast?.let { Text("Получено ${WeatherRegionTimezones.formatFull(it.fetchedAt, resolvedZone)}",
                    style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f)) }
            }
        }
        return
    }

    Card(
        Modifier.fillMaxWidth().testTag("weather-state-banner"),
        colors = CardDefaults.cardColors(
            containerColor = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
            contentColor = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
        ),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val empty = state is WeatherUiState.OfflineWithoutData || state is WeatherUiState.FirstEmpty ||
                (state is WeatherUiState.NoConsent && !gatewayConfigured)
            var showReason by rememberSaveable(title) { mutableStateOf(false) }
            if (empty) {
                Text("Пока нет данных", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                TextButton(onClick = { showReason = !showReason }, modifier = Modifier.heightIn(min = 48.dp)
                    .testTag("weather-state-info")) { Text(if (showReason) "Скрыть" else "Информация") }
            }
            if (!empty || showReason) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(body, style = MaterialTheme.typography.bodySmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (state) {
                    is WeatherUiState.NoConsent -> {
                        if (gatewayConfigured) OutlinedButton(onClick = { onToggleConsent(true) }, modifier = Modifier.heightIn(min = 48.dp).testTag("weather-banner-consent")) { Text("Разрешить") }
                        else OutlinedButton(onClick = onOpenPlaces, modifier = Modifier.heightIn(min = 48.dp)) { Text("Места") }
                        Unit
                    }
                    is WeatherUiState.Loading -> {
                        if (gatewayConfigured) OutlinedButton(onClick = onCancelRefresh, modifier = Modifier.heightIn(min = 48.dp).testTag("weather-banner-cancel")) { Text("Отменить") }
                        Unit
                    }
                    WeatherUiState.FirstEmpty, is WeatherUiState.UnknownLocation -> OutlinedButton(onClick = onOpenPlaces, modifier = Modifier.heightIn(min = 48.dp)) { Text("Выбрать регион") }
                    is WeatherUiState.StaleOffline, is WeatherUiState.ProviderUnavailable, is WeatherUiState.OfflineWithoutData, is WeatherUiState.Cancelled, is WeatherUiState.ChangedLocationPending ->
                        OutlinedButton(onClick = onRefresh, modifier = Modifier.heightIn(min = 48.dp).testTag("weather-banner-retry")) { Text(if (gatewayConfigured) "Повторить" else "Перечитать данные") }
                    else -> Unit
                }
            }
        }
    }
}

/** Four real source points; the separate detailed tab remains the full hourly view. */
@Composable
private fun V155NowHourlyPreview(
    points: List<WeatherForecastPoint>,
    zone: WeatherRegionTimezones.ResolvedZone,
) {
    val ink = Color(0xFFF9F7F1)
    val panel = Color(0xFF0A2918)
    val timeFormat = DateTimeFormatter.ofPattern("HH:mm", Locale("ru"))
    fun timeLabel(p: WeatherForecastPoint) = Instant.ofEpochMilli(p.time).atZone(zone.zoneId).format(timeFormat)
    Surface(Modifier.fillMaxWidth().testTag("v155-now-hourly-preview"),
        shape = RoundedCornerShape(20.dp), color = panel) {
        Column(Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val compact = maxWidth < 280.dp || LocalDensity.current.fontScale >= 1.5f
                if (compact) {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    points.forEachIndexed { index, p ->
                        Text(buildString {
                            append(WeatherRegionTimezones.formatFull(p.time, zone))
                            p.temperatureC?.let { append(" · ${fmt(it).replace('.', ',')} °C") }
                            p.precipitationMm?.let { append(" · осадки за 1 ч: ${weatherSixHourPrecipitationAmount(it)} мм") }
                            p.precipitationNext6hMm?.let { append(" · осадки за следующие 6 ч: ${weatherSixHourPrecipitationAmount(it)} мм") }
                        }, color = ink, style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.testTag("v155-now-hourly-row-$index"))
                    }
                    }
                } else {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth().padding(start = 64.dp)) {
                        points.forEachIndexed { index, p ->
                            Column(Modifier.weight(1f).testTag("v155-now-hourly-row-$index"),
                                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(timeLabel(p), color = ink, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 14.sp))
                                Box(Modifier.height(22.dp), contentAlignment = Alignment.Center) {
                                    ReferenceWeatherConditionGlyph(p, Modifier.size(22.dp).testTag("v171-hourly-condition-$index"))
                                }
                                Text(p.temperatureC?.let { "${fmt(it).replace('.', ',')}°" } ?: "—",
                                    color = ink, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall.copy(fontSize = 16.sp, lineHeight = 19.sp))
                            }
                        }
                    }
                    InteractiveTemperatureChart(points, 0, onSelect = {}, preview = true)
                    InteractivePrecipitationChart(points, 0, preview = true)
                    if (points.none { it.temperatureC != null } &&
                        precipitationChartSeries(points) == null)
                        Text("Температура и осадки недоступны", color = ink,
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun InteractiveTemperatureChart(
    points: List<WeatherForecastPoint>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    preview: Boolean = false,
    metric: HourMetric = HourMetric.TEMPERATURE,
    labelModifier: Modifier = Modifier,
) {
    val series = remember(points, metric) {
        points.mapIndexedNotNull { i, p -> metric.read(p)?.let { Triple(i, p.time, it) } }
    }
    if (series.isEmpty()) return
    val minT = series.minOf { it.third }
    val maxT = series.maxOf { it.third }
    val referenceAxis = if (preview) referenceTemperatureAxis(minT, maxT) else null
    val scaleMin = referenceAxis?.minimum ?: minT
    val range = referenceAxis?.let { it.maximum - it.minimum } ?: ((maxT - minT).takeIf { it > 0.0 } ?: 1.0)
    val lineColor = Color(0xFFFF665C)
    val bg = if (preview) Color(0xFF0A2918) else MaterialTheme.colorScheme.surfaceVariant
    val labelColor = if (preview) Color(0xFFF9F7F1) else MaterialTheme.colorScheme.onSurfaceVariant
    val grid = if (preview) Color(0xFF496454) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)

    Column(Modifier.fillMaxWidth().testTag(if (preview) "v155-now-temp-chart" else "weather-temp-chart")) {
        Text(
            metric.title,
            style = if (preview) MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 13.sp) else MaterialTheme.typography.labelMedium,
            color = labelColor,
            modifier = labelModifier.testTag(if (preview) "v155-now-temp-chart-label" else "weather-temp-chart-label"),
        )
        val chart: @Composable (Modifier) -> Unit = { chartModifier ->
        Canvas(
            chartModifier.height(if (preview) 54.dp else 124.dp).selectSlot(points.size, preview, onSelect)
                .semantics {
                    contentDescription = if (metric == HourMetric.TEMPERATURE) "График температуры от ${fmt(minT)} до ${fmt(maxT)} градусов, ${series.size} точек"
                    else "${metric.title}, от ${fmt(minT)} до ${fmt(maxT)}, ${series.size} точек"
                },
        ) {
            drawRect(bg)
            val padX = 0f
            val padY = if (preview) 6.dp.toPx() else 10.dp.toPx()
            val h = size.height - padY * 2
            (if (preview) listOf(0f, 1f/3f, 2f/3f, 1f) else listOf(0f, 0.5f, 1f)).forEach { f ->
                val y = padY + h * f
                drawLine(grid, Offset(padX, y), Offset(size.width - padX, y), strokeWidth = 1.dp.toPx())
            }
            val path = Path()
            var prevIndex = -2
            var prevTime = Long.MIN_VALUE
            val segments = mutableListOf<MutableList<Offset>>()
            series.forEach { (idx, millis, temp) ->
                val x = size.width * slotCenter(idx, points.size)
                val y = padY + h * (1f - ((temp - scaleMin) / range).toFloat())
                val gap = prevIndex < 0 || !joinSamples(idx - prevIndex, millis - prevTime)
                if (gap) {
                    path.moveTo(x, y)
                    segments.add(mutableListOf(Offset(x,y)))
                } else {
                    path.lineTo(x, y)
                    segments.last().add(Offset(x,y))
                }
                if (!preview && idx == selectedIndex) drawCircle(lineColor, radius = 5.dp.toPx(), center = Offset(x, y))
                prevIndex = idx
                prevTime = millis
            }
            run {
                val baseline = padY + h
                segments.filter { it.size >= 2 }.forEach { segment ->
                    val fill = Path().apply {
                        moveTo(segment.first().x, baseline)
                        segment.forEach { lineTo(it.x,it.y) }
                        lineTo(segment.last().x, baseline)
                        close()
                    }
                    drawPath(fill, brush = Brush.verticalGradient(listOf(lineColor.copy(alpha = .30f), Color.Transparent),startY=padY,endY=baseline))
                }
                segments.flatten().forEach { p ->
                    drawLine(grid.copy(alpha=.85f),Offset(p.x,padY),Offset(p.x,baseline),strokeWidth=1.dp.toPx(),
                        pathEffect=PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(),3.dp.toPx())))
                }
            }
            drawPath(path, color = lineColor, style = Stroke(width = if (preview) 2.dp.toPx() else 3.dp.toPx(), cap = StrokeCap.Round))
            series.forEach { (idx, _, temp) ->
                val x = size.width * slotCenter(idx, points.size)
                val y = padY + h * (1f - ((temp - scaleMin) / range).toFloat())
                drawCircle(lineColor, radius = 3.8.dp.toPx(), center = Offset(x,y))
                drawCircle(Color(0xFFF9F7F1), radius = 2.3.dp.toPx(), center = Offset(x,y))
            }
        }
        }
        if (preview) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.width(64.dp).height(54.dp).padding(top = 4.dp, bottom = 4.dp, end = 4.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End) {
                    (referenceAxis?.ticksDescending ?: listOf(minT + range, minT + range * 2.0/3.0, minT + range / 3.0, minT)).forEach { tick ->
                        Text("${fmt(tick).replace('.', ',')}°", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp),
                            color = labelColor, maxLines = 1)
                    }
                }
                chart(Modifier.weight(1f))
            }
        } else chart(Modifier.fillMaxWidth())
    }
}

private enum class HourMetric(val title: String, val read: (WeatherForecastPoint) -> Double?) {
    TEMPERATURE("Температура, °C", { it.temperatureC }),
    PRESSURE("Давление на уровне моря, гПа", { it.pressureHpa }),
    HUMIDITY("Влажность, %", { it.humidityPercent?.toDouble() }),
    WIND("Ветер, м/с", { it.windSpeedMps }),
    GUST("Порывы, м/с", { it.windGustMps }),
    CLOUD("Облачность, %", { it.cloudCoverPercent?.toDouble() }),
    CLOUD_AVERAGE("Средняя облачность за интервал, %", { it.cloudCoverPreviousIntervalPercent })
}

private fun Modifier.selectSlot(count: Int, preview: Boolean, select: (Int) -> Unit): Modifier =
    if (preview) this else pointerInput(count, select) {
        detectTapGestures { select((it.x / size.width * count).toInt().coerceIn(0, count - 1)) }
    }

private fun fmt(value: Double) = weatherNumber(value)

@Composable
private fun InteractivePrecipitationChart(
    points: List<WeatherForecastPoint>,
    selectedIndex: Int,
    preview: Boolean = false,
    onSelect: (Int) -> Unit = {},
    labelModifier: Modifier = Modifier,
) {
    val chart = remember(points) { precipitationChartSeries(points) } ?: return
    val maxAmount = chart.maxMm
    val trace = chart.points.any { it.amountMm > 0.0 && it.amountMm < 0.001 }
    val knownZero = chart.points.any { it.amountMm == 0.0 }
    val maximumLabel = weatherSixHourPrecipitationAmount(maxAmount)
    val six = chart.kind == PrecipitationSeriesKind.SIX_HOUR
    val period = if (six) "за следующие 6 ч" else "за 1 ч"
    val description = buildString {
        append("График осадков $period, ${chart.points.size} точек, максимум $maximumLabel мм")
        if (trace) append(". Есть след меньше 0,001 мм, это не ноль")
        if (knownZero) append(". Есть значение 0 мм от источника")
        append(". Пропуски не заполняются")
    }
    val barColor = Color(0xFF9DD5ED)
    val bg = if (preview) Color(0xFF0A2918) else MaterialTheme.colorScheme.surfaceVariant
    val labelColor = if (preview) Color(0xFFF9F7F1) else MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().testTag(if (preview) "v155-now-precip-chart" else "weather-precip-chart")) {
        if (preview) {
            val labelStyle = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 13.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Осадки $period, мм", style = labelStyle, color = labelColor, modifier = Modifier.weight(1f))
                Text("Максимум по точкам: $maximumLabel мм", style = labelStyle, color = labelColor,
                    modifier = Modifier.testTag("v155-now-precip-chart-max"))
            }
            Row(Modifier.fillMaxWidth().padding(start = 64.dp)) {
                points.indices.forEach { index ->
                    val amount = chart.points.firstOrNull { it.index == index }?.amountMm
                    Text(amount?.let { weatherSixHourPrecipitationAmount(it) } ?: "—", color = labelColor,
                        style = labelStyle, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                }
            }
        } else {
            Text(
                "Осадки $period, мм",
                modifier = labelModifier,
                style = MaterialTheme.typography.labelMedium,
                color = labelColor,
            )
            Text(
                "Максимум по точкам: $maximumLabel мм",
                style = MaterialTheme.typography.labelSmall,
                color = labelColor,
                modifier = labelModifier.testTag("weather-precip-chart-max"),
            )
        }
        Canvas(
            Modifier.fillMaxWidth().then(if (preview) Modifier.padding(start = 64.dp) else Modifier)
                .height(if (preview) 28.dp else 72.dp).selectSlot(points.size, preview, onSelect).semantics {
                contentDescription = description
            },
        ) {
            drawRect(bg)
            val padX = 0f
            val padY = if (preview) 4.dp.toPx() else 8.dp.toPx()
            val w = size.width - padX * 2
            val h = size.height - padY * 2
            if (preview) drawLine(labelColor.copy(alpha = 0.45f),
                Offset(padX, padY + h), Offset(size.width-padX, padY+h), strokeWidth = 1.dp.toPx())
            chart.points.forEach { point ->
                val x = size.width * slotCenter(point.index, points.size)
                val width = minOf(if (preview || point.index == selectedIndex) 28.dp.toPx() else 18.dp.toPx(),
                    w / (points.size * 1.6f))
                if (point.amountMm == 0.0) {
                    // A known zero gets a baseline dot; an absent point has no glyph.
                    drawCircle(barColor, radius = if (!preview && point.index == selectedIndex) 4.dp.toPx() else 2.dp.toPx(), center = Offset(x, padY + h))
                } else {
                    val barH = h * (point.amountMm / maxAmount).toFloat().coerceIn(0f, 1f)
                    drawRoundRect(barColor, topLeft = Offset(x - width / 2f, padY + h - barH),
                        size = Size(width, barH), cornerRadius = CornerRadius(minOf(3.dp.toPx(), barH / 2f)))
                }
            }
        }
    }
}
