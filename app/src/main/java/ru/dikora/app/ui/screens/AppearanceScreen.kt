package ru.dikora.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.graphics.RectangleShape
import ru.dikora.app.ui.theme.DalveterSwissTokens
import ru.dikora.app.ui.theme.DalveterVisualGrammar
import ru.dikora.app.ui.theme.LocalDalveterVisualGrammar
import ru.dikora.app.ui.theme.resolveDalveterSwissPresentation
import ru.dikora.app.ui.theme.dalveterSwissActionShape
import ru.dikora.app.ui.theme.DikoraAssetImage
import ru.dikora.app.ui.theme.dalveterV2ThemeArtworkPath
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import ru.dikora.app.ui.theme.DalveterRadius
import ru.dikora.app.ui.theme.DalveterStroke
import ru.dikora.app.ui.theme.rememberDalveterSurfaces
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import ru.dikora.app.data.appearance.AppearanceIconStyle
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceBadgeStyle
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.data.appearance.AppearanceCardShape
import ru.dikora.app.data.appearance.AppearanceDensity
import ru.dikora.app.data.appearance.AppearanceMotion
import androidx.compose.foundation.shape.RoundedCornerShape
import ru.dikora.app.ui.theme.DalveterNavigationChrome
import ru.dikora.app.ui.theme.DalveterIconKey
import ru.dikora.app.ui.theme.DalveterStyledIcon
import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.dikoraTileColumns
import ru.dikora.app.ui.theme.dvTestTag
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import ru.dikora.app.ui.theme.resolveDalveterV2Presentation
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.DikoraForwardChevron
import ru.dikora.app.ui.theme.DikoraForwardChevronBadgeSize

private data class AppearancePreset(val key: String, val label: String, val hex: String?)

private val appearancePresets = listOf(
    AppearancePreset("default", "Стандартный акцент", null),
    AppearancePreset("ocean", "Океан", "#246BD6"),
    AppearancePreset("emerald", "Изумруд", "#13845A"),
    AppearancePreset("copper", "Медь", "#B65C20"),
    AppearancePreset("rose", "Роза", "#B83C87"),
    AppearancePreset("slate", "Сланец", "#526684"),
)

private val appearanceBaseChoices = AppearanceBasePalette.entries.toList()

/** A ready style is an explicit reusable draft recipe, never a stored style ID or an automatic save. */
private data class ReadyAppearanceStyle(val key: String, val label: String, val description: String, val value: AppearanceSettings)

private val readyAppearanceStyles = listOf(
    ReadyAppearanceStyle("pearl", "Жемчуг / Полночь", "Рекомендуемый · жемчужная и титановая палитры, матовое стекло", AppearanceSettings(
        iconStyle = AppearanceIconStyle.ROUNDED, basePalette = AppearanceBasePalette.PEARL,
        glassMode = AppearanceGlassMode.FROST, glassIntensity = 75, cardShape = AppearanceCardShape.ROUNDED,
        badgeStyle = AppearanceBadgeStyle.RELIEF)),
    ReadyAppearanceStyle("forest", "Лес", "Мягкий шалфей и глубокая зелень, спокойное матовое стекло", AppearanceSettings(
        basePalette = AppearanceBasePalette.NATURE, glassMode = AppearanceGlassMode.FROST, glassIntensity = 65,
        cardShape = AppearanceCardShape.ROUNDED, badgeStyle = AppearanceBadgeStyle.RELIEF)),
    ReadyAppearanceStyle("taiga", "Тайга", "Холодная еловая палитра, компактные карточки, меньше движения", AppearanceSettings(
        basePalette = AppearanceBasePalette.TAIGA, glassMode = AppearanceGlassMode.FROST, glassIntensity = 45,
        density = AppearanceDensity.COMPACT, motion = AppearanceMotion.REDUCED, badgeStyle = AppearanceBadgeStyle.RELIEF)),
    ReadyAppearanceStyle("marble", "Мрамор", "Светлая каменная и тёмная стальная палитры, прозрачное стекло", AppearanceSettings(
        iconStyle = AppearanceIconStyle.ROUNDED, basePalette = AppearanceBasePalette.MARBLE,
        glassMode = AppearanceGlassMode.CLEAR, glassIntensity = 60, cardShape = AppearanceCardShape.ROUNDED,
        badgeStyle = AppearanceBadgeStyle.RELIEF)),
    ReadyAppearanceStyle("wood", "Дерево", "Тёплые оттенки крема, ореха и меди, сдержанные карточки", AppearanceSettings(
        iconStyle = AppearanceIconStyle.ROUNDED, basePalette = AppearanceBasePalette.WOOD,
        glassMode = AppearanceGlassMode.FROST, glassIntensity = 35, badgeStyle = AppearanceBadgeStyle.RELIEF)),
    ReadyAppearanceStyle("aurora", "Северное сияние", "Жемчужная основа, лиловый акцент и бирюзовая навигация", AppearanceSettings(
        accentHex = "#7049CE", iconStyle = AppearanceIconStyle.ROUNDED, basePalette = AppearanceBasePalette.PEARL,
        glassMode = AppearanceGlassMode.CLEAR, glassIntensity = 70, cardShape = AppearanceCardShape.ROUNDED,
        navigationAccentHex = "#168C85", badgeStyle = AppearanceBadgeStyle.RELIEF)),
    ReadyAppearanceStyle("lake", "Горное озеро", "Таёжная основа, озёрный синий и отдельный зелёный акцент", AppearanceSettings(
        accentHex = "#246BD6", basePalette = AppearanceBasePalette.TAIGA,
        glassMode = AppearanceGlassMode.FROST, glassIntensity = 55, cardShape = AppearanceCardShape.ROUNDED,
        density = AppearanceDensity.COMPACT, navigationAccentHex = "#28765D", motion = AppearanceMotion.REDUCED,
        badgeStyle = AppearanceBadgeStyle.RELIEF)),
    ReadyAppearanceStyle("sunrise", "Горный рассвет", "Древесная основа, медный акцент и тёплая навигация", AppearanceSettings(
        accentHex = "#B65C20", iconStyle = AppearanceIconStyle.ROUNDED, basePalette = AppearanceBasePalette.WOOD,
        glassMode = AppearanceGlassMode.FROST, glassIntensity = 40, cardShape = AppearanceCardShape.ROUNDED,
        navigationAccentHex = "#A34446", badgeStyle = AppearanceBadgeStyle.RELIEF)),
    ReadyAppearanceStyle("graphite", "Спокойный графит", "Прежнее нейтральное оформление без дополнительного эффекта", AppearanceSettings()),
    ReadyAppearanceStyle("violet", "Фиолетовый · классика", "Прежняя фирменная фиолетовая основа DALVETER", AppearanceSettings(basePalette = AppearanceBasePalette.VIOLET)),
    ReadyAppearanceStyle("taiga-v2", "Тайга V2", "Хвойная глубина, мята и контур", AppearanceSettings(
        basePalette = AppearanceBasePalette.TAIGA_V2, glassMode = AppearanceGlassMode.FROST, glassIntensity = 65,
        cardShape = AppearanceCardShape.ROUNDED, density = AppearanceDensity.COMPACT)),
    ReadyAppearanceStyle("marble-v2", "Мрамор V2", "Светлый природный камень и нефрит", AppearanceSettings(
        basePalette = AppearanceBasePalette.MARBLE_V2, glassMode = AppearanceGlassMode.FROST, glassIntensity = 65,
        cardShape = AppearanceCardShape.ROUNDED, density = AppearanceDensity.COMPACT)),
    ReadyAppearanceStyle("aurora-v2", "Северное сияние V2", "Ночное небо и сияние", AppearanceSettings(
        basePalette = AppearanceBasePalette.AURORA_V2, glassMode = AppearanceGlassMode.FROST, glassIntensity = 65,
        cardShape = AppearanceCardShape.ROUNDED, density = AppearanceDensity.COMPACT)),
    ReadyAppearanceStyle("graphite-v2", "Графит V2", "Графитовые слои и ледяной акцент", AppearanceSettings(
        basePalette = AppearanceBasePalette.GRAPHITE_V2, glassMode = AppearanceGlassMode.FROST, glassIntensity = 65,
        cardShape = AppearanceCardShape.ROUNDED, density = AppearanceDensity.COMPACT)),
    ReadyAppearanceStyle("wood-v2", "Дерево V2", "Орех, древесные слои и шалфей", AppearanceSettings(
        basePalette = AppearanceBasePalette.WOOD_V2, glassMode = AppearanceGlassMode.FROST, glassIntensity = 65,
        cardShape = AppearanceCardShape.ROUNDED, density = AppearanceDensity.COMPACT)),
    ReadyAppearanceStyle("lake-v2", "Озеро V2", "Глубокая вода и бирюза", AppearanceSettings(
        basePalette = AppearanceBasePalette.LAKE_V2, glassMode = AppearanceGlassMode.FROST, glassIntensity = 65,
        cardShape = AppearanceCardShape.ROUNDED, density = AppearanceDensity.COMPACT)),
    ReadyAppearanceStyle("stone-v2", "Горный камень V2", "Слоистый камень и тёплый приглушённый акцент", AppearanceSettings(
        basePalette = AppearanceBasePalette.STONE_V2, glassMode = AppearanceGlassMode.FROST, glassIntensity = 65,
        cardShape = AppearanceCardShape.ROUNDED, density = AppearanceDensity.COMPACT)),
)
/** Exact immutable recipe values for real renderer previews and tests; no persistence or selection. */
internal fun dalveterReadyAppearanceSettings(): List<Pair<String, AppearanceSettings>> =
    readyAppearanceStyles.map { it.key to it.value }

