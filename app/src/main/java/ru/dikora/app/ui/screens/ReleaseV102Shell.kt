package ru.dikora.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Settings
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceIconStyle
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.ceil
import ru.dikora.app.data.profile.HomeRegionCatalog
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.DalveterBackAction
import ru.dikora.app.ui.theme.DalveterCategoryStackCard
import ru.dikora.app.ui.theme.DalveterEditorialCard
import ru.dikora.app.ui.theme.DalveterNoticeCard
import ru.dikora.app.ui.theme.DalveterRadius
import ru.dikora.app.ui.theme.DalveterSpacing
import ru.dikora.app.ui.theme.DalveterStatusChip
import ru.dikora.app.ui.theme.DalveterStroke
import ru.dikora.app.ui.theme.rememberDalveterSurfaces

internal enum class ReleaseV102Tab(val label: String) {
    HOME("Главная"), MAP("Карта"), COMMUNITY("Сообщество"), REFERENCE("Справочник"), SETTINGS("Настройки")
}

internal enum class ReleaseV102Reference(val label: String) {
    ANIMALS("Животные"), FISH("Рыбы"), GENERAL("Баллистика"), NATURE("Природа и библиотека")
}

/** V106 clean dimensional dock pill with crisp V106 3D icon and subtle top indicator (no clipped border). */
@Composable
private fun ReleaseV102IconBadge(tab: ReleaseV102Tab, selected: Boolean) {
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss
    val appearance = LocalDalveterAppearanceSettings.current
    val reference = appearance.basePalette in setOf(AppearanceBasePalette.NEUTRAL, AppearanceBasePalette.SWISS) &&
        appearance.iconStyle == AppearanceIconStyle.OUTLINE
    if (reference) {
        val vector = when (tab) {
            ReleaseV102Tab.HOME -> Icons.Outlined.Home
            ReleaseV102Tab.MAP -> Icons.Outlined.Place
            ReleaseV102Tab.COMMUNITY -> Icons.Outlined.People
            ReleaseV102Tab.REFERENCE -> Icons.AutoMirrored.Outlined.MenuBook
            ReleaseV102Tab.SETTINGS -> Icons.Outlined.Settings
        }
        Icon(vector, contentDescription = null, modifier = Modifier.size(26.dp)
            .testTag("v104-rendered-icon-" + tab.name),
            tint = if (selected) tokens.actionInk else tokens.iconInk)
        return
    }
    val shape = RoundedCornerShape(14.dp)
    val pillColor by animateColorAsState(
        targetValue = if (selected) surfaces.accentSoft else Color.Transparent,
        animationSpec = tween(durationMillis = 150),
        label = "nav-pill",
    )
    val indicatorWidth by animateDpAsState(
        targetValue = if (selected) 22.dp else 0.dp,
        animationSpec = tween(durationMillis = 150),
        label = "nav-indicator",
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(
            Modifier
                .width(indicatorWidth)
                .height(2.5.dp)
                .background(if (selected) tokens.accent else Color.Transparent, RoundedCornerShape(2.dp)),
        )
        Surface(
            modifier = Modifier.size(width = 48.dp, height = 38.dp),
            shape = shape,
            color = pillColor,
            border = if (selected) BorderStroke(DalveterStroke.hairline, surfaces.accentBorder) else null,
        ) {
            Box(contentAlignment = Alignment.Center) {
                ReleaseV104RenderedIcon(
                    name = tab.name.lowercase(java.util.Locale.ROOT),
                    modifier = Modifier.size(30.dp).testTag("v104-rendered-icon-" + tab.name),
                )
            }
        }
    }
}

