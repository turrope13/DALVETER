package ru.dikora.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import ru.dikora.app.data.news.MchsNewsAccess
import ru.dikora.app.data.news.MchsNewsState
import ru.dikora.app.data.news.MchsNewsSource
import ru.dikora.app.data.news.MchsNewsStatus
import ru.dikora.app.data.news.isMchsNewsArticleUrl
import ru.dikora.app.ui.theme.DalveterRadius
import ru.dikora.app.ui.theme.DalveterSpacing
import ru.dikora.app.ui.theme.rememberDalveterSurfaces
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

private val mchsNewsTimeFormat = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.ROOT)
    .withZone(ZoneId.of("Europe/Moscow"))

private fun mchsNewsTime(millis: Long): String =
    mchsNewsTimeFormat.format(Instant.ofEpochMilli(millis)) + " МСК"

private data class MchsNewsSelection(val source: MchsNewsSource, val refreshOnMount: Boolean)

/** A committed publisher mount, distinct even on re-entry to the same publisher.
 * The atomic flag is read by IO admission checks; bind/revoke run on the UI thread.
 */
internal class MchsNewsRouteLease {
    private val current = AtomicBoolean(false)
    private var cancel: (() -> Unit)? = null

    fun activate() { current.set(true) }
    fun isCurrent(): Boolean = current.get()
    fun bindCancel(action: () -> Unit) { cancel = action }
    fun clearCancel() { cancel = null }
    fun revoke() {
        current.set(false)
        val action = cancel
        cancel = null
        action?.invoke()
    }
}

/** Central publisher first; selected regional publisher is mounted only by explicit selection. */
@Composable
internal fun MchsNewsHubRoute(
    selectedRegionId: String?,
    federalAccess: MchsNewsAccess,
    regionalAccess: MchsNewsAccess?,
    onBack: () -> Unit,
) {
    val regionalSource = MchsNewsSource.forSelectedRegion(selectedRegionId).takeIf { regionalAccess != null }
    var selected by remember { mutableStateOf(MchsNewsSelection(MchsNewsSource.FEDERAL, true)) }
    // A changed profile invalidates the old publisher immediately. Retain the cached-only
    // intent in state when normalizing; recomposition cannot turn fallback into an explicit fetch.
    val active = selected.takeIf { it.source == MchsNewsSource.FEDERAL || it.source == regionalSource }
        ?: MchsNewsSelection(MchsNewsSource.FEDERAL, false)
    SideEffect { if (selected != active) selected = active }
    val access = if (active.source != MchsNewsSource.FEDERAL && regionalAccess != null)
        regionalAccess else federalAccess
    val lease = remember(active.source, access) { MchsNewsRouteLease() }
    val currentLease = remember { AtomicReference<MchsNewsRouteLease?>(null) }
    DisposableEffect(lease) {
        // Revoke the old publisher before the new child's cache/refresh work starts.
        currentLease.getAndSet(lease)?.revoke()
        lease.activate()
        onDispose {
            lease.revoke()
            currentLease.compareAndSet(lease, null)
        }
    }
    key(active.source) {
        MchsNewsRoute(
            access = access, onBack = onBack, source = active.source, sourceLease = lease,
            shouldRefreshOnMount = active.refreshOnMount,
            selectedRegionId = selectedRegionId, regionalSource = regionalSource,
            onSelectSource = { target ->
                if (target == MchsNewsSource.FEDERAL || target == regionalSource)
                    selected = MchsNewsSelection(target, true)
            },
        )
    }
}

