package ru.dikora.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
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
import ru.dikora.app.ui.theme.DalveterEditorialCard
import ru.dikora.app.ui.theme.DalveterElevation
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
    ANIMALS("Животные"), FISH("Рыбы"), GENERAL("Баллистика")
}

/** Authentic 3-D studio icon in a theme-aware dimensional dock well with top accent cue. */
@Composable
private fun ReleaseV102IconBadge(tab: ReleaseV102Tab, selected: Boolean) {
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss
    val shape = RoundedCornerShape(13.dp)
    val front by animateColorAsState(
        targetValue = if (selected) surfaces.accentSoft else surfaces.cardSubtle,
        label = "nav-front",
    )
    val lower by animateColorAsState(
        targetValue = if (selected) lerp(surfaces.accentSoft, tokens.accent, 0.14f) else surfaces.cardSubtle,
        label = "nav-depth",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) tokens.accent else tokens.hairline,
        label = "nav-border",
    )
    val lift by animateDpAsState(targetValue = if (selected) 4.dp else 0.dp, label = "nav-lift")
    val indicatorWidth by animateDpAsState(targetValue = if (selected) 20.dp else 0.dp, label = "nav-indicator")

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
        Box(
            Modifier
                .size(42.dp)
                .shadow(lift, shape)
                .background(Brush.verticalGradient(listOf(front, lower)), shape)
                .border(if (selected) DalveterStroke.active else DalveterStroke.hairline, borderColor, shape),
            contentAlignment = Alignment.Center,
        ) {
            ReleaseV104RenderedIcon(
                name = tab.name.lowercase(java.util.Locale.ROOT),
                modifier = Modifier.size(36.dp).testTag("v104-rendered-icon-" + tab.name),
            )
        }
    }
}