private val appearancePackChoices = listOf(AppearanceIconStyle.OUTLINE, AppearanceIconStyle.ROUNDED)
private val appearanceExampleKeys = listOf(
    DalveterIconKey.NAV_HOME, DalveterIconKey.NAV_OUTING, DalveterIconKey.NAV_TOOLS,
    DalveterIconKey.BOOK, DalveterIconKey.PROFILE,
)

/**
 * The caller supplies authoritative confirmed settings and exactly the same palette resolver
 * as the real app theme. Editing and reset here change a draft only; onApply is called once
 * per explicit confirmation, never on a color/pack click. A storage error is caller-owned.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppearanceScreen(
    current: AppearanceSettings,
    previewScheme: (AppearanceSettings, Boolean) -> ColorScheme,
    onApply: (AppearanceSettings) -> Unit,
    onBack: () -> Unit,
    saving: Boolean = false,
    applyError: String? = null,
    modifier: Modifier = Modifier,
) {
    val currentAccent = current.accentHex
    val currentPack = current.iconStyle.name
    val currentBase = current.basePalette.name
    var useDefault by rememberSaveable(current) { mutableStateOf(currentAccent == null) }
    var hexInput by rememberSaveable(current) { mutableStateOf(currentAccent.orEmpty()) }
    var packKey by rememberSaveable(current) { mutableStateOf(currentPack) }
    var baseKey by rememberSaveable(current) { mutableStateOf(currentBase) }
    var hue by rememberSaveable(current) { mutableFloatStateOf(accentHue(currentAccent)) }
    var confirmOpen by rememberSaveable(current) { mutableStateOf(false) }
    val selectedPack = appearancePackChoices.firstOrNull { it.name == packKey } ?: current.iconStyle
    val selectedBase = appearanceBaseChoices.firstOrNull { it.name == baseKey } ?: current.basePalette
    var glassKey by rememberSaveable(current) { mutableStateOf(current.glassMode.name) }
    var intensity by rememberSaveable(current) { mutableFloatStateOf(current.glassIntensity.toFloat()) }
    var shapeKey by rememberSaveable(current) { mutableStateOf(current.cardShape.name) }
    var densityKey by rememberSaveable(current) { mutableStateOf(current.density.name) }
    var motionKey by rememberSaveable(current) { mutableStateOf(current.motion.name) }
    var badgeKey by rememberSaveable(current) { mutableStateOf(current.badgeStyle.name) }
    var inheritNavigationAccent by rememberSaveable(current) { mutableStateOf(current.navigationAccentHex == null) }
    var navigationHexInput by rememberSaveable(current) { mutableStateOf(current.navigationAccentHex.orEmpty()) }
    val glass = AppearanceGlassMode.entries.firstOrNull { it.name == glassKey } ?: current.glassMode
    val cardShape = AppearanceCardShape.entries.firstOrNull { it.name == shapeKey } ?: current.cardShape
    val density = AppearanceDensity.entries.firstOrNull { it.name == densityKey } ?: current.density
    val motion = AppearanceMotion.entries.firstOrNull { it.name == motionKey } ?: current.motion
    val badge = AppearanceBadgeStyle.entries.firstOrNull { it.name == badgeKey } ?: current.badgeStyle
    val canonicalHex = canonicalAccentInput(hexInput)
    val navigationHex = canonicalAccentInput(navigationHexInput)
    val primaryValid = useDefault || canonicalHex != null
    val navigationValid = inheritNavigationAccent || navigationHex != null
    val valid = primaryValid && navigationValid
    val candidate = if (valid) current.copy(
        accentHex = if (useDefault) null else canonicalHex,
        iconStyle = selectedPack, basePalette = selectedBase,
        glassMode = glass, glassIntensity = intensity.roundToInt().coerceIn(0,100),
        cardShape = cardShape, density = density,
        navigationAccentHex = if (inheritNavigationAccent) null else navigationHex,
        motion = motion,
        badgeStyle = badge,
    ) else null
    // A previous failed confirmation may have changed the stored value. Re-confirming
    // the current UI value is meaningful only in that case, and still needs an explicit click.
    val requiresConfirmation = candidate != current || !applyError.isNullOrBlank()
    val canApply = !saving && candidate != null && requiresConfirmation

    fun selectDraft(settings: AppearanceSettings) {
        // Presets/reset change only the existing saveable form values. The one confirmation
        // button below remains the sole call to onApply and the light/dark setting is untouched.
        useDefault = settings.accentHex == null
        hexInput = settings.accentHex.orEmpty()
        packKey = settings.iconStyle.name
        baseKey = settings.basePalette.name
        hue = accentHue(settings.accentHex)
        glassKey = settings.glassMode.name
        intensity = settings.glassIntensity.toFloat()
        shapeKey = settings.cardShape.name
        densityKey = settings.density.name
        motionKey = settings.motion.name
        badgeKey = settings.badgeStyle.name
        inheritNavigationAccent = settings.navigationAccentHex == null
        navigationHexInput = settings.navigationAccentHex.orEmpty()
    }

    // Never submit an invalid seed to the real resolver, or imply that an invalid draft was applied.
    val previewSettings = candidate ?: current
    val light = remember(previewSettings, previewScheme) { previewScheme(previewSettings, false) }
    val dark = remember(previewSettings, previewScheme) { previewScheme(previewSettings, true) }
    val navPreview = previewSettings.navigationAccentHex?.let { previewSettings.copy(accentHex = it) } ?: previewSettings
    val lightNav = remember(navPreview, previewScheme) { previewScheme(navPreview, false) }
    val darkNav = remember(navPreview, previewScheme) { previewScheme(navPreview, true) }
    val defaultLight = remember(selectedBase, previewScheme) {
        previewScheme(AppearanceSettings(basePalette = selectedBase), false).primary
    }
    val defaultDark = remember(selectedBase, previewScheme) {
        previewScheme(AppearanceSettings(basePalette = selectedBase), true).primary
    }
    val colors = MaterialTheme.colorScheme
    val swiss = LocalDalveterVisualGrammar.current == DalveterVisualGrammar.SWISS
    val swissTokens = if (swiss) resolveDalveterSwissPresentation(colors,current) else null
    val formScroll = rememberScrollState()
    val jumpScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    Column(
        modifier.fillMaxSize().verticalScroll(formScroll)
            .padding(horizontal = DikoraTokens.pageGutter, vertical = DikoraTokens.spaceSmall)
            .dvTestTag("dalveter-appearance"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.widthIn(max = 760.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceMedium),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)) {
                IconButton(onClick = onBack, enabled = !saving,
                    modifier = Modifier.size(DikoraTokens.touchTarget).dvTestTag("appearance-back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад")
                }
                Text(if(swiss) "Внешний вид" else "Оформление", modifier = Modifier.weight(1f).semantics { heading() },
                    style = if(swiss) MaterialTheme.typography.headlineLarge.copy(fontSize=31.sp,letterSpacing=(-1.2).sp) else MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold, color = swissTokens?.ink ?: colors.onBackground)
            }
            Text("Настройте цвета, значки и декоративные эффекты поддерживаемых разделов. Предпросмотр не изменяет карту, личные данные или настройки доступа.",
                style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)

            // A navigation shortcut, never an Apply action. Keep confirmation and storage unchanged.
            val jumpEnabled = !saving && formScroll.maxValue in 1 until Int.MAX_VALUE
            val jumpSurfaces = if (swiss) rememberDalveterSurfaces(colors, current) else null
            val jumpShape = if (swiss) RoundedCornerShape(DalveterRadius.card) else DikoraTokens.controlRadius
            OutlinedButton(
                onClick = {
                    focusManager.clearFocus()
                    keyboard?.hide()
                    jumpScope.launch {
                        val end = formScroll.maxValue
                        if (end in 1 until Int.MAX_VALUE) formScroll.scrollTo(end)
                    }
                },
                enabled = jumpEnabled,
                modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget)
                    .then(if (jumpSurfaces != null && jumpEnabled) Modifier.shadow(jumpSurfaces.cardShadow, jumpShape) else Modifier)
                    .dvTestTag("appearance-jump-to-save"),
                shape = jumpShape,
                border = BorderStroke(if (swiss) DalveterStroke.contour else 1.dp,
                    if (!jumpEnabled) colors.onSurface.copy(alpha = 0.12f) else jumpSurfaces?.cardContour ?: colors.outline),
                colors = if (jumpSurfaces != null) ButtonDefaults.outlinedButtonColors(
                    containerColor = jumpSurfaces.cardElevated, contentColor = jumpSurfaces.swiss.accentText
                ) else ButtonDefaults.outlinedButtonColors(),
            ) {
                // The outlined button's real padded width is the label's viewport. Avoid the
                // shrink-wrapped intrinsic paragraph rounding that can flag a clipped glyph at
                // enlarged font scales. Wrap normally; reserve the measured full paragraph height.
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val label = "К сохранению"
                    val labelStyle = MaterialTheme.typography.labelLarge.copy(
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    val labelDensity = LocalDensity.current
                    val availableWidthPx = with(labelDensity) { maxWidth.roundToPx() }.coerceAtLeast(1)
                    val labelMeasurer = androidx.compose.ui.text.rememberTextMeasurer()
                    val measured = labelMeasurer.measure(
                        androidx.compose.ui.text.AnnotatedString(label), style = labelStyle,
                        constraints = androidx.compose.ui.unit.Constraints(maxWidth = availableWidthPx))
                    val lineBottom = if (measured.lineCount > 0) measured.getLineBottom(measured.lineCount - 1) else 0f
                    val paragraphHeightPx = kotlin.math.ceil(maxOf(
                        measured.size.height.toFloat(), measured.multiParagraph.height, lineBottom)).toInt()
                    val minimumHeight = with(labelDensity) { paragraphHeightPx.toDp() + 2.dp }
                    Text(label, modifier = Modifier.fillMaxWidth().heightIn(min = minimumHeight), style = labelStyle)
                }
            }

            if (swissTokens != null) {
                AppearanceHeading("Стиль приложения", "Выберите цветовую основу; ваши цвета, значки и остальные настройки сохранятся.")
                SwissAppearanceFeaturedGrid(selectedBase, !saving, swissTokens) { baseKey = it.name }
            } else {
                AppearanceHeading("Готовые стили", "Выберите стиль как черновик. Затем измените любой параметр и подтвердите сохранение. Светлая или тёмная тема не переключается автоматически.")
                Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    readyAppearanceStyles.forEach { preset ->
                        val styleLight = remember(preset.value, previewScheme) { previewScheme(preset.value, false) }
                        val styleDark = remember(preset.value, previewScheme) { previewScheme(preset.value, true) }
                        ReadyAppearanceStyleOption(preset, styleLight, styleDark, candidate == preset.value, !saving) {
                            selectDraft(preset.value)
                        }
                    }
                }
                if (candidate != null && readyAppearanceStyles.none { it.value == candidate }) {
                    Text("Свой вариант оформления", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }

                AppearanceHeading("Основа оформления", "Выберите цветовую основу. Она не сбрасывает остальные параметры черновика.")
                Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    appearanceBaseChoices.forEach { base ->
                        val baseSettings = AppearanceSettings(basePalette = base)
                        val baseLight = remember(base, previewScheme) { previewScheme(baseSettings, false) }
                        val baseDark = remember(base, previewScheme) { previewScheme(baseSettings, true) }
                        AppearanceBaseOption(
                            base = base, light = baseLight, dark = baseDark,
                            selected = selectedBase == base, enabled = !saving,
                            onClick = { baseKey = base.name },
                        )
                    }
                }
            }

            AppearanceHeading("Цвет интерфейса", "Выберите акцент выбранной основы или задайте собственный цвет.")
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val columns = dikoraTileColumns(maxWidth.value, LocalDensity.current.fontScale, 2, 208f, 8f)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.selectableGroup()) {
                    appearancePresets.chunked(columns).forEach { group ->
                        val paired = group.size > 1
                        Row(Modifier.fillMaxWidth().then(if (paired) Modifier.height(IntrinsicSize.Min) else Modifier),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            group.forEach { preset ->
                                val selected = if (preset.hex == null) useDefault else !useDefault && canonicalHex == preset.hex
                                AppearancePresetOption(
                                    preset = preset,
                                    swatch = preset.hex?.let(::accentColor) ?: defaultLight,
                                    selected = selected,
                                    enabled = !saving,
                                    onClick = {
                                        useDefault = preset.hex == null
                                        hexInput = preset.hex.orEmpty()
                                        hue = accentHue(preset.hex)
                                    },
                                    modifier = Modifier.weight(1f).then(if (paired) Modifier.fillMaxHeight() else Modifier),
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = hexInput,
                onValueChange = { raw ->
                    useDefault = false
                    hexInput = raw.take(32)
                    canonicalAccentInput(hexInput)?.let { hue = accentHue(it) }
                },
                enabled = !saving,
                singleLine = true,
                isError = !primaryValid,
                modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.controlHeight)
                    .dvTestTag("appearance-hex"),
                label = { Text("Свой цвет · HEX") },
                placeholder = { Text("#RRGGBB") },
                supportingText = {
                    Text(if (primaryValid) "Например, #6850E8. Цвета интерфейса адаптируются для читаемости."
                        else "Введите ровно 6 шестнадцатеричных цифр: 0–9, A–F.")
                },
                shape = DikoraTokens.controlRadius,
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Оттенок для выбора: ${hue.roundToInt()}°", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                val hueInteraction = remember { MutableInteractionSource() }
                Slider(
                    value = hue.coerceIn(0f, 359f),
                    onValueChange = {
                        hue = it.coerceIn(0f, 359f)
                        useDefault = false
                        hexInput = accentFromHue(hue)
                    },
                    valueRange = 0f..359f,
                    enabled = !saving,
                    interactionSource = hueInteraction,
                    // Material's default handle is 44dp. Give the real slider layout
                    // at least 48dp instead of relying only on outer hit-area padding.
                    thumb = {
                        SliderDefaults.Thumb(
                            interactionSource = hueInteraction,
                            enabled = !saving,
                            thumbSize = DpSize(4.dp, DikoraTokens.touchTarget),
                        )
                    },
                    // Use the native Slider track slot: its measured range and RTL placement
                    // remain the source of truth for touch, drag and SetProgress.
                    track = { AppearanceHueSpectrumTrack(enabled = !saving) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget).dvTestTag("appearance-hue")
                        .semantics {
                            contentDescription = "Оттенок цвета"
                            stateDescription = "${hue.roundToInt()}°"
                        },
                )
                AppearanceHueDraftSwatches(useDefault, canonicalHex, defaultLight, defaultDark)
                Text("Для точного оттенка и насыщенности используйте HEX.",
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }

            AppearanceHeading("Набор значков", "Меняет значки нижней панели и обновлённых элементов главной, меню, профиля, сообщества, снаряжения, базы знаний и сводки планировщика. Специальные значки и иллюстрации сохраняются.")
            Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                appearancePackChoices.forEach { pack ->
                    AppearancePackOption(
                        pack = pack,
                        selected = selectedPack == pack,
                        enabled = !saving,
                        onClick = { packKey = pack.name },
                    )
                }
            }

            AppearanceHeading("Объём значков главной", "Отдельный выбор для декоративных значков трёх карточек главной. Навигационные значки и кнопки сохраняют выбранный контурный или скруглённый набор.")
            Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppearanceBadgeStyle.entries.forEach { option ->
                    AppearanceBadgeOption(option, selectedPack, light, dark, badge == option, !saving) {
                        badgeKey = option.name
                    }
                }
            }

            AppearanceHeading("Эффект стекла", "Имитация стекла на нижней панели, главной, в меню и профиле, в части погодных панелей и декоративных значках сообщества. Непрозрачный фон без размытия; для читаемости интенсивность может быть ниже выбранной.")
            AppearanceChoiceGroup(
                choices = AppearanceGlassMode.entries.map { it.name to glassTitle(it) },
                selected = glassKey, enabled = !saving, tag = "appearance-glass",
                sample = { key ->
                    val mode = AppearanceGlassMode.entries.first { it.name == key }
                    // Render the actual shared dock chrome, not an invented picture of a finish.
                    DalveterNavigationChrome(
                        colors = colors, appearance = previewSettings.copy(glassMode = mode),
                        modifier = Modifier.size(48.dp, 36.dp).dvTestTag("appearance-glass-sample-" + key),
                        backdropColor = colors.background,
                    ) {
                        Box(Modifier.align(Alignment.Center).size(12.dp)
                            .background(colors.primary, RoundedCornerShape(6.dp)))
                    }
                },
                onSelect = { glassKey = it },
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Интенсивность: ${intensity.roundToInt()}%", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                val intensityInteraction = remember { MutableInteractionSource() }
                Slider(
                    value = intensity.coerceIn(0f,100f),
                    onValueChange = { intensity = it.coerceIn(0f,100f) },
                    valueRange = 0f..100f,
                    enabled = !saving && glass != AppearanceGlassMode.OFF,
                    interactionSource = intensityInteraction,
                    thumb = {
                        SliderDefaults.Thumb(interactionSource = intensityInteraction,
                            enabled = !saving && glass != AppearanceGlassMode.OFF,
                            thumbSize = DpSize(4.dp, DikoraTokens.touchTarget))
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget)
                        .dvTestTag("appearance-glass-intensity").semantics {
                            contentDescription = "Интенсивность стекла"
                            stateDescription = "${intensity.roundToInt()}%"
                        },
                )
            }
            AppearanceHeading("Форма карточек", "Меняет скругление обновлённых карточек главной, меню, профиля, погоды, снаряжения, базы знаний, сообщества и центра управления, а также сводки планировщика и аналитики дневника. Остальные сохраняют свою форму.")
            AppearanceChoiceGroup(AppearanceCardShape.entries.map { it.name to cardShapeTitle(it) },
                shapeKey, !saving, "appearance-shape") { shapeKey = it }
            AppearanceHeading("Плотность интерфейса", "Уменьшает декоративные отступы обновлённых карточек, меню, сводки планировщика и аналитики дневника, сохраняя заданные минимальные размеры элементов нажатия и масштаб текста.")
            AppearanceChoiceGroup(AppearanceDensity.entries.map { it.name to densityTitle(it) },
                densityKey, !saving, "appearance-density") { densityKey = it }
            AppearanceHeading("Цвет навигации", "Акцент выбранной вкладки нижней панели. По умолчанию используется общий акцент интерфейса.")
            AppearanceChoiceGroup(listOf("inherit" to "Как у интерфейса", "custom" to "Свой цвет навигации"),
                if (inheritNavigationAccent) "inherit" else "custom", !saving, "appearance-nav-accent") {
                    inheritNavigationAccent = it == "inherit"
                    if (!inheritNavigationAccent && navigationHexInput.isEmpty()) {
                        navigationHexInput = canonicalHex ?: "#246BD6"
                    }
                }
            if (!inheritNavigationAccent) OutlinedTextField(
                value = navigationHexInput,
                onValueChange = { navigationHexInput = it.take(32) },
                enabled = !saving, singleLine = true,
                isError = navigationHex == null,
                modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.controlHeight)
                    .dvTestTag("appearance-nav-hex"),
                label = { Text("Цвет навигации · HEX") },
                placeholder = { Text("#RRGGBB") },
                supportingText = { Text("Шесть шестнадцатеричных цифр: 0–9, A–F.") },
                shape = DikoraTokens.controlRadius,
            )
            AppearanceHeading("Декоративные анимации", "Системный режим учитывает настройки устройства. Управляются переходы вкладок вне карты, входные эффекты и индикатор нижней панели; индикация загрузки и системный отклик сохраняются.")
            AppearanceChoiceGroup(AppearanceMotion.entries.map { it.name to motionTitle(it) },
                motionKey, !saving, "appearance-motion") { motionKey = it }
            AppearanceMotionPreview(motion = previewSettings.motion, enabled = !saving)

            if (swissTokens != null) {
                AppearanceHeading("Готовые стили", "Выберите стиль как черновик. Затем измените любой параметр и подтвердите сохранение. Светлая или тёмная тема не переключается автоматически.")
                Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    readyAppearanceStyles.forEach { preset ->
                        val styleLight = remember(preset.value, previewScheme) { previewScheme(preset.value, false) }
                        val styleDark = remember(preset.value, previewScheme) { previewScheme(preset.value, true) }
                        ReadyAppearanceStyleOption(preset, styleLight, styleDark, candidate == preset.value, !saving) {
                            selectDraft(preset.value)
                        }
                    }
                }
                if (candidate != null && readyAppearanceStyles.none { it.value == candidate }) {
                    Text("Свой вариант оформления", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }

                AppearanceHeading("Основа оформления", "Выберите цветовую основу. Она не сбрасывает остальные параметры черновика.")
                Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    appearanceBaseChoices.filterNot { it in swissFeaturedBases }.forEach { base ->
                        val baseSettings = AppearanceSettings(basePalette = base)
                        val baseLight = remember(base, previewScheme) { previewScheme(baseSettings, false) }
                        val baseDark = remember(base, previewScheme) { previewScheme(baseSettings, true) }
                        AppearanceBaseOption(
                            base = base, light = baseLight, dark = baseDark,
                            selected = selectedBase == base, enabled = !saving,
                            onClick = { baseKey = base.name },
                        )
                    }
                }
            }

            AppearanceHeading("Предпросмотр", "Палитры рассчитаны приложением. Карточка и панель показаны как примеры оформления.")
            if (!valid) Text("Цвет введён неверно. Пока показано сохранённое оформление.",
                style = MaterialTheme.typography.bodyMedium, color = colors.error)
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val wide = maxWidth.value >= 640f && LocalDensity.current.fontScale < 1.3f
                if (wide) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppearancePalettePreview("Светлая тема", light, lightNav, previewSettings, Modifier.weight(1f))
                        AppearancePalettePreview("Тёмная тема", dark, darkNav, previewSettings, Modifier.weight(1f))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppearancePalettePreview("Светлая тема", light, lightNav, previewSettings)
                        AppearancePalettePreview("Тёмная тема", dark, darkNav, previewSettings)
                    }
                }
            }
            Text("Это образец внешнего вида; элементы предпросмотра не открывают разделы.",
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)

            if (!applyError.isNullOrBlank()) {
                Surface(shape = DikoraTokens.controlRadius, color = colors.errorContainer, contentColor = colors.onErrorContainer) {
                    Text(applyError, modifier = Modifier.fillMaxWidth().padding(12.dp).semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodyMedium, color = colors.onErrorContainer)
                }
            }
            OutlinedButton(
                onClick = { selectDraft(AppearanceSettings()) },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.controlHeight).dvTestTag("appearance-reset"),
                shape = DikoraTokens.controlRadius,
            ) { Text("Сбросить выбор к стандартному", modifier = Modifier.fillMaxWidth(),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
            Text("В текущем сеансе изменения вступают в силу только после подтверждённого сохранения.",
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            if(swissTokens != null) {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val shape = dalveterSwissActionShape(maxWidth.value,LocalDensity.current.fontScale)
                    Button(onClick={ if(canApply) confirmOpen=true }, enabled=canApply,
                        modifier=Modifier.fillMaxWidth().heightIn(min=DikoraTokens.controlHeight).dvTestTag("appearance-apply"),
                        shape=shape, colors=ButtonDefaults.buttonColors(containerColor=swissTokens.actionFill,contentColor=swissTokens.actionInk)) {
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically) {
                            Text(if(saving) "Сохранение…" else "Сохранить настройки",modifier=Modifier.weight(1f),
                                style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold,textAlign=TextAlign.Start)
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward,null,modifier=Modifier.size(24.dp))
                        }
                    }
                }
            } else {
                Button(
                    onClick = { if (canApply) confirmOpen = true },
                    enabled = canApply,
                    modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.controlHeight).dvTestTag("appearance-apply"),
                    shape = DikoraTokens.controlRadius,
                ) { Text(if (saving) "Сохранение…" else "Сохранить оформление", modifier = Modifier.fillMaxWidth(),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
            }
        }
    }

    if (confirmOpen && candidate != null && requiresConfirmation) {
        AlertDialog(
            onDismissRequest = { if (!saving) confirmOpen = false },
            title = { Text("Применить оформление?") },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()).dvTestTag("appearance-confirm-body"),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Основа: ${appearanceBaseTitle(candidate.basePalette)}")
                    Text("Акцент: ${candidate.accentHex ?: "Стандартный"}")
                    Text("Значки: ${appearancePackTitle(candidate.iconStyle)}")
                    Text("Значки главной: ${badgeTitle(candidate.badgeStyle)}")
                    Text("Стекло: ${glassTitle(candidate.glassMode)}, ${candidate.glassIntensity}%")
                    Text("Карточки: ${cardShapeTitle(candidate.cardShape)}")
                    Text("Плотность: ${densityTitle(candidate.density)}")
                    Text("Цвет навигации: ${candidate.navigationAccentHex ?: "Как у интерфейса"}")
                    Text("Анимации: ${motionTitle(candidate.motion)}")
                    Text("Изменятся только оформление и набор значков интерфейса. Данные и содержимое карты останутся без изменений.")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (!saving) {
                            confirmOpen = false
                            onApply(candidate)
                        }
                    },
                    enabled = !saving,
                    modifier = Modifier.heightIn(min = DikoraTokens.touchTarget).dvTestTag("appearance-confirm"),
                ) { Text("Подтвердить") }
            },
            dismissButton = {
                TextButton(onClick = { confirmOpen = false }, enabled = !saving,
                    modifier = Modifier.heightIn(min = DikoraTokens.touchTarget).dvTestTag("appearance-cancel-confirm")) { Text("Отмена") }
            },
        )
    }
}

private fun glassTitle(value: AppearanceGlassMode) = when (value) {
    AppearanceGlassMode.OFF -> "Без стекла"
    AppearanceGlassMode.FROST -> "Матовое стекло"
    AppearanceGlassMode.CLEAR -> "Прозрачное стекло"
}
private fun cardShapeTitle(value: AppearanceCardShape) = when (value) {
    AppearanceCardShape.NORMAL -> "Стандартные"
    AppearanceCardShape.ROUNDED -> "Более округлые"
}
private fun densityTitle(value: AppearanceDensity) = when (value) {
    AppearanceDensity.COMFORTABLE -> "Комфортная"
    AppearanceDensity.COMPACT -> "Компактная"
}
private fun motionTitle(value: AppearanceMotion) = when (value) {
    AppearanceMotion.SYSTEM -> "Как в системе"
    AppearanceMotion.REDUCED -> "Меньше движения"
    AppearanceMotion.OFF -> "Без анимаций"
}

@Composable
private fun AppearanceChoiceGroup(
    choices: List<Pair<String, String>>,
    selected: String,
    enabled: Boolean,
    tag: String,
    sample: (@Composable (String) -> Unit)? = null,
    onSelect: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        choices.forEach { (key, label) ->
            val active = key == selected
            val shape = referenceShape()
            val background = if (active) colors.primaryContainer else colors.surface
            val foreground = if (active) colors.onPrimaryContainer else colors.onSurface
            Row(
                Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget)
                    .dvTestTag("$tag-$key").clip(shape).background(background)
                    .border(1.dp, if (active) colors.primary else colors.outlineVariant, shape)
                    .selectable(active, enabled = enabled, role = Role.RadioButton, onClick = { onSelect(key) })
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                sample?.invoke(key)
                Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = foreground)
                RadioButton(selected = active, onClick = null, enabled = enabled)
            }
        }
    }
}

@Composable
private fun AppearanceHeading(title: String, detail: String) {
    val swiss=LocalDalveterVisualGrammar.current==DalveterVisualGrammar.SWISS
    val appearance=LocalDalveterAppearanceSettings.current
    val colors=MaterialTheme.colorScheme
    val tokens=if(swiss) resolveDalveterSwissPresentation(colors,appearance) else null
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if(tokens!=null) Box(Modifier.fillMaxWidth().height(1.dp).background(tokens.hairline))
        Text(title, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold, color = tokens?.ink ?: colors.onBackground)
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = tokens?.mutedInk ?: colors.onSurfaceVariant)
    }
}


@Composable
private fun ReadyAppearanceStyleOption(
    preset: ReadyAppearanceStyle,
    light: ColorScheme,
    dark: ColorScheme,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = DikoraTokens.controlRadius
    val foreground = if (selected) colors.onPrimaryContainer else colors.onSurface
    val optionModifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.controlHeight)
        .dvTestTag("appearance-ready-${preset.key}").clip(shape)
        .background(if (selected) colors.primaryContainer else colors.surface)
        .border(1.dp, colors.outlineVariant, shape)
        .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
        .padding(DikoraTokens.spaceSmall)
    if (LocalDensity.current.fontScale >= 1.3f) {
        // At high text scale the ordinary weighted column may be narrower than a single
        // Cyrillic word. Put the decorative color samples and passive radio on their own
        // row; give both native text paragraphs all remaining width in one selectable card.
        Column(optionModifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf(light, dark).forEach { scheme ->
                        Box(Modifier.size(28.dp).clip(shape).background(scheme.background).border(1.dp, colors.outline, shape),
                            contentAlignment = Alignment.Center) {
                            Box(Modifier.size(17.dp).clip(shape).background(scheme.primary))
                        }
                    }
                }
                RadioButton(selected = selected, onClick = null, enabled = enabled)
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val density = LocalDensity.current
                val availableWidth = maxWidth
                val widthPx = with(density) { availableWidth.roundToPx() }.coerceAtLeast(1)
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AppearanceReadyCompleteText(preset.label,
                        MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), foreground, widthPx)
                    AppearanceReadyCompleteText(preset.description, MaterialTheme.typography.bodySmall, foreground, widthPx)
                }
            }
        }
    } else {
        Row(optionModifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                // Actual resolved day/night samples, not a static concept image.
                listOf(light, dark).forEach { scheme ->
                    Box(Modifier.size(28.dp).clip(shape).background(scheme.background).border(1.dp, colors.outline, shape),
                        contentAlignment = Alignment.Center) {
                        Box(Modifier.size(17.dp).clip(shape).background(scheme.primary))
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(preset.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = foreground)
                Text(preset.description, style = MaterialTheme.typography.bodySmall, color = foreground)
            }
            RadioButton(selected = selected, onClick = null, enabled = enabled)
        }
    }
}

/** Preserve all native text at accessibility font scales, using the exact assigned width. */
@Composable
private fun AppearanceReadyCompleteText(
    text: String,
    style: androidx.compose.ui.text.TextStyle,
    color: Color,
    widthPx: Int,
) {
    val density = LocalDensity.current
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val measured = measurer.measure(androidx.compose.ui.text.AnnotatedString(text), style = style,
        constraints = androidx.compose.ui.unit.Constraints(maxWidth = widthPx))
    val lastLineBottom = if (measured.lineCount > 0) measured.getLineBottom(measured.lineCount - 1) else 0f
    val contentHeightPx = kotlin.math.ceil(maxOf(measured.size.height.toFloat(), measured.multiParagraph.height, lastLineBottom)).toInt()
    val minimumHeight = with(density) { contentHeightPx.toDp() + 2.dp }
    Text(text = text, style = style, color = color, modifier = Modifier.fillMaxWidth().heightIn(min = minimumHeight))
}

