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
import android.graphics.Bitmap
import androidx.compose.runtime.produceState
import androidx.compose.runtime.key
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.ui.theme.DikoraAssetBitmapCache
import ru.dikora.app.ui.theme.DalveterV2DecorativeMotif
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


/** Home-only decorative treatment. A card is not itself an action: the existing
 * CTA/shortcuts retain their independent outlines, semantics and touch targets. */
internal data class HomeDashboardChromeTokens(
    val top: Color,
    val center: Color,
    val bottom: Color,
    val rimTop: Color,
    val rimCenter: Color,
    val rimBottom: Color,
)

internal fun homeDashboardChromeTokens(
    colors: androidx.compose.material3.ColorScheme,
    mode: AppearanceGlassMode,
    intensity: Int,
): HomeDashboardChromeTokens {
    val strength = if (mode == AppearanceGlassMode.OFF) 0f else intensity.coerceIn(0, 100) / 100f
    val center = colors.surface
    val bottom = colors.surfaceContainerLow
    fun blend(base: Color, tint: Color, opacity: Float): Color =
        tint.copy(alpha = opacity).compositeOver(base)
    val neutralTop = blend(center, colors.surfaceContainerHigh, 0.28f)
    fun contrast(a: Color, b: Color): Float {
        val x = a.luminance(); val y = b.luminance()
        return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
    }
    val requestedTint = if (mode == AppearanceGlassMode.CLEAR) 0.70f else 0.35f
    val tinted = blend(neutralTop, colors.primaryContainer, requestedTint * strength)
    // The title, status and error ink retain their existing semantic roles. Reject
    // extra tint if the actual top or internal gradient samples lose contrast.
    val bodyInks = listOf(colors.onSurface, colors.onSurfaceVariant, colors.error)
    val top = if (strength > 0f && (0..8).all { stop ->
            val sample = blend(center, tinted, stop / 8f)
            bodyInks.all { contrast(it, sample) >= 4.55f }
        }) tinted else neutralTop
    val rimInk = blend(colors.outlineVariant, colors.primary, strength * 0.50f)
    return HomeDashboardChromeTokens(
        top, center, bottom,
        blend(top, rimInk, 0.18f + strength * 0.12f),
        blend(center, colors.outlineVariant, 0.14f),
        blend(bottom, colors.outlineVariant, 0.24f),
    )
}

/** Existing project art only; no selected location, weather reading or user photo. */
private fun homeV2WallpaperAsset(palette: AppearanceBasePalette): String? = when (palette) {
    AppearanceBasePalette.TAIGA_V2, AppearanceBasePalette.LAKE_V2 -> "visual/bg_taiga_lake_sunrise.webp"
    AppearanceBasePalette.MARBLE_V2 -> "visual/bg_spring_birch_forest.webp"
    AppearanceBasePalette.AURORA_V2 -> "visual/bg_mountain_valley_sunset.webp"
    AppearanceBasePalette.GRAPHITE_V2 -> "visual/bg_overcast_mountain_river.webp"
    AppearanceBasePalette.WOOD_V2 -> "visual/bg_autumn_forest_trail.webp"
    AppearanceBasePalette.STONE_V2 -> "visual/bg_alpine_trail.webp"
    else -> null
}

private fun homeV2CardPhotoAsset(tag: String): String? = when (tag) {
    "weather" -> "images/weather_hero.jpg"
    "outing" -> "images/planner_hero.jpg"
    "community" -> "images/community_hero.jpg"
    else -> null
}

private fun homeV2EffectsEnabled(appearance: AppearanceSettings, fontScale: Float): Boolean =
    homeV2WallpaperAsset(appearance.basePalette) != null &&
        appearance.glassMode != AppearanceGlassMode.OFF && appearance.glassIntensity > 0 &&
        fontScale.isFinite() && fontScale < 1.3f

/** Conservative alpha ceiling: black and white bound every unknown RGB photo pixel.
 * Every foreground stays readable over every sampled actual chrome stop. The
 * layer is optional: no valid contrast margin means no image/no decode. */
