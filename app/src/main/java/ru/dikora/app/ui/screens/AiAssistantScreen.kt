package ru.dikora.app.ui.screens

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities

import ru.dikora.app.ui.theme.dvTestTag
import ru.dikora.app.ui.theme.DalveterSwissTokens
import ru.dikora.app.ui.theme.DalveterVisualGrammar
import ru.dikora.app.ui.theme.LocalDalveterVisualGrammar
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.resolveDalveterSwissPresentation
import ru.dikora.app.ui.theme.DikoraAssetImage
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceGlassMode
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.automirrored.rounded.Send
import ru.dikora.app.R
import ru.dikora.app.ui.theme.DalveterAssetIcon
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.mapSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import ru.dikora.app.data.ai.ActionDraftStatus
import ru.dikora.app.data.ai.AiActionDraft
import ru.dikora.app.data.ai.AiAnswerRating
import ru.dikora.app.data.ai.AiConversation
import ru.dikora.app.data.ai.AiInsightBatch
import ru.dikora.app.data.ai.insightAccess
import ru.dikora.app.data.ai.AiLaunchContext
import ru.dikora.app.data.ai.AiLoadResult
import ru.dikora.app.data.ai.AiMessage
import ru.dikora.app.data.ai.AiMessageRole
import ru.dikora.app.data.ai.AiMode
import ru.dikora.app.data.ai.AiPreferences
import ru.dikora.app.data.ai.AiModule
import ru.dikora.app.data.ai.AiRepository
import ru.dikora.app.data.ai.PcServerSessionGrant
import ru.dikora.app.data.ai.PcV2Codec
import ru.dikora.app.data.ai.AiProviderMode
import ru.dikora.app.data.ai.isReservedAiPilotCommand
import ru.dikora.app.data.ai.AiSource
import ru.dikora.app.data.ai.AiWriteResult
import ru.dikora.app.ui.theme.DikoraModuleHeader
import ru.dikora.app.ui.theme.DikoraTokens

internal enum class AiComposerRoute { EXPLICIT_PROVIDER, OFFLINE, PC_SESSION }

/** UI preflight only. Repository remains the authority for actual remote eligibility and data policy. */
internal fun selectAiComposerRoute(provider: AiProviderMode?, mode: AiMode, raw: String, plainContext: Boolean): AiComposerRoute =
    when {
        provider == AiProviderMode.ONLY_LOCAL || provider == AiProviderMode.ONLY_CLOUD || provider == AiProviderMode.DISABLED ->
            AiComposerRoute.EXPLICIT_PROVIDER
        provider != AiProviderMode.AUTO || mode != AiMode.LOCAL || !plainContext ||
            !PcV2Codec.validQuestion(raw) || !PcV2Codec.validQuestion(raw.trim()) || isReservedAiPilotCommand(raw) ->
            AiComposerRoute.OFFLINE
        else -> AiComposerRoute.PC_SESSION
    }

private data class PcPendingQuestion(val text: String, val fromComposer: Boolean, val composerDraft: String?, val owner: AiReplyOwner)

private val AiDraftsSaver = mapSaver<Map<String, String>>(
    save = { it },
    restore = { saved -> saved.mapValues { (_, text) -> text as String } }
)

