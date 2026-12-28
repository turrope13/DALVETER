package ru.dikora.app.ui.screens

import ru.dikora.app.ui.theme.dvTestTag
import ru.dikora.app.R
import androidx.compose.ui.res.painterResource
import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.DikoraExpeditionHeader
import ru.dikora.app.ui.theme.DikoraConfirmationDialog
import ru.dikora.app.ui.theme.DikoraInputField
import ru.dikora.app.ui.theme.DikoraLoadingState
import ru.dikora.app.ui.theme.DikoraErrorState
import ru.dikora.app.ui.theme.DikoraIllustratedEmptyState

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ru.dikora.app.data.safety.SafetyChecklistGroup
import ru.dikora.app.data.safety.SafetyChecklistItem
import ru.dikora.app.data.safety.SafetyChecklistKind
import ru.dikora.app.data.safety.SafetyContact
import ru.dikora.app.data.safety.SafetyLoadResult
import ru.dikora.app.data.safety.SafetyPlan
import ru.dikora.app.data.safety.SafetyPlanDraft
import ru.dikora.app.data.safety.SafetyPlanStatus
import ru.dikora.app.data.safety.SafetyReminderScheduler
import ru.dikora.app.data.safety.SafetyReminderState
import ru.dikora.app.data.safety.SafetyRepository
import ru.dikora.app.data.export.safetyPlanExportRecord
import ru.dikora.app.ui.components.LocalExportButton
import ru.dikora.app.data.safety.SafetySnapshot
import ru.dikora.app.data.safety.SafetyPlanFilter
import ru.dikora.app.data.safety.safetyPlanOverview
import ru.dikora.app.data.safety.safetyPlanPage
import ru.dikora.app.data.safety.safetyRemainingMinutes
import ru.dikora.app.data.safety.SafetyDeadlineStatus
import ru.dikora.app.data.safety.classifySafetyDeadline
import ru.dikora.app.data.safety.resolveSafetyDeadlineSelection
import ru.dikora.app.data.safety.SafetyTripType
import ru.dikora.app.data.safety.formatSafetyDate
import java.util.Calendar

private enum class SafetySection(val title: String) {
    PLANS("Планы"), CONTACTS("Контакты"), CHECKLISTS("Чек-листы"), GUIDES("Памятки")
}