private fun homeV2SafeDecorAlpha(requested: Float, surfaces: List<Color>, inks: List<Color>): Float {
    if (surfaces.isEmpty() || inks.isEmpty()) return 0f
    fun contrast(a: Color, b: Color): Float {
        val x = a.luminance(); val y = b.luminance()
        return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
    }
    for (step in (requested.coerceIn(0f, 1f) * 100).toInt() downTo 1) {
        val alpha = step / 100f
        val safe = surfaces.all { surface ->
            listOf(Color.Black, Color.White).all { extreme ->
                val composite = extreme.copy(alpha = alpha).compositeOver(surface)
                inks.all { contrast(it, composite) >= 4.55f }
            }
        }
        if (safe) return alpha
    }
    return 0f
}

/** Asynchronous, bounded actual bitmap only. The existing decoder/cache enforces
 * size/allocation limits; absent or undecodable assets render nothing, not a fake
 * scene. The readiness tag exists only after a real decoded Image is mounted. */
@Composable
private fun HomeV2DecorPhoto(
    assetPath: String,
    maxEdge: Int,
    tag: String,
    modifier: Modifier,
    opacity: Float,
    fadeStart: Color? = null,
) {
    if (opacity <= 0f) return
    val cacheKey = DikoraAssetBitmapCache.key(assetPath, maxEdge)
    key(cacheKey) {
        val context = LocalContext.current
        val cached = remember(cacheKey) { DikoraAssetBitmapCache.get(cacheKey) }
        val bitmap by produceState<Bitmap?>(initialValue = cached, key1 = cacheKey) {
            if (cached == null) value = withContext(Dispatchers.IO) {
                DikoraAssetBitmapCache.prefetch(context, assetPath, maxEdge)
            }
        }
        val image = bitmap ?: return@key
        // The entire photo and its scrim are one alpha-bounded layer.
        Box(modifier.alpha(opacity)) {
            Image(bitmap = remember(image) { image.asImageBitmap() }, contentDescription = null,
                modifier = Modifier.fillMaxSize().testTag(tag), contentScale = ContentScale.Crop)
            if (fadeStart != null) {
                Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
                    0f to fadeStart, 0.42f to fadeStart.copy(alpha = 0.75f), 1f to Color.Transparent
                )))
            }
        }
    }
}

/** Only the primary Home viewport; cards, header and dock remain opaque above it.
 * No decorative layer when legacy, OFF, zero or accessibility font is selected. */
@Composable
internal fun HomeV2Wallpaper(modifier: Modifier = Modifier) {
    val appearance = LocalDalveterAppearanceSettings.current
    val colors = MaterialTheme.colorScheme
    if (!homeV2EffectsEnabled(appearance, LocalDensity.current.fontScale)) return
    val path = homeV2WallpaperAsset(appearance.basePalette) ?: return
    val strength = appearance.glassIntensity.coerceIn(0, 100) / 100f
    val budget = remember(colors, strength) {
        homeV2SafeDecorAlpha(0.18f * strength, listOf(colors.background),
            listOf(colors.onBackground, colors.onSurface, colors.onSurfaceVariant))
    }
    if (budget <= 0f) return
    Box(modifier) {
        HomeV2DecorPhoto(path, 640, "home-v2-wallpaper", Modifier.matchParentSize(), budget)
        // The shared approved motif is static; the Home header/cards are opaque,
        // so visible wallpaper ornaments remain in the otherwise empty gutters.
        DalveterV2DecorativeMotif(Modifier.matchParentSize().testTag("home-v2-motif-${appearance.basePalette.name}"),
            appearance = appearance, colors = colors)
    }
}

/** A quiet right-hand photo as an underlay, never a new column or action. */
@Composable
private fun HomeV2HeaderPhoto(tag: String, chrome: HomeDashboardChromeTokens, modifier: Modifier = Modifier) {
    val appearance = LocalDalveterAppearanceSettings.current
    val colors = MaterialTheme.colorScheme
    if (!homeV2EffectsEnabled(appearance, LocalDensity.current.fontScale)) return
    val path = homeV2CardPhotoAsset(tag) ?: return
    val strength = appearance.glassIntensity.coerceIn(0, 100) / 100f
    val budget = remember(chrome, colors, strength) {
        val stops = listOf(chrome.top, chrome.center, chrome.bottom)
        // Include intermediate vertical gradient colors, not just the endpoints.
        val samples = stops.zipWithNext().flatMap { (a, b) ->
            (0..16).map { step -> androidx.compose.ui.graphics.lerp(a, b, step / 16f) }
        }
        homeV2SafeDecorAlpha(0.72f * strength, samples, listOf(colors.onSurface, colors.onSurfaceVariant))
    }
    if (budget <= 0f) return
    Box(modifier) {
        HomeV2DecorPhoto(path, 320, "home-v2-photo-$tag",
            Modifier.align(Alignment.TopEnd).width(160.dp).height(56.dp).clip(RoundedCornerShape(14.dp)),
            budget, fadeStart = chrome.center)
    }
}