@Composable
private fun AppearanceBaseOption(
    base: AppearanceBasePalette,
    light: ColorScheme,
    dark: ColorScheme,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = DikoraTokens.controlRadius
    val foreground = if (selected) colors.onPrimaryContainer else colors.onSurface
    Row(
        Modifier.fillMaxWidth().heightIn(min = DikoraTokens.controlHeight)
            .dvTestTag("appearance-base-" + base.name)
            .clip(shape).background(if (selected) colors.primaryContainer else colors.surface)
            .border(1.dp, colors.outlineVariant, shape)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(DikoraTokens.spaceSmall),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.size(24.dp).background(light.primary, shape).border(1.dp, colors.outline, shape))
            Box(Modifier.size(24.dp).background(dark.primary, shape).border(1.dp, colors.outline, shape))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(appearanceBaseTitle(base), style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold, color = foreground)
            Text(when (base) {
                AppearanceBasePalette.NEUTRAL -> "Сдержанная нейтральная основа"
                AppearanceBasePalette.VIOLET -> "Фирменная фиолетовая основа DALVETER"
                AppearanceBasePalette.PEARL -> "Альпийский жемчуг и тёмный титан"
                AppearanceBasePalette.NATURE -> "Светлый шалфей и глубокий лес"
                AppearanceBasePalette.TAIGA -> "Холодный туман и тёмная ель"
                AppearanceBasePalette.MARBLE -> "Светлый камень и тёмная сталь"
                AppearanceBasePalette.WOOD -> "Кремовые, древесные и медные тона"
                AppearanceBasePalette.TAIGA_V2 -> "Хвойная глубина, мята и контур"
                AppearanceBasePalette.MARBLE_V2 -> "Светлый природный камень и нефрит"
                AppearanceBasePalette.AURORA_V2 -> "Ночное небо и сияние"
                AppearanceBasePalette.GRAPHITE_V2 -> "Графитовые слои и ледяной акцент"
                AppearanceBasePalette.WOOD_V2 -> "Орех, древесные слои и шалфей"
                AppearanceBasePalette.LAKE_V2 -> "Глубокая вода и бирюза"
                AppearanceBasePalette.STONE_V2 -> "Слоистый камень и тёплый приглушённый акцент"
                AppearanceBasePalette.SWISS -> "Швейцарская бело-красная основа"
            }, style = MaterialTheme.typography.bodySmall, color = foreground)
        }
        RadioButton(selected = selected, onClick = null, enabled = enabled)
    }
}

