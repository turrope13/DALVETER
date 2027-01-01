package ru.dikora.app.ui.map

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.dikora.app.R
import ru.dikora.app.data.CoordinateValidator
import ru.dikora.app.data.PlaceCategory
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.ui.screens.MapToolsCard
import ru.dikora.app.ui.screens.ReleaseV103Chevron
import ru.dikora.app.ui.screens.ReleaseV103PrimaryAction
import ru.dikora.app.ui.screens.ReleaseV104RenderedIcon
import ru.dikora.app.ui.theme.DalveterEditorialCard
import ru.dikora.app.ui.theme.DalveterElevation
import ru.dikora.app.ui.theme.DalveterNoticeCard
import ru.dikora.app.ui.theme.DalveterRadius
import ru.dikora.app.ui.theme.DalveterSpacing
import ru.dikora.app.ui.theme.DalveterStatusChip
import ru.dikora.app.ui.theme.DalveterStroke
import ru.dikora.app.ui.theme.rememberDalveterSurfaces

/** The directory supplies only a sourced point, never a boundary or permission to hunt. */
internal data class V1MapGroundSelection(
    val name: String,
    val coordinates: PlaceCoordinates,
    val kind: String,
) {
    init {
        require(name.isNotBlank())
        require(CoordinateValidator.isValid(coordinates.latitude, coordinates.longitude))
        require(kind in setOf("office", "entrance", "approximate_center"))
    }

    val description: String
        get() = when (kind) {
            "office" -> "Офис · не границы угодья"
            "entrance" -> "Точка въезда · не границы угодья"
            else -> "Приблизительный центр · не границы угодья"
        }
}

/** Fixed Natural Earth equirectangular extent used by the bundled starter image. */
internal fun v1OverviewFraction(coordinates: PlaceCoordinates): Pair<Float, Float>? {
    if (!CoordinateValidator.isValid(coordinates.latitude, coordinates.longitude)) return null
    val longitude = if (coordinates.longitude < 15) coordinates.longitude + 360 else coordinates.longitude
    val x = ((longitude - 15) / 186).toFloat()
    val y = ((86 - coordinates.latitude) / 47).toFloat()
    return if (x in 0f..1f && y in 0f..1f) x to y else null
}

/**
 * Release-v1 map: bundled overview is ready on first entry, no file import or network access.
 * Detailed raster tiles are on-demand only after an explicit disclosure/choice. The renderer,
 * tile client, cache and retry policy are the existing map components, not another engine.
 */