/** Shared actual Home badge renderer; preview callers can explicitly choose the
 * cosmetic mode and palette. Art is decorative, never a click or weather reading. */
@Composable
internal fun HomePremiumBadge(
    iconKey: DalveterIconKey,
    badgeStyle: AppearanceBadgeStyle,
    iconStyle: AppearanceIconStyle,
    colors: ColorScheme,
    modifier: Modifier = Modifier,
) {
    val art = when (iconKey) {
        DalveterIconKey.WEATHER -> R.drawable.dv_premium_home_weather
        DalveterIconKey.NAV_OUTING -> R.drawable.dv_premium_home_outing
        DalveterIconKey.PROFILE -> R.drawable.dv_premium_home_community
        else -> null
    }
    Box(modifier.size(56.dp), contentAlignment = Alignment.Center) {
        if (badgeStyle == AppearanceBadgeStyle.RELIEF && art != null) {
            Image(androidx.compose.ui.res.painterResource(art), contentDescription = null,
                modifier = Modifier.fillMaxSize().testTag("home-relief-art-${iconKey.name}"))
        } else {
            val pair = when (iconKey) {
                DalveterIconKey.WEATHER -> colors.surfaceContainerHigh to colors.primary
                DalveterIconKey.PROFILE -> colors.secondaryContainer to colors.onSecondaryContainer
                else -> colors.primaryContainer to colors.onPrimaryContainer
            }
            Surface(modifier = Modifier.size(52.dp), shape = RoundedCornerShape(18.dp),
                color = pair.first, contentColor = pair.second,
                border = BorderStroke(1.dp, pair.second.copy(alpha = 0.14f)), shadowElevation = 1.dp) {
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(
                    colors.surface.copy(alpha = 0.12f), Color.Transparent,
                ))), contentAlignment = Alignment.Center) {
                    DalveterStyledIcon(key = iconKey, contentDescription = null, modifier = Modifier.size(28.dp),
                        tint = pair.second, style = iconStyle)
                }
            }
        }
    }
}

/** A quiet information strip with no click affordance. Dynamic long/warning text grows. */
@Composable
internal fun HomeDashboardInfoPanel(
    iconKey: DalveterIconKey? = null,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier = Modifier.fillMaxWidth().heightIn(min = 38.dp), shape = RoundedCornerShape(14.dp),
        color = colors.surfaceContainerHigh, contentColor = colors.onSurface) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (iconKey != null) DalveterStyledIcon(iconKey, modifier = Modifier.size(20.dp), tint = colors.primary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp), content = content)
        }
    }
}

/** Supply the real allocated header width to Text, instead of its rounded
 * intrinsic width. Reserve actual measured paragraph/line height without a fixed
 * cap; badges and all larger-font/multiline headers retain natural growth. */
@Composable
private fun HomeDashboardMeasuredTitle(title: String) {
    val style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp,
        lineHeight = 28.sp, letterSpacing = 0.sp, fontWeight = FontWeight.Bold)
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val measurer = androidx.compose.ui.text.rememberTextMeasurer()
        val widthPx = with(density) { maxWidth.roundToPx() }.coerceAtLeast(1)
        val measured = measurer.measure(androidx.compose.ui.text.AnnotatedString(title), style = style,
            constraints = androidx.compose.ui.unit.Constraints(minWidth = widthPx, maxWidth = widthPx))
        val lineBottom = if (measured.lineCount > 0) measured.getLineBottom(measured.lineCount - 1) else 0f
        val heightPx = kotlin.math.ceil(maxOf(measured.size.height.toFloat(), measured.multiParagraph.height,
            lineBottom)).toInt()
        val minimumHeight = with(density) { heightPx.toDp() + 2.dp }
        Text(title, modifier = Modifier.fillMaxWidth().heightIn(min = minimumHeight).semantics { heading() },
            style = style)
    }
}