private fun appearanceBaseTitle(base: AppearanceBasePalette): String = when (base) {
    AppearanceBasePalette.NEUTRAL -> "Графит"
    AppearanceBasePalette.VIOLET -> "Фиолетовый DALVETER"
    AppearanceBasePalette.PEARL -> "Жемчужная основа"
    AppearanceBasePalette.NATURE -> "Лесная основа"
    AppearanceBasePalette.TAIGA -> "Таёжная основа"
    AppearanceBasePalette.MARBLE -> "Мраморная основа"
    AppearanceBasePalette.WOOD -> "Древесная основа"
    AppearanceBasePalette.TAIGA_V2 -> "Тайга V2"
    AppearanceBasePalette.MARBLE_V2 -> "Мрамор V2"
    AppearanceBasePalette.AURORA_V2 -> "Северное сияние V2"
    AppearanceBasePalette.GRAPHITE_V2 -> "Графит V2"
    AppearanceBasePalette.WOOD_V2 -> "Дерево V2"
    AppearanceBasePalette.LAKE_V2 -> "Озеро V2"
    AppearanceBasePalette.STONE_V2 -> "Горный камень V2"
    AppearanceBasePalette.SWISS -> "Swiss"
}

@Composable
private fun AppearancePresetOption(
    preset: AppearancePreset,
    swatch: Color,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = DikoraTokens.controlRadius
    val background = if (selected) colors.primaryContainer else colors.surface
    val foreground = if (selected) colors.onPrimaryContainer else colors.onSurface
    Row(
        modifier.heightIn(min = DikoraTokens.controlHeight).dvTestTag("appearance-accent-" + preset.key)
            .clip(shape).background(background).border(1.dp, colors.outlineVariant, shape)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(DikoraTokens.spaceSmall),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(28.dp).background(swatch, shape).border(1.dp, colors.outline, shape))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(preset.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = foreground)
            preset.hex?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = foreground) }
        }
        RadioButton(selected = selected, onClick = null, enabled = enabled)
    }
}

