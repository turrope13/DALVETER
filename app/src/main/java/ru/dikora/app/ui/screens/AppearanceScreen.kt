package ru.dikora.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import ru.dikora.app.data.appearance.AppearanceIconStyle
import ru.dikora.app.data.appearance.AppearanceBasePalette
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

private data class AppearancePreset(val key: String, val label: String, val hex: String?)

private val appearancePresets = listOf(
    AppearancePreset("default", "Стандартный акцент", null),
    AppearancePreset("ocean", "Океан", "#246BD6"),
    AppearancePreset("emerald", "Изумруд", "#13845A"),
    AppearancePreset("copper", "Медь", "#B65C20"),
    AppearancePreset("rose", "Роза", "#B83C87"),
    AppearancePreset("slate", "Сланец", "#526684"),
)

private val appearanceBaseChoices = listOf(AppearanceBasePalette.NEUTRAL, AppearanceBasePalette.VIOLET)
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
    var inheritNavigationAccent by rememberSaveable(current) { mutableStateOf(current.navigationAccentHex == null) }
    var navigationHexInput by rememberSaveable(current) { mutableStateOf(current.navigationAccentHex.orEmpty()) }
    val glass = AppearanceGlassMode.entries.firstOrNull { it.name == glassKey } ?: current.glassMode
    val cardShape = AppearanceCardShape.entries.firstOrNull { it.name == shapeKey } ?: current.cardShape
    val density = AppearanceDensity.entries.firstOrNull { it.name == densityKey } ?: current.density
    val motion = AppearanceMotion.entries.firstOrNull { it.name == motionKey } ?: current.motion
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
    ) else null
    // A previous failed confirmation may have changed the stored value. Re-confirming
    // the current UI value is meaningful only in that case, and still needs an explicit click.
    val requiresConfirmation = candidate != current || !applyError.isNullOrBlank()
    val canApply = !saving && candidate != null && requiresConfirmation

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
    val colors = MaterialTheme.colorScheme

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState())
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
                Text("Оформление", modifier = Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                    color = colors.onBackground)
            }
            Text("Настройте цвета, значки и декоративные эффекты поддерживаемых разделов. Предпросмотр не изменяет карту, личные данные или настройки доступа.",
                style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)

            AppearanceHeading("Основа оформления", "Выберите нейтральную или фирменную палитру DALVETER.")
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

            AppearanceHeading("Цвет интерфейса", "Выберите акцент выбранной основы или задайте собственный цвет.")
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val columns = dikoraTileColumns(maxWidth.value, LocalDensity.current.fontScale, 2, 208f, 8f)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.selectableGroup()) {
                    appearancePresets.chunked(columns).forEach { group ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                    modifier = Modifier.weight(1f),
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
                    modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget).dvTestTag("appearance-hue")
                        .semantics {
                            contentDescription = "Оттенок цвета"
                            stateDescription = "${hue.roundToInt()}°"
                        },
                )
                Text("Для точного оттенка и насыщенности используйте HEX.",
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }

            AppearanceHeading("Набор значков", "Выберите форму значков интерфейса. Показаны доступные наборы.")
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

            AppearanceHeading("Эффект стекла", "Имитация стекла на нижней панели, отдельных элементах и обновлённых панелях погоды: непрозрачный фон без размытия. Для читаемости интенсивность может быть ниже выбранной.")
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
            AppearanceHeading("Форма карточек", "Меняет скругление обновлённых карточек: на главной, в меню, профиле и погодных панелях. Остальные карточки пока сохраняют свою форму.")
            AppearanceChoiceGroup(AppearanceCardShape.entries.map { it.name to cardShapeTitle(it) },
                shapeKey, !saving, "appearance-shape") { shapeKey = it }
            AppearanceHeading("Плотность интерфейса", "Компактный вариант уменьшает отступы в поддерживаемых карточках и меню, но не размеры зон нажатия.")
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

            AppearanceHeading("Предпросмотр", "Палитры рассчитаны приложением. Карточка и панель показаны как примеры; режим анимаций указан текстом.")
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
                onClick = {
                    useDefault = true
                    hexInput = ""
                    packKey = AppearanceIconStyle.OUTLINE.name
                    baseKey = AppearanceBasePalette.NEUTRAL.name
                    hue = accentHue(null)
                    val defaults = AppearanceSettings()
                    glassKey = defaults.glassMode.name
                    intensity = defaults.glassIntensity.toFloat()
                    shapeKey = defaults.cardShape.name
                    densityKey = defaults.density.name
                    motionKey = defaults.motion.name
                    inheritNavigationAccent = defaults.navigationAccentHex == null
                    navigationHexInput = defaults.navigationAccentHex.orEmpty()
                },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.controlHeight).dvTestTag("appearance-reset"),
                shape = DikoraTokens.controlRadius,
            ) { Text("Сбросить выбор к стандартному") }
            Button(
                onClick = { if (canApply) confirmOpen = true },
                enabled = canApply,
                modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.controlHeight).dvTestTag("appearance-apply"),
                shape = DikoraTokens.controlRadius,
            ) { Text(if (saving) "Сохранение…" else "Сохранить оформление") }
            Text("В текущем сеансе изменения вступают в силу только после подтверждённого сохранения.",
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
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
            val shape = DikoraTokens.controlRadius
            val background = if (active) colors.primaryContainer else colors.surface
            val foreground = if (active) colors.onPrimaryContainer else colors.onSurface
            Row(
                Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget)
                    .dvTestTag("$tag-$key").clip(shape).background(background)
                    .border(1.dp, colors.outlineVariant, shape)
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
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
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
            Text(if (base == AppearanceBasePalette.NEUTRAL) "Сдержанная нейтральная основа" else "Фирменная фиолетовая основа DALVETER",
                style = MaterialTheme.typography.bodySmall, color = foreground)
        }
        RadioButton(selected = selected, onClick = null, enabled = enabled)
    }
}

private fun appearanceBaseTitle(base: AppearanceBasePalette): String = when (base) {
    AppearanceBasePalette.NEUTRAL -> "Графит"
    AppearanceBasePalette.VIOLET -> "Фиолетовый DALVETER"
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