/** Equal 198dp minimum cards for ordinary content, with natural growth for larger
 * fonts, real user text, or warnings. The CTA and shortcuts alone own actions. */
@Composable
internal fun HomeDashboardBlock(
    tag: String,
    title: String,
    iconKey: DalveterIconKey,
    actionLabel: String,
    onAction: () -> Unit,
    primary: Boolean = false,
    actionEnabled: Boolean = true,
    subtitle: String? = null,
    body: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val appearance = LocalDalveterAppearanceSettings.current
    val compact = appearance.density == AppearanceDensity.COMPACT
    val chrome = remember(colors, appearance.glassMode, appearance.glassIntensity) {
        homeDashboardChromeTokens(colors, appearance.glassMode, appearance.glassIntensity)
    }
    val cardShape = if (appearance.cardShape == AppearanceCardShape.ROUNDED) RoundedCornerShape(32.dp)
        else RoundedCornerShape(26.dp)
    val actionShape = RoundedCornerShape(if (appearance.cardShape == AppearanceCardShape.ROUNDED) 20.dp else 16.dp)
    val actionContainer = if (primary) colors.primary else colors.primaryContainer
    val actionInk = if (primary) colors.onPrimary else colors.onPrimaryContainer
    Card(
        modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth().testTag("home-block-$tag"),
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = colors.surface, contentColor = colors.onSurface),
        border = BorderStroke(1.dp, Brush.verticalGradient(listOf(chrome.rimTop, chrome.rimCenter, chrome.rimBottom))),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(min = 198.dp)
                .background(Brush.verticalGradient(0f to chrome.top, 0.34f to chrome.center, 1f to chrome.bottom))
                .padding(horizontal = 16.dp, vertical = if (compact) 10.dp else 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)) {
                Box(Modifier.fillMaxWidth()) {
                    HomeV2HeaderPhoto(tag, chrome, Modifier.matchParentSize())
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HomePremiumBadge(iconKey, appearance.badgeStyle, LocalAppearanceIconStyle.current, colors,
                            Modifier.testTag("home-expressive-icon-$tag"))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            HomeDashboardMeasuredTitle(title)
                            subtitle?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 17.sp, letterSpacing = 0.sp),
                                    fontWeight = FontWeight.Medium, color = colors.onSurfaceVariant)
                            }
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 4.dp), content = body)
            }
            Button(onClick = onAction,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    .heightIn(min = DikoraTokens.touchTarget).testTag("home-cta-$tag"),
                enabled = actionEnabled, shape = actionShape,
                colors = ButtonDefaults.buttonColors(containerColor = actionContainer, contentColor = actionInk),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Spacer(Modifier.size(ru.dikora.app.ui.theme.DikoraForwardChevronBadgeSize))
                    Text(actionLabel, modifier = Modifier.weight(1f), textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    ru.dikora.app.ui.theme.DikoraForwardChevron(
                        modifier = Modifier.testTag("home-forward-chevron-$tag"),
                        backdropColor = if (actionEnabled) actionContainer else null,
                    )
                }
            }
        }
    }
}

@Composable
internal fun HomeDashboardShortcut(
    label: String,
    tag: String,
    iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier,
    stacked: Boolean,
    iconKey: DalveterIconKey? = null,
) {
    val appearance = LocalDalveterAppearanceSettings.current
    val compact = appearance.density == AppearanceDensity.COMPACT
    val shortcutShape = RoundedCornerShape(if (appearance.cardShape == AppearanceCardShape.ROUNDED) 20.dp else 16.dp)
    val drawIcon: @Composable (Modifier) -> Unit = { iconModifier ->
        HomeDashboardShortcutGlyph(iconRes, iconKey, iconModifier.testTag("home-outing-shortcut-icon-$tag"))
    }
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = DikoraTokens.touchTarget).testTag("home-outing-shortcut-$tag"),
        shape = shortcutShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        if (stacked) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = if (compact) 8.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                drawIcon(Modifier.size(22.dp))
                Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = if (compact) 4.dp else 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                drawIcon(Modifier.size(20.dp))
                Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
            }
        }
    }
}