@Composable
private fun ReleaseV102BottomBar(selected: ReleaseV102Tab, onSelect: (ReleaseV102Tab) -> Unit) {
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss
    Surface(
        color = surfaces.dockSurface,
        tonalElevation = 0.dp,
        shadowElevation = DalveterElevation.dock,
    ) {
        Column(Modifier.fillMaxWidth()) {
            HorizontalDivider(color = tokens.hairline, thickness = DalveterStroke.hairline)
            BoxWithConstraints(Modifier.fillMaxWidth().navigationBarsPadding().selectableGroup()) {
                val available = maxWidth
                val density = LocalDensity.current
                val measurer = rememberTextMeasurer()
                val style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, textAlign = TextAlign.Center)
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
                        val equal = available / group.size
                        val equalCells = group.all { required.getValue(it) <= equal }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            group.forEach { item ->
                                BoxWithConstraints(
                                    Modifier
                                        .weight(if (equalCells) 1f else required.getValue(item).value)
                                        .heightIn(min = 72.dp)
                                        .selectable(selected = item == selected, role = Role.Tab, onClick = { onSelect(item) })
                                        .padding(horizontal = 3.dp, vertical = 5.dp)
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
                                        ReleaseV102IconBadge(item, item == selected)
                                        Text(
                                            text = item.label,
                                            modifier = Modifier.fillMaxWidth().heightIn(min = minHeight),
                                            style = labelStyle,
                                            color = if (item == selected) tokens.accentText else tokens.ink,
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

@Composable
private fun ReleaseV102ReferenceBar(selected: ReleaseV102Reference, onSelect: (ReleaseV102Reference) -> Unit) {
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss
    @Composable
    fun Choice(item: ReleaseV102Reference, modifier: Modifier) {
        val active = selected == item
        val bg by animateColorAsState(if (active) tokens.actionFill else Color.Transparent, label = "ref-bg")
        val fg by animateColorAsState(if (active) tokens.actionInk else tokens.ink, label = "ref-fg")
        Surface(
            modifier = modifier
                .heightIn(min = 48.dp)
                .selectable(selected = active, role = Role.Tab, onClick = { onSelect(item) })
                .testTag("release-v102-reference-" + item.name),
            shape = RoundedCornerShape(DalveterRadius.control),
            color = bg,
            contentColor = fg,
            shadowElevation = if (active) DalveterElevation.card else DalveterElevation.flat,
        ) {
            Box(Modifier.padding(horizontal = 8.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                )
            }
        }
    }

    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .selectableGroup(),
    ) {
        val scale = LocalDensity.current.fontScale
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(DalveterRadius.card),
            color = surfaces.cardSubtle,
            border = BorderStroke(DalveterStroke.hairline, tokens.hairline),
        ) {
            if (scale >= 1.5f || maxWidth < 300.dp) {
                Column(Modifier.padding(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ReleaseV102Reference.entries.forEach { Choice(it, Modifier.fillMaxWidth()) }
                }
            } else {
                Row(Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ReleaseV102Reference.entries.forEach { Choice(it, Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** Navigation has no dependency on a server. All leaf screens are supplied by the owning app. */
@Composable
internal fun ReleaseV102Shell(
    homeContent: @Composable (openPreparation: () -> Unit) -> Unit,
    mapContent: @Composable (openGrounds: () -> Unit) -> Unit,
    groundsContent: @Composable (openMap: () -> Unit) -> Unit,
    communityContent: @Composable (goHome: () -> Unit) -> Unit,
    referenceContent: @Composable (ReleaseV102Reference) -> Unit,
    settingsContent: @Composable () -> Unit,
    preparationContent: @Composable (close: () -> Unit) -> Unit,
) {
    var selected by rememberSaveable { mutableStateOf(ReleaseV102Tab.HOME.name) }
    var reference by rememberSaveable { mutableStateOf(ReleaseV102Reference.ANIMALS.name) }
    var grounds by rememberSaveable { mutableStateOf(false) }
    var preparing by rememberSaveable { mutableStateOf(false) }
    val tab = ReleaseV102Tab.entries.firstOrNull { it.name == selected } ?: ReleaseV102Tab.HOME
    val section = ReleaseV102Reference.entries.firstOrNull { it.name == reference } ?: ReleaseV102Reference.ANIMALS
    val holder = rememberSaveableStateHolder()
    fun goHome() {
        selected = ReleaseV102Tab.HOME.name
        grounds = false
        preparing = false
    }
    BackHandler(enabled = tab != ReleaseV102Tab.HOME || preparing || grounds) {
        when {
            preparing -> preparing = false
            grounds -> grounds = false
            else -> goHome()
        }
    }
    Scaffold(
        modifier = Modifier.testTag("release-v102-shell"),
        topBar = {
            if (tab != ReleaseV102Tab.COMMUNITY) ReleaseV103Masthead()
        },
        bottomBar = {
            ReleaseV102BottomBar(tab) { item ->
                if (item != tab) {
                    selected = item.name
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
                        preparationContent { preparing = false }
                    } else holder.SaveableStateProvider("home") { homeContent { preparing = true } }
                    ReleaseV102Tab.MAP -> if (grounds) holder.SaveableStateProvider("grounds") {
                        groundsContent { grounds = false }
                    } else holder.SaveableStateProvider("map") { mapContent { grounds = true } }
                    ReleaseV102Tab.COMMUNITY -> holder.SaveableStateProvider("community") { communityContent { goHome() } }
                    ReleaseV102Tab.SETTINGS -> holder.SaveableStateProvider("settings") { settingsContent() }
                    ReleaseV102Tab.REFERENCE -> Column(Modifier.fillMaxSize()) {
                        ReleaseV102ReferenceBar(section) { reference = it.name }
                        Box(Modifier.fillMaxWidth().weight(1f)) {
                            holder.SaveableStateProvider("reference-" + section.name) { referenceContent(section) }
                        }
                    }
                }
            }
            if (tab == ReleaseV102Tab.COMMUNITY) {
                CurrentPage()
            } else {
                ReleaseV103PageTheme {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { CurrentPage() }
                }
            }
        }
    }
}

@Composable
internal fun ReleaseV102GeneralReference() {
    val surfaces = rememberDalveterSurfaces()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = DalveterSpacing.lg, vertical = DalveterSpacing.md),
        verticalArrangement = Arrangement.spacedBy(DalveterSpacing.md),
    ) {
        Text(
            text = "Баллистика: общие сведения",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
            fontWeight = FontWeight.ExtraBold,
            color = surfaces.swiss.ink,
        )
        DalveterStatusChip(text = "Образовательная справка · без расчётов", accent = true)
        DalveterEditorialCard(elevated = true) {
            Text(
                text = "Физика движения",
                style = MaterialTheme.typography.titleLarge,
                color = surfaces.swiss.ink,
            )
            Text(
                text = "На движение объектов в воздухе влияют гравитация и сопротивление среды.",
                style = MaterialTheme.typography.bodyMedium,
                color = surfaces.swiss.ink,
            )
        }
        DalveterEditorialCard(elevated = true) {
            Text(
                text = "Погодные условия",
                style = MaterialTheme.typography.titleLarge,
                color = surfaces.swiss.ink,
            )
            Text(
                text = "Температура, ветер и давление относятся к общим метеорологическим данным. Актуальный прогноз отображается отдельно на главной, если источник доступен.",
                style = MaterialTheme.typography.bodyMedium,
                color = surfaces.swiss.ink,
            )
        }
        DalveterEditorialCard(accentRailColor = surfaces.swiss.accent) {
            Text(
                text = "Безопасность",
                style = MaterialTheme.typography.titleLarge,
                color = surfaces.swiss.ink,
            )
            Text(
                text = "Соблюдайте правила безопасности, законодательство и инструкции производителя. Раздел не является калькулятором стрельбы.",
                style = MaterialTheme.typography.bodyMedium,
                color = surfaces.swiss.ink,
            )
        }
        DalveterNoticeCard(
            text = "Справочный раздел носит исключительно ознакомительный характер и не содержит прицельных поправок, расчётов стрельбы или подбора снаряжения.",
        )
        Spacer(Modifier.height(DalveterSpacing.sm))
    }
}