@Composable
fun SafetyScreen(
    repository: SafetyRepository,
    reminderScheduler: SafetyReminderScheduler,
    initialPlanId: String? = null,
    onInitialPlanConsumed: () -> Unit = {},
    initialPlanDraft: SafetyPlanDraft? = null,
    onInitialPlanDraftConsumed: () -> Unit = {},
    initialOpenChecklists: Boolean = false,
    onInitialOpenChecklistsConsumed: () -> Unit = {},
    onSafetyPlanCreated: suspend (String) -> String? = { null },
    initialSwissOverview: Boolean = false,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val recovery = LocalSafetyRecoveryUi.current
    LaunchedEffect(recovery?.refresh) { recovery?.refresh?.invoke() }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var snapshot by remember { mutableStateOf<SafetySnapshot?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var section by rememberSaveable { mutableStateOf(SafetySection.PLANS) }
    // Entry intent is captured once. Consuming a directed plan/checklist must never switch it to an overview.
    var overviewEntry by rememberSaveable { mutableStateOf(initialSwissOverview && initialPlanId == null &&
        initialPlanDraft == null && !initialOpenChecklists) }
    var overviewRequested by rememberSaveable { mutableStateOf(overviewEntry) }
    var planEditId by rememberSaveable { mutableStateOf<String?>(null) }
    val planToEdit = snapshot?.plans?.singleOrNull { it.id == planEditId }
    var planPrefill by rememberSaveable(stateSaver = ru.dikora.app.SafetyPlanDraftSaver) { mutableStateOf<SafetyPlanDraft?>(null) }
    var showPlanForm by rememberSaveable { mutableStateOf(false) }
    var contactToEdit by remember { mutableStateOf<SafetyContact?>(null) }
    var showContactForm by remember { mutableStateOf(false) }
    var checklistItemToEdit by rememberSafetyChecklistEditSelection(repository)
    var checklistToAdd by rememberSaveable { mutableStateOf<SafetyChecklistKind?>(null) }
    var restoreBaseline by remember { mutableStateOf<List<SafetyChecklistGroup>?>(null) }
    var showReminderExplanation by remember { mutableStateOf(false) }
    var reminderState by remember { mutableStateOf<SafetyReminderState?>(null) }
    var busy by remember { mutableStateOf(false) }

    val refreshMutex = remember(repository) { Mutex() }
    suspend fun refresh() = refreshMutex.withLock {
        // A previous scheduling receipt cannot describe a refresh that is still running.
        reminderState = null
        when (val result = withContext(Dispatchers.IO) { repository.load() }) {
            is SafetyLoadResult.Success -> {
                val previousPlans = snapshot?.plans.orEmpty()
                snapshot = result.snapshot
                loadError = null
                reminderState = withContext(Dispatchers.IO) {
                    reminderScheduler.reconcile(previousPlans, repository::load)
                }
            }
            is SafetyLoadResult.Failure -> {
                loadError = result.message
                reminderState = SafetyReminderState.SYSTEM_UNAVAILABLE
            }
        }
    }
    suspend fun refreshSafely() {
        try {
            refresh()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            loadError = error.message ?: "Не удалось обновить данные безопасности."
            reminderState = SafetyReminderState.SYSTEM_UNAVAILABLE
        }
    }
    fun launchRefresh() { scope.launch { refreshSafely() } }
    // The foreground observation also covers Settings opened outside this launcher.
    val notificationSettingsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {}
    fun openNotificationSettings() {
        try {
            val destination = reminderScheduler.reminderNotificationSettingsIntent()
            try {
                notificationSettingsLauncher.launch(destination)
            } catch (missing: android.content.ActivityNotFoundException) {
                if (destination.action != Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS) throw missing
                notificationSettingsLauncher.launch(reminderScheduler.reminderNotificationSettingsIntent(preferChannel = false))
            }
        } catch (_: Exception) {
            scope.launch { snackbar.showSnackbar("Открой настройки Android → Приложения → DALVETER → Уведомления.") }
        }
    }
    fun openPhone(phone: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", phone, null)))
        } catch (_: Exception) {
            scope.launch { snackbar.showSnackbar("Не удалось открыть системный телефон.") }
        }
    }
    fun mutate(action: () -> Result<*>, after: (suspend () -> Unit)? = null) {
        if (busy || loadError != null) return
        busy = true
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) { action() }
                result.getOrThrow()
                refreshSafely()
                after?.invoke()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                refreshSafely()
                snackbar.showSnackbar(error.message ?: "Запись не подтверждена. Проверь актуальные данные перед повтором.")
            } finally { busy = false }
        }
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            launchRefresh()
        } else reminderState = SafetyReminderState.PERMISSION_REQUIRED
    }

    SafetyReminderForegroundRefresh(repository) {
        refreshSafely()
    }
    LaunchedEffect(initialOpenChecklists) {
        if (initialOpenChecklists) {
            section = SafetySection.CHECKLISTS
            onInitialOpenChecklistsConsumed()
        }
    }
    LaunchedEffect(initialPlanId, initialPlanDraft, snapshot) {
        val loaded = snapshot ?: return@LaunchedEffect
        if (initialPlanId != null) {
            val target = loaded.plans.singleOrNull { it.id == initialPlanId }
            if (target == null) {
                scope.launch { snackbar.showSnackbar("Связанный план SAFETY не найден. Исходная связь не удалена.") }
            } else {
                planEditId = target.id
                planPrefill = null
                showPlanForm = true
            }
            onInitialPlanConsumed()
        } else if (initialPlanDraft != null) {
            planEditId = null
            planPrefill = initialPlanDraft
            showPlanForm = true
            onInitialPlanDraftConsumed()
        }
    }
    val swiss = if (ru.dikora.app.ui.theme.LocalDalveterVisualGrammar.current == ru.dikora.app.ui.theme.DalveterVisualGrammar.SWISS)
        ru.dikora.app.ui.theme.resolveDalveterSwissPresentation(MaterialTheme.colorScheme,
            ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings.current) else null
    val activePlan = snapshot?.plans.orEmpty().any { it.status == SafetyPlanStatus.ACTIVE }
    val directedEntry = initialPlanId != null || initialPlanDraft != null || initialOpenChecklists
    val reminderUnavailable = reminderState == SafetyReminderState.SYSTEM_UNAVAILABLE ||
        reminderState == SafetyReminderState.PERMISSION_REQUIRED
    val overviewAvailable = swiss != null && overviewEntry && !directedEntry && snapshot != null &&
        loadError == null && !activePlan && !reminderUnavailable
    val showOverview = overviewAvailable && overviewRequested
    // Active or unreadable safety state always stays in the original Plans workflow; do not hide warning/112.
    LaunchedEffect(activePlan, loadError, directedEntry, reminderUnavailable, swiss == null) {
        if (overviewEntry && (activePlan || loadError != null || directedEntry || reminderUnavailable || swiss == null)) {
            if (overviewRequested && !directedEntry) section = SafetySection.PLANS
            overviewEntry = false
            overviewRequested = false
        }
    }
    fun openOverviewSection(target: SafetySection) {
        section = target
        overviewRequested = false
    }
    fun leaveSection() {
        if (overviewAvailable && !overviewRequested) overviewRequested = true else onBack()
    }
    BackHandler(enabled = true) { leaveSection() }
    // One original warning/action implementation serves both the overview and the existing Plans tab.
    val planWarning: @Composable (Modifier) -> Unit = { warningModifier ->
        Column(Modifier.fillMaxWidth().then(warningModifier).padding(horizontal = DikoraTokens.pageGutter, vertical = 4.dp)) {
            Text("Контроль возвращения", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                color = swiss?.accentText ?: androidx.compose.material3.LocalContentColor.current)
            Text("Локальные напоминания могут работать без интернета, но Android может задержать или заблокировать их. Приложение не отправляет сигналы спасателям или доверенным лицам автоматически.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = { showReminderExplanation = true },
                modifier = if (swiss != null) Modifier.heightIn(min = 48.dp) else Modifier,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp, vertical = 2.dp)) {
                Icon(painterResource(R.drawable.dv_action_bell), null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Настроить напоминания")
            }
            val reminderStatus = reminderState
            val reminderLabel = when (reminderStatus) {
                null -> "Проверяем локальные напоминания…"
                SafetyReminderState.PERMISSION_REQUIRED ->
                    "Напоминания заблокированы Android. Не рассчитывай на уведомление." +
                        if (snapshot?.plans.orEmpty().any { it.status == SafetyPlanStatus.ACTIVE && (it.returnAt ?: 0L) > 0L })
                            " Контрольное время сохранено в плане; его можно проверить вручную."
                        else ""
                else -> reminderStatus.label
            }
            Text(reminderLabel, style = MaterialTheme.typography.labelSmall,
                color = if (reminderStatus == SafetyReminderState.SYSTEM_UNAVAILABLE || reminderStatus == SafetyReminderState.PERMISSION_REQUIRED)
                    MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            if (reminderState == SafetyReminderState.PERMISSION_REQUIRED) {
                TextButton(onClick = ::openNotificationSettings,
                    modifier = if (swiss != null) Modifier.heightIn(min = 48.dp) else Modifier) { Text("Открыть настройки уведомлений Android") }
            }
            TextButton(onClick = { openPhone("112") },
                modifier = if (swiss != null) Modifier.heightIn(min = 48.dp) else Modifier) {
                Icon(painterResource(R.drawable.dv_outdoor_first_aid_emergency_phone), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Экстренная связь 112 — открыть телефон")
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        if (swiss != null) SwissSafetyHeader(swiss, ::leaveSection)
        else DikoraExpeditionHeader(
            title = "Безопасность",
            assetPath = "visual/bg_mountain_valley_sunset.webp",
            subtitle = "Личная безопасность · хранится на устройстве",
            icon = Icons.Rounded.Security,
            onBack = onBack
        )
        recovery?.let { SafetyRecoveryStatusPanel(it.state, swiss) }
        if (showOverview && swiss != null) {
            SwissSafetyOverview(
                tokens = swiss,
                modifier = Modifier.weight(1f),
                onContacts = { openOverviewSection(SafetySection.CONTACTS) },
                onReminders = { openOverviewSection(SafetySection.PLANS) },
                onGuides = { openOverviewSection(SafetySection.GUIDES) },
                warning = { planWarning(Modifier) }
            )
        } else {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutterCompact), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SafetySection.entries.forEach { item ->
                    if (swiss == null) FilterChip(selected = section == item, onClick = { section = item }, label = { Text(item.title) })
                    else FilterChip(selected = section == item, onClick = { section = item },
                        label = { Text(item.title) },
                        modifier = Modifier.heightIn(min = 48.dp).dvTestTag("swiss-safety-section-${item.name.lowercase()}"),
                        shape = androidx.compose.ui.graphics.RectangleShape,
                        colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                            containerColor = swiss.panel, labelColor = swiss.ink,
                            selectedContainerColor = swiss.selectionFill, selectedLabelColor = swiss.selectionInk))
                }
            }
            if (section == SafetySection.PLANS) {
                val warningModifier = if (swiss != null) Modifier.heightIn(
                    max = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp *
                        (if (recovery != null) 0.30f else 0.40f)).dp)
                    .verticalScroll(rememberScrollState()).dvTestTag("swiss-safety-warning-scroll") else Modifier
                planWarning(warningModifier)
            }
            if (snapshot != null && loadError == null) TextButton(onClick = ::launchRefresh, enabled = !busy) { Text("Обновить данные") }
            if (snapshot != null && loadError != null) {
                Text("Не удалось обновить SAFETY. Показаны предыдущие данные; изменения заблокированы.",
                    modifier = Modifier.padding(horizontal = DikoraTokens.pageGutter), color = MaterialTheme.colorScheme.error)
                TextButton(onClick = ::launchRefresh) { Text("Повторить чтение") }
            }
            when {
                snapshot == null -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (loadError == null) DikoraLoadingState(label = "Открываем планы безопасности")
                    else DikoraErrorState(loadError.orEmpty(), onRetry = ::launchRefresh, modifier = Modifier.padding(DikoraTokens.pageGutter))
                }
                else -> when (section) {
                    SafetySection.PLANS -> PlansSection(
                        plans = snapshot!!.plans, busy = busy || loadError != null, repository = repository,
                        onAdd = { planEditId = null; showPlanForm = true },
                        onEdit = { planEditId = it.id; showPlanForm = true },
                        onReturned = { plan -> mutate({ repository.setPlanStatus(plan.id, SafetyPlanStatus.RETURNED, plan) }) },
                        onCancel = { plan -> mutate({ repository.setPlanStatus(plan.id, SafetyPlanStatus.CANCELLED, plan) }) },
                        onDelete = { plan -> mutate({ repository.deletePlan(plan.id, plan) }) },
                        onExtend = { plan -> planEditId = plan.id; showPlanForm = true }
                    )
                    SafetySection.CONTACTS -> ContactsSection(
                        contacts = snapshot!!.contacts, busy = busy || loadError != null,
                        onAdd = { contactToEdit = null; showContactForm = true },
                        onEdit = { contactToEdit = it; showContactForm = true },
                        onDelete = { mutate({ repository.deleteContact(it.id, it) }) },
                        onDial = ::openPhone
                    )
                    SafetySection.CHECKLISTS -> ChecklistsSection(
                        groups = snapshot!!.checklists, busy = busy || loadError != null,
                        onToggle = { kind, item -> mutate({ repository.setChecklistChecked(kind, item.id, !item.checked, item) }) },
                        onAdd = { checklistToAdd = it },
                        onEdit = { kind, item -> checklistItemToEdit = kind to item },
                        onDelete = { kind, item -> mutate({ repository.deleteChecklistItem(kind, item.id, item) }) },
                        onAddBackup = {
                            snapshot?.checklists?.let { baseline ->
                                mutate({ repository.addBackupRouteChecklistItems(baseline) })
                            }
                        },
                        onRestore = { restoreBaseline = snapshot?.checklists }
                    )
                    SafetySection.GUIDES -> SafetyGuidesSection()
                }
            }
        }
        SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.CenterHorizontally))
    }

    if (showPlanForm && snapshot != null && (planEditId == null || planToEdit != null)) SafetyPlanDialog(planToEdit, prefill = planPrefill, canSave = !busy && loadError == null, onDismiss = { showPlanForm = false; planPrefill = null }) { draft, expectedUpdatedAt ->
        val shouldLinkCreatedPlan = planPrefill != null
        var createdPlanId: String? = null
        mutate({
            repository.savePlan(draft, expectedUpdatedAt).also { saved ->
                if (draft.id == null) createdPlanId = saved.getOrNull()?.id
            }
        }) {
            showPlanForm = false
            planPrefill = null
             if (shouldLinkCreatedPlan) createdPlanId?.let { id -> onSafetyPlanCreated(id)?.let { snackbar.showSnackbar(it) } }
        }
    }
    if (showContactForm && snapshot != null) {
        val baseline = contactToEdit
        SafetyContactDialog(baseline, onDismiss = { showContactForm = false; contactToEdit = null }) { id, name, phone, relation ->
            mutate({ repository.saveContact(id, name, phone, relation, baseline) }) { showContactForm = false; contactToEdit = null }
        }
    }
    checklistToAdd?.let { kind -> SafetyChecklistTextDialog("Добавить пункт", "Название пункта", onDismiss = { checklistToAdd = null }) { text ->
        mutate({ repository.addChecklistItem(kind, text) }) { checklistToAdd = null }
    } }
    checklistItemToEdit?.let { (kind, item) -> SafetyChecklistTextDialog("Изменить пункт", "Название пункта", item.title, onDismiss = { checklistItemToEdit = null }) { text ->
        mutate({ repository.updateChecklistItem(kind, item.id, text, item) }) { checklistItemToEdit = null }
    } }
    restoreBaseline?.let { baseline -> AlertDialog(
        onDismissRequest = { restoreBaseline = null },
        title = { Text("Вернуть стандартные чек-листы?") },
        text = { Text("Текущие пункты чек-листов будут заменены исходным набором. Планы и контакты не изменятся.") },
        confirmButton = { TextButton(onClick = { mutate({ repository.restoreDefaultChecklists(baseline) }) { restoreBaseline = null } }) { Text("Восстановить") } },
        dismissButton = { TextButton(onClick = { restoreBaseline = null }) { Text("Отмена") } }
    )
    }
    if (showReminderExplanation) AlertDialog(
        onDismissRequest = { showReminderExplanation = false },
        title = { Text("Локальные напоминания") },
        text = { Text("DALVETER использует неточные локальные напоминания о времени возвращения. На Android 13 и новее требуется разрешение на уведомления. Без него, при ограничениях энергосбережения, перезапуске или настройках устройства доставка может задержаться или не состояться. Точное время и постоянный GPS не используются.") },
        confirmButton = { TextButton(onClick = {
            showReminderExplanation = false
            if (android.os.Build.VERSION.SDK_INT >= 33 && !reminderScheduler.runtimeNotificationPermissionGranted()) {
                notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            } else if (runCatching { reminderScheduler.notificationsAllowed() }.getOrDefault(false)) {
                launchRefresh()
            } else {
                openNotificationSettings()
            }
        }) { Text(if (android.os.Build.VERSION.SDK_INT >= 33 && !reminderScheduler.runtimeNotificationPermissionGranted()) "Разрешить уведомления" else "Проверить настройки") } },
        dismissButton = { TextButton(onClick = { showReminderExplanation = false }) { Text("Позже") } }
    )
}

