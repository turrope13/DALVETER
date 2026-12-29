package ru.dikora.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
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
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.resolveDalveterSwissPresentation

internal enum class ReleaseV102Tab(val label: String) {
    HOME("Главная"), MAP("Карта"), COMMUNITY("Сообщество"), REFERENCE("Справочник"), SETTINGS("Настройки")
}
internal enum class ReleaseV102Reference(val label: String) {
    ANIMALS("Животные"), FISH("Рыбы"), GENERAL("Баллистика")
}

private val ReleaseV102Tab.icon: ImageVector
    get() = when (this) {
        ReleaseV102Tab.HOME -> Icons.Rounded.Home
        ReleaseV102Tab.MAP -> Icons.Rounded.Explore
        ReleaseV102Tab.COMMUNITY -> Icons.Rounded.Person
        ReleaseV102Tab.REFERENCE -> Icons.AutoMirrored.Rounded.MenuBook
        ReleaseV102Tab.SETTINGS -> Icons.Rounded.Settings
    }

/** Native vector badge: shaped depth, tonal highlight, no raster blur, theme-aware. */
@Composable
private fun ReleaseV102IconBadge(icon: ImageVector, selected: Boolean) {
    val colors = MaterialTheme.colorScheme
    val tokens = resolveDalveterSwissPresentation(colors, LocalDalveterAppearanceSettings.current)
    val shape = RoundedCornerShape(12.dp)
    val front by animateColorAsState(if (selected) tokens.actionFill else colors.surface, label = "nav-front")
    val lower by animateColorAsState(if (selected) lerp(tokens.actionFill, tokens.ink, 0.10f)
        else colors.surfaceVariant, label = "nav-depth")
    val ink by animateColorAsState(if (selected) tokens.actionInk else tokens.iconInk, label = "nav-ink")
    val lift by animateDpAsState(if (selected) 6.dp else 3.dp, label = "nav-lift")
    Box(
        Modifier.size(38.dp).shadow(lift, shape)
            .background(Brush.verticalGradient(listOf(front, lower)), shape)
            .border(1.dp, if (selected) tokens.actionInk.copy(alpha = 0.22f) else tokens.hairline, shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(23.dp), tint = ink)
    }
}

@Composable
private fun ReleaseV102BottomBar(selected: ReleaseV102Tab, onSelect: (ReleaseV102Tab) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp, shadowElevation = 5.dp) {
        BoxWithConstraints(Modifier.fillMaxWidth().navigationBarsPadding().selectableGroup()) {
            val available = maxWidth
            val density = LocalDensity.current
            val measurer = rememberTextMeasurer()
            val style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, textAlign = TextAlign.Center)
            val required = ReleaseV102Tab.entries.associateWith { tab ->
                val measured = listOf(FontWeight.Medium, FontWeight.Bold).map { weight ->
                    measurer.measure(AnnotatedString(tab.label), style.copy(fontWeight = weight), maxLines = 1, softWrap = false)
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
                                Modifier.weight(if (equalCells) 1f else required.getValue(item).value)
                                    .heightIn(min = 70.dp)
                                    .selectable(selected = item == selected, role = Role.Tab, onClick = { onSelect(item) })
                                    .padding(horizontal = 3.dp, vertical = 6.dp)
                                    .testTag("release-v102-tab-" + item.name),
                                contentAlignment = Alignment.Center,
                            ) {
                                val labelStyle = style.copy(fontWeight = if (item == selected) FontWeight.Bold else FontWeight.Medium)
                                val px = with(density) { maxWidth.roundToPx() }.coerceAtLeast(1)
                                val measured = measurer.measure(AnnotatedString(item.label), labelStyle, constraints = Constraints(maxWidth = px))
                                val last = if (measured.lineCount > 0) measured.getLineBottom(measured.lineCount - 1) else 0f
                                val minHeight = with(density) { ceil(maxOf(measured.size.height.toFloat(), measured.multiParagraph.height, last)).toInt().toDp() } + 2.dp
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    ReleaseV102IconBadge(item.icon, item == selected)
                                    Text(item.label, modifier = Modifier.fillMaxWidth().heightIn(min = minHeight),
                                        style = labelStyle, color = if (item == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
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
    @Composable fun Choice(item: ReleaseV102Reference, modifier: Modifier) {
        val tokens = resolveDalveterSwissPresentation(MaterialTheme.colorScheme, LocalDalveterAppearanceSettings.current)
        Surface(modifier.heightIn(min = 48.dp)
            .selectable(selected = selected == item, role = Role.Tab, onClick = { onSelect(item) })
            .testTag("release-v102-reference-" + item.name),
            shape = RoundedCornerShape(16.dp),
            color = if (selected == item) tokens.actionFill else tokens.panel,
            contentColor = if (selected == item) tokens.actionInk else tokens.ink,
            border = androidx.compose.foundation.BorderStroke(1.dp, if (selected == item) tokens.actionFill else tokens.hairline),
            shadowElevation = if (selected == item) 2.dp else 0.dp,
        ) {
            Box(Modifier.padding(8.dp), contentAlignment = Alignment.Center) {
                Text(item.label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center,
                    fontWeight = if (selected == item) FontWeight.Bold else FontWeight.Medium)
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).selectableGroup()) {
        val scale = LocalDensity.current.fontScale
        if (scale >= 1.5f || maxWidth < 300.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                ReleaseV102Reference.entries.forEach { Choice(it, Modifier.fillMaxWidth()) }
            }
        } else Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            ReleaseV102Reference.entries.forEach { Choice(it, Modifier.weight(1f)) }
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
    fun goHome() { selected = ReleaseV102Tab.HOME.name; grounds = false; preparing = false }
    BackHandler(enabled = tab != ReleaseV102Tab.HOME || preparing || grounds) {
        when {
            preparing -> preparing = false
            grounds -> grounds = false
            else -> goHome()
        }
    }
    Scaffold(modifier = Modifier.testTag("release-v102-shell"), topBar = {
        if (tab != ReleaseV102Tab.COMMUNITY) ReleaseV103Masthead()
    }, bottomBar = {
        ReleaseV102BottomBar(tab) { item ->
            if (item != tab) { selected = item.name; grounds = false; preparing = false }
        }
    }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            @Composable fun CurrentPage() {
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
            if (tab == ReleaseV102Tab.COMMUNITY) CurrentPage()
            else ReleaseV103PageTheme { CurrentPage() }
        }
    }
}

@Composable
internal fun ReleaseV102GeneralReference() {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Баллистика: общие сведения", style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() }, fontWeight = FontWeight.Bold)
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceVariant) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Физика движения", style = MaterialTheme.typography.titleLarge)
                Text("На движение объектов в воздухе влияют гравитация и сопротивление среды.")
                Text("Погодные условия", style = MaterialTheme.typography.titleLarge)
                Text("Температура, ветер и давление относятся к общим метеорологическим данным. Актуальный прогноз отображается отдельно на главной, если источник доступен.")
            }
        }
        Text("Безопасность", style = MaterialTheme.typography.titleLarge)
        Text("Соблюдайте правила безопасности, законодательство и инструкции производителя. Раздел не является калькулятором стрельбы.")
    }
}