@Composable
private fun AppearancePackOption(
    pack: AppearanceIconStyle,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = DikoraTokens.controlRadius
    val background = if (selected) colors.primaryContainer else colors.surface
    val foreground = if (selected) colors.onPrimaryContainer else colors.onSurface
    Column(
        Modifier.fillMaxWidth().heightIn(min = DikoraTokens.controlHeight).dvTestTag("appearance-pack-" + pack.name)
            .clip(shape).background(background).border(1.dp, colors.outlineVariant, shape)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(appearancePackTitle(pack), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = foreground)
                Text(if (pack == AppearanceIconStyle.OUTLINE) "Чёткий контур" else "Мягкие скруглённые формы",
                    style = MaterialTheme.typography.bodySmall, color = foreground)
            }
            RadioButton(selected = selected, onClick = null, enabled = enabled)
        }
        AppearanceIconExamples(pack, foreground)
    }
}

private fun badgeTitle(style: AppearanceBadgeStyle) = when (style) {
    AppearanceBadgeStyle.FLAT -> "Стандартные векторные"
    AppearanceBadgeStyle.RELIEF -> "Объёмные декоративные"
}

@Composable
private fun AppearanceBadgeOption(
    style: AppearanceBadgeStyle,
    iconStyle: AppearanceIconStyle,
    light: ColorScheme,
    dark: ColorScheme,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = DikoraTokens.controlRadius
    val foreground = if (selected) colors.onPrimaryContainer else colors.onSurface
    Column(Modifier.fillMaxWidth().heightIn(min = DikoraTokens.controlHeight)
        .dvTestTag("appearance-badge-${style.name}").clip(shape)
        .background(if (selected) colors.primaryContainer else colors.surface)
        .border(1.dp, colors.outlineVariant, shape)
        .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
        .padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(badgeTitle(style), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = foreground)
                Text(if (style == AppearanceBadgeStyle.FLAT) "Оригинальный векторный набор" else "Авторские объёмные иллюстрации главной",
                    style = MaterialTheme.typography.bodySmall, color = foreground)
            }
            RadioButton(selected = selected, onClick = null, enabled = enabled)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Светлый" to light, "Тёмный" to dark).forEachIndexed { index, (caption, scheme) ->
                Column(Modifier.weight(1f).clip(shape).background(scheme.surfaceContainerHigh)
                    .border(1.dp, scheme.outlineVariant, shape).padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    HomePremiumBadge(iconKey = DalveterIconKey.WEATHER, badgeStyle = style, iconStyle = iconStyle, colors = scheme,
                        modifier = Modifier.dvTestTag("appearance-badge-example-${style.name}-$index"))
                    Text(caption, style = MaterialTheme.typography.bodySmall, color = scheme.onSurface)
                }
            }
        }
    }
}

