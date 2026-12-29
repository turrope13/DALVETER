package ru.dikora.app.ui.screens

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PreferenceWriteResult
import ru.dikora.app.data.appearance.AppearancePreferences
import ru.dikora.app.data.appearance.AppearanceSettings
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

/** Local profile and the existing full seven-style appearance editor, no mandatory account. */
@Composable
internal fun ReleaseV102SettingsScreen(state: ReleaseV102SettingsState) {
    var showAppearance by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = showAppearance) { if (!state.saving) showAppearance = false }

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
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)
                .testTag("v102-settings-screen"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Настройки", Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
            Surface(Modifier.fillMaxWidth().testTag("v104-profile-card"),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface, shadowElevation = 3.dp,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (androidx.compose.ui.platform.LocalDensity.current.fontScale <= 1.4f)
                            ReleaseV104RenderedIcon("community", Modifier.size(58.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Профиль", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                            Text("Гость · локальный профиль", Modifier.testTag("v102-settings-guest"),
                                style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    Text("Вход в аккаунт не требуется. Настройки хранятся на устройстве.",
                        style = MaterialTheme.typography.bodyMedium)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    HomeRegionField(
                        selectedId = state.homeRegionId,
                        enabled = !state.saving,
                        onSelect = state::chooseHomeRegion,
                    )
                }
            }
            Surface(Modifier.fillMaxWidth(), shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface, shadowElevation = 3.dp,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (androidx.compose.ui.platform.LocalDensity.current.fontScale <= 1.4f)
                            ReleaseV104RenderedIcon("settings", Modifier.size(46.dp))
                        Text("Внешний вид", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                    }
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Тёмная тема", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        Switch(
                            checked = state.darkTheme,
                            onCheckedChange = state::chooseDarkTheme,
                            enabled = !state.saving,
                            modifier = Modifier.testTag("v102-settings-dark"),
                        )
                    }
                    ReleaseV103PrimaryAction(
                        "Стиль, цвета и оформление", onClick = { showAppearance = true },
                        modifier = Modifier.testTag("v102-settings-appearance"), enabled = !state.saving,
                    )
                }
            }
            if (state.saving) LinearProgressIndicator(Modifier.fillMaxWidth())
            state.applyError?.let { Text(it, color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium) }
        }
    }
}
