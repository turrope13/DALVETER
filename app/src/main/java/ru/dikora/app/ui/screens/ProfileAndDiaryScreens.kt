package ru.dikora.app.ui.screens

import ru.dikora.app.ui.theme.DalveterAssetIcon
import ru.dikora.app.ui.theme.DalveterIconKey
import ru.dikora.app.ui.theme.DalveterStyledIcon
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.resolveDalveterV2Presentation
import ru.dikora.app.ui.theme.dalveterV2PanelChrome
import ru.dikora.app.ui.theme.LocalAppearanceIconStyle
import ru.dikora.app.data.appearance.AppearanceCardShape
import ru.dikora.app.data.appearance.AppearanceBadgeStyle
import ru.dikora.app.data.appearance.AppearanceDensity
import ru.dikora.app.data.appearance.AppearanceIconStyle
import ru.dikora.app.R
import ru.dikora.app.ui.theme.DikoraNatureMark
import ru.dikora.app.ui.theme.DikoraScrimTokens
import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.DikoraPalette
import ru.dikora.app.ui.theme.DikoraPrimaryButton
import ru.dikora.app.ui.theme.DikoraSecondaryButton
import ru.dikora.app.ui.theme.DikoraCard
import ru.dikora.app.ui.theme.DikoraClickableCard
import ru.dikora.app.data.core.SmartTaskKind
import ru.dikora.app.data.core.WorkspaceShortcut
import ru.dikora.app.ui.theme.DikoraSectionHeading
import ru.dikora.app.ui.theme.DikoraEmptyState
import ru.dikora.app.ui.theme.DikoraStateKind
import ru.dikora.app.ui.theme.dikoraEntrance
import ru.dikora.app.ui.theme.DikoraQuickAction
import ru.dikora.app.ui.theme.DikoraQuickActionsRow
import ru.dikora.app.ui.theme.DikoraStateView
import ru.dikora.app.ui.theme.DikoraPageHeading
import ru.dikora.app.ui.theme.DikoraAssetImage
import ru.dikora.app.ui.theme.StatusBadge
import ru.dikora.app.ui.theme.ActionCard
import ru.dikora.app.ui.theme.AppHeader
import ru.dikora.app.ui.theme.SectionHeader
import ru.dikora.app.ui.theme.ModuleCard
import ru.dikora.app.ui.theme.InformationBanner
import ru.dikora.app.ui.theme.PineTreeIcon
import ru.dikora.app.ui.theme.LeafIcon
import ru.dikora.app.ui.theme.StatusBadgeTone
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import java.util.Calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import ru.dikora.app.data.core.HomeAction
import ru.dikora.app.data.core.requiresAttention
import ru.dikora.app.data.core.visibleHomePriorities
import ru.dikora.app.ui.theme.dikoraTileColumns
import ru.dikora.app.ui.theme.stackDikoraSection
import ru.dikora.app.data.core.HomeContext
import ru.dikora.app.data.core.HomeOutingMode
import ru.dikora.app.data.core.homeOutingMode
import ru.dikora.app.ui.theme.DikoraStatusPanel
import ru.dikora.app.ui.theme.DikoraStatusTone
import ru.dikora.app.data.core.prioritizeHome
import ru.dikora.app.data.core.WorkspaceHealth
import ru.dikora.app.data.core.WorkspaceModule
import ru.dikora.app.data.core.workspaceState
import ru.dikora.app.data.core.reviewOfflineRecords
import ru.dikora.app.data.core.homeEvidenceCount
import ru.dikora.app.data.core.homeSafetySignal
import ru.dikora.app.data.core.homeFieldPlanTarget
import ru.dikora.app.data.planner.plannedExpeditionEnd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Backpack
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Water
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dikora.app.AppTab
import ru.dikora.app.LogoMark
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.ai.AiAnswer
import ru.dikora.app.data.ai.AiRepository
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.data.community.CommunityDraftStatus
import ru.dikora.app.data.community.CommunityLoadResult
import ru.dikora.app.data.community.CommunityRepository
import ru.dikora.app.data.TripEntry
import ru.dikora.app.data.TripKind
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.PlaceLoadResult
import ru.dikora.app.data.PlaceRepository
import ru.dikora.app.data.PlaceVisitLoadResult
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.data.gear.GearLoadResult
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.journal.JournalRepository
import ru.dikora.app.data.journal.OutingEntity
import ru.dikora.app.data.weather.WeatherPreviewGap
import ru.dikora.app.data.journal.OutingKind
import ru.dikora.app.data.journal.OutingStatus
import ru.dikora.app.data.knowledge.KnowledgeLoadResult
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.planner.PlannerGearPreparationLoadResult
import ru.dikora.app.data.planner.PlannerGearPreparationStore
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.PlannerPlan
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.planner.PlannerStatus
import ru.dikora.app.data.safety.SafetyLoadResult
import ru.dikora.app.data.safety.SafetyPlan
import ru.dikora.app.data.safety.SafetyPlanStatus
import ru.dikora.app.data.safety.SafetyRepository
import ru.dikora.app.data.weather.WeatherForecast
import ru.dikora.app.data.weather.WeatherLoadResult
import ru.dikora.app.data.weather.WeatherObservation
import ru.dikora.app.data.weather.WeatherRepository
import kotlinx.coroutines.Dispatchers
import androidx.compose.material3.AssistChip
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.withContext
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale


@Composable
fun DiaryScreen(store: LocalStore) {
    var selectedKind by remember { mutableStateOf(TripKind.FISHING) }
    var entries by remember(store) { mutableStateOf(emptyList<TripEntry>()) }
    var showDialog by remember { mutableStateOf(false) }
    var loading by remember(store) { mutableStateOf(true) }
    var saving by remember(store) { mutableStateOf(false) }
    var readConfirmed by remember(store) { mutableStateOf(false) }
    var problem by remember(store) { mutableStateOf<String?>(null) }
    var refresh by remember(store) { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(store, refresh) {
        loading = true
        readConfirmed = false
        try {
            entries = withContext(Dispatchers.IO) { store.trips() }
            readConfirmed = true
            problem = null
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            problem = "Не удалось прочитать историю выездов. Исходные данные не изменены."
        } finally {
            loading = false
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
        ScreenHeading("Мои выезды", "Истории, которые хочется сохранить")
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            TripKind.entries.forEach { kind ->
                FilterChip(selected = selectedKind == kind, onClick = { selectedKind = kind }, label = { Text(kind.label) }, leadingIcon = if (selectedKind == kind) ({ Icon(if (kind == TripKind.FISHING) Icons.Rounded.Water else Icons.Rounded.Terrain, null, Modifier.size(18.dp)) }) else null)
            }
        }
        Spacer(Modifier.height(18.dp))
        problem?.let { message ->
            Text(message, color = MaterialTheme.colorScheme.error)
            TextButton(onClick = { refresh++ }, enabled = !loading && !saving) { Text("Перечитать историю") }
        }
        Button(onClick = { showDialog = true }, enabled = readConfirmed && !loading && !saving,
            modifier = Modifier.fillMaxWidth().height(DikoraTokens.controlHeight), shape = DikoraTokens.controlRadius) {
            Icon(Icons.Rounded.Add, null)
            Spacer(Modifier.width(8.dp))
            Text("Начать выезд", fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(DikoraTokens.pageGutter))
        val visibleEntries = entries.filter { it.kind == selectedKind }
        if (loading) {
            Text("Чтение локальной истории…", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else if (!readConfirmed) {
            Text("История требует повторной проверки.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else if (visibleEntries.isEmpty()) {
            EmptyState(
                icon = if (selectedKind == TripKind.FISHING) Icons.Rounded.Water else Icons.Rounded.Terrain,
                title = "Пока здесь тихо",
                body = "Добавь первый выезд — и сохрани его название в своём дневнике."
            )
        } else {
            Text("ЗАПИСИ · ${visibleEntries.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.2.sp)
            Spacer(Modifier.height(DikoraTokens.spaceSmall))
            visibleEntries.forEach { entry ->
                TripCard(entry)
                Spacer(Modifier.height(DikoraTokens.spaceSmall))
            }
        }
        Spacer(Modifier.height(18.dp))
    }
    if (showDialog) {
        AddTripDialog(
            selectedKind = selectedKind,
            saving = saving,
            onDismiss = { if (!saving) showDialog = false },
            onSave = { title, kind ->
                if (!saving && readConfirmed) {
                    saving = true
                    scope.launch {
                        try {
                            entries = withContext(Dispatchers.IO) { store.addTrip(title, kind) }
                            selectedKind = kind
                            showDialog = false
                        } catch (cancelled: kotlinx.coroutines.CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            // A commit may have changed memory/disk. No automatic retry.
                            readConfirmed = false
                            showDialog = false
                            problem = "Сохранение не подтверждено. Перечитай историю перед повтором."
                        } finally {
                            saving = false
                        }
                    }
                }
            }
        )
    }
}

@Composable
fun ProfileScreen(
    darkTheme: Boolean,
    onDarkThemeChange: (Boolean) -> Unit,
    onOpenCommunity: () -> Unit,
    onOpenControlCenter: () -> Unit,
    onOpenOfflineCenter: () -> Unit,
    onOpenBackupCenter: () -> Unit,
    regionField: @Composable () -> Unit = {},
    onOpenAppearance: (() -> Unit)? = null,
) {
    var showDataNotice by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var showLicenses by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    if (showLicenses) DalveterLicensesDialog(onDismiss = { showLicenses = false })
    if (showDataNotice) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showDataNotice = false },
            title = { ProfileDataNoticeTitle() },
            text = { ProfileDataNoticeContent() },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { showDataNotice = false }) { Text("Закрыть") } }
        )
    }
    if (ru.dikora.app.ui.theme.LocalDalveterVisualGrammar.current == ru.dikora.app.ui.theme.DalveterVisualGrammar.SWISS) {
        SwissProfilePresentation(darkTheme, onDarkThemeChange, onOpenCommunity, onOpenControlCenter,
            onOpenOfflineCenter, onOpenBackupCenter, regionField, onOpenAppearance,
            onDataNotice = { showDataNotice = true }, onLicenses = { showLicenses = true })
        return
    }
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val narrowLargeText = maxWidth.value <= 400f &&
            androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.3f
        val colors = MaterialTheme.colorScheme
        val appearance = LocalDalveterAppearanceSettings.current
        val v2 = resolveDalveterV2Presentation(appearance, colors)
            ?.takeIf { it.strength > 0f && maxWidth.value >= 360f &&
                androidx.compose.ui.platform.LocalDensity.current.fontScale < 1.3f }
        val compactDensity = appearance.density == AppearanceDensity.COMPACT
        val premium = ru.dikora.app.ui.theme.isDalveterPremiumAppearance(appearance)
        val rowPadding = if (compactDensity) 12.dp else if (premium) 14.dp else DikoraTokens.spaceMedium
        val rounded = appearance.cardShape == AppearanceCardShape.ROUNDED
        val rowShape = if (rounded) RoundedCornerShape(24.dp) else if (premium) RoundedCornerShape(20.dp) else DikoraTokens.cardRadius
        val heroShape = if (rounded) RoundedCornerShape(32.dp) else if (premium) RoundedCornerShape(24.dp) else DikoraTokens.cardRadius
        val rowBacking = if (premium && colors.background.luminance() < 0.5f) colors.surfaceContainerHigh else colors.surface
        val softRim = colors.outlineVariant.copy(alpha = if (colors.background.luminance() < 0.5f) 0.30f else 0.14f)
        val panelDepth = if (premium) 3.dp else 1.dp
        val rowBadgeSize = if (premium) 48.dp else 44.dp
        val heroBadgeSize = if (premium) 52.dp else 48.dp
        val bodyStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp)
        val controlHeight = ru.dikora.app.ui.theme.dikoraControlHeightDp(
            androidx.compose.ui.platform.LocalDensity.current.fontScale).dp
        val finish = when (appearance.glassMode) {
            ru.dikora.app.data.appearance.AppearanceGlassMode.OFF -> ru.dikora.app.ui.theme.DalveterGlassFinish.OFF
            ru.dikora.app.data.appearance.AppearanceGlassMode.FROST -> ru.dikora.app.ui.theme.DalveterGlassFinish.FROST
            ru.dikora.app.data.appearance.AppearanceGlassMode.CLEAR -> ru.dikora.app.ui.theme.DalveterGlassFinish.CLEAR
        }
        val profileBadge: @Composable (String, androidx.compose.ui.unit.Dp, androidx.compose.ui.graphics.vector.ImageVector, DalveterIconKey?) -> Unit =
            { tag, badgeSize, icon, key ->
                // Decorative glass only, never on a privacy disclosure or text surface.
                ru.dikora.app.ui.theme.DalveterGlassChrome(
                    modifier = Modifier.size(badgeSize).testTag(tag),
                    shape = if (premium && appearance.basePalette != ru.dikora.app.data.appearance.AppearanceBasePalette.PEARL)
                        RoundedCornerShape(16.dp) else CircleShape,
                    containerColor = colors.primaryContainer,
                    contentColor = colors.onPrimaryContainer,
                    outlineColor = colors.primary.copy(alpha = 0.20f),
                    effectsEnabled = true,
                    depth = ru.dikora.app.ui.theme.DalveterGlassDepth.BADGE,
                    backdropColor = rowBacking,
                    glassMode = finish,
                    intensity = appearance.glassIntensity,
                    softDecorativeRim = premium,
                ) {
                    val tint = androidx.compose.material3.LocalContentColor.current
                    val glyphModifier = Modifier.align(Alignment.Center)
                        .size(if (premium) { if (badgeSize == heroBadgeSize) 28.dp else 26.dp }
                            else if (badgeSize == 48.dp) 26.dp else DikoraTokens.iconMedium)
                    if (key != null) DalveterStyledIcon(key = key, contentDescription = null,
                        modifier = glyphModifier, tint = tint)
                    else Icon(icon, contentDescription = null, modifier = glyphModifier, tint = tint)
                }
            }
        val profileShortcut: @Composable (String, String, String, androidx.compose.ui.graphics.vector.ImageVector, () -> Unit) -> Unit =
            { tag, title, subtitle, icon, onClick ->
                Card(
                    onClick = onClick,
                    modifier = Modifier.fillMaxWidth().heightIn(min = controlHeight).testTag("profile-row-$tag"),
                    shape = rowShape,
                    colors = CardDefaults.cardColors(containerColor = rowBacking, contentColor = colors.onSurface),
                    border = BorderStroke(1.dp, if (premium) softRim else colors.outline),
                    elevation = CardDefaults.cardElevation(defaultElevation = panelDepth),
                ) {
                    if (narrowLargeText) {
                        // The icon and arrow are decorative; retain the full clickable card and
                        // give long Cyrillic words the available width instead of shrinking text.
                        Column(Modifier.fillMaxWidth().padding(rowPadding),
                            verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceTight)) {
                            if (premium) {
                                ProfilePremiumCompleteText(title, MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), colors.onSurface)
                                ProfilePremiumCompleteText(subtitle, bodyStyle, colors.onSurfaceVariant)
                            } else {
                                ProfilePremiumCompleteText(title, MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), colors.onSurface)
                                ProfilePremiumCompleteText(subtitle, MaterialTheme.typography.bodySmall, colors.onSurfaceVariant)
                            }
                        }
                    } else {
                        // Explicit opaque row backing makes the decorative glass backdrop known.
                        Row(
                            Modifier.fillMaxWidth().background(rowBacking).padding(rowPadding),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val key = when (icon) {
                                Icons.Rounded.Person -> DalveterIconKey.PROFILE
                                Icons.Rounded.Settings -> DalveterIconKey.SETTINGS
                                Icons.Rounded.Security -> DalveterIconKey.SAFETY
                                Icons.Rounded.CloudOff -> DalveterIconKey.OFFLINE
                                Icons.AutoMirrored.Rounded.MenuBook -> DalveterIconKey.BOOK
                                else -> null
                            }
                            profileBadge("profile-row-badge-$tag", rowBadgeSize, icon, key)
                            Column(
                                Modifier.padding(start = if (compactDensity) 8.dp else 12.dp).weight(1f),
                                verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceTight),
                            ) {
                                if (premium) {
                                    ProfilePremiumCompleteText(title, MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), colors.onSurface)
                                    ProfilePremiumCompleteText(subtitle, bodyStyle, colors.onSurfaceVariant)
                                } else {
                                    ProfilePremiumCompleteText(title, MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), colors.onSurface)
                                    ProfilePremiumCompleteText(subtitle, MaterialTheme.typography.bodySmall, colors.onSurfaceVariant)
                                }
                            }
                            // Both alignment anchors match; the row still owns every click.
                            Box(Modifier.size(rowBadgeSize), contentAlignment = Alignment.Center) {
                                ru.dikora.app.ui.theme.DikoraForwardChevron(
                                    modifier = Modifier.testTag("profile-row-chevron-$tag"),
                                    tint = if (premium) colors.primary else colors.onSurfaceVariant,
                                    backdropColor = rowBacking,
                                )
                            }
                        }
                    }
                }
            }
        Column(
            Modifier.widthIn(max = 640.dp).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = DikoraTokens.pageGutter, vertical = DikoraTokens.spaceSmall),
            verticalArrangement = Arrangement.spacedBy(if (premium && compactDensity) 6.dp else DikoraTokens.spaceSmall)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth().testTag("profile-hero"),
                shape = heroShape,
                colors = CardDefaults.cardColors(containerColor = rowBacking, contentColor = colors.onSurface),
                border = if (v2 == null) BorderStroke(1.dp, if (premium) softRim else colors.outlineVariant) else null,
                elevation = CardDefaults.cardElevation(defaultElevation = panelDepth),
            ) {
                Row(
                    Modifier.fillMaxWidth().then(if (v2 == null) Modifier.background(rowBacking)
                        else Modifier.dalveterV2PanelChrome(v2, heroShape)).padding(rowPadding),
                    horizontalArrangement = Arrangement.spacedBy(if (compactDensity) 12.dp else DikoraTokens.spaceMedium),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!narrowLargeText) {
                        profileBadge("profile-hero-badge", heroBadgeSize, Icons.Rounded.Person, DalveterIconKey.PROFILE)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceTight)) {
                        if (premium) {
                            ProfilePremiumCompleteText("Профиль", MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                colors.onSurface, Modifier.semantics { heading() })
                            ProfilePremiumCompleteText("Личные данные, настройки и резервные копии", bodyStyle, colors.onSurfaceVariant)
                        } else {
                            ProfilePremiumCompleteText("Профиль", MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                colors.onSurface, Modifier.semantics { heading() })
                            ProfilePremiumCompleteText("Личные данные, настройки и резервные копии",
                                MaterialTheme.typography.bodyMedium, colors.onSurfaceVariant)
                        }
                    }
                    if (v2 != null) ProfileCenterV2Decoration("profile", appearance, colors)
                }
            }
            SectionHeading("Личный кабинет")
            profileShortcut("account", "Мой профиль", "Имя, фото, интересы и видимость", Icons.Rounded.Person, onOpenCommunity)

            regionField()

            SectionHeading("Внешний вид")
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = rowShape,
                colors = CardDefaults.cardColors(containerColor = rowBacking, contentColor = colors.onSurface),
                border = BorderStroke(1.dp, if (premium) softRim else colors.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = panelDepth),
            ) {
                Row(
                    Modifier.fillMaxWidth().background(rowBacking)
                        .heightIn(min = controlHeight)
                        .toggleable(value = darkTheme, role = Role.Switch, onValueChange = onDarkThemeChange)
                        .testTag("profile-theme-toggle")
                        .padding(rowPadding),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!narrowLargeText) {
                        profileBadge("profile-theme-badge", rowBadgeSize,
                            if (darkTheme) Icons.Rounded.DarkMode else Icons.Rounded.LightMode, null)
                    }
                    Column(Modifier.padding(horizontal = DikoraTokens.spaceSmall).weight(1f)) {
                        if (premium) {
                            ProfilePremiumCompleteText("Тёмная тема", MaterialTheme.typography.titleMedium, colors.onSurface)
                            ProfilePremiumCompleteText(if (darkTheme) "Включена" else "Выключена", bodyStyle, colors.onSurfaceVariant)
                        } else {
                            Text("Тёмная тема", style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (darkTheme) "Включена" else "Выключена",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(checked = darkTheme, onCheckedChange = null)
                }
            }
            onOpenAppearance?.let { open ->
                profileShortcut("appearance", "Оформление", "Цвета, стекло, формы, значки, плотность и анимации", Icons.Rounded.Settings, open)
            }
            SectionHeading("Конфиденциальность")
            profileShortcut("data-access", "Данные и доступ", "Хранение, разрешения и сетевые запросы", Icons.Rounded.Security) { showDataNotice = true }
            profileShortcut("control", "Центр управления", "Приватность и диагностика хранилищ", Icons.Rounded.Settings, onOpenControlCenter)

            SectionHeading("Данные и офлайн")
            profileShortcut("offline", "Офлайн-центр", "Доступность модулей, данные и фотографии", Icons.Rounded.CloudOff, onOpenOfflineCenter)
            profileShortcut("backup", "Резервное копирование", "Создать или проверить архив", Icons.Rounded.CloudUpload, onOpenBackupCenter)
            if (premium) ProfilePremiumCompleteText("Доступность функций без сети и состояние локальных данных можно проверить в офлайн-центре. Архив помогает сохранить копию данных.", bodyStyle, colors.onSurfaceVariant)
            else Text("Доступность функций без сети и состояние локальных данных можно проверить в офлайн-центре. Архив помогает сохранить копию данных.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            SectionHeading("О приложении")
            profileShortcut("licenses", "Лицензии и авторство", "Шрифты, графика и открытые компоненты", Icons.AutoMirrored.Rounded.MenuBook) { showLicenses = true }
            val versionContent: @Composable () -> Unit = {
                Row(Modifier.fillMaxWidth().padding(if (premium) rowPadding else DikoraTokens.spaceMedium), verticalAlignment = Alignment.CenterVertically) {
                    DikoraNatureMark(Modifier.size(44.dp), MaterialTheme.colorScheme.primary)
                    Column(Modifier.padding(start = DikoraTokens.spaceSmall).weight(1f)) {
                        if (premium) {
                            ProfilePremiumCompleteText("DALVETER", MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), colors.onSurface)
                            ProfilePremiumCompleteText("Версия " + ru.dikora.app.BuildConfig.VERSION_NAME, bodyStyle, colors.onSurfaceVariant)
                        } else {
                            Text("DALVETER", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Версия " + ru.dikora.app.BuildConfig.VERSION_NAME, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            if (premium) Card(modifier = Modifier.fillMaxWidth(), shape = rowShape,
                colors = CardDefaults.cardColors(containerColor = rowBacking, contentColor = colors.onSurface),
                border = BorderStroke(1.dp, softRim), elevation = CardDefaults.cardElevation(defaultElevation = panelDepth)) {
                versionContent()
            } else DikoraCard { versionContent() }
        }
    }
}

/** Swiss reference is a visual grammar, not a new account or invented activity
 * route. The existing profile callbacks, privacy/license dialogs and region
 * field are all still owned by ProfileScreen. No account photo or data inferred. */
@Composable
private fun SwissProfilePresentation(
    darkTheme:Boolean, onDarkThemeChange:(Boolean)->Unit, onOpenCommunity:()->Unit,
    onOpenControlCenter:()->Unit,onOpenOfflineCenter:()->Unit,onOpenBackupCenter:()->Unit,
    regionField:@Composable ()->Unit,onOpenAppearance:(()->Unit)?,
    onDataNotice:()->Unit,onLicenses:()->Unit,
) {
    val colors=MaterialTheme.colorScheme
    val tokens=ru.dikora.app.ui.theme.resolveDalveterSwissPresentation(colors,LocalDalveterAppearanceSettings.current)
    val font=androidx.compose.ui.platform.LocalDensity.current.fontScale
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().background(tokens.canvas),
        contentAlignment=Alignment.TopCenter) {
        val large=maxWidth<340.dp || font>1.15f
        val bodyStyle=MaterialTheme.typography.bodyMedium.copy(fontSize=12.sp,lineHeight=16.sp,letterSpacing=0.sp)
        val titleStyle=MaterialTheme.typography.titleMedium.copy(fontSize=16.sp,lineHeight=21.sp,fontWeight=FontWeight.Bold,
            letterSpacing=0.sp)
        Column(Modifier.widthIn(max=640.dp).fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal=18.dp,vertical=8.dp).testTag("profile-swiss"),
            verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Column(Modifier.fillMaxWidth().testTag("profile-hero"),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                ProfilePremiumCompleteText("Профиль",MaterialTheme.typography.headlineLarge.copy(
                    fontSize=if(large)24.sp else 31.sp,lineHeight=if(large)30.sp else 36.sp,
                    fontWeight=FontWeight.Black,letterSpacing=if(large)0.sp else (-1).sp),
                    tokens.ink,Modifier.semantics { heading() })
                ProfilePremiumCompleteText("Личные данные, настройки и резервные копии",bodyStyle,tokens.mutedInk)
            }
            // Original entry opens actual personal settings. Generic profile icon
            // deliberately cannot imply an avatar is present.
            Card(onClick=onOpenCommunity,
                modifier=Modifier.fillMaxWidth().heightIn(min=if(large)80.dp else 120.dp).testTag("profile-row-account").semantics { role = Role.Button },
                shape=androidx.compose.ui.graphics.RectangleShape,
                colors=CardDefaults.cardColors(containerColor=colors.surfaceContainerHigh,contentColor=tokens.ink),
                elevation=CardDefaults.cardElevation(defaultElevation=0.dp)) {
                Row(Modifier.fillMaxWidth().heightIn(min=if(large)80.dp else 120.dp)
                    .padding(14.dp),verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                    if(!large) Box(Modifier.size(68.dp).background(tokens.panel,CircleShape)
                        .testTag("profile-swiss-account-avatar"),contentAlignment=Alignment.Center) {
                        DalveterStyledIcon(DalveterIconKey.PROFILE,contentDescription=null,
                            modifier=Modifier.size(36.dp),tint=tokens.iconInk)
                    }
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                        ProfilePremiumCompleteText("Мой профиль",titleStyle.copy(fontSize=if(large)16.sp else 24.sp,
                            lineHeight=if(large)21.sp else 30.sp),tokens.ink)
                        ProfilePremiumCompleteText("Имя, фото, интересы и видимость",bodyStyle,tokens.mutedInk)
                    }
                    if(!large) DalveterAssetIcon(resource=R.drawable.dv_action_edit,contentDescription=null,
                        modifier=Modifier.size(24.dp).testTag("profile-row-chevron-account"),tint=tokens.accentText)
                }
            }
            regionField()
            SwissProfileSectionHeading("Внешний вид",tokens)
            Row(Modifier.fillMaxWidth().background(tokens.panel).heightIn(min=if(large)80.dp else 64.dp)
                .toggleable(value=darkTheme,role=Role.Switch,onValueChange=onDarkThemeChange)
                .testTag("profile-theme-toggle").padding(horizontal=6.dp,vertical=8.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                if(!large) Icon(if(darkTheme)Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                    contentDescription=null,modifier=Modifier.size(26.dp),tint=tokens.iconInk)
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
                    ProfilePremiumCompleteText("Тёмная тема",titleStyle,tokens.ink)
                    ProfilePremiumCompleteText(if(darkTheme)"Включена" else "Выключена",bodyStyle,tokens.mutedInk)
                }
                Switch(checked=darkTheme,onCheckedChange=null)
            }
            onOpenAppearance?.let { SwissProfileRow("appearance","Оформление",
                "Цвета, стекло, формы, значки, плотность и анимации",Icons.Rounded.Settings,DalveterIconKey.SETTINGS,
                tokens,titleStyle,bodyStyle,large,it) }
            SwissProfileSectionHeading(if(large)"Приватность" else "Конфиденциальность",tokens)
            SwissProfileRow("data-access","Данные и доступ","Хранение, разрешения и сетевые запросы",Icons.Rounded.Security,
                DalveterIconKey.SAFETY,tokens,titleStyle,bodyStyle,large,onDataNotice)
            SwissProfileRow("control","Центр управления","Приватность и диагностика хранилищ",Icons.Rounded.Settings,
                DalveterIconKey.SETTINGS,tokens,titleStyle,bodyStyle,large,onOpenControlCenter)
            SwissProfileSectionHeading("Данные и офлайн",tokens)
            SwissProfileRow("offline","Офлайн-центр","Доступность модулей, данные и фотографии",Icons.Rounded.CloudOff,
                DalveterIconKey.OFFLINE,tokens,titleStyle,bodyStyle,large,onOpenOfflineCenter)
            SwissProfileRow("backup","Резервное копирование","Создать или проверить архив",Icons.Rounded.CloudUpload,
                null,tokens,titleStyle,bodyStyle,large,onOpenBackupCenter)
            ProfilePremiumCompleteText("Доступность функций без сети и состояние локальных данных можно проверить в офлайн-центре. Архив помогает сохранить копию данных.",bodyStyle,tokens.mutedInk)
            SwissProfileSectionHeading("О приложении",tokens)
            SwissProfileRow("licenses","Лицензии и авторство","Шрифты, графика и открытые компоненты",Icons.AutoMirrored.Rounded.MenuBook,
                DalveterIconKey.BOOK,tokens,titleStyle,bodyStyle,large,onLicenses)
            Row(Modifier.fillMaxWidth().padding(8.dp),verticalAlignment=Alignment.CenterVertically,
                horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                if(!large) DikoraNatureMark(Modifier.size(44.dp),tokens.accent)
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
                    ProfilePremiumCompleteText("DALVETER",titleStyle,tokens.ink)
                    ProfilePremiumCompleteText("Версия "+ru.dikora.app.BuildConfig.VERSION_NAME,bodyStyle,tokens.mutedInk)
                }
            }
        }
    }
}

