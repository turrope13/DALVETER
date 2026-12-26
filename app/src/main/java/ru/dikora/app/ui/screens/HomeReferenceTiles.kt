package ru.dikora.app.ui.screens

import ru.dikora.app.ui.theme.DalveterAssetIcon
import ru.dikora.app.ui.theme.DalveterIconKey
import ru.dikora.app.ui.theme.DalveterStyledIcon
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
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


internal data class HomeModule(
    val title: String,
    val subtitle: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val onClick: () -> Unit,
    val asset: String
)

@Composable
internal fun HomeFeatureTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    asset: String
) {
    Card(
        onClick = onClick,
        modifier = modifier.heightIn(min = 76.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = DikoraPalette.ForestGreen)
    ) {
        Box(Modifier.fillMaxWidth().heightIn(min = 76.dp), contentAlignment = Alignment.BottomStart) {
            if (title == "Карта") HomeDecorativeContours(Modifier.matchParentSize())
            else DikoraAssetImage(asset, null, Modifier.matchParentSize(), shape = RoundedCornerShape(14.dp), maxEdge = 640)
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(DikoraTokens.tileScrimColors)))
            Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val resource = when (title) {
                    "Карта" -> ru.dikora.app.R.drawable.ic_dalveter_map
                    "Знания" -> ru.dikora.app.R.drawable.ic_dalveter_book
                    "Снаряжение" -> ru.dikora.app.R.drawable.ic_dalveter_bag
                    "Планировщик" -> ru.dikora.app.R.drawable.ic_dalveter_calendar
                    "Дневник" -> ru.dikora.app.R.drawable.ic_dalveter_journal
                    else -> null
                }
                if (resource != null) Icon(androidx.compose.ui.res.painterResource(resource), contentDescription = null, modifier = Modifier.size(27.dp), tint = Color.White)
                else Icon(icon, contentDescription = null, modifier = Modifier.size(27.dp), tint = Color.White)
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
                if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color.White)
            }
        }
    }
}

@Composable
internal fun TrailShortcutIcon(iconRes: Int, modifier: Modifier) {
    androidx.compose.foundation.Image(
        painter = androidx.compose.ui.res.painterResource(iconRes),
        contentDescription = null,
        modifier = modifier,
    )
}

@Composable
internal fun HomeShortcut(
    title: String,
    detail: String,
    iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val content = if (emphasized) colors.onPrimaryContainer else colors.onSurface
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = DikoraTokens.controlRadius,
        colors = CardDefaults.cardColors(containerColor = if (emphasized) colors.primaryContainer else colors.surface),
        border = if (emphasized) null else BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            when (iconRes) {
                R.drawable.dv_trail3d_map, R.drawable.dv_trail3d_weather, R.drawable.dv_trail3d_field ->
                    TrailShortcutIcon(iconRes, Modifier.size(36.dp))
                else -> DalveterAssetIcon(iconRes, modifier = Modifier.size(22.dp),
                    tint = if (emphasized) content else colors.primary)
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = content)
                Text(detail, style = MaterialTheme.typography.bodySmall,
                    color = if (emphasized) content else colors.onSurfaceVariant)
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(16.dp), tint = content)
        }
    }
}

@Composable
private fun HomeQuickTile(title: String, iconRes: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Card(onClick = onClick, modifier = modifier.heightIn(min = 80.dp), shape = DikoraTokens.controlRadius,
        colors = CardDefaults.cardColors(containerColor = colors.surface), border = BorderStroke(1.dp, colors.outline)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            DalveterAssetIcon(iconRes, modifier = Modifier.size(24.dp), tint = colors.primary)
            Text(title, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
        }
    }
}

@Composable
internal fun HomeReferenceRecommendation(title: String, detail: String, asset: String, urgent: Boolean = false, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = DikoraTokens.controlRadius,
        colors = CardDefaults.cardColors(containerColor = if (urgent) colors.errorContainer else colors.surface),
        border = BorderStroke(1.dp, if (urgent) colors.error.copy(alpha = 0.4f) else colors.outlineVariant)) {
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().padding(6.dp)) {
            val showImage = ru.dikora.app.ui.theme.showDikoraRecommendationPhoto(maxWidth.value, androidx.compose.ui.platform.LocalDensity.current.fontScale)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            if (showImage) DikoraAssetImage(asset, null, Modifier.size(width = 76.dp, height = 60.dp), shape = RoundedCornerShape(9.dp), maxEdge = 320)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                    color = if (urgent) colors.onErrorContainer else colors.onSurface)
                if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodySmall,
                    color = if (urgent) colors.onErrorContainer else colors.onSurfaceVariant)
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
internal fun HomeReferenceMini(title: String, detail: String, icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit, modifier: Modifier = Modifier, asset: Int? = null) {
    val colors = MaterialTheme.colorScheme
    Card(onClick = onClick, modifier = modifier.heightIn(min = 64.dp), shape = DikoraTokens.controlRadius,
        colors = CardDefaults.cardColors(containerColor = colors.surface), border = BorderStroke(1.dp, colors.outline)) {
        Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (asset != null) ru.dikora.app.ui.theme.DalveterAssetIcon(asset, Modifier.size(24.dp), tint = colors.primary)
            else Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(24.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
internal fun HomeReferencePlace(place: PlaceEntry, repository: PlaceRepository, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Card(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(11.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface), border = BorderStroke(1.dp, colors.outlineVariant)) {
        Column(Modifier.fillMaxWidth().padding(4.dp)) {
            val file = place.photoFileNames.firstOrNull()?.let { runCatching { repository.photoFile(it) }.getOrNull() }
            PlacePhoto(file, Modifier.fillMaxWidth().height(64.dp))
            Column(Modifier.padding(4.dp)) {
                Text(place.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(if (place.isFavorite) "Избранное" else place.category.label, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
internal fun HomeSeasonTile(name: String, description: String, asset: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(onClick = onClick, modifier = modifier.heightIn(min = 88.dp), shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = DikoraPalette.ForestGreen)) {
        Box(Modifier.fillMaxWidth().heightIn(min = 88.dp), contentAlignment = Alignment.BottomStart) {
            DikoraAssetImage("images/dalveter/season_$asset.webp", null, Modifier.matchParentSize(),
                shape = RoundedCornerShape(10.dp), maxEdge = 160)
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(DikoraTokens.tileScrimColors)))
            Column(Modifier.fillMaxWidth().padding(5.dp)) {
                Text(name, style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.Bold)
                Text(description, style = MaterialTheme.typography.bodySmall, color = Color.White)
            }
        }
    }
}

/** Decorative contour illustration, never cartographic or navigational data. */
@Composable
private fun HomeDecorativeContours(modifier: Modifier) {
    androidx.compose.foundation.Canvas(modifier.background(Brush.horizontalGradient(listOf(DikoraScrimTokens.heroForestGradientStart, DikoraScrimTokens.heroForestGradientEnd)))) {
        val w = size.width
        val h = size.height
        repeat(13) { index ->
            val t = index / 12f
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(w * (0.25f + t * 0.9f), -h * 0.05f)
                cubicTo(w * (0.12f + t * 0.72f), h * 0.30f, w * (0.94f + t * 0.18f), h * 0.17f, w * (0.60f + t * 0.45f), h * 0.55f)
                cubicTo(w * (0.32f + t * 0.72f), h * 0.86f, w * (1.0f + t * 0.45f), h * 0.76f, w * (0.8f + t * 0.56f), h * 1.07f)
            }
            drawPath(path, Color.White.copy(alpha = 0.12f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 0.8.dp.toPx()))
        }
    }
}