@Composable
private fun ColumnScope.PlansSection(
    plans: List<SafetyPlan>, busy: Boolean, repository: SafetyRepository,
    onAdd: () -> Unit, onEdit: (SafetyPlan) -> Unit, onReturned: (SafetyPlan) -> Unit,
    onCancel: (SafetyPlan) -> Unit, onDelete: (SafetyPlan) -> Unit, onExtend: (SafetyPlan) -> Unit
) {
    var terminalAction by remember { mutableStateOf<Pair<SafetyPlan, SafetyPlanStatus>?>(null) }
    var deleteTarget by remember { mutableStateOf<SafetyPlan?>(null) }
    var filter by rememberSaveable { mutableStateOf(SafetyPlanFilter.ALL) }
    var planQuery by rememberSaveable { mutableStateOf("") }
    var requestedPage by rememberSaveable { mutableStateOf(0) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(15_000L)
        }
    }
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
        Button(onClick = onAdd, enabled = !busy, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(DikoraTokens.controlHeight).dvTestTag("dv_safety_add"), shape = DikoraTokens.controlRadius) {
            Icon(Icons.Rounded.Add, null); Spacer(Modifier.width(7.dp)); Text("Создать план безопасности")
        }
        Spacer(Modifier.height(12.dp))
        if (plans.isEmpty()) SafetyEmpty("Планов пока нет", "Сохрани место и контрольное время возвращения перед поездкой.", plans = true)
        val overview = remember(plans, now, filter) { safetyPlanOverview(plans, now, filter) }
        OutlinedTextField(planQuery, { planQuery = it.take(256); requestedPage = 0 },
            label = { Text("Поиск по названию, месту и типу") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SafetyPlanFilter.entries.forEach { option -> androidx.compose.material3.FilterChip(selected = option == filter, onClick = { filter = option; requestedPage = 0 }, label = { Text(option.label) }) }
        }
        val page = remember(overview.plans, planQuery, requestedPage) { safetyPlanPage(overview.plans, planQuery, requestedPage) }
        val dueCount = overview.due
        val approachingCount = overview.approaching
        if (overview.ambiguousIds > 0) Text("Записей с неоднозначным ID: ${overview.ambiguousIds}. Они исключены из списка действий; данные не удалены.", color = MaterialTheme.colorScheme.error)
        if (overview.missingDeadline > 0 || overview.missingContact > 0 || overview.missingPlace > 0) Text("Без контрольного времени: ${overview.missingDeadline} · без доверенного лица: ${overview.missingContact} · без места: ${overview.missingPlace}")
        if (plans.isNotEmpty() && page.plans.isEmpty()) Text("Нет однозначных записей по запросу и фильтру.")
        if (dueCount > 0 || approachingCount > 0) {
            Card(Modifier.fillMaxWidth().padding(bottom = 10.dp), colors = CardDefaults.cardColors(containerColor = if (dueCount > 0) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Контрольное время", fontWeight = FontWeight.Bold, color = if (dueCount > 0) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer)
                    Text("Наступило: $dueCount · приближается: $approachingCount", style = MaterialTheme.typography.bodyMedium, color = if (dueCount > 0) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
        }
        if (page.total > 0) Text("Найдено: ${page.total} · страница ${page.page + 1} из ${page.pages}", style = MaterialTheme.typography.bodySmall)
        page.plans.forEach { plan ->
            Card(Modifier.fillMaxWidth().padding(bottom = 10.dp), shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(15.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(plan.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${plan.type.label} · ${plan.status.label}", style = MaterialTheme.typography.labelMedium, color = if (plan.status == SafetyPlanStatus.ACTIVE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(enabled = !busy, onClick = { onEdit(plan) }) { Icon(painterResource(R.drawable.dv_action_edit), "Изменить план") }
                        IconButton(enabled = !busy, onClick = { deleteTarget = plan }) { Icon(painterResource(R.drawable.dv_action_trash), "Удалить план", tint = MaterialTheme.colorScheme.error) }
                    }
                    when (classifySafetyDeadline(plan, now)) {
                        SafetyDeadlineStatus.DUE_OR_OVERDUE -> Text("Контрольное время наступило. Проверь состояние плана.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                        SafetyDeadlineStatus.APPROACHING -> Text("До контрольного времени не более 30 минут.", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                        else -> Unit
                    }
                    safetyRemainingMinutes(plan, now)?.takeIf { it > 0 }?.let { Text("До контрольного времени: ${it / 60} ч ${it % 60} мин", style = MaterialTheme.typography.bodySmall) }
                    if (plan.place.isNotBlank()) Text("Место: ${plan.place}", modifier = Modifier.padding(top = 7.dp), style = MaterialTheme.typography.bodyMedium)
                    Text(plan.returnAt?.let { "Контроль возвращения: ${formatSafetyDate(it)}" } ?: "Контрольное время не задано", modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium)
                    if (plan.participants.isNotBlank()) Text("Участники: ${plan.participants}", modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall)
                    if (plan.trustedContact.isNotBlank()) Text("Доверенное лицо: ${plan.trustedContact}", modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall)
                    if (plan.notes.isNotBlank()) Text(plan.notes, modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LocalExportButton(
                        request = ru.dikora.app.data.export.LocalExportRequest("SAFETY", "PLAN", plan.id, "SAFETY-${plan.title}")
                    )
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (plan.status == SafetyPlanStatus.ACTIVE) {
                            TextButton(enabled = !busy, onClick = { terminalAction = plan to SafetyPlanStatus.RETURNED }) { Icon(painterResource(R.drawable.dv_action_success), null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Я вернулся") }
                            TextButton(enabled = !busy, onClick = { onExtend(plan) }) { Text("Продлить / изменить время") }
                            TextButton(enabled = !busy, onClick = { terminalAction = plan to SafetyPlanStatus.CANCELLED }) { Text("Отменить") }
                        }
                    }
                }
            }
        }
        if (page.pages > 1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = { requestedPage = page.page - 1 }, enabled = page.page > 0) { Text("Назад") }
            TextButton(onClick = { requestedPage = page.page + 1 }, enabled = page.page + 1 < page.pages) { Text("Далее") }
        }
        Spacer(Modifier.height(DikoraTokens.pageGutter))
    }
    terminalAction?.let { (plan, status) ->
        val returning = status == SafetyPlanStatus.RETURNED
        val current = plans.singleOrNull { it.id == plan.id } == plan
        AlertDialog(
            onDismissRequest = { terminalAction = null },
            title = { Text(if (returning) "Подтвердить возвращение?" else "Отменить план?") },
            text = {
                Text(if (current) "«${plan.title}» перестанет быть активным. Напоминания о возвращении по этому плану будут отключены."
                    else "План изменился. Закрой окно и проверь актуальный план.")
            },
            confirmButton = {
                TextButton(enabled = !busy && current, onClick = {
                    terminalAction = null
                    if (returning) onReturned(plan) else onCancel(plan)
                }) { Text(if (returning) "Подтвердить возвращение" else "Отменить план") }
            },
            dismissButton = { TextButton(onClick = { terminalAction = null }) { Text("Оставить активным") } }
        )
    }
    deleteTarget?.let { plan -> DikoraConfirmationDialog(
        title = "Удалить план?",
        message = "«${plan.title}» будет удалён с устройства.",
        confirmLabel = "Удалить",
        destructive = true,
        onConfirm = { onDelete(plan); deleteTarget = null },
        onDismiss = { deleteTarget = null }
    ) }
}

@Composable
private fun SafetyPlanDialog(plan: SafetyPlan?, prefill: SafetyPlanDraft? = null, canSave: Boolean = true, onDismiss: () -> Unit, onSave: (SafetyPlanDraft, Long?) -> Unit) {
    val context = LocalContext.current
    val originalVersion = rememberSaveable(plan?.id) { plan?.updatedAt ?: 0L }.takeIf { it > 0L }
    var title by rememberSaveable(plan?.id, prefill) { mutableStateOf(plan?.title ?: prefill?.title.orEmpty()) }
    var type by rememberSaveable(plan?.id, prefill) { mutableStateOf(plan?.type ?: prefill?.type ?: SafetyTripType.FISHING) }
    var place by rememberSaveable(plan?.id, prefill) { mutableStateOf(plan?.place ?: prefill?.place.orEmpty()) }
    var returnAt by rememberSaveable(plan?.id, prefill) { mutableStateOf(plan?.returnAt ?: prefill?.returnAt) }
    var invalidDeadlineSelection by rememberSaveable(plan?.id, prefill) { mutableStateOf(false) }
    var participants by rememberSaveable(plan?.id, prefill) { mutableStateOf(plan?.participants ?: prefill?.participants.orEmpty()) }
    var trusted by rememberSaveable(plan?.id, prefill) { mutableStateOf(plan?.trustedContact ?: prefill?.trustedContact.orEmpty()) }
    var notes by rememberSaveable(plan?.id, prefill) { mutableStateOf(plan?.notes ?: prefill?.notes.orEmpty()) }
    var error by rememberSaveable(plan?.id, prefill) { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (plan == null) "Новый план безопасности" else "Изменить план") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                DikoraInputField(title, { title = it; error = null }, label = "Название поездки *", modifier = Modifier.dvTestTag("dv_safety_name"), singleLine = true)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    SafetyTripType.entries.forEach { item -> FilterChip(selected = type == item, onClick = { type = item }, label = { Text(item.label) }) }
                }
                DikoraInputField(place, { place = it }, label = "Место или район", singleLine = true)
                Text("Контрольное время возвращения", modifier = Modifier.padding(top = 11.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        val calendar = Calendar.getInstance().apply { timeInMillis = returnAt ?: (System.currentTimeMillis() + 2 * 60 * 60 * 1000L) }
                        val zone = calendar.timeZone.toZoneId()
                        DatePickerDialog(context, { _, year, month, day ->
                            TimePickerDialog(context, { _, hour, minute ->
                                val selected = resolveSafetyDeadlineSelection(returnAt, year, month, day, hour, minute, zone)
                                invalidDeadlineSelection = selected == null
                                if (selected != null) returnAt = selected
                            }, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE), true).show()
                        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
                    }) { Text(returnAt?.let(::formatSafetyDate) ?: "Выбрать дату и время") }
                    if (returnAt != null || invalidDeadlineSelection) TextButton(onClick = {
                        returnAt = null
                        invalidDeadlineSelection = false
                    }) { Text("Очистить") }
                }
                if (invalidDeadlineSelection) Text(
                    "Это время не существует или повторяется в текущем часовом поясе. Выбери другое время или очисти поле.",
                    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall
                )
                DikoraInputField(participants, { participants = it }, label = "Участники", minLines = 1, maxLines = 3, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
                DikoraInputField(trusted, { trusted = it }, label = "Доверенное лицо / контакт", minLines = 1, maxLines = 2)
                DikoraInputField(notes, { notes = it }, label = "Дополнительная информация", minLines = 2, maxLines = 5)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                Text("Поля необязательны, кроме названия. Данные остаются в отдельном локальном хранилище.", modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(enabled = canSave && !invalidDeadlineSelection, modifier = Modifier.dvTestTag("dv_safety_save"), onClick = {
            if (title.isBlank()) error = "Укажи название поездки."
            else onSave(SafetyPlanDraft(plan?.id, title, type, place, returnAt, participants, trusted, notes), originalVersion)
        }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
private fun ColumnScope.ContactsSection(contacts: List<SafetyContact>, busy: Boolean, onAdd: () -> Unit, onEdit: (SafetyContact) -> Unit, onDelete: (SafetyContact) -> Unit, onDial: (String) -> Unit) {
    var deleteTarget by remember { mutableStateOf<SafetyContact?>(null) }
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
        Button(onClick = onAdd, enabled = !busy, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(DikoraTokens.controlHeight), shape = DikoraTokens.controlRadius) { Icon(Icons.Rounded.Add, null); Spacer(Modifier.width(7.dp)); Text("Добавить контакт") }
        Spacer(Modifier.height(12.dp))
        if (contacts.isEmpty()) SafetyEmpty("Контактов пока нет", "Добавь доверенного человека. Нажатие на телефон откроет системный набор номера.")
        contacts.forEach { contact ->
            Card(Modifier.fillMaxWidth().padding(bottom = 9.dp), shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(Modifier.padding(start = 15.dp, end = 5.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(contact.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        if (contact.relationship.isNotBlank()) Text(contact.relationship, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        TextButton(onClick = { onDial(contact.phone) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp, vertical = 2.dp)) {
                            Icon(painterResource(R.drawable.dv_outdoor_first_aid_emergency_phone), null, Modifier.size(16.dp)); Spacer(Modifier.width(5.dp)); Text(contact.phone)
                        }
                    }
                    IconButton(enabled = !busy, onClick = { onEdit(contact) }) { Icon(painterResource(R.drawable.dv_action_edit), "Изменить") }
                    IconButton(enabled = !busy, onClick = { deleteTarget = contact }) { Icon(painterResource(R.drawable.dv_action_trash), "Удалить", tint = MaterialTheme.colorScheme.error) }
                }
            }
        }
        Text("Вызов не выполняется автоматически. DALVETER не отправляет SMS и не передаёт координаты.", modifier = Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    deleteTarget?.let { contact -> AlertDialog(onDismissRequest = { deleteTarget = null }, title = { Text("Удалить контакт?") }, text = { Text(contact.name) }, confirmButton = { TextButton(onClick = { onDelete(contact); deleteTarget = null }) { Text("Удалить") } }, dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Отмена") } }) }
}

@Composable
private fun SafetyContactDialog(contact: SafetyContact?, onDismiss: () -> Unit, onSave: (String?, String, String, String) -> Unit) {
    var name by rememberSaveable(contact?.id) { mutableStateOf(contact?.name.orEmpty()) }
    var phone by rememberSaveable(contact?.id) { mutableStateOf(contact?.phone.orEmpty()) }
    var relation by rememberSaveable(contact?.id) { mutableStateOf(contact?.relationship.orEmpty()) }
    var error by rememberSaveable(contact?.id) { mutableStateOf<String?>(null) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (contact == null) "Экстренный контакт" else "Изменить контакт") },
        text = { Column {
            DikoraInputField(name, { name = it; error = null }, label = "Имя *", singleLine = true)
            DikoraInputField(phone, { phone = it; error = null }, label = "Телефон *", singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
            DikoraInputField(relation, { relation = it }, label = "Кем приходится / комментарий", singleLine = true)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Text("Контакты сохраняются только на устройстве.", modifier = Modifier.padding(top = 5.dp), style = MaterialTheme.typography.bodySmall)
        } },
        confirmButton = { TextButton(onClick = { if (name.isBlank() || phone.isBlank()) error = "Заполни имя и телефон." else onSave(contact?.id, name, phone, relation) }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } })
}

@Composable
private fun ColumnScope.ChecklistsSection(groups: List<SafetyChecklistGroup>, busy: Boolean, onToggle: (SafetyChecklistKind, SafetyChecklistItem) -> Unit, onAdd: (SafetyChecklistKind) -> Unit, onEdit: (SafetyChecklistKind, SafetyChecklistItem) -> Unit, onDelete: (SafetyChecklistKind, SafetyChecklistItem) -> Unit, onAddBackup: () -> Unit, onRestore: () -> Unit) {
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
        Text("Общий чек-лист безопасности для всех поездок. Резервные пункты можно добавить без сброса отметок.", style = MaterialTheme.typography.bodySmall)
        TextButton(enabled = !busy, onClick = onAddBackup) { Text("Добавить недостающие резервные пункты") }
        TextButton(enabled = !busy, onClick = onRestore, modifier = Modifier.align(Alignment.End)) { Icon(painterResource(R.drawable.dv_action_refresh), null, Modifier.size(17.dp)); Spacer(Modifier.width(4.dp)); Text("Восстановить стандартные") }
        groups.sortedBy { it.kind.ordinal }.forEach { group ->
            Card(Modifier.fillMaxWidth().padding(bottom = 10.dp), shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(13.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(group.kind.label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        TextButton(enabled = !busy, onClick = { onAdd(group.kind) }) { Icon(Icons.Rounded.Add, null, Modifier.size(16.dp)); Text("Добавить") }
                    }
                    group.items.forEach { item ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = item.checked, enabled = !busy, onCheckedChange = { onToggle(group.kind, item) })
                            Text(item.title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = if (item.checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                            IconButton(enabled = !busy, onClick = { onEdit(group.kind, item) }) { Icon(painterResource(R.drawable.dv_action_edit), "Изменить пункт", Modifier.size(18.dp)) }
                            IconButton(enabled = !busy, onClick = { onDelete(group.kind, item) }) { Icon(painterResource(R.drawable.dv_action_trash), "Удалить пункт", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SafetyChecklistTextDialog(title: String, label: String, initial: String = "", onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by rememberSafetyChecklistDraftText(title, initial)
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) }, text = { DikoraInputField(text, { text = it }, label = label, singleLine = true) },
        confirmButton = { TextButton(onClick = { if (text.isNotBlank()) onSave(text) }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } })
}

@Composable
private fun ColumnScope.SafetyGuidesSection() {
    val guides = listOf(
        "Потерялся в лесу или незнакомой местности" to "Остановись в безопасном месте, оцени обстановку и постарайся связаться с доверенным лицом или местной экстренной службой. Не продолжай путь наугад. Береги заряд телефона и сообщи ориентиры, если можешь.",
        "Переохлаждение" to "Перейди в укрытие от ветра и влаги, попроси помощи и свяжись с экстренной службой при ухудшении состояния. Не оставляй человека одного; следуй указаниям диспетчера или медицинского специалиста.",
        "Перегрев" to "Прекрати нагрузку, перейди в более прохладное место и попроси помощи. При спутанности сознания, обмороке или быстром ухудшении немедленно обратись в экстренную службу и выполняй указания диспетчера.",
        "Гроза и ухудшение погоды" to "Прекрати деятельность на воде и открытых возвышенных местах, ищи безопасное укрытие. Держись подальше от воды и отдельных высоких объектов. Следуй местным предупреждениям и не выходи до улучшения условий.",
        "Травма" to "Обеспечь безопасность места, оцени необходимость срочной помощи и свяжись с местной экстренной службой при угрозе жизни или серьёзной травме. Не перемещай пострадавшего, если это может ухудшить состояние, кроме непосредственной опасности.",
        "Опасность на воде и льду" to "Не выходи на сомнительный лёд и не рискуй, пытаясь спасать человека самостоятельно. Позови помощь и вызови местную экстренную службу; следуй указаниям диспетчера. На воде используй подходящий спасательный жилет."
    )
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
        Text("Краткие общие ориентиры, не медицинская инструкция. При угрозе жизни, ухудшении состояния или сомнениях обращайся в местную экстренную службу и следуй указаниям специалистов.", modifier = Modifier.padding(top = 8.dp, bottom = 12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        guides.forEach { (title, body) ->
            Card(Modifier.fillMaxWidth().padding(bottom = 9.dp), shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(15.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(body, modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyMedium, lineHeight = 23.sp)
                }
            }
        }
    }
}

@Composable
private fun SafetyEmpty(title: String, body: String, plans: Boolean = false) = DikoraIllustratedEmptyState(
    title = title,
    body = body,
    assetPath = if (plans) "visual/dv_state_empty_trips.webp" else "visual/dv_state_empty_contacts.webp",
    fallbackIcon = Icons.Rounded.Security
)