@Composable
private fun AppearanceIconExamples(style: AppearanceIconStyle, tint: Color) {
    // Actual app icon resolver; the same keys are used in navigation/hubs.
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        appearanceExampleKeys.forEach { key ->
            DalveterStyledIcon(key = key, modifier = Modifier.size(24.dp), tint = tint, style = style)
        }
    }
}

@Composable
private fun AppearancePalettePreview(label: String, scheme: ColorScheme, navScheme: ColorScheme, settings: AppearanceSettings, modifier: Modifier = Modifier) {
    val presentation = resolveDalveterV2Presentation(settings, scheme)
    if (presentation != null && presentation.strength > 0f) {
        AppearanceRaisedPalettePreview(label, scheme, navScheme, settings, modifier)
        return
    }
    val pack = settings.iconStyle
    val radius = if (settings.cardShape == AppearanceCardShape.ROUNDED) RoundedCornerShape(32.dp) else DikoraTokens.cardRadiusLarge
    val innerPadding = if (settings.density == AppearanceDensity.COMPACT) 10.dp else 14.dp
    Card(
        modifier.fillMaxWidth(),
        shape = DikoraTokens.cardRadiusLarge,
        colors = CardDefaults.cardColors(containerColor = scheme.background, contentColor = scheme.onBackground),
        border = BorderStroke(1.dp, scheme.outline),
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = scheme.onBackground)
            Surface(Modifier.fillMaxWidth(), shape = radius,
                color = scheme.surface, contentColor = scheme.onSurface, border = BorderStroke(1.dp, scheme.outlineVariant)) {
                Column(Modifier.padding(innerPadding), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Пример карточки", style = MaterialTheme.typography.titleMedium, color = scheme.onSurface)
                    Text("Подпись и локальные данные", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    AppearanceIconExamples(pack, scheme.primary)
                    Text("Значки главной", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        listOf(DalveterIconKey.WEATHER, DalveterIconKey.NAV_OUTING, DalveterIconKey.PROFILE).forEach { key ->
                            HomePremiumBadge(iconKey = key, badgeStyle = settings.badgeStyle, iconStyle = pack, colors = scheme)
                        }
                    }
                }
            }
            Surface(Modifier.fillMaxWidth(), shape = DikoraTokens.controlRadius,
                color = scheme.primary, contentColor = scheme.onPrimary) {
                Text("Основное действие", Modifier.padding(12.dp), style = MaterialTheme.typography.labelLarge, color = scheme.onPrimary)
            }
            DalveterNavigationChrome(
                colors = navScheme, appearance = settings,
                modifier = Modifier.fillMaxWidth(), backdropColor = scheme.background,
            ) {
                Row(Modifier.fillMaxWidth().padding(innerPadding), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(shape = RoundedCornerShape(20.dp), color = navScheme.primaryContainer,
                        contentColor = navScheme.onPrimaryContainer) {
                        DalveterStyledIcon(key = DalveterIconKey.NAV_HOME, modifier = Modifier.padding(12.dp).size(24.dp),
                            tint = navScheme.onPrimaryContainer, style = pack)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Навигация", style = MaterialTheme.typography.titleSmall, color = navScheme.onSurface)
                        Text(glassTitle(settings.glassMode), style = MaterialTheme.typography.bodySmall, color = navScheme.onSurface)
                    }
                }
            }
            Text("Анимации: ${motionTitle(settings.motion)}", style = MaterialTheme.typography.bodySmall, color = scheme.onBackground)
        }
    }
}