@Composable
private fun SwissProfileSectionHeading(title:String,tokens:ru.dikora.app.ui.theme.DalveterSwissTokens) {
    ProfilePremiumCompleteText(title,MaterialTheme.typography.titleMedium.copy(fontSize=14.sp,lineHeight=19.sp,
        fontWeight=FontWeight.Bold,letterSpacing=.6.sp),tokens.accentText,Modifier.semantics { heading() })
    Box(Modifier.fillMaxWidth().height(1.dp).background(tokens.hairline))
}

@Composable
private fun SwissProfileRow(tag:String,title:String,subtitle:String,icon:androidx.compose.ui.graphics.vector.ImageVector,
    key:DalveterIconKey?,tokens:ru.dikora.app.ui.theme.DalveterSwissTokens,
    titleStyle:androidx.compose.ui.text.TextStyle,bodyStyle:androidx.compose.ui.text.TextStyle,
    large:Boolean,onClick:()->Unit) {
    Card(onClick=onClick,modifier=Modifier.fillMaxWidth().heightIn(min=if(large)80.dp else 74.dp).testTag("profile-row-$tag").semantics { role = Role.Button },
        shape=androidx.compose.ui.graphics.RectangleShape,
        colors=CardDefaults.cardColors(containerColor=tokens.panel,contentColor=tokens.ink),
        elevation=CardDefaults.cardElevation(defaultElevation=0.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min=if(large)80.dp else 74.dp).padding(horizontal=6.dp,vertical=8.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
            if(!large) {
                if(key!=null)DalveterStyledIcon(key,contentDescription=null,modifier=Modifier.size(26.dp),tint=tokens.iconInk)
                else Icon(icon,contentDescription=null,modifier=Modifier.size(26.dp),tint=tokens.iconInk)
            }
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                ProfilePremiumCompleteText(title,titleStyle,tokens.ink)
                ProfilePremiumCompleteText(subtitle,bodyStyle,tokens.mutedInk)
            }
            if(!large) Icon(Icons.AutoMirrored.Rounded.ArrowForward,contentDescription=null,
                modifier=Modifier.size(24.dp).testTag("profile-row-chevron-$tag"),tint=tokens.accentText)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(tokens.hairline))
    }
}