@Composable
private fun ReleaseV102BottomBar(selected: ReleaseV102Tab, enabled: Boolean = true, onSelect: (ReleaseV102Tab) -> Unit) {
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss
    val appearance = LocalDalveterAppearanceSettings.current
    val referenceDock = appearance.basePalette in setOf(AppearanceBasePalette.NEUTRAL, AppearanceBasePalette.SWISS) &&
        appearance.iconStyle == AppearanceIconStyle.OUTLINE
    val dockColor = if (referenceDock && surfaces.isLight) Color(0xFFFAF1E9) else surfaces.dockSurface
    Surface(
        color = dockColor,
        tonalElevation = 0.dp,
        shadowElevation = surfaces.dockShadow,
    ) {
        Column(Modifier.fillMaxWidth()) {
            HorizontalDivider(color = tokens.hairline, thickness = DalveterStroke.hairline)
            BoxWithConstraints(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 4.dp)
                    .selectableGroup(),
            ) {
                val available = maxWidth
                val density = LocalDensity.current
                val measurer = rememberTextMeasurer()
                val style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp,
                    textAlign = TextAlign.Center,
                )
                val required = ReleaseV102Tab.entries.associateWith { tab ->
                    val measured = listOf(FontWeight.Medium, FontWeight.Bold).map { weight ->
                        measurer.measure(
                            AnnotatedString(tab.label),
                            style.copy(fontWeight = weight),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    val px = measured.maxOf { ceil(maxOf(it.size.width.toFloat(), it.multiParagraph.width)).toInt() }
                    maxOf(48.dp, with(density) { px.toDp() } + 8.dp)
                }
                val groups = mutableListOf<MutableList<ReleaseV102Tab>>()
                var used = 0.dp
                for (tab in ReleaseV102Tab.entries) {
                    val need = required.getValue(tab)
                    if (groups.isEmpty() || used + need > available) {
                        groups.add(mutableListOf(tab))
                        used = need
                    } else {
                        groups.last().add(tab)
                        used += need
                    }
                }
                Column(Modifier.fillMaxWidth()) {
                    groups.forEach { group ->
                        val compact = groups.size > 1 && density.fontScale >= 1.5f
                        val equal = available / group.size
                        val equalCells = group.all { required.getValue(it) <= equal }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            group.forEach { item ->
                                BoxWithConstraints(
                                    Modifier
                                        .weight(if (equalCells) 1f else required.getValue(item).value)
                                        .heightIn(min = if (compact) 48.dp else if (referenceDock) 58.dp else 66.dp)
                                        .background(
                                            if (referenceDock && item == selected) tokens.actionFill
                                            else if (compact && item == selected) tokens.accent.copy(alpha = 0.12f)
                                            else Color.Transparent,
                                            RoundedCornerShape(if (referenceDock) 18.dp else 14.dp),
                                        )
                                        .selectable(selected = item == selected, enabled = enabled, role = Role.Tab, onClick = { onSelect(item) })
                                        .padding(horizontal = 2.dp, vertical = 5.dp)
                                        .testTag("release-v102-tab-" + item.name),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val labelStyle = style.copy(
                                        fontWeight = if (item == selected) FontWeight.Bold else FontWeight.Medium,
                                    )
                                    val px = with(density) { maxWidth.roundToPx() }.coerceAtLeast(1)
                                    val measured = measurer.measure(
                                        AnnotatedString(item.label),
                                        labelStyle,
                                        constraints = Constraints(maxWidth = px),
                                    )
                                    val last = if (measured.lineCount > 0) measured.getLineBottom(measured.lineCount - 1) else 0f
                                    val minHeight = with(density) {
                                        ceil(maxOf(measured.size.height.toFloat(), measured.multiParagraph.height, last))
                                            .toInt()
                                            .toDp()
                                    } + 2.dp
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        if (!compact) ReleaseV102IconBadge(item, item == selected)
                                        Text(
                                            text = item.label,
                                            modifier = Modifier.fillMaxWidth().heightIn(min = minHeight),
                                            style = labelStyle,
                                            color = if (referenceDock && item == selected) tokens.actionInk
                                                else if (referenceDock) tokens.ink
                                                else if (item == selected) tokens.accentText else tokens.mutedInk,
                                        )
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

/**
 * V106 Reference Hub — dedicated landing screen for the "Справочник" tab.
 * Displays strictly ONE heading, compact profile region line, and a vertical stack of
 * exactly FOUR full-width proportional cards from top to bottom:
 *   1. Животные
 *   2. Рыбы
 *   3. Баллистика: общая теория и безопасность
 *   4. Природа и библиотека
 * No top horizontal switcher, no auto-opening Animals.
 */
@Composable
internal fun ReleaseV106ReferenceHub(
    profileRegionId: String?,
    onSelect: (ReleaseV102Reference) -> Unit,
) {
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss
    val profileRegion = HomeRegionCatalog.find(profileRegionId)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = DalveterSpacing.screenHorizontal, vertical = DalveterSpacing.md)
            .testTag("release-v106-reference-hub"),
        verticalArrangement = Arrangement.spacedBy(DalveterSpacing.md),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Справочник",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = tokens.ink,
                modifier = Modifier.semantics { heading() },
            )
            Surface(
                shape = RoundedCornerShape(DalveterRadius.chip),
                color = if (profileRegion != null) surfaces.accentSoft else surfaces.cardSubtle,
                border = BorderStroke(
                    DalveterStroke.hairline,
                    if (profileRegion != null) surfaces.accentBorder else tokens.hairline,
                ),
            ) {
                Text(
                    text = profileRegion?.let { "Регион профиля: ${it.name}" }
                        ?: "Регион не выбран · настроить в профиле",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (profileRegion != null) tokens.accentText else tokens.mutedInk,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag("release-v102-profile-region"),
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().testTag("release-v106-reference-stack"),
            verticalArrangement = Arrangement.spacedBy(DalveterSpacing.sm),
        ) {
            DalveterCategoryStackCard(
                title = "Животные",
                subtitle = "Виды, реальные фото и региональные сведения",
                iconAssetPath = v144OutdoorIconPath("animals", LocalDalveterAppearanceSettings.current.basePalette),
                onClick = { onSelect(ReleaseV102Reference.ANIMALS) },
                modifier = Modifier.testTag("release-v102-reference-ANIMALS"),
            )
            DalveterCategoryStackCard(
                title = "Рыбы",
                subtitle = "Пресноводные и морские виды, правила рыбалки",
                iconAssetPath = "$V106_ICON_ASSET_ROOT/fish.webp",
                onClick = { onSelect(ReleaseV102Reference.FISH) },
                modifier = Modifier.testTag("release-v102-reference-FISH"),
            )
            DalveterCategoryStackCard(
                title = "Баллистика: общая теория и безопасность",
                subtitle = "Общая физика, словарь механики и правила безопасности",
                iconAssetPath = "$V106_ICON_ASSET_ROOT/ballistics.webp",
                onClick = { onSelect(ReleaseV102Reference.GENERAL) },
                modifier = Modifier.testTag("release-v102-reference-GENERAL"),
            )
            DalveterCategoryStackCard(
                title = ReleaseV102Reference.NATURE.label,
                subtitle = "Растения, грибы и сезонные наблюдения",
                iconAssetPath = "$V106_ICON_ASSET_ROOT/reference.webp",
                onClick = { onSelect(ReleaseV102Reference.NATURE) },
                modifier = Modifier.testTag("release-v102-reference-NATURE"),
            )
        }

        DalveterNoticeCard(
            text = "Справочник доступен офлайн. Для правовых сведений проверяйте источник и дату; отсутствие данных не означает разрешение.",
        )
        Spacer(Modifier.height(DalveterSpacing.xs))
    }
}

/**
 * V106 Shell — preserves all 5 bottom destinations, removes the top Reference switcher,
 * introduces the vertical 4-card Reference Hub, and preserves per-tab state & back navigation.
 */
@Composable
internal fun ReleaseV102Shell(
    homeContent: @Composable (openPreparation: () -> Unit) -> Unit,
    mapContent: @Composable (openGrounds: () -> Unit, openTools: () -> Unit, openRoutes: () -> Unit) -> Unit,
    routesContent: @Composable (close: () -> Unit) -> Unit,
    groundsContent: @Composable (openMap: () -> Unit) -> Unit,
    communityContent: @Composable (goHome: () -> Unit) -> Unit,
    referenceContent: @Composable (ReleaseV102Reference, onBack: () -> Unit) -> Unit,
    settingsContent: @Composable () -> Unit,
    preparationContent: @Composable (close: () -> Unit) -> Unit,
    profileRegionId: String? = null,
    navigationLock: State<Boolean>? = null,
) {
    var selected by rememberSaveable { mutableStateOf(ReleaseV102Tab.HOME.name) }
    // Null means the user is on the 4-card Reference Hub landing screen (never auto-opens Animals)
    var referenceSection by rememberSaveable { mutableStateOf<String?>(null) }
    var mapTool by rememberSaveable { mutableStateOf<MapToolPage?>(null) }
    var grounds by rememberSaveable { mutableStateOf(false) }
    var routes by rememberSaveable { mutableStateOf(false) }
    var preparing by rememberSaveable { mutableStateOf(false) }
    val tab = ReleaseV102Tab.entries.firstOrNull { it.name == selected } ?: ReleaseV102Tab.HOME
    val activeReference = ReleaseV102Reference.entries.firstOrNull { it.name == referenceSection }
    val holder = rememberSaveableStateHolder()

    fun goHome() {
        if (navigationLock?.value == true) return
        selected = ReleaseV102Tab.HOME.name
        mapTool = null
        grounds = false
        routes = false
        preparing = false
    }

    BackHandler(enabled = tab != ReleaseV102Tab.HOME || preparing) {
        if (navigationLock?.value == true) return@BackHandler
        when {
            preparing && (tab == ReleaseV102Tab.HOME || tab == ReleaseV102Tab.MAP) -> preparing = false
            tab == ReleaseV102Tab.MAP && mapTool != null -> mapTool = mapTool?.parent()
            tab == ReleaseV102Tab.MAP && grounds -> grounds = false
            tab == ReleaseV102Tab.MAP && routes -> routes = false
            tab == ReleaseV102Tab.REFERENCE && activeReference != null -> referenceSection = null
            else -> goHome()
        }
    }

    Scaffold(
        modifier = Modifier.testTag("release-v102-shell"),
        topBar = {
            if (tab != ReleaseV102Tab.COMMUNITY) ReleaseV103Masthead()
        },
        bottomBar = {
            ReleaseV102BottomBar(tab, enabled = navigationLock?.value != true) { item ->
                if (navigationLock?.value == true) return@ReleaseV102BottomBar
                mapTool = null
                routes = false
                if (item == tab) {
                    // Pocket Casts pattern: tapping the active tab resets its inner stack to root
                    when (item) {
                        ReleaseV102Tab.HOME -> preparing = false
                        ReleaseV102Tab.MAP -> { grounds = false; preparing = false }
                        ReleaseV102Tab.REFERENCE -> referenceSection = null
                        else -> Unit
                    }
                } else {
                    selected = item.name
                    if (item == ReleaseV102Tab.REFERENCE) referenceSection = null
                    grounds = false
                    preparing = false
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            @Composable
            fun CurrentPage() {
                when (tab) {
                    ReleaseV102Tab.HOME -> if (preparing) holder.SaveableStateProvider("preparation") {
                        // The content above is already padded by Scaffold. Consume that
                        // padding for descendants that apply IME insets (ordinary diary).
                        Box(Modifier.fillMaxSize().consumeWindowInsets(padding)) {
                            preparationContent { if (navigationLock?.value != true) preparing = false }
                        }
                    } else holder.SaveableStateProvider("home") { homeContent { preparing = true } }
                    ReleaseV102Tab.MAP -> if (preparing) holder.SaveableStateProvider("preparation") {
                        Box(Modifier.fillMaxSize().consumeWindowInsets(padding)) {
                            preparationContent { if (navigationLock?.value != true) preparing = false }
                        }
                    } else if (routes) holder.SaveableStateProvider("routes") {
                        // This Box is already inset by Scaffold's padding above. Tell the route
                        // editor's IME modifier which portion has already been consumed.
                        Box(Modifier.fillMaxSize().consumeWindowInsets(padding)) {
                            routesContent { if (navigationLock?.value != true) routes = false }
                        }
                    } else if (grounds) holder.SaveableStateProvider("grounds") {
                        groundsContent { grounds = false }
                    } else {
                        val page = mapTool
                        if (page != null) {
                            MapFieldTools(page, { mapTool = it }, {
                                if (navigationLock?.value != true) preparing = true
                            })
                        } else holder.SaveableStateProvider("map") {
                            mapContent({ grounds = true }, { mapTool = MapToolPage.MENU },
                                { if (navigationLock?.value != true) routes = true })
                        }
                    }
                    ReleaseV102Tab.COMMUNITY -> holder.SaveableStateProvider("community") { communityContent { goHome() } }
                    ReleaseV102Tab.SETTINGS -> holder.SaveableStateProvider("settings") { settingsContent() }
                    ReleaseV102Tab.REFERENCE -> {
                        if (activeReference == null) {
                            holder.SaveableStateProvider("reference-hub") {
                                ReleaseV106ReferenceHub(
                                    profileRegionId = profileRegionId,
                                    onSelect = { chosen -> referenceSection = chosen.name },
                                )
                            }
                        } else {
                            holder.SaveableStateProvider("reference-" + activeReference.name) {
                                referenceContent(activeReference) { referenceSection = null }
                            }
                        }
                    }
                }
            }
            if (tab == ReleaseV102Tab.COMMUNITY) {
                CurrentPage()
            } else {
                ReleaseV103PageTheme {
                    val appearance = LocalDalveterAppearanceSettings.current
                    val warm = tab != ReleaseV102Tab.HOME && rememberDalveterSurfaces().isLight &&
                        appearance.basePalette in setOf(AppearanceBasePalette.NEUTRAL, AppearanceBasePalette.SWISS)
                    val canvas = if (warm) Color(0xFFFAF1E9) else MaterialTheme.colorScheme.background
                    Box(Modifier.fillMaxSize().background(canvas)) { CurrentPage() }
                }
            }
        }
    }
}

/**
 * General educational physics & safety section (no weapon calculations, aiming tables, or ballistics solver).
 */
@Composable
internal fun ReleaseV102GeneralReference(onBack: (() -> Unit)? = null) {
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = DalveterSpacing.screenHorizontal, vertical = DalveterSpacing.sm)
            .testTag("release-v106-general-reference"),
        verticalArrangement = Arrangement.spacedBy(DalveterSpacing.sm),
    ) {
        if (onBack != null) {
            DalveterBackAction(
                label = "Справочник",
                onClick = onBack,
                modifier = Modifier.testTag("release-v106-reference-back"),
            )
        }
        Text(
            text = "Баллистика: общая теория и безопасность",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
            fontWeight = FontWeight.ExtraBold,
            color = tokens.ink,
        )
        DalveterStatusChip(text = "Общее образование · без расчётов", accent = true)

        val topics = listOf(
            "Физика движения" to "Кинематика описывает изменение положения тела во времени. Скорость характеризует движение, ускорение — изменение скорости.",
            "Силы в природе" to "Тяжесть направлена к Земле. Сопротивление среды возникает при движении тела относительно воздуха или воды.",
            "Атмосфера" to "Температура, давление и влажность характеризуют состояние воздуха. В разделе «Погода» отображаются доступные данные и время их обновления.",
            "Измерения" to "Любое измерение имеет погрешность. Сравнивайте сведения из надёжных источников, обращая внимание на единицы и время наблюдения.",
            "Безопасный выезд" to "Проверьте правила территории, предупреждения об опасной погоде, связь, аптечку и план возвращения. При чрезвычайной ситуации — 112.",
        )
        topics.forEach { (heading, description) ->
            DalveterEditorialCard(elevated = true) {
                Text(
                    text = heading,
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.ink,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.ink,
                )
            }
        }
        DalveterNoticeCard(text = "Общие сведения не заменяют официальные правила безопасности.")
        Spacer(Modifier.height(DalveterSpacing.xs))
    }
}