/** V2-only sample of the same quiet raised hierarchy as the approved Home board.
 * The preview is never an action, a data source, or a persisted theme change. */
@Composable
private fun AppearanceRaisedPalettePreview(
    label: String, scheme: ColorScheme, navScheme: ColorScheme,
    settings: AppearanceSettings, modifier: Modifier = Modifier,
) {
    val pack = settings.iconStyle
    val radius = RoundedCornerShape(if (settings.cardShape == AppearanceCardShape.ROUNDED) 32.dp else 26.dp)
    val chrome = homeDashboardChromeTokens(scheme, settings.glassMode, settings.glassIntensity)
    val font = LocalDensity.current.fontScale
    val normal = font.isFinite() && font < 1.3f
    val innerPadding = if (settings.density == AppearanceDensity.COMPACT) 10.dp else 12.dp
    val suffix = if (label == "Тёмная тема") "dark" else "light"
    Card(
        modifier.fillMaxWidth(),
        shape = DikoraTokens.cardRadiusLarge,
        colors = CardDefaults.cardColors(containerColor = scheme.background, contentColor = scheme.onBackground),
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.24f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                color = scheme.onBackground)
            Card(
                Modifier.fillMaxWidth().dvTestTag("appearance-v2-preview-sample-$suffix"),
                shape = radius,
                colors = CardDefaults.cardColors(containerColor = scheme.surface, contentColor = scheme.onSurface),
                border = BorderStroke(1.dp, Brush.verticalGradient(listOf(chrome.rimTop, chrome.rimCenter, chrome.rimBottom))),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            ) {
                Column(Modifier.fillMaxWidth()
                    .background(Brush.verticalGradient(0f to chrome.top, 0.34f to chrome.center, 1f to chrome.bottom))
                    .padding(horizontal = 12.dp, vertical = innerPadding),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (normal) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HomePremiumBadge(DalveterIconKey.NAV_OUTING, AppearanceBadgeStyle.FLAT, pack, scheme)
                            AppearanceRaisedPreviewHeading(scheme, Modifier.weight(1f))
                        }
                    } else {
                        AppearanceRaisedPreviewHeading(scheme, Modifier.fillMaxWidth())
                    }
                    AppearanceIconExamples(pack, scheme.primary)
                    Text("Значки главной", style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 13.sp, lineHeight = 19.sp, letterSpacing = 0.sp, fontWeight = FontWeight.Medium),
                        color = scheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        listOf(DalveterIconKey.WEATHER, DalveterIconKey.NAV_OUTING, DalveterIconKey.PROFILE).forEach { key ->
                            HomePremiumBadge(iconKey = key, badgeStyle = settings.badgeStyle, iconStyle = pack, colors = scheme)
                        }
                    }
                }
            }
            Surface(Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget),
                shape = RoundedCornerShape(if (settings.cardShape == AppearanceCardShape.ROUNDED) 20.dp else 16.dp),
                color = scheme.primary, contentColor = scheme.onPrimary) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (normal) Spacer(Modifier.size(DikoraForwardChevronBadgeSize))
                    Text("Основное действие", Modifier.weight(1f), textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, lineHeight = 20.sp,
                            letterSpacing = 0.sp, fontWeight = FontWeight.SemiBold), color = scheme.onPrimary)
                    if (normal) CompositionLocalProvider(LocalDalveterAppearanceSettings provides settings) {
                        DikoraForwardChevron(tint = scheme.onPrimary, backdropColor = scheme.primary)
                    }
                }
            }
            DalveterNavigationChrome(
                colors = navScheme, appearance = settings,
                modifier = Modifier.fillMaxWidth(), backdropColor = scheme.background,
            ) {
                Row(Modifier.fillMaxWidth().padding(innerPadding), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(shape = RoundedCornerShape(20.dp), color = navScheme.primaryContainer,
                        contentColor = navScheme.onPrimaryContainer) {
                        DalveterStyledIcon(key = DalveterIconKey.NAV_HOME, modifier = Modifier.padding(12.dp).size(24.dp),
                            tint = navScheme.onPrimaryContainer, style = pack)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Навигация", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                            color = navScheme.onSurface)
                        Text(glassTitle(settings.glassMode), style = MaterialTheme.typography.bodySmall,
                            color = navScheme.onSurface)
                    }
                }
            }
            Text("Анимации: ${motionTitle(settings.motion)}", style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium, color = scheme.onBackground)
        }
    }
}

@Composable
private fun AppearanceRaisedPreviewHeading(scheme: ColorScheme, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val widthPx = with(LocalDensity.current) { maxWidth.roundToPx() }.coerceAtLeast(1)
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            AppearanceReadyCompleteText("Пример карточки", MaterialTheme.typography.titleLarge.copy(
                fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = 0.sp, fontWeight = FontWeight.Bold),
                scheme.onSurface, widthPx)
            AppearanceReadyCompleteText("Подпись и локальные данные", MaterialTheme.typography.bodySmall.copy(
                fontSize = 13.sp, lineHeight = 19.sp, letterSpacing = 0.sp, fontWeight = FontWeight.Medium),
                scheme.onSurfaceVariant, widthPx)
        }
    }
}