/** Keep the existing caller-supplied outline artwork exactly; the optional semantic key
 * selects alternate rounded artwork only. This avoids replacing Plan's original checklist. */
@Composable
internal fun HomeDashboardShortcutGlyph(
    iconRes: Int,
    iconKey: DalveterIconKey?,
    modifier: Modifier = Modifier,
) {
    if (iconKey != null && LocalAppearanceIconStyle.current == AppearanceIconStyle.ROUNDED) {
        DalveterStyledIcon(key = iconKey, contentDescription = null,
            tint = MaterialTheme.colorScheme.primary, modifier = modifier)
    } else {
        Icon(androidx.compose.ui.res.painterResource(iconRes), contentDescription = null,
            tint = MaterialTheme.colorScheme.primary, modifier = modifier)
    }
}

private fun greetingForNow(): String = when (java.time.LocalTime.now().hour) {
    in 5..11 -> "Доброе утро"
    in 12..17 -> "Добрый день"
    in 18..22 -> "Добрый вечер"
    else -> "Хорошего отдыха"
}

private fun homeStatusLine(openOuting: OutingEntity?, plan: PlannerPlan?): String = when {
    openOuting != null -> "${openOuting.status.label} · ${openOuting.title}"
    plan != null -> "Следующий план: ${plan.title}"
    else -> "Твоё личное пространство для выездов · офлайн"
}

internal fun formatHomeDateRange(startsAt: Long, endsAt: Long = startsAt): String {
    val calStart = Calendar.getInstance().apply { timeInMillis = startsAt }
    val calEnd = Calendar.getInstance().apply { timeInMillis = endsAt }
    val monthNames = arrayOf("янв.", "февр.", "мар.", "апр.", "мая", "июн.", "июл.", "авг.", "сент.", "окт.", "нояб.", "дек.")
    val startMonth = monthNames[calStart.get(Calendar.MONTH)]
    val year = calStart.get(Calendar.YEAR)
    val startDay = calStart.get(Calendar.DAY_OF_MONTH)
    val endDay = calEnd.get(Calendar.DAY_OF_MONTH)
    return if (endsAt <= startsAt || (calStart.get(Calendar.YEAR) == calEnd.get(Calendar.YEAR) && calStart.get(Calendar.DAY_OF_YEAR) == calEnd.get(Calendar.DAY_OF_YEAR))) {
        "$startDay $startMonth $year"
    } else if (year != calEnd.get(Calendar.YEAR)) {
        "$startDay $startMonth $year – $endDay ${monthNames[calEnd.get(Calendar.MONTH)]} ${calEnd.get(Calendar.YEAR)}"
    } else if (calStart.get(Calendar.MONTH) == calEnd.get(Calendar.MONTH)) {
        "$startDay–$endDay $startMonth $year"
    } else {
        val endMonth = monthNames[calEnd.get(Calendar.MONTH)]
        "$startDay $startMonth – $endDay $endMonth $year"
    }
}