/** Mounted only on the explicit Home entry or explicit source selection. No worker, GPS, or resume-triggered requests. */
@Composable
internal fun MchsNewsRoute(
    access: MchsNewsAccess,
    onBack: () -> Unit,
    source: MchsNewsSource = MchsNewsSource.FEDERAL,
    shouldRefreshOnMount: Boolean = true,
    selectedRegionId: String? = null,
    regionalSource: MchsNewsSource? = null,
    onSelectSource: ((MchsNewsSource) -> Unit)? = null,
    sourceLease: MchsNewsRouteLease? = null,
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    val allowed = remember(lifecycle) {
        AtomicBoolean(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    val generation = remember(lifecycle, access) { AtomicLong(0L) }
    var state by remember(access) { mutableStateOf(MchsNewsState()) }
    var loading by remember(access) { mutableStateOf(true) }
    var request by remember(access) { mutableStateOf<Job?>(null) }

    fun stop() {
        allowed.set(false)
        generation.incrementAndGet()
        request?.cancel()
        request = null
        loading = false
    }

    fun refresh() {
        if (loading || !allowed.get() || sourceLease?.isCurrent() == false) return
        val ticket = generation.incrementAndGet()
        loading = true
        request = scope.launch {
            val admitted = { allowed.get() && generation.get() == ticket && sourceLease?.isCurrent() != false }
            try {
                val result = access.refreshExplicit(admitted)
                if (admitted()) state = result
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (admitted()) state = state.copy(status = MchsNewsStatus.UNAVAILABLE)
            } finally {
                if (generation.get() == ticket) {
                    loading = false
                    request = null
                }
            }
        }
    }

    DisposableEffect(lifecycle, access, sourceLease) {
        sourceLease?.bindCancel { stop() }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> allowed.set(true)
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_DESTROY -> stop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            sourceLease?.clearCancel()
            stop()
        }
    }

    LaunchedEffect(lifecycle, access, sourceLease) {
        val ticket = generation.get()
        val cached = try {
            access.readCached()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            MchsNewsState(status = MchsNewsStatus.UNAVAILABLE)
        }
        // A foreground departure during cache IO must not schedule its initial request later.
        if (generation.get() == ticket && sourceLease?.isCurrent() != false) {
            state = cached
            loading = false
            if (shouldRefreshOnMount) refresh()
        }
    }

    val close = {
        stop()
        onBack()
    }
    BackHandler(onBack = close)
    val switchSource: ((MchsNewsSource) -> Unit)? = onSelectSource?.let { select ->
        { target ->
            if (target != source && (target == MchsNewsSource.FEDERAL || target == regionalSource)) {
                stop()
                select(target)
            }
        }
    }
    MchsNewsScreen(state = state, loading = loading, onRefresh = { refresh() }, onBack = close,
        source = source, selectedRegionId = selectedRegionId, regionalSource = regionalSource,
        onSelectSource = switchSource)
}

@Composable
internal fun MchsNewsScreen(
    state: MchsNewsState,
    loading: Boolean,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    openSource: ((String) -> Unit)? = null,
    source: MchsNewsSource = MchsNewsSource.FEDERAL,
    selectedRegionId: String? = null,
    regionalSource: MchsNewsSource? = null,
    onSelectSource: ((MchsNewsSource) -> Unit)? = null,
) {
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss
    val uriHandler = LocalUriHandler.current
    val snapshot = state.snapshot
    val rows = snapshot?.candidates.orEmpty()
    var sourceErrorUrl by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(rows) {
        if (rows.none { it.url == sourceErrorUrl }) sourceErrorUrl = null
    }

    val statusText = if (loading) {
        if (snapshot == null) "Получаем ленту…" else "Обновляем сохранённую ленту…"
    } else when (state.status) {
        MchsNewsStatus.NOT_CHECKED -> "Лента ещё не получена."
        MchsNewsStatus.CACHED -> "Сохранённая лента."
        MchsNewsStatus.UPDATED -> "Лента получена."
        MchsNewsStatus.WAIT -> if (snapshot == null) "Обновление пока недоступно."
            else "Сохранённая лента · пауза между обновлениями."
        MchsNewsStatus.UNAVAILABLE -> if (snapshot == null) "Не удалось получить ленту."
            else "Сохранённая лента · обновить не удалось."
        MchsNewsStatus.REJECTED -> if (snapshot == null) "Полученная лента не прошла проверку."
            else "Сохранённая лента · новое содержимое не прошло проверку."
    }

    // One scroll container keeps long metadata and refresh control accessible at 200% font size.
    LazyColumn(
        Modifier.fillMaxSize().background(surfaces.canvas).testTag("mchs-news-screen"),
        contentPadding = PaddingValues(horizontal = DalveterSpacing.screenHorizontal, vertical = DalveterSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp).testTag("mchs-news-back")) {
                Text("← К новостям")
            }
            Text("Лента МЧС", style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Black, color = tokens.ink, modifier = Modifier.semantics { heading() })
            onSelectSource?.let { select ->
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val narrow = maxWidth < 320.dp || LocalDensity.current.fontScale >= 1.3f
                    val federalChip: @Composable (Modifier) -> Unit = { modifier ->
                        FilterChip(
                            selected = source == MchsNewsSource.FEDERAL,
                            onClick = { select(MchsNewsSource.FEDERAL) },
                            label = { Text("Центральная") },
                            modifier = modifier.heightIn(min = 48.dp).testTag("mchs-news-federal-tab"),
                        )
                    }
                    val regionalChip: @Composable (Modifier) -> Unit = { modifier ->
                        FilterChip(
                            selected = regionalSource != null && source == regionalSource,
                            enabled = regionalSource != null,
                            onClick = { regionalSource?.let(select) },
                            label = { Text(regionalSource?.regionDisplayName ?: "Мой регион") },
                            modifier = modifier.heightIn(min = 48.dp).testTag("mchs-news-regional-tab"),
                        )
                    }
                    if (narrow) {
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            federalChip(Modifier.fillMaxWidth())
                            regionalChip(Modifier.fillMaxWidth())
                        }
                    } else {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            federalChip(Modifier.weight(1f))
                            regionalChip(Modifier.weight(1f))
                        }
                    }
                }
                if (regionalSource == null) Text(
                    if (selectedRegionId == null) "Выберите регион в настройках."
                    else "Для выбранного региона лента МЧС пока недоступна.",
                    style = MaterialTheme.typography.bodySmall, color = tokens.mutedInk,
                    modifier = Modifier.testTag("mchs-news-regional-unavailable"))
            }
            Text(source.publisherName, style = MaterialTheme.typography.titleSmall, color = tokens.ink,
                modifier = Modifier.testTag("mchs-news-publisher"))
            Text("Лента издателя · не экстренные оповещения",
                style = MaterialTheme.typography.bodySmall, color = tokens.mutedInk)
            Text(statusText, modifier = Modifier.testTag("mchs-news-status"),
                style = MaterialTheme.typography.bodyMedium, color = tokens.ink)
            snapshot?.let {
                Text("Получено: " + mchsNewsTime(it.checkedAtMs), modifier = Modifier.testTag("mchs-news-last-fetch"),
                    style = MaterialTheme.typography.bodySmall, color = tokens.mutedInk)
                if (it.withheld > 0) Text("Часть сообщений не включена в подборку.",
                    style = MaterialTheme.typography.bodySmall, color = tokens.mutedInk)
            }
            state.nextAllowedAtMs?.let {
                Text("Следующее обновление не ранее: " + mchsNewsTime(it),
                    style = MaterialTheme.typography.bodySmall, color = tokens.mutedInk)
            }
            TextButton(onClick = onRefresh, enabled = !loading,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("mchs-news-refresh")) {
                Text("Обновить ленту")
            }
            if (!loading && rows.isEmpty() && snapshot != null) {
                Text("В полученной подборке нет сообщений.",
                    modifier = Modifier.testTag("mchs-news-empty"), color = tokens.ink)
            }
        }
        items(rows, key = { it.url }) { item ->
            Column(Modifier.fillMaxWidth()) {
                Surface(
                    onClick = {
                        // Validate again at the external navigation boundary.
                        sourceErrorUrl = if (isMchsNewsArticleUrl(item.url, source) && runCatching {
                                if (openSource != null) openSource(item.url) else uriHandler.openUri(item.url)
                            }.isSuccess) null else item.url
                    },
                    shape = RoundedCornerShape(DalveterRadius.card), color = surfaces.cardElevated,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("mchs-news-item-${item.url}"),
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(item.title, style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold, color = tokens.ink)
                            Text(source.publisherName + " · " + mchsNewsTime(item.publishedAtMs),
                                style = MaterialTheme.typography.bodySmall, color = tokens.mutedInk)
                            Text("Открыть источник", style = MaterialTheme.typography.labelMedium, color = tokens.accentText)
                        }
                        Icon(Icons.Rounded.KeyboardArrowRight, contentDescription = null, tint = tokens.ink)
                    }
                }
                if (sourceErrorUrl == item.url) Text("Не удалось открыть источник. Повторите попытку.",
                    modifier = Modifier.padding(vertical = 4.dp).testTag("mchs-news-source-error-${item.url}"),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
