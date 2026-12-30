package ru.dikora.app.ui.screens

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PreferenceWriteResult
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearancePreferences
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.ui.theme.DalveterEditorialCard
import ru.dikora.app.ui.theme.DalveterRadius
import ru.dikora.app.ui.theme.DalveterSpacing
import ru.dikora.app.ui.theme.DalveterStatusChip
import ru.dikora.app.ui.theme.DalveterStroke
import ru.dikora.app.ui.theme.DikoraSecondaryButton
import ru.dikora.app.ui.theme.rememberDalveterSurfaces
import ru.dikora.app.ui.theme.resolveDalveterAppearanceScheme

/** Root-owned state; explicit, serialized confirmed writes use the existing local stores. */
internal class ReleaseV102SettingsState(
    private val context: Context,
    private val store: LocalStore,
    private val scope: CoroutineScope,
) {
    var darkTheme by mutableStateOf(store.isDarkTheme)
        private set
    var appearance by mutableStateOf(AppearancePreferences.readForRoot(context))
        private set
    var homeRegionId by mutableStateOf(store.homeRegionId)
        private set
    var saving by mutableStateOf(false)
        private set
    var applyError by mutableStateOf<String?>(null)
        private set

    fun chooseDarkTheme(requested: Boolean) {
        if (requested == darkTheme && applyError == null) return
        persist({ store.saveDarkTheme(requested) }) { darkTheme = requested }
    }

    fun chooseHomeRegion(requested: String?) {
        if (requested == homeRegionId && applyError == null) return
        persist({ store.saveHomeRegion(requested) }) { homeRegionId = requested }
    }

    fun applyAppearance(requested: AppearanceSettings) {
        if (requested == appearance && applyError == null) return
        persist({ AppearancePreferences.save(context, requested) }) { appearance = requested }
    }

    private fun persist(write: () -> PreferenceWriteResult, confirmed: () -> Unit) {
        if (saving) return
        saving = true
        applyError = null
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    try {
                        write()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: RuntimeException) {
                        PreferenceWriteResult.UNCERTAIN
                    }
                }
                when (result) {
                    PreferenceWriteResult.CONFIRMED -> confirmed()
                    PreferenceWriteResult.BLOCKED -> applyError =
                        "Запись настроек временно недоступна. На экране осталось прежнее значение."
                    PreferenceWriteResult.UNCERTAIN -> applyError =
                        "Сохранение не подтверждено. На экране осталось прежнее значение, " +
                            "но запись могла измениться. Повторите действие или проверьте после перезапуска."
                }
            } finally {
                saving = false
            }
        }
    }
}

@Composable
internal fun rememberReleaseV102SettingsState(context: Context, store: LocalStore): ReleaseV102SettingsState {
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    return remember(appContext, store, scope) { ReleaseV102SettingsState(appContext, store, scope) }
}

private fun paletteDisplayName(palette: AppearanceBasePalette): String = when (palette) {
    AppearanceBasePalette.SWISS -> "Swiss"
    AppearanceBasePalette.TAIGA_V2 -> "Тайга"
    AppearanceBasePalette.MARBLE_V2 -> "Мрамор"
    AppearanceBasePalette.AURORA_V2 -> "Северное сияние"
    AppearanceBasePalette.GRAPHITE_V2 -> "Графит"
    AppearanceBasePalette.WOOD_V2 -> "Дерево"
    AppearanceBasePalette.LAKE_V2 -> "Озеро"
    AppearanceBasePalette.STONE_V2 -> "Горный камень"
    else -> "Пользовательская"
}

/** Local profile and the existing full seven-style appearance editor, no mandatory account. */
@Composable
internal fun ReleaseV102SettingsScreen(state: ReleaseV102SettingsState) {
    var showAppearance by rememberSaveable { mutableStateOf(false) }
    var showLicenses by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = showAppearance) { if (!state.saving) showAppearance = false }
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss

    if (showAppearance) {
        Box(Modifier.fillMaxSize().testTag("v102-settings-appearance-editor")) {
            AppearanceScreen(
                current = state.appearance,
                previewScheme = ::resolveDalveterAppearanceScheme,
                onApply = state::applyAppearance,
                onBack = { if (!state.saving) showAppearance = false },
                saving = state.saving,
                applyError = state.applyError,
            )
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = DalveterSpacing.screenHorizontal, vertical = DalveterSpacing.sm)
                .testTag("v102-settings-screen"),
            verticalArrangement = Arrangement.spacedBy(DalveterSpacing.sm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Настройки",
                    modifier = Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium,
                    color = tokens.ink,
                )
                DalveterStatusChip(text = "Локально")
            }

            DalveterEditorialCard(
                modifier = Modifier.testTag("v104-profile-card"),
                elevated = true,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (LocalDensity.current.fontScale <= 1.4f) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .background(surfaces.cardSubtle, RoundedCornerShape(DalveterRadius.iconWell)),
                            contentAlignment = Alignment.Center,
                        ) {
                            ReleaseV104RenderedIcon("community", Modifier.size(40.dp))
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Профиль",
                            modifier = Modifier.semantics { heading() },
                            style = MaterialTheme.typography.titleLarge,
                            color = tokens.ink,
                        )
                        Text(
                            text = "Гость · локальный профиль",
                            modifier = Modifier.testTag("v102-settings-guest"),
                            style = MaterialTheme.typography.titleSmall,
                            color = tokens.accentText,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                Text(
                    text = "Вход в аккаунт не требуется. Настройки хранятся на устройстве.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.mutedInk,
                )
                HorizontalDivider(color = tokens.hairline)
                HomeRegionField(
                    selectedId = state.homeRegionId,
                    enabled = !state.saving,
                    onSelect = state::chooseHomeRegion,
                )
            }

            DalveterEditorialCard(elevated = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (LocalDensity.current.fontScale <= 1.4f) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .background(surfaces.cardSubtle, RoundedCornerShape(DalveterRadius.iconWell)),
                            contentAlignment = Alignment.Center,
                        ) {
                            ReleaseV104RenderedIcon("settings", Modifier.size(36.dp))
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Внешний вид",
                            modifier = Modifier.semantics { heading() },
                            style = MaterialTheme.typography.titleLarge,
                            color = tokens.ink,
                        )
                        Text(
                            text = "Палитра: ${paletteDisplayName(state.appearance.basePalette)} · ${if (state.darkTheme) "Тёмная" else "Светлая"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.mutedInk,
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .background(surfaces.cardSubtle, RoundedCornerShape(DalveterRadius.control))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Тёмная тема",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.ink,
                    )
                    Switch(
                        checked = state.darkTheme,
                        onCheckedChange = state::chooseDarkTheme,
                        enabled = !state.saving,
                        modifier = Modifier.testTag("v102-settings-dark"),
                    )
                }
                ReleaseV103PrimaryAction(
                    label = "Стиль, цвета и оформление",
                    onClick = { showAppearance = true },
                    modifier = Modifier.testTag("v102-settings-appearance"),
                    enabled = !state.saving,
                )
            }

            DikoraSecondaryButton(
                onClick = { showLicenses = true },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v102-settings-licenses"),
                enabled = !state.saving,
            ) {
                Text("Лицензии и источники")
            }

            if (state.saving) LinearProgressIndicator(Modifier.fillMaxWidth())
            state.applyError?.let {
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Spacer(Modifier.height(DalveterSpacing.xs))
        }
    }
    if (showLicenses) DalveterLicensesDialog(onDismiss = { showLicenses = false })
}