/** Use the existing fixed-saturation/value selector's exact seeds over its native 0..359 range. */
internal fun appearanceHueSpectrumStops(rtl: Boolean): List<Pair<Float, String>> {
    val stops = listOf(0f, 60f, 120f, 180f, 240f, 300f, 359f)
        .map { hue -> hue / 359f to accentFromHue(hue) }
    return if (rtl) stops.asReversed().map { (fraction, hex) -> (1f - fraction) to hex } else stops
}

@Composable
private fun AppearanceHueSpectrumTrack(enabled: Boolean) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val gradient = remember(rtl) {
        Brush.horizontalGradient(*appearanceHueSpectrumStops(rtl)
            .map { (fraction, hex) -> fraction to accentColor(hex) }.toTypedArray())
    }
    val shape = RoundedCornerShape(8.dp)
    val alpha = if (enabled) 1f else 0.38f
    Box(
        Modifier.fillMaxWidth().height(16.dp).background(gradient, shape, alpha)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = alpha), shape)
            .dvTestTag("appearance-hue-spectrum")
    )
}

/** A custom draft swatch is the exact HEX seed, not a contrast-adjusted preview or hue estimate. */
@Composable
private fun AppearanceHueDraftSwatches(
    useDefault: Boolean,
    canonicalHex: String?,
    defaultLight: Color,
    defaultDark: Color
) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (useDefault) {
            AppearanceHueDraftSwatch(defaultLight, "appearance-hue-default-light-swatch")
            AppearanceHueDraftSwatch(defaultDark, "appearance-hue-default-dark-swatch")
        } else if (canonicalHex != null) {
            AppearanceHueDraftSwatch(accentColor(canonicalHex), "appearance-hue-draft-swatch")
        }
        val label = when {
            useDefault -> "Стандартный акцент · светлая и тёмная темы"
            canonicalHex != null -> "Черновик акцента: $canonicalHex"
            else -> "Цвет не задан · проверьте HEX"
        }
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
            color = if (!useDefault && canonicalHex == null) colors.error else colors.onSurfaceVariant)
    }
}

@Composable
private fun AppearanceHueDraftSwatch(color: Color, tag: String) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier.size(32.dp).clip(shape).background(color)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape).dvTestTag(tag)
    )
}

private fun appearancePackTitle(pack: AppearanceIconStyle): String = when {
    pack == AppearanceIconStyle.OUTLINE -> "Контурные"
    pack == AppearanceIconStyle.ROUNDED -> "Скруглённые"
    else -> pack.name
}

/** UI accepts lower-case and an optional #; only strict canonical #RRGGBB is applied. */
private fun canonicalAccentInput(raw: String): String? {
    val hex = raw.trim().removePrefix("#")
    return if (hex.length == 6 && hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' })
        "#" + hex.uppercase(Locale.ROOT) else null
}

private fun accentColor(hex: String): Color = Color(0xFF000000L or hex.removePrefix("#").toLong(16))

private fun accentHue(hex: String?): Float {
    val rgb = hex?.removePrefix("#")?.toIntOrNull(16) ?: return 250f
    val r = ((rgb shr 16) and 255) / 255f
    val g = ((rgb shr 8) and 255) / 255f
    val b = (rgb and 255) / 255f
    val hi = maxOf(r, g, b)
    val delta = hi - minOf(r, g, b)
    if (delta <= 0f) return 0f
    val hue = when (hi) {
        r -> 60f * (((g - b) / delta) % 6f)
        g -> 60f * ((b - r) / delta + 2f)
        else -> 60f * ((r - g) / delta + 4f)
    }
    return ((hue + 360f) % 360f).coerceIn(0f, 359f)
}

/** A deterministic hue selector with a fixed mid-bright seed; the palette resolver ensures contrast. */
private fun accentFromHue(rawHue: Float): String {
    val hue = if (rawHue.isFinite()) rawHue.coerceIn(0f, 359f) else 250f
    val chroma = .82f * .62f
    val x = chroma * (1f - abs((hue / 60f) % 2f - 1f))
    val m = .82f - chroma
    val (r, g, b) = when {
        hue < 60f -> Triple(chroma, x, 0f)
        hue < 120f -> Triple(x, chroma, 0f)
        hue < 180f -> Triple(0f, chroma, x)
        hue < 240f -> Triple(0f, x, chroma)
        hue < 300f -> Triple(x, 0f, chroma)
        else -> Triple(chroma, 0f, x)
    }
    fun channel(value: Float): Int = ((value + m) * 255f).roundToInt().coerceIn(0, 255)
    return String.format(Locale.ROOT, "#%02X%02X%02X", channel(r), channel(g), channel(b))
}

private val swissFeaturedBases=listOf(AppearanceBasePalette.SWISS,AppearanceBasePalette.TAIGA_V2,
    AppearanceBasePalette.MARBLE_V2,AppearanceBasePalette.WOOD_V2,AppearanceBasePalette.AURORA_V2,
    AppearanceBasePalette.GRAPHITE_V2,AppearanceBasePalette.STONE_V2,AppearanceBasePalette.LAKE_V2)

@Composable
private fun SwissAppearanceFeaturedGrid(selected:AppearanceBasePalette,enabled:Boolean,tokens:DalveterSwissTokens,onSelect:(AppearanceBasePalette)->Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val font=LocalDensity.current.fontScale
        val columns=dikoraTileColumns(maxWidth.value,font,4,66f,8f)
        Column(Modifier.fillMaxWidth().selectableGroup().dvTestTag("appearance-swiss-featured-bases"),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            swissFeaturedBases.chunked(columns).forEach { group ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    group.forEach { base ->
                        val active=base==selected
                        val caption=when(base) {
                            AppearanceBasePalette.SWISS -> "Swiss"
                            AppearanceBasePalette.TAIGA_V2 -> "Тайга"
                            AppearanceBasePalette.MARBLE_V2 -> "Мрамор"
                            AppearanceBasePalette.WOOD_V2 -> "Дерево"
                            AppearanceBasePalette.AURORA_V2 -> "Сияние"
                            AppearanceBasePalette.GRAPHITE_V2 -> "Графит"
                            AppearanceBasePalette.STONE_V2 -> "Камень"
                            AppearanceBasePalette.LAKE_V2 -> "Озеро"
                            else -> appearanceBaseTitle(base)
                        }
                        val asset=if(base==AppearanceBasePalette.SWISS) "images/dalveter/swiss/weather_panorama.webp" else requireNotNull(dalveterV2ThemeArtworkPath(base))
                        val tileSurfaces = rememberDalveterSurfaces()
                        Surface(
                            modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = DikoraTokens.touchTarget)
                                .dvTestTag("appearance-base-" + base.name)
                                .selectable(selected = active, enabled = enabled, role = Role.RadioButton, onClick = { onSelect(base) }),
                            shape = RoundedCornerShape(DalveterRadius.control),
                            color = tileSurfaces.cardElevated,
                            shadowElevation = if (active) tileSurfaces.raisedShadow else tileSurfaces.cardShadow,
                            border = BorderStroke(if (active) DalveterStroke.active else DalveterStroke.contour,
                                if (active) tokens.accent else tileSurfaces.cardContour),
                        ) {
                            Column(Modifier.fillMaxWidth().padding(4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(10.dp)).background(tokens.panel)) {
                                    DikoraAssetImage(assetPath = asset, contentDescription = null,
                                        modifier = Modifier.fillMaxSize(), shape = RectangleShape, maxEdge = 128)
                                    if (active) {
                                        // Selection remains visible without relying on colour alone.
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = tokens.ink,
                                            modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)
                                                .size(22.dp).background(tokens.panel, RoundedCornerShape(11.dp)).padding(3.dp),
                                        )
                                    }
                                }
                                Box(Modifier.fillMaxWidth().height(3.dp)) {
                                    Box(Modifier.fillMaxWidth().height(if (active) 3.dp else 1.dp)
                                        .background(if (active) tokens.accent else tileSurfaces.cardContour))
                                }
                                Text(caption, modifier = Modifier.fillMaxWidth().padding(bottom = 3.dp),
                                    textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (active) tokens.accentText else tokens.ink)
                            }
                        }
                    }
                    repeat(columns-group.size){Spacer(Modifier.weight(1f))}
                }
            }
        }
    }
}