@Composable
private fun HomeOutingCard(outing: OutingEntity, placeName: String?, onClick: () -> Unit, onOpenPlace: (() -> Unit)?) {
    Card(onClick = onClick, shape = DikoraTokens.cardRadiusLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f)) {
                    Icon(if (outing.status == OutingStatus.ACTIVE) Icons.Rounded.Explore else Icons.Rounded.History, contentDescription = null, modifier = Modifier.padding(9.dp).size(20.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Spacer(Modifier.width(8.dp))
                StatusBadge(
                    text = "${outing.status.label.uppercase(Locale("ru"))} · ${outing.kind.label}",
                    containerColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.14f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Text(outing.title, modifier = Modifier.padding(top = 12.dp), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("${formatHomeDate(outing.startedAt)} · ${placeName ?: "Место не указано"}", modifier = Modifier.padding(top = 5.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Открыть JOURNAL  →", modifier = Modifier.weight(1f).padding(top = 12.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold)
                if (onOpenPlace != null) {
                    TextButton(onClick = onOpenPlace) { Text("Место") }
                }
            }
        }
    }
}

@Composable
private fun HomePlannerShortcutCard(plan: PlannerPlan, subtitle: String, onClick: () -> Unit) {
    Card(onClick = onClick, shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius),
                contentAlignment = Alignment.Center
            ) {
                DalveterAssetIcon(R.drawable.dv_action_calendar, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.padding(start = 10.dp).weight(1f)) {
                Text(plan.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("$subtitle · ${plan.type.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun HomeGearKitShortcutCard(name: String, availableItemCount: Int, onClick: () -> Unit) {
    DikoraClickableCard(onClick = onClick, modifier = Modifier.padding(top = 6.dp)) {
        Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
            DalveterAssetIcon(R.drawable.dv_outdoor_gear_backpack, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.padding(start = 11.dp).weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Комплект GEAR · $availableItemCount доступных предметов по текущему каталогу", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Открыть комплект", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun HomePlanCard(plan: PlannerPlan, placeName: String?, gearCount: Int, preparationLabel: String?, onClick: () -> Unit) {
    DikoraClickableCard(onClick = onClick) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusBadge(
                    text = "${plan.type.label} · ${plan.status.label}",
                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    contentColor = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    formatHomeDate(plan.startsAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(plan.title, modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(placeName, preparationLabel, if (gearCount > 0) "$gearCount предметов в выбранных комплектах" else null).joinToString(" · ").ifBlank { "Открой план: детали, чек-лист и комплект" }, modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Открыть план и комплект  →", modifier = Modifier.padding(top = 10.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun HomeSafetyCard(plan: SafetyPlan, pendingChecklistItems: Int?, onClick: () -> Unit) {
    DikoraClickableCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius),
                contentAlignment = Alignment.Center
            ) {
                DalveterAssetIcon(R.drawable.dv_outdoor_first_aid_kit, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            }
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusBadge(text = "${plan.status.label} · ${plan.type.label}")
                }
                Text(plan.title, modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    plan.returnAt?.let { "Контрольное возвращение: ${formatSafetyReturnAt(it)}${if (it < System.currentTimeMillis()) " · время прошло" else ""}" }
                        ?: "Контрольное время возвращения не указано",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                pendingChecklistItems?.let { count -> Text("Невыполненных пунктов чек-листов: $count", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Text("Локальное напоминание · GPS-контроль не выполняется", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun HomeWeatherObservationCard(
    observation: WeatherObservation,
    places: Map<String, PlaceEntry>,
    onClick: () -> Unit
) {
    val location = observation.mapPlaceId?.let(places::get)?.name
        ?: observation.locationName.ifBlank { "Место не указано" }
    val measurements = listOfNotNull(
        observation.temperatureC?.let { "${formatHomeNumber(it)} °C" },
        observation.windSpeedMps?.let { "ветер ${formatHomeNumber(it)} м/с" },
        observation.precipitationMm?.let { "осадки ${formatHomeNumber(it)} мм" },
        observation.pressureHpa?.let { "${formatHomeNumber(it)} гПа" }
    ).joinToString(" · ").ifBlank { "Показатели не заполнены" }
    DikoraClickableCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius),
                contentAlignment = Alignment.Center
            ) {
                DalveterAssetIcon(R.drawable.dv_weather_metric_cloud_cover, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            }
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text("Последнее сохранённое наблюдение", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text("$location · ${formatHomeDate(observation.observedAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(measurements, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                Text("Ручная запись · не текущий прогноз", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun HomeSavedForecastCard(forecast: WeatherForecast, locationName: String?, onClick: () -> Unit) {
    val point = forecast.current
    val measurements = listOfNotNull(
        point?.temperatureC?.let { "${formatHomeNumber(it)} °C" },
        point?.windSpeedMps?.let { "ветер ${formatHomeNumber(it)} м/с" },
        point?.precipitationMm?.let { "осадки ${formatHomeNumber(it)} мм" }
    ).joinToString(" · ").ifBlank { "В сохранённом прогнозе нет текущих показателей" }
    DikoraClickableCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius),
                contentAlignment = Alignment.Center
            ) {
                DalveterAssetIcon(R.drawable.dv_weather_metric_cloud_cover, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            }
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text("Сохранённый прогноз погоды", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text("${locationName ?: "Точка прогноза"} · получен ${formatHomeDate(forecast.fetchedAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(measurements, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                Text("Локальная копия · не автообновление", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun HomeForecastUnavailableCard(onClick: () -> Unit) {
    DikoraClickableCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(26.dp))
            Column(Modifier.padding(start = 12.dp)) {
                Text("Нет доступных сохранённых данных", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text("Открой погодный дневник для проверки источника и записей.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

internal fun formatHomeNumber(value: Double): String = String.format(Locale.ROOT, "%.1f", value).trimEnd('0').trimEnd('.')

private fun formatSafetyReturnAt(timestamp: Long): String = SimpleDateFormat("d MMM yyyy · HH:mm", Locale("ru")).format(Date(timestamp))

@Composable
private fun HomeEmptyAction(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String, actionLabel: String, onClick: () -> Unit) {
    Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(title, modifier = Modifier.padding(start = 10.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Text(body, modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onClick, modifier = Modifier.align(Alignment.End)) { Text(actionLabel) }
        }
    }
}

@Composable
private fun HomeQuietEmpty(message: String) {
    Text(message, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun HomeQuickAction(modifier: Modifier, title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    DikoraClickableCard(onClick = onClick, modifier = modifier) {
        Row(Modifier.fillMaxWidth().heightIn(min = 76.dp).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(42.dp)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.padding(start = 10.dp).weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun HomeOutingRow(outing: OutingEntity, onClick: () -> Unit) {
    DikoraClickableCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius),
                contentAlignment = Alignment.Center
            ) {
                Icon(if (outing.kind == OutingKind.FISHING) Icons.Rounded.Water else Icons.Rounded.Terrain, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.padding(start = 11.dp).weight(1f)) {
                Text(outing.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${outing.kind.label} · ${formatHomeDate(outing.startedAt)} · ${outing.status.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Открыть запись", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun HomePlaceRow(place: PlaceEntry, subtitle: String, onClick: () -> Unit) {
    DikoraClickableCard(onClick = onClick, modifier = Modifier.padding(top = 6.dp)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Place, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.padding(start = 10.dp).weight(1f)) {
                Text(place.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${place.category.label} · $subtitle", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Открыть место", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
internal fun HomeSummaryCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String, action: String, onClick: () -> Unit) {
    DikoraClickableCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            }
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = action, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun HomeStatsCard(
    completed: Int,
    places: Int?,
    gearItems: Int?,
    gearKits: Int?,
    plans: Int?,
    knowledgeMaterials: Int?,
    outings: List<OutingEntity>
) {
    DikoraCard {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                HomeMetric("${outings.size}", "выездов", Modifier.weight(1f))
                places?.let { HomeMetric("$it", "мест", Modifier.weight(1f)) }
                if (gearItems != null && gearKits != null) HomeMetric("$gearItems / $gearKits", "предметов / комплектов", Modifier.weight(1.3f))
            }
            if (plans != null || knowledgeMaterials != null) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    plans?.let { HomeMetric("$it", "планов", Modifier.weight(1f)) }
                    knowledgeMaterials?.let { HomeMetric("$it", "материалов", Modifier.weight(1f)) }
                }
            }
            Text("Завершено выездов: $completed", modifier = Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (outings.isNotEmpty()) {
                Text("ВЫЕЗДЫ ПО ТИПАМ", modifier = Modifier.padding(top = 15.dp, bottom = 6.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                OutingKind.entries.forEach { kind ->
                    val count = outings.count { it.kind == kind }
                    if (count > 0) Text("${kind.label}  ·  $count", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("Последнее изменение: ${formatHomeDate(outings.maxOf(OutingEntity::updatedAt))}", modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun HomeMetric(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

internal fun formatHomeDate(timestamp: Long): String = SimpleDateFormat("d MMM · HH:mm", Locale("ru")).format(Date(timestamp))
internal fun formatHomeObservationDate(timestamp: Long): String = SimpleDateFormat("d MMM yyyy · HH:mm", Locale("ru")).format(Date(timestamp))

internal fun pluralRu(value: Int, one: String, few: String, many: String): String {
    val lastTwo = value % 100
    val last = value % 10
    return when {
        lastTwo in 11..14 -> many
        last == 1 -> one
        last in 2..4 -> few
        else -> many
    }
}