/** Profile text measures its actual available width and full paragraph height;
 * legacy labels retain their exact prior typography, without squeezing or truncation. */
@Composable
private fun ProfilePremiumCompleteText(
    text: String,
    style: androidx.compose.ui.text.TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
) {
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val measurer = androidx.compose.ui.text.rememberTextMeasurer()
        val widthPx = with(density) { maxWidth.roundToPx() }.coerceAtLeast(1)
        val measured = measurer.measure(androidx.compose.ui.text.AnnotatedString(text), style = style,
            constraints = androidx.compose.ui.unit.Constraints(maxWidth = widthPx))
        val lastBottom = if (measured.lineCount > 0) measured.getLineBottom(measured.lineCount - 1) else 0f
        val minHeightPx = kotlin.math.ceil(maxOf(measured.size.height.toFloat(), measured.multiParagraph.height, lastBottom)).toInt()
        Text(text = text, style = style, color = color,
            modifier = modifier.fillMaxWidth().heightIn(min = with(density) { minHeightPx.toDp() + 2.dp }))
    }
}

@Composable
internal fun ProfileDataNoticeTitle() {
    Text("Данные и доступ", modifier = Modifier.semantics { heading() })
}

@Composable
internal fun ProfileDataNoticeContent() {
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("На устройстве", modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        Text("Дневник, места, снаряжение и планы сохраняются локально. Файлы, которые вы экспортировали, остаются в выбранной папке и после удаления приложения.")
        Text("Геолокация и карта", modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        Text("Для точного положения нужен доступ к геолокации. Разрешение можно отозвать в настройках Android. При просмотре онлайн-карты OpenStreetMap получает IP-адрес и номера тайлов, по которым виден участок карты.")
        Text("Помощник и поиск", modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        Text("В локальном режиме помощник обрабатывает вопросы на устройстве. Уже загруженная модель работает без сети. Её загрузка из приложения обращается к Hugging Face за файлом модели, не передавая переписку.")
        Text("Сетевой поиск отправляет текст запроса внешнему сервису. Если вы разрешили облачные ответы и указали личный API-ключ, помощник может отправить вопрос и ключ в OpenRouter, в том числе в автоматическом режиме. Не вводите личные данные и координаты.")
        Text("Подключение к оборудованию", modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        Text("При включении CONNECT приложение отправляет токен на указанный вами сервер Traccar и получает позиции оборудования. Опрос можно остановить в разделе CONNECT.")
        Text("Передача и резервные копии", modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        Text("Перед отправкой проверьте текст, фотографии и геометки. Доступ к файлу за пределами DALVETER зависит от выбранного приложения и получателя.")
    }
}

@Composable
private fun ScreenHeading(title: String, subtitle: String) {
    DikoraPageHeading(title, subtitle)
}

@Composable
internal fun SectionHeading(title: String, caption: String = "") {
    DikoraSectionHeading(title = title, caption = caption)
}

@Composable
internal fun FeatureRow(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    DikoraClickableCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(DikoraTokens.spaceMedium), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius), contentAlignment = Alignment.Center) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) }
            Column(Modifier.padding(start = 13.dp).weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun EmptyState(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String) {
    DikoraEmptyState(icon = icon, title = title, body = body)
}

@Composable
private fun TripCard(entry: TripEntry) {
    DikoraCard {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius), contentAlignment = Alignment.Center) {
                Icon(if (entry.kind == TripKind.FISHING) Icons.Rounded.Water else Icons.Rounded.Terrain, null, tint = MaterialTheme.colorScheme.primary)
            }
            Column(Modifier.padding(start = 13.dp)) {
                Text(entry.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${entry.kind.label} · ${formatDate(entry.createdAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun FutureFeatureCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String) {
    Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.padding(start = 13.dp).weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Surface(shape = DikoraTokens.subtleRadius, color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)) {
                Text("СКОРО", modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun AddTripDialog(selectedKind: TripKind, saving: Boolean, onDismiss: () -> Unit, onSave: (String, TripKind) -> Unit) {
    var title by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(selectedKind) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новый выезд", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text("Выбери направление и дай записи название.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TripKind.entries.forEach { option ->
                        FilterChip(selected = kind == option, onClick = { kind = option }, enabled = !saving, label = { Text(option.label) })
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, enabled = !saving, label = { Text("Название выезда") }, placeholder = { Text("Например, выходные у озера") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = { if (title.isNotBlank() && !saving) onSave(title.trim(), kind) },
                enabled = title.isNotBlank() && !saving) { Text(if (saving) "Сохранение…" else "Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("Отмена") } }
    )
}

private fun formatDate(millis: Long): String = SimpleDateFormat("d MMM yyyy", Locale("ru")).format(Date(millis))