@Composable
fun AiAssistantScreen(
    repository: AiRepository,
    launchContext: AiLaunchContext,
    initialQuestion: String? = null,
    onInitialQuestionConsumed: () -> Unit = {},
    onBack: () -> Unit,
    onOpenSource: (AiSource) -> Unit
) {
    val scope = rememberCoroutineScope()
    val visibleLaunchContext by rememberUpdatedState(launchContext)
    val clipboard = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current
    val conversationListState = rememberLazyListState()
    var snapshot by remember { mutableStateOf<ru.dikora.app.data.ai.AiSnapshot?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var selectedConversationId by rememberSaveable(launchContext) { mutableStateOf<String?>(null) }
    var conversationSelectionInitialized by rememberSaveable(launchContext) { mutableStateOf(false) }
    var drafts by key("assistantConversationDrafts") {
        rememberSaveable(launchContext, stateSaver = AiDraftsSaver) {
            mutableStateOf(emptyMap<String, String>())
        }
    }
    var selectedMode by remember { mutableStateOf(AiMode.LOCAL) }
    var processing by remember { mutableStateOf(false) }
    var activeJob by remember { mutableStateOf<Job?>(null) }
    var activeReplyOwner by remember { mutableStateOf<AiReplyOwner?>(null) }
    var streamingOutput by remember { mutableStateOf<String?>(null) }
    val visibleStream = streamingOutput.takeIf { activeReplyOwner?.matches(launchContext, selectedConversationId) == true }
    var showAiSettings by remember { mutableStateOf(false) }
    var showSwissChatMenu by remember { mutableStateOf(false) }
    var pcGrant by remember(repository, launchContext) { mutableStateOf<PcServerSessionGrant?>(null) }
    var pcDeclined by remember(repository, launchContext) { mutableStateOf(false) }
    var pcPending by remember(repository, launchContext, selectedConversationId) { mutableStateOf<PcPendingQuestion?>(null) }
    var pcChecking by remember(repository, launchContext) { mutableStateOf(false) }
    var pcEpoch by remember(repository, launchContext) { mutableLongStateOf(0L) }
    fun revokePcSession() {
        pcEpoch++
        pcGrant?.revoke()
        pcGrant = null
    }
    DisposableEffect(repository, launchContext) {
        onDispose { pcGrant?.revoke() }
    }
    var showGuide by rememberSaveable { mutableStateOf(false) }
    var showSwissVisionReport by remember { mutableStateOf(false) }
    var showQwenSetup by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<AiConversation?>(null) }
    var showClearHistory by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var showInsights by remember { mutableStateOf(false) }
    val insightAccess = snapshot?.preferences?.insightAccess()
    var insightBatch by remember(repository, insightAccess) { mutableStateOf<AiInsightBatch?>(null) }
    var insightLoading by remember(repository, insightAccess) { mutableStateOf(false) }
    var insightUpdatedAt by remember(repository, insightAccess) { mutableStateOf<Long?>(null) }
    var insightRefresh by remember(repository) { mutableIntStateOf(0) }
    val insights = insightBatch?.takeIf { it.access == insightAccess }?.answers.orEmpty()
    val insightWarnings = insightBatch?.warnings.orEmpty()
    var mutationLoading by remember { mutableStateOf(false) }
    var actionNotice by remember { mutableStateOf<String?>(null) }

    val question = drafts[selectedConversationId.orEmpty()].orEmpty()
    fun updateDraft(conversationId: String?, text: String) {
        val key = conversationId.orEmpty()
        drafts = if (text.isEmpty()) drafts - key else drafts + (key to text)
    }
    fun selectCreatedConversation(createdId: String) {
        if (selectedConversationId == null) {
            updateDraft(createdId, drafts[""].orEmpty())
            updateDraft(null, "")
        }
        selectedConversationId = createdId
    }

    fun reloadSnapshot() {
        scope.launch {
            when (val res = withContext(Dispatchers.IO) { repository.load() }) {
                is AiLoadResult.Success -> snapshot = res.snapshot
                is AiLoadResult.Failure -> error = res.message
            }
        }
    }

    // A caller can still supply the same prompt after saved-state restoration.
    var appliedPrompt by rememberSaveable(launchContext) { mutableStateOf<String?>(null) }
    LaunchedEffect(launchContext, initialQuestion) {
        val prompt = initialQuestion?.take(AiRepository.MAX_USER_MESSAGE_LENGTH)
        if (prompt == null) {
            appliedPrompt = null
        } else if (prompt != appliedPrompt) {
            appliedPrompt = prompt
            selectedConversationId = null
            conversationSelectionInitialized = true
            updateDraft(null, prompt)
            showHistory = false
            onInitialQuestionConsumed()
        }
    }
    LaunchedEffect(repository, launchContext) {
        when (val result = withContext(Dispatchers.IO) { repository.load() }) {
            is AiLoadResult.Success -> {
                snapshot = result.snapshot
                selectedMode = result.snapshot.preferences.mode
                if (!conversationSelectionInitialized) {
                    if (launchContext.module == null && launchContext.recordId == null) {
                        selectedConversationId = result.snapshot.conversations.firstOrNull()?.id
                    }
                    conversationSelectionInitialized = true
                } else if (result.snapshot.conversations.none { it.id == selectedConversationId }) {
                    selectedConversationId = null
                }
            }
            is AiLoadResult.Failure -> error = result.message
        }
    }

    LaunchedEffect(repository, insightAccess, insightRefresh) {
        if (insightAccess == null) return@LaunchedEffect
        insightLoading = true
        try {
            val result = withContext(Dispatchers.IO) { repository.loadInsightBatch() }
            insightBatch = result.takeIf { it.access == insightAccess || it.access == null }
            insightUpdatedAt = System.currentTimeMillis().takeIf { result.access == insightAccess }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            insightBatch = AiInsightBatch(null, emptyList(), listOf("Локальная аналитика временно недоступна."))
            insightUpdatedAt = null
        } finally {
            insightLoading = false
        }
    }

    val current = snapshot
    LaunchedEffect(current?.conversations) {
        if (current != null) {
            val savedIds = current.conversations.mapTo(mutableSetOf()) { it.id }
            drafts = drafts.filterKeys { it.isEmpty() || it in savedIds }
        }
    }
    val conversation = current?.conversations?.singleOrNull { it.id == selectedConversationId }
    val messageCount = conversation?.messages?.size ?: 0
    LaunchedEffect(conversation?.id, messageCount, processing) {
        if (processing || messageCount > 0) {
            // Keep the response itself in view instead of scrolling past it to the footer.
            conversationListState.scrollToItem(if (processing) messageCount else messageCount - 1)
        }
    }
    fun runWrite(
        action: () -> AiWriteResult,
        refreshOnFailure: Boolean = false,
        onDone: (() -> Unit)? = null,
    ) {
        if (mutationLoading) return
        mutationLoading = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { action() }
            when (result) {
                is AiWriteResult.Saved -> { snapshot = result.snapshot; error = null; onDone?.invoke() }
                is AiWriteResult.Failure -> {
                    error = result.message
                    if (refreshOnFailure) {
                        val current = withContext(Dispatchers.IO) { repository.load() }
                        // On read failure do not keep showing permissions from the rejected draft's old snapshot.
                        snapshot = (current as? AiLoadResult.Success)?.snapshot
                    }
                }
            }
            mutationLoading = false
        }
    }
    fun newConversation(context: AiLaunchContext = launchContext) {
        runWrite({ repository.createConversation(context) }) {
            snapshot?.conversations?.firstOrNull()?.id?.let(::selectCreatedConversation)
            showHistory = false
        }
    }
    fun send(
        text: String = question,
        fromComposer: Boolean = false,
        encyclopediaOnly: Boolean = false,
        pcOnly: Boolean = false,
        remoteGrant: PcServerSessionGrant? = null,
        submittedComposerDraft: String? = null,
    ) {
        val value = text.trim()
        if (processing || mutationLoading || value.isBlank()) return
        val submittedDraft = if (fromComposer) submittedComposerDraft ?: question else null
        if (fromComposer) focusManager.clearFocus()
        val mode = selectedMode
        var owner = AiReplyOwner(launchContext, selectedConversationId)
        activeReplyOwner = owner
        error = null
        processing = true
        streamingOutput = ""
        activeJob = scope.launch {
            val responseJob = coroutineContext[Job]
            try {
                if (owner.conversationId == null) {
                    when (val created = withContext(Dispatchers.IO) { repository.createConversation(launchContext) }) {
                        is AiWriteResult.Failure -> {
                            if (owner.matches(visibleLaunchContext, selectedConversationId)) error = created.message
                            return@launch
                        }
                        is AiWriteResult.Saved -> {
                            if (!owner.matches(visibleLaunchContext, selectedConversationId)) return@launch
                            snapshot = created.snapshot
                            val createdId = created.snapshot.conversations.firstOrNull()?.id ?: return@launch
                            selectCreatedConversation(createdId)
                            owner = owner.copy(conversationId = createdId)
                            activeReplyOwner = owner
                        }
                    }
                }
                val id = owner.conversationId ?: return@launch
                val result = deliverAiReply(perform = {
                    if (encyclopediaOnly) withContext(Dispatchers.IO) { repository.searchEncyclopedia(id, value) }
                    else if (pcOnly) {
                        if (remoteGrant != null) repository.askPcServer(id, value, mode, remoteGrant)
                        else repository.askPcServerOffline(id, value, mode)
                    } else repository.askStream(id, value, mode) { token ->
                        withContext(Dispatchers.Main) {
                            if (activeJob === responseJob && processing &&
                                owner.matches(visibleLaunchContext, selectedConversationId)) {
                                streamingOutput = streamingOutput.orEmpty() + token
                            }
                        }
                    }
                }) { saved, cancelledHandoff ->
                    if (activeJob === responseJob && visibleLaunchContext == owner.launchContext) {
                        snapshot = saved.snapshot
                        if (submittedDraft != null && drafts[id] == submittedDraft) updateDraft(id, "")
                        if (cancelledHandoff && owner.matches(visibleLaunchContext, selectedConversationId)) {
                            actionNotice = "Ответ уже был сохранён к моменту остановки."
                        }
                    }
                }
                if (result is AiWriteResult.Failure && owner.matches(visibleLaunchContext, selectedConversationId)) {
                    error = result.message
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                if (owner.matches(visibleLaunchContext, selectedConversationId)) {
                    error = exception.message ?: "Локальный анализ не выполнен."
                }
            } finally {
                streamingOutput = null
                activeReplyOwner = null
                processing = false
                activeJob = null
            }
        }
    }
    fun requestComposerSend(text: String = question, fromComposer: Boolean = false) {
        val value = text.trim()
        if (value.isBlank() || processing || mutationLoading || pcChecking || pcPending != null) return
        val owner = AiReplyOwner(launchContext, selectedConversationId)
        val submittedDraft = question.takeIf { fromComposer }
        val requestMode = selectedMode
        val plainContext = launchContext == AiLaunchContext() && (conversation == null || conversation.context == AiLaunchContext())
        when(selectAiComposerRoute(snapshot?.preferences?.providerMode,requestMode,text,plainContext)) {
            AiComposerRoute.EXPLICIT_PROVIDER -> {
                revokePcSession()
                send(value,fromComposer,submittedComposerDraft=submittedDraft)
                return
            }
            AiComposerRoute.OFFLINE -> {
                send(value,fromComposer,pcOnly=true,submittedComposerDraft=submittedDraft)
                return
            }
            AiComposerRoute.PC_SESSION -> Unit
        }
        if (pcDeclined) {
            send(value, fromComposer, pcOnly=true, submittedComposerDraft=submittedDraft)
            return
        }
        val existingGrant = pcGrant
        val epoch = pcEpoch
        pcChecking = true
        scope.launch(Dispatchers.Main.immediate) {
            val offer = try {
                withContext(Dispatchers.IO) { repository.canOfferPcServerSession() }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                false
            } finally {
                pcChecking = false
            }
            if (epoch != pcEpoch || !owner.matches(visibleLaunchContext, selectedConversationId) ||
                selectedMode != requestMode || snapshot?.preferences?.providerMode != AiProviderMode.AUTO) return@launch
            if (!offer) {
                revokePcSession()
                send(value, fromComposer, pcOnly=true, submittedComposerDraft=submittedDraft)
            } else if (existingGrant != null && pcGrant === existingGrant) {
                send(value, fromComposer, pcOnly=true, remoteGrant=existingGrant, submittedComposerDraft=submittedDraft)
            } else {
                pcPending = PcPendingQuestion(value, fromComposer, submittedDraft, owner)
            }
        }
    }

    fun acceptPcDisclosure(pending: PcPendingQuestion) {
        if (pcPending !== pending || pcChecking || processing || mutationLoading) return
        pcPending = null
        if (selectedMode != AiMode.LOCAL || snapshot?.preferences?.providerMode != AiProviderMode.AUTO) return
        val epoch = pcEpoch
        pcChecking = true
        scope.launch(Dispatchers.Main.immediate) {
            var obtained: PcServerSessionGrant? = null
            try {
                // Capture before the cancellable dispatcher handoff, so cancellation can revoke it.
                withContext(Dispatchers.IO) { obtained = repository.grantPcServerSessionAfterDisclosure() }
                if (epoch != pcEpoch || !pending.owner.matches(visibleLaunchContext, selectedConversationId) ||
                    selectedMode != AiMode.LOCAL || snapshot?.preferences?.providerMode != AiProviderMode.AUTO) {
                    obtained?.revoke()
                    return@launch
                }
                revokePcSession()
                pcGrant = obtained
                pcDeclined = false
                send(pending.text, pending.fromComposer, pcOnly=true, remoteGrant=obtained, submittedComposerDraft=pending.composerDraft)
            } catch (cancelled: CancellationException) {
                obtained?.revoke()
                throw cancelled
            } catch (_: Exception) {
                obtained?.revoke()
                if (epoch == pcEpoch && pending.owner.matches(visibleLaunchContext, selectedConversationId) &&
                    selectedMode == AiMode.LOCAL && snapshot?.preferences?.providerMode == AiProviderMode.AUTO) {
                    revokePcSession()
                    send(pending.text, pending.fromComposer, pcOnly=true, submittedComposerDraft=pending.composerDraft)
                }
            } finally {
                pcChecking = false
            }
        }
    }

    LaunchedEffect(current?.preferences?.providerMode) {
        val providerMode = current?.preferences?.providerMode
        if (providerMode != null && providerMode != ru.dikora.app.data.ai.AiProviderMode.AUTO) revokePcSession()
    }

    fun loadInsights() {
        if (!insightLoading) insightRefresh++
    }

    val showComposer = current != null || error != null || processing
    val swiss = if(LocalDalveterVisualGrammar.current==DalveterVisualGrammar.SWISS)
        resolveDalveterSwissPresentation(MaterialTheme.colorScheme,LocalDalveterAppearanceSettings.current) else null
    val swissEmpty = swiss != null && showComposer && !processing && messageCount == 0
    val moreMenu: @Composable () -> Unit = {
                Box {
                    var menuExpanded by remember { mutableStateOf(false) }
                    TextButton(onClick = { menuExpanded = true }) { Text("Ещё") }
                    androidx.compose.material3.DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        androidx.compose.material3.DropdownMenuItem(text = { Text("Приватность") }, onClick = { menuExpanded = false; showPrivacy = true })
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(if(pcDeclined) "Сервер ПК: спросить разрешение снова"
                                else if(pcGrant!=null) "Сервер ПК: отключить" else "Сервер ПК: не предлагать") },
                            enabled = !processing && !mutationLoading && !pcChecking,
                            onClick = { menuExpanded = false; revokePcSession(); pcDeclined = !pcDeclined }
                        )
                        androidx.compose.material3.DropdownMenuItem(text = { Text("Сводка и связи") }, onClick = { menuExpanded = false; showInsights = true; loadInsights() })
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text("Сбросить контекст") },
                            enabled = conversation != null && !processing && !mutationLoading,
                            onClick = { menuExpanded = false; if (conversation != null) runWrite({ repository.clearConversationContext(conversation.id) }) }
                        )
                    }
                }
    }
    val compactComposer = LocalConfiguration.current.screenWidthDp < 360 || LocalDensity.current.fontScale >= 1.3f
    val composerLines = if (compactComposer) 2 else 4
    val compactHistoryControls = (messageCount > 0 || processing) && compactComposer
    val topActions: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutterCompact), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TextButton(onClick = { showGuide = true }, modifier = Modifier.dvTestTag("dv_ai_guide")) {
                Text("Офлайн-справка")
            }
            TextButton(onClick = { newConversation() }, enabled = !mutationLoading && !processing, modifier = Modifier.dvTestTag("dv_ai_new")) { Text("Новый диалог") }
            TextButton(onClick = { showHistory = true }, enabled = !processing && !mutationLoading, modifier = Modifier.dvTestTag("dv_ai_history")) { Text("История (${current?.conversations?.size ?: 0})") }
            moreMenu()
        }
    }
    Scaffold(
        bottomBar = {
            // Measure the composer before optional content so Send stays tappable on short screens.
            if (showComposer) {
                Row(
                    Modifier.fillMaxWidth().navigationBarsPadding().imePadding()
                        .padding(horizontal = if(swiss != null)18.dp else 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    val editQuestion: (String) -> Unit = {
                        updateDraft(selectedConversationId, it.take(AiRepository.MAX_USER_MESSAGE_LENGTH))
                    }
                    if (swiss == null) OutlinedTextField(
                        value = question, onValueChange = editQuestion,
                        modifier = Modifier.weight(1f).dvTestTag("dv_ai_question"),
                        label = { Text(if (compactComposer) "Вопрос" else "Вопрос · до ${AiRepository.MAX_USER_MESSAGE_LENGTH} символов") },
                        maxLines = composerLines, enabled = !processing
                    )
                    else OutlinedTextField(value = question, onValueChange = editQuestion,
                        modifier = Modifier.weight(1f).dvTestTag("dv_ai_question"), label = { Text("Вопрос") },
                        maxLines = composerLines, enabled = !processing,shape=RectangleShape,
                        colors=OutlinedTextFieldDefaults.colors(focusedContainerColor=swiss.panel,
                            unfocusedContainerColor=swiss.ink.copy(alpha=0.055f).compositeOver(swiss.panel),
                            focusedTextColor=swiss.ink,unfocusedTextColor=swiss.ink,focusedBorderColor=swiss.accentText,
                            unfocusedBorderColor=swiss.hairline,focusedLabelColor=swiss.accentText,unfocusedLabelColor=swiss.mutedInk))
                    IconButton(
                        onClick = {
                            if (processing) activeJob?.cancel()
                            else requestComposerSend(fromComposer=true)
                        },
                        modifier = Modifier.size(48.dp).dvTestTag("dv_ai_send"),
                        enabled = processing || (!mutationLoading && !pcChecking && pcPending == null && question.isNotBlank())
                    ) {
                        if(swiss!=null) {
                            val canSend=processing||(!mutationLoading&&!pcChecking&&pcPending==null&&question.isNotBlank())
                            Box(Modifier.size(40.dp).background(if(canSend)swiss.actionFill else swiss.selectionFill,CircleShape),contentAlignment=Alignment.Center) {
                                if(processing)DalveterAssetIcon(R.drawable.dv_action_stop,contentDescription="Остановить ответ",tint=swiss.actionInk)
                                else Icon(Icons.AutoMirrored.Rounded.ArrowForward,"Отправить",tint=if(canSend)swiss.actionInk else swiss.selectionInk)
                            }
                        } else if (processing) DalveterAssetIcon(R.drawable.dv_action_stop, contentDescription = "Остановить ответ")
                        else Icon(Icons.AutoMirrored.Rounded.Send, "Отправить")
                    }
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if(swiss!=null) AiSwissHeader(swiss,onBack={revokePcSession();onBack()},onMore={showSwissChatMenu=true})
            else DikoraModuleHeader("ИИ-помощник", "Ответы, источники и история диалогов", Icons.Rounded.AutoAwesome, {revokePcSession();onBack()})
            if (swiss == null && !compactHistoryControls) topActions()
            error?.let { AiNotice(it, isError = true) }
            if (swiss != null && current?.preferences?.usePersonalData == true) {
                TextButton(onClick={showPrivacy=true},modifier=Modifier.padding(horizontal=12.dp).heightIn(min=48.dp)) {
                    Text("Личные данные включены")
                }
            }
            if (swiss != null) actionNotice?.let { notice ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(notice, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { actionNotice = null }) { Text("Закрыть") }
                }
            }
            if (!showComposer) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else {
                val pref = current?.preferences
            val privacySummary = if (pref?.usePersonalData == true) {
                val allowedNames = pref.enabledModules.joinToString { it.label }
                "Личные данные включены: ${allowedNames.ifBlank { "модули не выбраны" }}"
            } else {
                "Личные данные выключены · доступен справочник"
            }
            val modeLabel = when (pref?.providerMode) {
                ru.dikora.app.data.ai.AiProviderMode.ONLY_LOCAL -> "На телефоне"
                ru.dikora.app.data.ai.AiProviderMode.ONLY_CLOUD -> "Облако"
                ru.dikora.app.data.ai.AiProviderMode.DISABLED -> "Выключен"
                else -> "Авто (Core 3.0)"
            }
            val auxiliaryActions: @Composable () -> Unit = {
                TextButton(
                    onClick = { send(fromComposer = true, encyclopediaOnly = true) },
                    enabled = !processing && !mutationLoading && question.isNotBlank(),
                    modifier = Modifier.padding(horizontal = 12.dp).dvTestTag("dv_ai_search_encyclopedia"),
                ) { Text("Найти офлайн в энциклопедии") }
                if (!processing && current?.preferences != null && conversation?.messages.isNullOrEmpty()) {
                    TextButton(
                        onClick = { showQwenSetup = true },
                        enabled = !processing && !mutationLoading,
                        modifier = Modifier.padding(horizontal = 12.dp).dvTestTag("dv_ai_qwen_setup"),
                    ) { Text("Настроить локальную модель Qwen") }
                }
            }
            val actualControls: @Composable (Dp?) -> Unit = { railMax ->
            val railActionModifier = if (railMax != null) Modifier.widthIn(max = railMax).heightIn(min = 48.dp) else Modifier
            if (swissEmpty && swiss != null) AiSwissPrivacyStatus(swiss,privacySummary,modeLabel,onProvider={showAiSettings=true})
            else AiPrivacyStatusCard(
                privacySummary = privacySummary,
                modeLabel = modeLabel,
                onProvider = { showAiSettings = true },
                onAccess = { showPrivacy = true }
            )
            if (!swissEmpty && !processing && messageCount == 0) {
                AiNotice("Справка работает без сети и модели. Ответы модели могут содержать ошибки.")
            }
                if (launchContext.module != null) AiNotice("Точка входа: ${launchContext.module.label}${launchContext.title?.let { " · $it" }.orEmpty()}. Контекст читается только при включённом доступе к этому модулю.")
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AiMode.entries.forEach { mode -> FilterChip(selected = selectedMode == mode, enabled = !processing, onClick = { selectedMode = mode; scope.launch { withContext(Dispatchers.IO) { repository.updatePreferences { it.copy(mode = mode) } }.also { if (it is AiWriteResult.Saved) snapshot = it.snapshot } } }, modifier = railActionModifier, label = { Text(mode.label) }) }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).dvTestTag("dv_ai_prompts").padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        Triple("fishing", "Как ловить щуку на спиннинг?", AiMode.LOCAL),
                        Triple("reel", "Найди катушку до 3000 рублей", AiMode.GEAR),
                        Triple("checklist", "Собрать чеклист снаряжения", AiMode.TRIP),
                        Triple("recent_trips", "Покажи мои последние выезды", AiMode.DATA),
                        Triple("sonar", "Подбери бюджетный эхолот", AiMode.GEAR),
                        Triple("bear", "Что делать при встрече с медведем?", AiMode.SAFETY),
                        Triple("fishing_gear", "Проверь снаряжение к рыбалке", AiMode.GEAR)
                    ).forEach { (id, prompt, mode) ->
                        TextButton(onClick = { selectedMode = mode; requestComposerSend(prompt) }, enabled = !processing && !mutationLoading, modifier = railActionModifier.dvTestTag("dv_ai_prompt_$id")) {
                            if (railMax == null) Text(prompt, maxLines = 1, overflow = TextOverflow.Ellipsis) else Text(prompt)
                        }
                    }
                }
                if (swiss == null) actionNotice?.let { notice ->
                    Surface(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                        shape = DikoraTokens.cardRadius,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(notice, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { actionNotice = null }) { Text("✕") }
                        }
                    }
                }
            }
                if (swiss == null) {
                    if (compactHistoryControls) {
                        // Compact history keeps the toolbar inside the same bounded controls viewport.
                        // The fixed header and composer retain their existing placement; history gets the remaining body.
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            if (maxHeight.value.isFinite()) {
                                val railMax = (maxWidth - 24.dp).coerceAtLeast(48.dp)
                                Column(Modifier.fillMaxWidth().heightIn(max = maxHeight * 0.45f).verticalScroll(rememberScrollState())) {
                                    topActions()
                                    actualControls(railMax)
                                }
                            } else {
                                topActions()
                                actualControls(null)
                            }
                        }
                    } else actualControls(null)
                }
                if (swiss != null && showSwissChatMenu) {
                    AlertDialog(
                        onDismissRequest = { showSwissChatMenu = false },
                        title = { Text("Настройки помощника") },
                        text = {
                            Column(Modifier.fillMaxWidth().heightIn(max=520.dp).verticalScroll(rememberScrollState()),
                                verticalArrangement=Arrangement.spacedBy(4.dp)) {
                                val ready = !processing && !mutationLoading && !pcChecking
                                TextButton(onClick={showSwissChatMenu=false;newConversation()}, enabled=ready,
                                    modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).dvTestTag("dv_ai_new")) { Text("Новый диалог") }
                                TextButton(onClick={showSwissChatMenu=false;showHistory=true},enabled=ready,
                                    modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).dvTestTag("dv_ai_history")) { Text("История (${current?.conversations?.size ?: 0})") }
                                TextButton(onClick={showSwissChatMenu=false;showPrivacy=true},
                                    modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).dvTestTag("dv_ai_access")) { Text("Приватность") }
                                TextButton(onClick={
                                    revokePcSession()
                                    pcDeclined = !pcDeclined
                                },enabled=ready,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).dvTestTag("dv_ai_pc_session")) {
                                    Text(if(pcDeclined) "Сервер ПК: спросить разрешение снова"
                                        else if(pcGrant!=null) "Сервер ПК: отключить"
                                        else "Сервер ПК: не предлагать")
                                }
                                TextButton(onClick={showSwissChatMenu=false;showAiSettings=true},
                                    modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).dvTestTag("dv_ai_provider")) { Text("Дополнительно: другие подключения") }
                                TextButton(onClick={showSwissChatMenu=false;showGuide=true},
                                    modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).dvTestTag("dv_ai_guide")) { Text("Офлайн-справка") }
                                TextButton(onClick={showSwissChatMenu=false;send(fromComposer=true,encyclopediaOnly=true)},
                                    enabled=ready&&question.isNotBlank(),modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).dvTestTag("dv_ai_search_encyclopedia")) { Text("Найти офлайн в энциклопедии") }
                                TextButton(onClick={showSwissChatMenu=false;showQwenSetup=true},enabled=ready,
                                    modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).dvTestTag("dv_ai_qwen_setup")) { Text("Дополнительно: модель на телефоне") }
                                TextButton(onClick={showSwissChatMenu=false;showSwissVisionReport=true},
                                    modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).dvTestTag("dv_ai_vision_status")) { Text("Распознавание · статус функции") }
                                TextButton(onClick={showSwissChatMenu=false;showInsights=true;loadInsights()},
                                    modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) { Text("Сводка и связи") }
                                TextButton(onClick={showSwissChatMenu=false;if(conversation!=null)runWrite({repository.clearConversationContext(conversation.id)})},
                                    enabled=conversation!=null&&ready,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) { Text("Сбросить контекст") }
                                Text(privacySummary,modifier=Modifier.fillMaxWidth(),style=MaterialTheme.typography.bodySmall)
                                if (launchContext.module != null) Text("Контекст: ${launchContext.module.label}. Доступ требует разрешения.",style=MaterialTheme.typography.bodySmall)
                                Text("Режим: $modeLabel",style=MaterialTheme.typography.bodySmall)
                                AiMode.entries.forEach { mode ->
                                    FilterChip(selected=selectedMode==mode,enabled=ready, onClick={
                                        selectedMode=mode
                                        scope.launch { withContext(Dispatchers.IO) { repository.updatePreferences { it.copy(mode=mode) } }.also { if(it is AiWriteResult.Saved) snapshot=it.snapshot } }
                                    },modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),label={Text(mode.label)})
                                }
                                Text("Примеры вопросов",style=MaterialTheme.typography.titleSmall)
                                listOf(
                                    Triple("fishing", "Как ловить щуку на спиннинг?", AiMode.LOCAL),
                                    Triple("reel", "Найди катушку до 3000 рублей", AiMode.GEAR),
                                    Triple("checklist", "Собрать чеклист снаряжения", AiMode.TRIP),
                                    Triple("recent_trips", "Покажи мои последние выезды", AiMode.DATA),
                                    Triple("sonar", "Подбери бюджетный эхолот", AiMode.GEAR),
                                    Triple("bear", "Что делать при встрече с медведем?", AiMode.SAFETY),
                                    Triple("fishing_gear", "Проверь снаряжение к рыбалке", AiMode.GEAR)
                                ).forEach { (id,prompt,mode) ->
                                    TextButton(onClick={showSwissChatMenu=false;selectedMode=mode;requestComposerSend(prompt)},enabled=ready,
                                        modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).dvTestTag("dv_ai_prompt_$id")) { Text(prompt) }
                                }
                            }
                        },
                        confirmButton={TextButton(onClick={showSwissChatMenu=false}){Text("Готово")}}
                    )
                }
                val greetingContent: @Composable () -> Unit = {
                        if(!swissEmpty) Text("Привет!", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text("Задай конкретный вопрос. Я распознаю несколько тематик, ищу локальные записи и показываю источники. При недостатке данных скажу об этом.", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(14.dp))
                        Text("Полезные локальные действия", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Выбери режим выше или начни с энциклопедии, истории выездов, планов, инвентаря или SAFETY. Личные данные требуют отдельных разрешений.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (insights.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            Text("Последние выводы по разрешённым данным", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Снимок ${insightUpdatedAt?.let { DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(it)) } ?: ""}; может устареть — обнови перед использованием.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            insights.take(2).forEach { insight ->
                                AiNotice(insight.text + if (insight.insufficientData) "\nНебольшая выборка — вывод ограничен." else "")
                                if (insight.evidenceSummary.isNotBlank()) Text("Основание и период: ${insight.evidenceSummary}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                insight.sources.take(2).forEach { source -> TextButton(onClick = { onOpenSource(source) }) { Text("Открыть ${source.module.label}: ${source.title}") } }
                            }
                        } else if (current?.preferences?.usePersonalData != true) {
                            AiNotice("Личные данные по умолчанию выключены. Включи общий доступ и выбери модули в «Приватность», чтобы построить локальные выводы.")
                        }
                }
                if (!processing && messageCount == 0) {
                    if (swissEmpty && swiss != null) {
                        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).background(swiss.canvas)
                            .padding(horizontal=18.dp, vertical=20.dp).testTag("ai-swiss-chat-empty"),
                            verticalArrangement=Arrangement.spacedBy(8.dp)) {
                            Text("Задай вопрос", style=MaterialTheme.typography.headlineSmall, fontWeight=FontWeight.Bold, color=swiss.ink)
                            Text("Ответы могут содержать ошибки. Без сети доступна офлайн-справка.",
                                modifier=Modifier.fillMaxWidth(), style=MaterialTheme.typography.bodyMedium, color=swiss.mutedInk)
                        }
                    } else Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(DikoraTokens.pageGutter)) { greetingContent() }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = DikoraTokens.pageGutterCompact),
                        state = conversationListState,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (conversation != null) items(conversation.messages, key = AiMessage::id) { message ->
                            AiMessageCard(
                                message = message,
                                onCopy = { clipboard.setText(AnnotatedString(message.text)) },
                                canReuseQuestion = !processing && !mutationLoading && question.isEmpty(),
                                onReuseQuestion = {
                                    if (drafts[conversation.id].isNullOrEmpty()) updateDraft(conversation.id, message.text)
                                },
                                onSource = onOpenSource,
                                onRate = { rating -> runWrite({ repository.rateAnswer(conversation.id, message.id, rating) }) },
                                onOpenPrivacy = { showPrivacy = true },
                                onApplyAction = { draft ->
                                    scope.launch {
                                        mutationLoading = true
                                        val res = withContext(Dispatchers.IO) { repository.applyActionDraft(conversation.id, message.id) }
                                        mutationLoading = false
                                        if (res.isSuccess) {
                                            actionNotice = res.getOrNull()
                                            reloadSnapshot()
                                        } else {
                                            error = res.exceptionOrNull()?.message ?: "Не удалось применить действие"
                                        }
                                    }
                                },
                                onDismissAction = {
                                    scope.launch {
                                        val result = withContext(Dispatchers.IO) { repository.dismissActionDraft(conversation.id, message.id) }
                                        result.onFailure { error = it.message ?: "Не удалось подтвердить отклонение черновика." }
                                        reloadSnapshot()
                                    }
                                }
                            )
                        }
                        if (processing) {
                            item {
                                Card(
                                    Modifier.fillMaxWidth(),
                                    shape = DikoraTokens.cardRadius,
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column(Modifier.padding(12.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                if (swiss != null) "Готовлю ответ…" else if (visibleStream.isNullOrBlank()) "DALVETER AI · Локальный анализ…" else "DALVETER AI · Генерация ответа",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        if (!visibleStream.isNullOrBlank()) {
                                            Spacer(Modifier.height(8.dp))
                                            Text(
                                                visibleStream.orEmpty() + " ▌",
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        item { Spacer(Modifier.height(16.dp)) }
                    }
                }
                if (processing && swiss == null) {
                    Text("Готовлю ответ…", modifier = Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.labelSmall)
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                if(swiss == null) auxiliaryActions()
            }
        }
    }

    pcPending?.let { pending ->
        PcServerDisclosureDialog(
            onDismiss = { if (pcPending === pending) pcPending = null },
            onAccept = { acceptPcDisclosure(pending) },
            onOffline = {
                if (pcPending === pending && pending.owner.matches(visibleLaunchContext,selectedConversationId)) {
                    pcPending = null
                    revokePcSession()
                    pcDeclined = true
                    send(pending.text,pending.fromComposer,pcOnly=true,submittedComposerDraft=pending.composerDraft)
                }
            }
        )
    }
    if (showGuide) OfflineGuideDialog { showGuide = false }
    if (showSwissVisionReport) AiVisionStatusDialog { showSwissVisionReport = false }
    if (showHistory) AlertDialog(onDismissRequest = { showHistory = false }, title = { Text("История диалогов · только устройство") },
        text = { Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
            Text("Не более ${current?.preferences?.maxConversations ?: 30} диалогов; удаление — только по твоему действию.", style = MaterialTheme.typography.bodySmall)
            current?.conversations.orEmpty().forEach { row -> Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { selectedConversationId = row.id; selectedMode = current?.preferences?.mode ?: selectedMode; showHistory = false }, modifier = Modifier.weight(1f)) { Text(row.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                IconButton(onClick = { deleteTarget = row }) { Icon(Icons.Rounded.DeleteOutline, "Удалить диалог") }
            } }
            TextButton(onClick = { showClearHistory = true }, enabled = current?.conversations?.isNotEmpty() == true) { Text("Удалить всю историю") }
        } }, confirmButton = { TextButton(onClick = { showHistory = false }) { Text("Готово") } })

    deleteTarget?.let { target -> AlertDialog(onDismissRequest = { deleteTarget = null }, title = { Text("Удалить диалог?") }, text = { Text("Будут удалены сообщения и локальные источники этого диалога. Данные модулей не изменятся.") },
        confirmButton = { TextButton(enabled = !mutationLoading, onClick = {
            deleteTarget = null
            runWrite({ repository.deleteConversation(target) }, refreshOnFailure = true) {
                if (selectedConversationId == target.id) selectedConversationId = null
            }
        }) { Text("Удалить") } },
        dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Отмена") } }) }

    if (showClearHistory) AlertDialog(onDismissRequest = { showClearHistory = false }, title = { Text("Очистить всю историю AI?") }, text = { Text("Удалятся все диалоги и локальные ответы. Профиль, настройки доступа и данные модулей останутся.") },
        confirmButton = { TextButton(onClick = { runWrite({ repository.clearHistory() }) { drafts = emptyMap(); selectedConversationId = null; showClearHistory = false; showHistory = false } }) { Text("Очистить историю") } },
        dismissButton = { TextButton(onClick = { showClearHistory = false }) { Text("Отмена") } })

    if (showPrivacy) AiPrivacyDialog(current?.preferences, onDismiss = { showPrivacy = false }) { opened, changed ->
        runWrite({ repository.updatePreferences { latest -> latest.mergePrivacyDialog(opened, changed) } }, refreshOnFailure = true)
    }
    if (showAiSettings) AiProviderSettingsDialog(current?.preferences, onDismiss = { showAiSettings = false }) { opened, changed ->
        runWrite({ repository.updatePreferences { latest -> latest.mergeProviderDialog(opened, changed) } }, refreshOnFailure = true)
    }
    if (showQwenSetup) AiProviderSettingsDialog(
        current?.preferences,
        onDismiss = { showQwenSetup = false },
        modelSetupOnly = true,
    ) { opened, changed ->
        runWrite({ repository.updatePreferences { latest -> latest.mergeProviderDialog(opened, changed) } }, refreshOnFailure = true)
    }
    if (showInsights) AlertDialog(onDismissRequest = { showInsights = false }, title = { Text("Аналитика DALVETER") },
        text = { Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Обновляются при открытии или по кнопке. Расчёт: ${insightUpdatedAt?.let { DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(it)) } ?: "не выполнялся"}. Это локальный снимок, который может устареть; проверь исходные записи. Основаны на разрешённых модулях; малую выборку отмечаю отдельно. Выводы отдельно не кэшируются.", style = MaterialTheme.typography.bodySmall)
            Text("Метки различают факты о сохранённых записях, пользовательские наблюдения, вычисленные метрики, проверки ссылок и осторожные рекомендации. Они не подтверждают события независимо; неполный или недоступный источник не считается нулём.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (insightLoading) CircularProgressIndicator()
            if (insights.isEmpty() && !insightLoading) Text("Пока нет выводов из доступных данных. Проверь разрешения модулей и наличие записей.")
            insights.forEach { insight ->
                Column {
                    AiNotice(insight.text + if (insight.insufficientData) "\nНебольшая выборка — вывод ограничен." else "")
                    if (insight.evidenceSummary.isNotBlank()) Text("Основание и период: ${insight.evidenceSummary}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (insight.nextActions.isNotEmpty()) Text("[РЕКОМЕНДАЦИЯ · только предложение] ${insight.nextActions.joinToString(" · ")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    insight.sources.forEach { source -> TextButton(onClick = { showInsights = false; onOpenSource(source) }) { Text("Открыть источник: ${source.module.label} · ${source.title}") } }
                    insight.insightKey?.let { key -> TextButton(onClick = { runWrite({ repository.hideInsight(key, true) }) }) { Text("Скрыть этот вывод") } }
                }
            }
            if (current?.preferences?.hiddenInsightKeys?.isNotEmpty() == true) TextButton(onClick = { runWrite({ repository.updatePreferences { it.copy(hiddenInsightKeys = emptySet()) } }) }) { Text("Показать скрытые выводы снова") }
            insightWarnings.forEach { AiNotice(it, isError = true) }
        } }, confirmButton = { TextButton(onClick = { showInsights = false }) { Text("Закрыть") } },
        dismissButton = { TextButton(onClick = { loadInsights() }) { Text("Обновить") } })
}

/** Explicit PC-only consent. The user's current text is not submitted until affirmative choice. */
@Composable
internal fun PcServerDisclosureDialog(onDismiss:()->Unit,onAccept:()->Unit,onOffline:()->Unit) {
    AlertDialog(
        onDismissRequest=onDismiss,
        title={Text("Ответ через сервер ПК")},
        text={
            Column(Modifier.fillMaxWidth().heightIn(max=300.dp).verticalScroll(rememberScrollState()),
                verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("Текущий вопрос будет отправлен на сервер DALVETER (ПК) через интернет. Сервис туннеля также может видеть текст запроса.")
                Text("История, записи модулей и данные профиля не отправляются. Не вводи личные или чувствительные данные.")
                Text("Разрешение действует до выхода из помощника или отключения в его настройках. Можно ответить офлайн.")
                TextButton(onClick=onOffline,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).dvTestTag("dv_ai_pc_offline")) {Text("Ответить офлайн")}
            }
        },
        confirmButton={TextButton(onClick=onAccept,modifier=Modifier.heightIn(min=48.dp).dvTestTag("dv_ai_pc_allow")){Text("Разрешить")}},
        dismissButton={TextButton(onClick=onDismiss,modifier=Modifier.heightIn(min=48.dp)){Text("Отмена")}}
    )
}

// Called with fresh persisted preferences inside the repository's synchronized update.
private fun AiPreferences.mergePrivacyDialog(opened: AiPreferences, draft: AiPreferences): AiPreferences {
    val (personal, modules) = mergeAiDialogSetting(
        opened.usePersonalData to opened.enabledModules,
        draft.usePersonalData to draft.enabledModules,
        usePersonalData to enabledModules,
    )
    return copy(usePersonalData = personal, enabledModules = modules)
}

private fun AiPreferences.mergeProviderDialog(opened: AiPreferences, draft: AiPreferences): AiPreferences {
    val (cloud, key) = mergeAiDialogSetting(
        opened.isCloudConsentGranted to opened.userCloudApiKey,
        draft.isCloudConsentGranted to draft.userCloudApiKey,
        isCloudConsentGranted to userCloudApiKey,
    )
    return copy(
        providerMode = mergeAiDialogSetting(opened.providerMode, draft.providerMode, providerMode),
        downloadOverWifiOnly = mergeAiDialogSetting(opened.downloadOverWifiOnly, draft.downloadOverWifiOnly, downloadOverWifiOnly),
        isCloudConsentGranted = cloud,
        userCloudApiKey = key,
    )
}

private fun <T> mergeAiDialogSetting(opened: T, draft: T, persisted: T): T {
    if (draft == opened) return persisted
    require(persisted == opened || persisted == draft) {
        "Настройки AI изменились после открытия. Откройте окно заново и повторите действие."
    }
    return draft
}

@Composable
private fun AiPrivacyDialog(preferences: AiPreferences?, onDismiss: () -> Unit, onChange: (AiPreferences, AiPreferences) -> Unit) {
    if (preferences == null) return
    var local by remember(preferences) { mutableStateOf(preferences) }
    fun moduleDescription(module: AiModule): String = when (module) {
        AiModule.JOURNAL -> "История выездов, дневниковые записи, заметки и трофеи"
        AiModule.MAP -> "Сохранённые точки, места стоянок, избранные локации"
        AiModule.GEAR -> "Каталог снаряжения, спиннинги, приманки, комплекты и обслуживание"
        AiModule.PLANNER -> "Планы поездок, сборы снаряжения и чек-листы подготовки"
        AiModule.KNOWLEDGE -> "Встроенные статьи, определители рыбы и птиц, правила и безопасность"
        AiModule.WEATHER -> "Сохранённые погодные наблюдения и прогнозы"
        AiModule.SAFETY -> "Планы безопасности и контрольные чеклисты (без контактов доверия)"
        AiModule.COMMUNITY -> "Локальные черновики публикаций и гостевой профиль"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("AI · приватность и доступ") },
        text = {
            Column(Modifier.heightIn(max = 600.dp).verticalScroll(rememberScrollState())) {
                AiNotice("Обработка данных модулей локальная. При отдельно разрешённом облачном AI отправляется текст текущего вопроса, но не записи модулей. При отзыве доступа контекст диалогов сбрасывается, сохранённая история остаётся.")
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    shape = DikoraTokens.cardRadius,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                ) {
                    // Give the accessible control the visible label and the full row touch target.
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .toggleable(
                                value = local.usePersonalData,
                                role = Role.Switch,
                                onValueChange = { local = local.copy(usePersonalData = it) }
                            )
                            .padding(10.dp)
                    ) {
                        androidx.compose.material3.Switch(
                            checked = local.usePersonalData,
                            onCheckedChange = null
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Разрешить анализ личных данных", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            Text("Главный переключатель доступа к локальным базам", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Text("Разрешённые разделы (только при включённом общем доступе):", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp, bottom = 4.dp))
                AiModule.entries.forEach { module ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .toggleable(
                                value = module in local.enabledModules,
                                enabled = local.usePersonalData,
                                role = Role.Checkbox,
                                onValueChange = { enabled ->
                                    local = local.copy(enabledModules = if (enabled) local.enabledModules + module else local.enabledModules - module)
                                }
                            )
                            .padding(vertical = 4.dp)
                    ) {
                        androidx.compose.material3.Checkbox(
                            checked = module in local.enabledModules,
                            enabled = local.usePersonalData,
                            onCheckedChange = null
                        )
                        Column(Modifier.weight(1f).padding(start = 4.dp)) {
                            Text(module.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(moduleDescription(module), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Режимы и быстрые действия не обходят эти разрешения. SAFETY-контакты и точные координаты не включаются в общие ответы; если контекст не разрешён, помощник сообщит об этом.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = { onChange(preferences, local); onDismiss() }) { Text("Сохранить локально") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

internal fun formatAiModelDownloadProgress(percent: Int, downloadedMib: Float, speed: String): String =
    "Загрузка: %d%% (%.1f / 468.6 МБ) · %s".format(java.util.Locale.ROOT, percent, downloadedMib, speed)

@Composable
private fun AiProviderSettingsDialog(
    preferences: AiPreferences?,
    onDismiss: () -> Unit,
    modelSetupOnly: Boolean = false,
    onChange: (AiPreferences, AiPreferences) -> Unit
) {
    if (preferences == null) return
    var local by remember(preferences) { mutableStateOf(preferences) }
    var apiKeyText by remember(preferences.userCloudApiKey) { mutableStateOf(preferences.userCloudApiKey) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (modelSetupOnly) "Локальная модель Qwen" else "AI · Провайдеры и модели") },
        text = {
            Column(Modifier.heightIn(max = 580.dp).verticalScroll(rememberScrollState())) {
                if (!modelSetupOnly) {
                    Text("Режим работы ассистента:", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    ru.dikora.app.data.ai.AiProviderMode.entries.forEach { pMode ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                        ) {
                            androidx.compose.material3.RadioButton(
                                selected = local.providerMode == pMode,
                                onClick = { local = local.copy(providerMode = pMode) }
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(pMode.label, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("⚡ Локальная нейросеть (On-Device)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Модель: Qwen2.5-0.5B-Instruct (INT4 GGUF)\nРазмер: 491 МБ (469 МиБ) · Требуется RAM: ~850 МБ · Лицензия: Apache-2.0\n100% автономный инференс без интернета через llama.cpp runtime.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (modelSetupOnly) {
                    Text(
                        "Модель скачивается один раз. После установки интернет для ответов не нужен. Если загрузка прервётся, повторное нажатие попробует её продолжить.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                val context = androidx.compose.ui.platform.LocalContext.current
                val scope = rememberCoroutineScope()
                var modelRefreshTrigger by remember { mutableIntStateOf(0) }
                val modelState = remember(modelRefreshTrigger) {
                    ru.dikora.app.data.ai.AiModelManager(context).getModelState(ru.dikora.app.data.ai.AiModelRegistry.QWEN_2_5_0_5B)
                }
                var importMessage by remember { mutableStateOf<String?>(null) }
                var showDeleteConfirmDialog by remember { mutableStateOf(false) }
                var showVisionReport by remember { mutableStateOf(false) }
                var isDownloading by remember { mutableStateOf(false) }
                var downloadPercent by remember { mutableIntStateOf(0) }
                var downloadBytesDownloaded by remember { mutableLongStateOf(0L) }
                var downloadSpeedBytesPerSec by remember { mutableLongStateOf(0L) }
                val downloadMgr = remember { ru.dikora.app.data.ai.AiModelDownloadManager(ru.dikora.app.data.ai.AiModelManager(context)) }
                var downloadJob by remember { mutableStateOf<Job?>(null) }
                var diagnosticReport by remember { mutableStateOf<ru.dikora.app.data.ai.QwenDiagnosticReport?>(null) }

                val storageBytes = remember(modelRefreshTrigger) { ru.dikora.app.data.ai.AiModelManager(context).checkAvailableStorageBytes() }

                // Only the explicitly requested diagnostic may observe the native runtime.
                val statusText = aiLocalModelStatusText(modelState, diagnosticReport?.runtimeLoaded)

                Text(
                    statusText,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )

                Text(
                    "Свободно на накопителе: ${storageBytes / (1024 * 1024)} МБ",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 1.dp)
                )

                importMessage?.let { msg ->
                    Text(
                        msg,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                if (isDownloading) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        LinearProgressIndicator(
                            progress = { downloadPercent / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                        val speedMb = downloadSpeedBytesPerSec / (1024f * 1024f)
                        val currentMb = downloadBytesDownloaded / (1024f * 1024f)
                        val speedStr = if (speedMb >= 0.05f) "%.1f МБ/с".format(java.util.Locale.ROOT, speedMb) else "подключение..."
                        Row(
                            Modifier.fillMaxWidth().padding(top = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                formatAiModelDownloadProgress(downloadPercent, currentMb, speedStr),
                                style = MaterialTheme.typography.labelSmall
                            )
                            TextButton(
                                onClick = {
                                    downloadMgr.cancelDownload()
                                    downloadJob?.cancel()
                                    isDownloading = false
                                    importMessage = "Загрузка отменена пользователем."
                                }
                            ) {
                                Text("Отмена", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                ) {
                    androidx.compose.material3.Switch(
                        checked = local.downloadOverWifiOnly,
                        onCheckedChange = { local = local.copy(downloadOverWifiOnly = it) }
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Загружать модель только по Wi-Fi", style = MaterialTheme.typography.bodySmall)
                }
                if (!local.downloadOverWifiOnly) {
                    Text("Загрузка может использовать мобильный интернет.", style = MaterialTheme.typography.labelSmall)
                }
                Text(
                    "При отсутствии скачанной модели или native-библиотеки ассистент использует экспертное ядро Core 3.0.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )

                val safLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                    contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        scope.launch {
                            importMessage = "Импорт и проверка целостности GGUF..."
                            val modelMgr = ru.dikora.app.data.ai.AiModelManager(context)
                            val res = modelMgr.importModelFromUri(
                                context.contentResolver,
                                uri,
                                ru.dikora.app.data.ai.AiModelRegistry.QWEN_2_5_0_5B,
                            ) { copiedBytes, totalBytes ->
                                if (totalBytes > 0) {
                                    val pct = (copiedBytes * 100 / totalBytes).toInt()
                                    importMessage = "Копирование и проверка GGUF… $pct% (${copiedBytes / (1024 * 1024)} из ${totalBytes / (1024 * 1024)} МБ)"
                                }
                            }
                            importMessage = if (res.isSuccess) {
                                "✓ Модель Qwen2.5 успешно импортирована и верифицирована!"
                            } else {
                                "Ошибка импорта: ${res.exceptionOrNull()?.message}"
                            }
                            modelRefreshTrigger++
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TextButton(
                            onClick = {
                                val modelMgr = ru.dikora.app.data.ai.AiModelManager(context)
                                val localLlm = ru.dikora.app.data.ai.LocalLlmProvider(modelMgr)
                                diagnosticReport = localLlm.runDiagnostics()
                            }
                        ) {
                            Text("Диагностика Qwen")
                        }
                        TextButton(
                            onClick = {
                                safLauncher.launch(arrayOf("*/*"))
                            }
                        ) {
                            Text("Импорт (SAF)")
                        }
                        TextButton(
                            onClick = { showVisionReport = true }
                        ) {
                            Text("Оценка Vision")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (modelState !is ru.dikora.app.data.ai.AiModelState.FileHeaderMatched && !isDownloading) {
                            Button(
                                onClick = install@{
                                    if (!ru.dikora.app.data.ai.LlamaCppRuntime.isRuntimeAvailable()) {
                                        importMessage = "Эта сборка не поддерживает локальную нейросеть. Модель не скачивалась. Можно пользоваться офлайн-поиском по энциклопедии."
                                        return@install
                                    }
                                    val wifiNetwork = if (local.downloadOverWifiOnly) activeValidatedModelWifi(context) else null
                                    dispatchAiModelDownload(
                                        wifiOnly = local.downloadOverWifiOnly,
                                        safeWifiConfirmed = wifiNetwork != null,
                                        onBlocked = { importMessage = it },
                                    ) { confirmedWifi, allowCellular ->
                                        isDownloading = true
                                        downloadPercent = 0
                                        downloadBytesDownloaded = 0L
                                        downloadSpeedBytesPerSec = 0L
                                        downloadJob = scope.launch {
                                            val res = withContext(Dispatchers.IO) {
                                                downloadMgr.downloadModel(
                                                    metadata = ru.dikora.app.data.ai.AiModelRegistry.QWEN_2_5_0_5B,
                                                    isWifiConnected = confirmedWifi,
                                                    allowCellular = allowCellular,
                                                    openWifiConnection = wifiNetwork?.let { selected ->
                                                        { url ->
                                                            check(activeValidatedModelWifi(context) == selected) {
                                                                "Подтверждённое Wi-Fi-подключение изменилось. Повторите загрузку."
                                                            }
                                                            selected.openConnection(url)
                                                        }
                                                    },
                                                ) { pct ->
                                                    scope.launch(Dispatchers.Main) {
                                                        downloadPercent = pct
                                                        val st = downloadMgr.state
                                                        if (st is ru.dikora.app.data.ai.AiModelDownloadManager.DownloadState.InProgress) {
                                                            downloadBytesDownloaded = st.bytesDownloaded
                                                            downloadSpeedBytesPerSec = st.speedBytesPerSec
                                                        }
                                                    }
                                                }
                                            }
                                            isDownloading = false
                                            importMessage = if (res.isSuccess) {
                                                "✓ Модель Qwen2.5 успешно загружена и верифицирована!"
                                            } else {
                                                ru.dikora.app.data.ai.modelDownloadFailureNotice(res.exceptionOrNull())
                                            }
                                            modelRefreshTrigger++
                                        }
                                    }
                                }
                            ) {
                                Text(if (modelSetupOnly) "Установить Qwen (491 МБ)" else "Скачать модель (491 МБ)")
                            }
                        }
                        if (modelState is ru.dikora.app.data.ai.AiModelState.FileHeaderMatched) {
                            TextButton(
                                onClick = { showDeleteConfirmDialog = true }
                            ) {
                                Text("Удалить модель", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                if (showVisionReport) AiVisionStatusDialog { showVisionReport = false }

                if (showDeleteConfirmDialog) {
                    AlertDialog(
                        onDismissRequest = { showDeleteConfirmDialog = false },
                        title = { Text("Удалить модель?") },
                        text = { Text("Файл модели Qwen2.5 (491 МБ) будет безвозвратно удалён из приватного хранилища приложения. Вы всегда сможете скачать или импортировать его заново.") },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    val removed = downloadMgr.deleteModel(ru.dikora.app.data.ai.AiModelRegistry.QWEN_2_5_0_5B)
                                    showDeleteConfirmDialog = false
                                    importMessage = if (removed) {
                                        "Модель Qwen2.5 удалена."
                                    } else {
                                        "Не удалось удалить модель Qwen2.5. Повторите попытку позже."
                                    }
                                    modelRefreshTrigger++
                                }
                            ) {
                                Text("Удалить", color = MaterialTheme.colorScheme.error)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showDeleteConfirmDialog = false }) { Text("Отмена") }
                        }
                    )
                }

                diagnosticReport?.let { report ->
                    AlertDialog(
                        onDismissRequest = { diagnosticReport = null },
                        title = { Text("Диагностика On-Device Qwen") },
                        text = {
                            Column(Modifier.verticalScroll(rememberScrollState())) {
                                Text("• Native runtime: ${if (report.runtimeLoaded) "✓ Загружен" else "✗ Не загружен"}")
                                Text("• Статус: ${report.runtimeStatus}", style = MaterialTheme.typography.bodySmall)
                                Text("• Модель: ${if (report.modelInstalled) "✓ Установлена" else "✗ Отсутствует"}")
                                Text("• SHA-256 файла: ${if (report.modelSha256Verified) "совпадает" else "не подтверждена"}")
                                if (report.modelSha256Verified) Text("• Модель из дистрибутива: ${report.modelArchitecture}")
                                Text("• Процессор / ABI: ${report.deviceAbi} (${if (report.isAbiSupported) "поддерживается" else "не поддерживается"})")
                                Text("• Доступная RAM: ${report.memoryStatus.availableBytes / (1024 * 1024)} МБ / ${report.memoryStatus.totalBytes / (1024 * 1024)} МБ")
                                Text("• Контекст: ${report.contextWindowTokens} токенов")
                                if (report.failureReason != null) {
                                    Spacer(Modifier.height(8.dp))
                                    Text("Причина отказа / блокер:", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                                    Text(report.failureReason, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                                } else {
                                    Spacer(Modifier.height(8.dp))
                                    Text("Предварительные проверки пройдены. Загрузка модели в память и генерация не проверялись.", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { diagnosticReport = null }) { Text("Закрыть") }
                        }
                    )
                }

                if (!modelSetupOnly) {
                    Spacer(Modifier.height(12.dp))
                    Text("☁️ Облачные модели (BYOK · Опционально)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Используется прямой защищённый протокол HTTPS к OpenRouter (Llama 3.2 3B Free). DALVETER не имеет собственных серверов; ключ сохраняется на устройстве через Android Keystore.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    ) {
                        androidx.compose.material3.Checkbox(
                            checked = local.isCloudConsentGranted,
                            onCheckedChange = { local = local.copy(isCloudConsentGranted = it) }
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Я согласен на передачу текста вопросов в облако после фильтрации. Не вводи личные данные.", style = MaterialTheme.typography.bodySmall)
                    }

                    if (local.isCloudConsentGranted) {
                        OutlinedTextField(
                            value = apiKeyText,
                            onValueChange = {
                                apiKeyText = it
                                local = local.copy(userCloudApiKey = it.trim())
                            },
                            label = { Text("Личный API-ключ OpenRouter (sk-or-...)") },
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                            singleLine = true,
                            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation()
                        )
                        Text(
                            "Ключ используется для авторизации OpenRouter, не включается в резервные копии. Устаревший ключ потребуется ввести повторно.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onChange(preferences, local)
                onDismiss()
            }) {
                Text("Сохранить")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        }
    )
}

@Composable
private fun AiMessageCard(
    message: AiMessage,
    onCopy: () -> Unit,
    canReuseQuestion: Boolean,
    onReuseQuestion: () -> Unit,
    onSource: (AiSource) -> Unit,
    onRate: (AiAnswerRating) -> Unit,
    onOpenPrivacy: () -> Unit = {},
    onApplyAction: (AiActionDraft) -> Unit = {},
    onDismissAction: (AiActionDraft) -> Unit = {}
) {
    val user = message.role == AiMessageRole.USER
    val hasPrivacySuggestion = !user && (message.text.contains("настройк", ignoreCase = true) && message.text.contains("приватн", ignoreCase = true))

    Card(Modifier.fillMaxWidth(), shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = if (user) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(12.dp)) {
            val headerTitle = when {
                user -> "Ты"
                message.role == AiMessageRole.ASSISTANT && message.evidenceSummary.startsWith("Сервер ПК DALVETER · ответ удалённой модели; факты не проверены.") ->
                    "Сервер ПК · факты не проверены"
                message.role == AiMessageRole.ASSISTANT && message.evidenceSummary.startsWith("Сервер ПК недоступен · офлайн-ответ DALVETER.") ->
                    "Офлайн-ответ · сервер ПК недоступен"
                message.role == AiMessageRole.ASSISTANT && message.evidenceSummary.startsWith("Онлайн-пилот DALVETER · ответ удалённой модели; факты не проверены.") ->
                    "Тестовый онлайн-пилот · факты не проверены"
                message.role == AiMessageRole.ASSISTANT && message.evidenceSummary.startsWith("Онлайн-пилот недоступен · офлайн-ответ DALVETER. ") ->
                    "Офлайн-ответ DALVETER · пилот недоступен"
                message.evidenceSummary.startsWith("Офлайн-справка DALVETER.") -> "Справка DALVETER · без нейросети"
                message.evidenceSummary.startsWith("Офлайн-поиск по энциклопедии") -> "Энциклопедия · офлайн-поиск"
                isQwenAnswerEvidence(message.evidenceSummary) -> "Модель Qwen2.5 · на телефоне"
                message.evidenceSummary.startsWith("Ответ облачной модели") -> "Облачная модель · факты не проверены"
                message.evidenceSummary.contains("Wikipedia", ignoreCase = true) || message.text.contains("wikipedia", ignoreCase = true) -> "DALVETER AI · Интернет-поиск (Wikipedia)"
                else -> "Локальный ответ DALVETER"
            }
            Text(headerTitle, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Text(if (user) AnnotatedString(message.text) else remember(message.text) { formatAssistantText(message.text) }, Modifier.padding(top = 5.dp), style = MaterialTheme.typography.bodyMedium)

            message.actionDraft?.let { draft ->
                ActionDraftCard(
                    draft = draft,
                    onApply = { onApplyAction(draft) },
                    onDismiss = { onDismissAction(draft) }
                )
            }

            if (user) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onCopy) { Icon(Icons.Rounded.ContentCopy, null); Text("Копировать") }
                    TextButton(enabled = canReuseQuestion, onClick = onReuseQuestion) { Text("В черновик") }
                }
            } else {
                if (hasPrivacySuggestion) {
                    TextButton(onClick = onOpenPrivacy, modifier = Modifier.padding(top = 4.dp)) {
                        Icon(Icons.Rounded.Tune, null)
                        Spacer(Modifier.width(4.dp))
                        Text("Перейти к настройкам приватности")
                    }
                }
                if (message.evidenceSummary.isNotBlank()) Text("Основание: ${message.evidenceSummary}", Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                message.sources.forEach { source -> TextButton(onClick = { onSource(source) }) { Text("${source.module.label}: ${source.title}${source.detail.takeIf(String::isNotBlank)?.let { " · $it" }.orEmpty()}", maxLines = 2, overflow = TextOverflow.Ellipsis) } }
                val compactReplyActions = LocalConfiguration.current.screenWidthDp < 360 || LocalDensity.current.fontScale >= 1.3f
                val replyActions: @Composable (Modifier) -> Unit = { actionModifier ->
                    TextButton(onClick = onCopy, modifier = actionModifier) { Icon(Icons.Rounded.ContentCopy, null); Text("Копировать") }
                    TextButton(onClick = { onRate(AiAnswerRating.USEFUL) }, modifier = actionModifier.heightIn(min = 48.dp)) { Text(if (message.rating == AiAnswerRating.USEFUL) "✓ Полезно" else "Полезно") }
                    TextButton(onClick = { onRate(AiAnswerRating.NOT_USEFUL) }, modifier = actionModifier.heightIn(min = 48.dp)) { Text(if (message.rating == AiAnswerRating.NOT_USEFUL) "✓ Не помогло" else "Не помогло") }
                }
                if (compactReplyActions) {
                    Column(Modifier.fillMaxWidth()) { replyActions(Modifier.fillMaxWidth().heightIn(min = 48.dp)) }
                } else Row(verticalAlignment = Alignment.CenterVertically) { replyActions(Modifier) }
            }
        }
    }
}

@Composable
private fun ActionDraftCard(
    draft: AiActionDraft,
    onApply: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        shape = DikoraTokens.cardRadius,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f),
        tonalElevation = 2.dp
    ) {
        Column(Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Действие: ${draft.title}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                when (draft.status) {
                    ActionDraftStatus.PENDING -> {
                        Surface(
                            shape = DikoraTokens.cardRadius,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                        ) {
                            Text(
                                "Черновик",
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    ActionDraftStatus.APPLIED -> {
                        Surface(
                            shape = DikoraTokens.cardRadius,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                        ) {
                            Text(
                                "✓ Применено",
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    ActionDraftStatus.DISMISSED -> {
                        Text(
                            "Отклонено",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            when (draft) {
                is AiActionDraft.GearKit -> {
                    Text("Категория: ${draft.category}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    draft.items.take(6).forEach { item ->
                        Text("• $item", style = MaterialTheme.typography.labelSmall)
                    }
                    if (draft.items.size > 6) {
                        Text("… и ещё ${draft.items.size - 6} элементов", style = MaterialTheme.typography.labelSmall)
                    }
                }
                is AiActionDraft.Checklist -> {
                    Text("Чеклист для: ${draft.category}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    draft.items.take(6).forEach { item ->
                        Text("☐ $item", style = MaterialTheme.typography.labelSmall)
                    }
                    if (draft.items.size > 6) {
                        Text("… и ещё ${draft.items.size - 6} пунктов", style = MaterialTheme.typography.labelSmall)
                    }
                }
                is AiActionDraft.MapPlaceDraft -> {
                    Text("Категория места: ${draft.category}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    Text(draft.description, style = MaterialTheme.typography.labelSmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                is AiActionDraft.JournalDraft -> {
                    Text(draft.notes, style = MaterialTheme.typography.labelSmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                is AiActionDraft.TripPlanDraft -> {
                    Text("Тип поездки: ${draft.tripType}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    if (draft.goals.isNotBlank()) {
                        Text("Цель: ${draft.goals}", style = MaterialTheme.typography.labelSmall)
                    }
                    draft.checklistItems.take(6).forEach { item ->
                        Text("☐ $item", style = MaterialTheme.typography.labelSmall)
                    }
                    if (draft.checklistItems.size > 6) {
                        Text("… и ещё ${draft.checklistItems.size - 6} пунктов", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            if (draft.status == ActionDraftStatus.PENDING) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Отклонить", style = MaterialTheme.typography.labelMedium)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = onApply) {
                        Text("Применить в приложение", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun AiVisionStatusDialog(onDismiss: () -> Unit) {
    val visionEvaluations = ru.dikora.app.data.ai.MobileVisionEvaluator.ALL_EVALUATIONS
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("AI Vision · Техническая оценка") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Исследованные мобильные vision-модели:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                visionEvaluations.forEach { eval ->
                    Card(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    ) {
                        Column(Modifier.padding(8.dp)) {
                            Text(eval.modelName, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                            Text("Архитектура: ${eval.architecture}", style = MaterialTheme.typography.labelSmall)
                            Text("Размер: ${eval.modelSizeBytes / (1024 * 1024)} МБ · RAM: ${eval.requiredRamBytes / (1024 * 1024)} МБ", style = MaterialTheme.typography.labelSmall)
                            Text("Лицензия: ${eval.license}", style = MaterialTheme.typography.labelSmall)
                            eval.blockerReason?.let { blocker ->
                                Text("⚠️ Блокер: $blocker", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Текущий статус: Текстовая модель Qwen2.5-0.5B не содержит весов сверточного энкодера изображений. Подготовка отдельного NDK/CLIP runtime запланирована для будущих этапов.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Понятно") }
        }
    )
}

/** Explicit Swiss visual grammar; real local/cloud provider status remains separate below. */
@Composable
private fun AiSwissHeader(swiss:DalveterSwissTokens,onBack:()->Unit,onMore:()->Unit) {
    val font=LocalDensity.current.fontScale
    Column(Modifier.fillMaxWidth().background(swiss.canvas).padding(horizontal=12.dp)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(swiss.hairline))
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            IconButton(onClick=onBack,modifier=Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack,"Назад",tint=swiss.iconInk)
            }
            Text("Помощник",modifier=Modifier.weight(1f).semantics{heading()},style=MaterialTheme.typography.titleLarge.copy(
                fontSize=if(font>=1.3f)18.sp else 27.sp,lineHeight=if(font>=1.3f)23.sp else 32.sp,
                letterSpacing=0.sp,fontWeight=FontWeight(780)),color=swiss.ink)
            IconButton(onClick=onMore,modifier=Modifier.size(48.dp).dvTestTag("dv_ai_chat_menu")) {
                Icon(Icons.Rounded.Tune,"Настройки помощника",tint=swiss.iconInk)
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(swiss.hairline))
    }
}

@Composable
private fun AiSwissIntro(swiss:DalveterSwissTokens) {
    val appearance=LocalDalveterAppearanceSettings.current;val config=LocalConfiguration.current;val font=LocalDensity.current.fontScale
    val canonical=appearance.basePalette==AppearanceBasePalette.SWISS
    val art=(canonical||(appearance.glassMode!=AppearanceGlassMode.OFF&&appearance.glassIntensity>0)) &&
        config.screenWidthDp>=360&&config.screenHeightDp>=640&&font.isFinite()&&font>0f&&font<=1.15f
    Column(Modifier.fillMaxWidth().testTag("ai-swiss-intro"),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        // Existing original scenic asset is decorative, not a result of a model or image recognition.
        if(art)DikoraAssetImage("images/dalveter/themes-v2/taiga.webp",null,Modifier.fillMaxWidth().height(146.dp)
            .background(swiss.panel).testTag("ai-swiss-photo"),shape=RectangleShape,maxEdge=384)
        Column(Modifier.fillMaxWidth().padding(horizontal=18.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Text("ПОМОЩНИК",style=MaterialTheme.typography.labelLarge.copy(fontSize=13.sp,lineHeight=18.sp,
                fontWeight=FontWeight(780),letterSpacing=0.8.sp),color=swiss.accentText)
            Text("Спроси о природе.",modifier=Modifier.semantics{heading()},style=MaterialTheme.typography.titleLarge.copy(
                fontSize=26.sp,lineHeight=32.sp,fontWeight=FontWeight(760)),color=swiss.ink)
            Text("Ответы, справка, подготовка выезда.",style=MaterialTheme.typography.bodyMedium.copy(fontSize=12.sp,lineHeight=16.sp),color=swiss.mutedInk)
            Text("Справка работает без сети и модели. Ответы модели могут содержать ошибки.",
                style=MaterialTheme.typography.bodySmall,color=swiss.mutedInk)
            Box(Modifier.fillMaxWidth().height(1.dp).background(swiss.hairline))
        }
    }
}

@Composable
private fun AiSwissActionRow(title:String,subtitle:String,icon:ImageVector,swiss:DalveterSwissTokens,tag:String,
                             enabled:Boolean=true,onClick:()->Unit) {
    Column(Modifier.fillMaxWidth().heightIn(min=64.dp).background(swiss.panel).dvTestTag(tag)
        .clickable(enabled=enabled,role=Role.Button,onClick=onClick)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(swiss.hairline))
        Row(Modifier.fillMaxWidth().heightIn(min=63.dp).padding(horizontal=4.dp,vertical=8.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            Icon(icon,contentDescription=null,modifier=Modifier.size(26.dp),tint=if(enabled)swiss.iconInk else swiss.mutedInk)
            Column(Modifier.weight(1f)) {
                Text(title,style=MaterialTheme.typography.titleMedium.copy(fontSize=16.sp,lineHeight=22.sp,fontWeight=FontWeight(690)),
                    color=if(enabled)swiss.ink else swiss.mutedInk)
                Text(subtitle,style=MaterialTheme.typography.bodySmall.copy(fontSize=12.sp,lineHeight=16.sp),color=swiss.mutedInk)
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward,contentDescription=null,modifier=Modifier.size(23.dp),
                tint=if(enabled)swiss.accentText else swiss.mutedInk)
        }
    }
}

/** Access already has its original independent real row in Swiss. Provider remains a distinct action. */
@Composable
private fun AiSwissPrivacyStatus(swiss:DalveterSwissTokens,privacySummary:String,modeLabel:String,onProvider:()->Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal=18.dp).background(swiss.panel),verticalArrangement=Arrangement.spacedBy(4.dp)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(swiss.hairline))
        Text(privacySummary,modifier=Modifier.fillMaxWidth().dvTestTag("dv_ai_privacy_summary"),style=MaterialTheme.typography.bodySmall,color=swiss.mutedInk)
        AiSwissActionRow(modeLabel,"Режим обработки и модель",Icons.Rounded.Tune,swiss,"dv_ai_provider",onClick=onProvider)
    }
}

/** Presentation-only status: longer access labels wrap without shrinking either action. */
@Composable
internal fun AiPrivacyStatusCard(
    privacySummary: String,
    modeLabel: String,
    onProvider: () -> Unit,
    onAccess: () -> Unit
) {
    Surface(
        Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutterCompact, vertical = 2.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        shape = DikoraTokens.cardRadius
    ) {
        Column(
            Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                privacySummary,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().dvTestTag("dv_ai_privacy_summary")
            )
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onProvider,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).dvTestTag("dv_ai_provider")
                ) {
                    Text(modeLabel, style = MaterialTheme.typography.labelSmall)
                }
                TextButton(
                    onClick = onAccess,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).dvTestTag("dv_ai_access")
                ) {
                    Text("Доступ", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun AiNotice(text: String, isError: Boolean = false) {
    Surface(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp), shape = DikoraTokens.cardRadius, color = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (isError) Icons.Rounded.DeleteOutline else Icons.Rounded.Lock, null, tint = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            Text(text, Modifier.padding(start = 8.dp), style = MaterialTheme.typography.bodySmall)
        }
    }
}


// The text of the generated reply never determines its provider label.
internal fun isQwenAnswerEvidence(summary: String): Boolean =
    summary.startsWith("Локальная модель. Передано записей: ") ||
        summary.startsWith("Ответ локальной нейросети Qwen2.5 с контекстом Core 3.0")

/** Presentation-only formatting for headings, bullets and paired bold markers. */
internal fun formatAssistantText(raw: String): AnnotatedString =
    androidx.compose.ui.text.buildAnnotatedString {
        raw.split('\n').forEachIndexed { index, original ->
            if (index > 0) append("\n")
            val heading = Regex("^#{1,6}\\s+").find(original)
            val line = if (heading != null) original.substring(heading.range.last + 1)
                else original.replaceFirst(Regex("^(\\s*)[-*]\\s+"), "$1• ")
            if (heading != null) pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold))
            val bold = Regex("\\*\\*([^*\\n]+)\\*\\*")
            var cursor = 0
            bold.findAll(line).forEach { match ->
                append(line.substring(cursor, match.range.first))
                pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold))
                append(match.groupValues[1])
                pop()
                cursor = match.range.last + 1
            }
            append(line.substring(cursor))
            if (heading != null) pop()
        }
    }

/** Local network state only; no SSID, scan, location permission, or network request. */
private fun activeValidatedModelWifi(context: Context): Network? {
    return try {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return null
        val network = manager.activeNetwork ?: return null
        val caps = manager.getNetworkCapabilities(network) ?: return null
        network.takeIf {
            isValidatedModelWifi(
                wifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI),
                internet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
                validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
                vpn = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) ||
                    !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN),
            ) && manager.activeNetwork == network
        }
    } catch (_: RuntimeException) {
        null
    }
}

@Composable
private fun OfflineGuideDialog(onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Справка без сети") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Что видно на карте без сети?", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                Text("Обзор показывает сушу и крупные водоёмы. По нему нельзя проверить дорогу. До выезда откройте нужный участок в авиарежиме и проверьте детализацию.")
                Text("Источник обзора — Natural Earth, масштаб 1:110 000 000.", style = MaterialTheme.typography.bodySmall)
                Text("Почему точка GPS не движется?", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                Text("Карта показывает разовое измерение. Проверьте его время и точность. Чтобы уточнить положение, запросите координаты ещё раз.")
                Text("Источник — руководство DALVETER «Работа без связи».", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Закрыть справку") } },
    )
}