@Composable
internal fun V1FieldMapScreen(
    selectedGround: V1MapGroundSelection? = null,
    onOpenGrounds: () -> Unit,
    onlineProvider: MapBasemapProvider = remember { OnlineRasterBasemapProvider() },
    onOpenTools: (() -> Unit)? = null,
    onOpenRoutes: (() -> Unit)? = null,
) {
    // Network consent applies only while this map view is open.
    var online by remember { mutableStateOf(false) }
    var rendererError by remember(selectedGround, online) { mutableStateOf("") }
    var overviewScale by rememberSaveable { mutableFloatStateOf(OverviewCamera.Home.scale) }
    var overviewFocusX by rememberSaveable { mutableFloatStateOf(OverviewCamera.Home.focusX) }
    var overviewFocusY by rememberSaveable { mutableFloatStateOf(OverviewCamera.Home.focusY) }
    val overviewCamera = overviewCamera(overviewScale, overviewFocusX, overviewFocusY)
    fun moveOverview(next: OverviewCamera) {
        overviewScale = next.scale
        overviewFocusX = next.focusX
        overviewFocusY = next.focusY
    }
    val attribution = LocalUriHandler.current
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss
    val availability = onlineProvider.availability as? MapBasemapAvailability.Available
    val canShowOnline = online && availability?.offlineCapable == false

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = DalveterSpacing.screenHorizontal, vertical = DalveterSpacing.md),
        verticalArrangement = Arrangement.spacedBy(DalveterSpacing.sm),
    ) {
        ru.dikora.app.ui.theme.DalveterSectionHeader("Карта",
            badge = if (canShowOnline) "Онлайн-слой" else "Офлайн-обзор",
            accentBadge = canShowOnline,
        )

        selectedGround?.let { ground ->
            DalveterEditorialCard(elevated = true) {
                Text(
                    text = ground.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = tokens.ink,
                )
                Text(
                    text = ground.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.accentText,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        // Tactile directory selector card preserving 48dp min target and exact label
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(role = Role.Button, onClick = onOpenGrounds),
            shape = RoundedCornerShape(DalveterRadius.card),
            color = surfaces.cardElevated,
            shadowElevation = surfaces.cardShadow,
            border = BorderStroke(DalveterStroke.hairline, tokens.hairline),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (LocalDensity.current.fontScale <= 1.4f) {
                    Surface(
                        modifier = Modifier.size(42.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = surfaces.cardSubtle,
                        border = BorderStroke(DalveterStroke.hairline, tokens.hairline),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            ReleaseV104RenderedIcon("grounds", Modifier.size(36.dp))
                        }
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Выбрать хозяйство или угодье",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.ink,
                    )
                    Text(
                        text = "Справочник хозяйств и ориентиров",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.mutedInk,
                    )
                }
                if (LocalDensity.current.fontScale <= 1.4f) {
                    ReleaseV103Chevron()
                }
            }
        }

        onOpenRoutes?.let { open ->
            Surface(
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                    .testTag("v111-route-open").clickable(role = Role.Button, onClick = open),
                shape = RoundedCornerShape(DalveterRadius.card),
                color = surfaces.cardElevated,
                border = BorderStroke(DalveterStroke.hairline, tokens.hairline),
            ) {
                Text("Маршруты", modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    color = tokens.ink)
            }
        }

        if (canShowOnline) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(DalveterRadius.card),
                color = surfaces.cardElevated,
                shadowElevation = surfaces.raisedShadow,
                border = BorderStroke(DalveterStroke.hairline, tokens.hairline),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    val center = selectedGround?.coordinates ?: PlaceCoordinates(61.0, 96.0)
                    val points = selectedGround?.let {
                        listOf(MapPlacePoint("v1-directory-point", it.name, it.coordinates, PlaceCategory.OTHER))
                    }.orEmpty()
                    key(selectedGround) {
                        onlineProvider.Content(
                            request = MapViewRequest(
                                points = points,
                                initialCenter = center,
                                viewport = MapViewport(center, if (selectedGround == null) 3 else 10),
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(360.dp)
                                .clip(RoundedCornerShape(topStart = DalveterRadius.card, topEnd = DalveterRadius.card)),
                            onRendererError = { rendererError = it },
                        )
                    }
                    HorizontalDivider(color = tokens.hairline)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = { attribution.openUri("https://www.openstreetmap.org/copyright") },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("© OpenStreetMap contributors · лицензия", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
            if (rendererError.isNotBlank()) {
                DalveterNoticeCard(
                    text = "Подробная карта недоступна или неполна. Отключите интернет-карту, чтобы вернуться к обзору.",
                )
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(DalveterRadius.control),
                color = surfaces.cardElevated,
                border = BorderStroke(DalveterStroke.hairline, tokens.hairline),
            ) {
                TextButton(
                    onClick = { online = false },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(
                        text = "Отключить онлайн-карту",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = tokens.accentText,
                    )
                }
            }
        } else {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(DalveterRadius.card),
                color = surfaces.cardElevated,
                shadowElevation = surfaces.raisedShadow,
                border = BorderStroke(DalveterStroke.hairline, tokens.hairline),
            ) {
                Column(Modifier.padding(DalveterSpacing.xs), verticalArrangement = Arrangement.spacedBy(DalveterSpacing.xxs)) {
                    var gps by remember { mutableStateOf<Pair<Float, Float>?>(null) }
                    val groundFraction = selectedGround?.coordinates?.let(::v1OverviewFraction)
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(2f)
                            .clip(RoundedCornerShape(DalveterRadius.control))
                            .testTag("overview-viewport")
                            .pointerInput(Unit) {
                                mapGestures({ overviewScale > 1f }) { anchor, pan, zoom, _ ->
                                    moveOverview(overviewGesture(
                                        OverviewCamera(overviewScale, overviewFocusX, overviewFocusY),
                                        size.width, size.height, anchor.x, anchor.y, pan.x, pan.y, zoom,
                                    ))
                                }
                            },
                    ) {
                        Image(
                            painter = painterResource(R.drawable.dv_starter_basemap),
                            contentDescription = "Обзор Северной Евразии",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.matchParentSize().graphicsLayer {
                                scaleX = overviewCamera.scale
                                scaleY = overviewCamera.scale
                                translationX = (0.5f - overviewCamera.focusX) * size.width * overviewCamera.scale
                                translationY = (0.5f - overviewCamera.focusY) * size.height * overviewCamera.scale
                                transformOrigin = TransformOrigin(0.5f, 0.5f)
                            },
                        )
                        groundFraction?.let { (imageX, imageY) ->
                            val (viewX, viewY) = overviewViewportFraction(overviewCamera, imageX, imageY)
                            if (viewX in 0f..1f && viewY in 0f..1f) {
                                val halo = MaterialTheme.colorScheme.onPrimary
                                val dot = tokens.accent
                                Canvas(Modifier.matchParentSize().testTag("overview-ground-dot")) {
                                    val center = Offset(size.width * viewX, size.height * viewY)
                                    drawCircle(halo, 8.dp.toPx(), center)
                                    drawCircle(dot, 5.5.dp.toPx(), center)
                                }
                            }
                        }
                        gps?.let { (x, y) ->
                            val (vx, vy) = overviewViewportFraction(overviewCamera, x, y)
                            val color = MaterialTheme.colorScheme.tertiary
                            val halo = MaterialTheme.colorScheme.surface
                            if (vx in 0f..1f && vy in 0f..1f) Canvas(Modifier.matchParentSize().testTag("m001-position")) {
                                val point = Offset(size.width * vx, size.height * vy)
                                drawCircle(halo, 9.dp.toPx(), point)
                                drawCircle(color, 6.dp.toPx(), point)
                                drawCircle(halo, 2.dp.toPx(), point)
                            }
                        }
                    }
                    Text(
                        text = "Кадр обзора ×${overviewFrameLabel(overviewCamera.scale)} · не навигация",
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.mutedInk,
                        modifier = Modifier.testTag("overview-scale"),
                    )
                    Text("↑ Север · масштаб изображения", style = MaterialTheme.typography.labelMedium)
                    OverviewLocation { point ->
                        gps = point
                        if (point != null) moveOverview(overviewCamera(4f, point.first, point.second))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = { moveOverview(overviewZoomed(overviewCamera, 2f)) },
                            enabled = overviewCamera.scale < OVERVIEW_MAX_SCALE - 0.01f,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("overview-zoom-in"),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(2.dp),
                        ) { Text("Крупнее", style = MaterialTheme.typography.labelMedium) }
                        TextButton(
                            onClick = { moveOverview(overviewZoomed(overviewCamera, 0.5f)) },
                            enabled = overviewCamera.scale > OVERVIEW_MIN_SCALE + 0.01f,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("overview-zoom-out"),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(2.dp),
                        ) { Text("Мельче", style = MaterialTheme.typography.labelMedium) }
                    }
                    TextButton(
                        onClick = { moveOverview(OverviewCamera.Home) },
                        enabled = !overviewCamera.isHome(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("overview-reset"),
                    ) { Text("Весь обзор") }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = { moveOverview(overviewPanned(overviewCamera, 0.2f, 0f)) },
                            enabled = overviewPanned(overviewCamera, 0.2f, 0f) != overviewCamera,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("overview-pan-west"),
                        ) { Text("Запад") }
                        TextButton(
                            onClick = { moveOverview(overviewPanned(overviewCamera, -0.2f, 0f)) },
                            enabled = overviewPanned(overviewCamera, -0.2f, 0f) != overviewCamera,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("overview-pan-east"),
                        ) { Text("Восток") }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = { moveOverview(overviewPanned(overviewCamera, 0f, 0.2f)) },
                            enabled = overviewPanned(overviewCamera, 0f, 0.2f) != overviewCamera,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("overview-pan-north"),
                        ) { Text("Север") }
                        TextButton(
                            onClick = { moveOverview(overviewPanned(overviewCamera, 0f, -0.2f)) },
                            enabled = overviewPanned(overviewCamera, 0f, -0.2f) != overviewCamera,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("overview-pan-south"),
                        ) { Text("Юг") }
                    }
                    if (selectedGround != null && groundFraction == null) {
                        Text(
                            "Точка вне обзора Северной Евразии. Этот кадр не показывает её положение.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.ink,
                            modifier = Modifier.testTag("overview-outside-crop"),
                        )
                    } else if (selectedGround != null && groundFraction != null) {
                        val (viewX, viewY) = overviewViewportFraction(overviewCamera, groundFraction.first, groundFraction.second)
                        if (viewX !in 0f..1f || viewY !in 0f..1f) {
                            Text(
                                "Точка есть на обзоре, но вне текущего кадра.",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.ink,
                                modifier = Modifier.testTag("overview-outside-frame"),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(surfaces.cardSubtle, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Офлайн-обзор · Natural Earth · не для навигации",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = tokens.mutedInk,
                        )
                    }
                }
            }
            DalveterNoticeCard(
                title = "Подключение подробных тайлов",
                text = "Подробная карта загружает только видимую область. Сервер получает IP-адрес и область просмотра. Доступность не гарантируется.",
            )
            ReleaseV103PrimaryAction(
                label = "Подробная карта по интернету",
                onClick = { online = true },
                enabled = availability?.offlineCapable == false,
            )
            // Independent, local-only physical overview. The starter and detailed
            // provider retain their existing behavior and are never replaced by it.
            PhysicalWorldOverviewCard()
        }

        onOpenTools?.let { MapToolsCard(it) }
        DalveterNoticeCard(
            text = "Точки хозяйств справочные. Уточняйте границы, режим территории и разрешения по официальным источникам.",
        )
        Spacer(Modifier.height(DalveterSpacing.xs))
    }
}
