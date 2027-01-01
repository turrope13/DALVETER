package ru.dikora.app.ui.screens

import android.app.DatePickerDialog
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Report
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import ru.dikora.app.data.community.CommunityEditorDraftBaseline
import ru.dikora.app.data.community.CommunityDraft
import ru.dikora.app.data.community.CommunityDraftSort
import ru.dikora.app.data.community.matchesCommunityDraft
import ru.dikora.app.data.community.CommunityDraftStatusFilter
import ru.dikora.app.data.community.matchesCommunityDraftStatus
import ru.dikora.app.data.community.sortCommunityDrafts
import ru.dikora.app.data.community.communityCoordinatePattern
import ru.dikora.app.data.community.communityDraftContainsCoordinates
import ru.dikora.app.data.community.CommunityDraftStatus
import ru.dikora.app.data.community.CommunityInterest
import ru.dikora.app.data.community.CommunityLoadResult
import ru.dikora.app.data.community.CommunityPhotoStore
import ru.dikora.app.data.community.CommunityPlaceDisclosure
import ru.dikora.app.data.community.CommunityPostType
import ru.dikora.app.data.community.CommunityProfile
import ru.dikora.app.data.community.CommunityProfileVisibility
import ru.dikora.app.data.community.CommunityReference
import ru.dikora.app.data.community.CommunityReferenceKind
import ru.dikora.app.data.community.CommunityRepository
import ru.dikora.app.data.community.CommunitySnapshot
import ru.dikora.app.data.community.CommunityTheme
import ru.dikora.app.data.community.CommunityVisibility
import ru.dikora.app.data.community.CommunityWriteResult
import ru.dikora.app.data.appearance.AppearanceCardShape
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceDensity
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.ui.theme.DalveterIconKey
import ru.dikora.app.ui.theme.DalveterV2DecorativeMotif
import ru.dikora.app.ui.theme.DalveterSwissTokens
import ru.dikora.app.ui.theme.DalveterVisualGrammar
import ru.dikora.app.ui.theme.LocalDalveterVisualGrammar
import ru.dikora.app.ui.theme.resolveDalveterSwissPresentation
import ru.dikora.app.ui.theme.dalveterSwissActionShape
import ru.dikora.app.ui.theme.dalveterV2ThemeArtworkPath
import ru.dikora.app.ui.theme.dalveterV2PanelChrome
import ru.dikora.app.ui.theme.resolveDalveterV2Presentation
import ru.dikora.app.ui.theme.DikoraAssetImage
import ru.dikora.app.ui.theme.DalveterStyledIcon
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.isDalveterPremiumAppearance
import ru.dikora.app.ui.theme.DikoraModuleHeader
import ru.dikora.app.ui.theme.DikoraPrimaryButton
import ru.dikora.app.ui.theme.DikoraSecondaryButton
import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.rememberDalveterSurfaces
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class CommunitySection(val title: String) {
    OVERVIEW("Обзор"), PUBLICATIONS("Мои публикации"), DRAFTS("Черновики"), READY("Готово к публикации"),
    PERSONAL("Личные материалы"), PROFILE("Мой профиль"), COMPOSE("Подготовить публикацию"),
    THEMES("Тематические подборки"), RULES("Правила"), PRIVACY("Приватность")
}

private enum class CommunityDraftPeriod(val label: String) { ANY("Любая дата"), LAST_7_DAYS("7 дней"), LAST_30_DAYS("30 дней"), CURRENT_YEAR("Этот год") }
private enum class CommunityPhotoTarget { PROFILE, DRAFT }

@Composable
fun CommunityScreen(
    repository: CommunityRepository,
    references: List<CommunityReference>,
    sourceWarnings: List<String>,
    initialOutingId: String? = null,
    onInitialOutingConsumed: () -> Unit = {},
    initialDraftId: String? = null,
    onInitialDraftConsumed: () -> Unit = {},
    initialProfile: Boolean = false,
    onInitialProfileConsumed: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var snapshot by remember { mutableStateOf<CommunitySnapshot?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableStateOf(0) }
    var section by rememberSaveable { mutableStateOf(CommunitySection.OVERVIEW) }
    var draftStatusFilter by rememberSaveable { mutableStateOf(CommunityDraftStatusFilter.DRAFT) }
    var draftTypeFilter by rememberSaveable { mutableStateOf<CommunityPostType?>(null) }
    var draftPeriodFilter by rememberSaveable { mutableStateOf(CommunityDraftPeriod.ANY) }
    var draftQuery by remember { mutableStateOf("") }
    var draftSort by rememberSaveable { mutableStateOf(CommunityDraftSort.UPDATED) }
    var draftsWithPhotosOnly by rememberSaveable { mutableStateOf(false) }
    var draftsWithLinksOnly by rememberSaveable { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var region by remember { mutableStateOf("") }
    var interests by remember { mutableStateOf(setOf<CommunityInterest>()) }
    var profileVisibility by remember { mutableStateOf(CommunityProfileVisibility.DEVICE_ONLY) }
    var editorPhotos by remember { mutableStateOf<List<String>>(emptyList()) }
    var pendingPhotoDiscards by remember { mutableStateOf<Set<String>>(emptySet()) }
    var photoTarget by remember { mutableStateOf<CommunityPhotoTarget?>(null) }
    var draftPhotoCopies by remember { mutableIntStateOf(0) }
    val editorSession = rememberCommunityEditorSession {
        editorPhotos.isEmpty() && pendingPhotoDiscards.isEmpty() && photoTarget == null && draftPhotoCopies == 0
    }
    var editorOpen by editorSession.open
    var editorDraft by editorSession.draft
    var editorBaseline by editorSession.baseline
    var editorSaveState by remember {
        mutableStateOf(if (editorSession.recoveringText) "Текст восстановлен в редакторе · сохранение не повторялось" else "")
    }
    var editorSaveRevision by remember { mutableIntStateOf(0) }
    val draftWriteMutex = remember { Mutex() }
    var previewDraft by remember { mutableStateOf<CommunityDraft?>(null) }
    var deleteDraft by remember { mutableStateOf<CommunityDraft?>(null) }
    var reportDialog by remember { mutableStateOf(false) }
    var pendingBlockedTopic by remember { mutableStateOf("") }
    var screenError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(initialOutingId, snapshot) {
        if (initialOutingId != null && snapshot != null) {
            val draft = CommunityDraft(outingId = initialOutingId)
            editorDraft = draft
            editorSession.recoveringText = false
            editorBaseline = CommunityEditorDraftBaseline(draft.id, null)
            editorPhotos = emptyList()
            pendingPhotoDiscards = emptySet()
            editorSaveState = "Новый материал ещё не сохранён"
            editorOpen = true
            section = CommunitySection.COMPOSE
            onInitialOutingConsumed()
        }
    }
    LaunchedEffect(initialDraftId, snapshot) {
        val targetId = initialDraftId ?: return@LaunchedEffect
        val loaded = snapshot ?: return@LaunchedEffect
        val target = loaded.drafts.singleOrNull { it.id == targetId }
        if (target == null || target.status == CommunityDraftStatus.PUBLISHED) {
            screenError = "Черновик COMMUNITY больше не найден. Сохранённая запись не изменена."
        } else {
            editorDraft = target
            editorSession.recoveringText = false
            editorBaseline = CommunityEditorDraftBaseline(target.id, target)
            editorPhotos = target.photoFileNames
            pendingPhotoDiscards = emptySet()
            editorSaveState = "Сохранено на устройстве"
            editorOpen = true
            section = CommunitySection.COMPOSE
        }
        onInitialDraftConsumed()
    }
    LaunchedEffect(initialProfile, snapshot) {
        if (initialProfile && snapshot != null) {
            section = CommunitySection.PROFILE
            onInitialProfileConsumed()
        }
    }
    LaunchedEffect(repository, retry) {
        when (val initialized = withContext(Dispatchers.IO) { repository.initialize() }) {
            is CommunityWriteResult.Failure -> loadError = initialized.message
            is CommunityWriteResult.Saved -> when (val result = withContext(Dispatchers.IO) { repository.load() }) {
                is CommunityLoadResult.Success -> {
                    snapshot = result.snapshot
                    loadError = null
                    name = result.snapshot.profile.visibleName
                    bio = result.snapshot.profile.bio
                    region = result.snapshot.profile.region
                    interests = result.snapshot.profile.interests.toSet()
                    profileVisibility = result.snapshot.profile.visibility
                }
                is CommunityLoadResult.Failure -> loadError = result.message
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val target = photoTarget
        photoTarget = null
        if (uri != null && target != null) {
            if (target == CommunityPhotoTarget.DRAFT) draftPhotoCopies++
            scope.launch {
                try {
                    val copied = withContext(Dispatchers.IO) { repository.addPhoto(uri) }
                    if (copied.isFailure) {
                        screenError = copied.exceptionOrNull()?.message ?: "Не удалось добавить фото."
                    } else {
                        val fileName = copied.getOrThrow()
                        when (target) {
                            CommunityPhotoTarget.PROFILE -> {
                                val current = snapshot?.profile
                                if (current == null) {
                                    screenError = "Профиль недоступен. Выбранное фото оставлено в локальном хранилище и не прикреплено."
                                } else {
                                    val result = withContext(Dispatchers.IO) { repository.saveProfile(current.copy(avatarFileName = fileName)) }
                                    applyCommunityWrite(result, { updated -> snapshot = updated }, { screenError = "$it Выбранный файл сохранён и не удалён; повторно прочитай профиль перед новой попыткой." })
                                }
                            }
                            CommunityPhotoTarget.DRAFT -> {
                                if (editorOpen && editorPhotos.size < CommunityPhotoStore.MAX_PHOTOS_PER_DRAFT) editorPhotos = (editorPhotos + fileName).distinct()
                                else withContext(Dispatchers.IO) { repository.discardUnreferencedPhoto(fileName) }
                            }
                        }
                    }
                } finally {
                    if (target == CommunityPhotoTarget.DRAFT) draftPhotoCopies--
                }
            }
        }
    }

    fun openNewDraft() {
        val draft = CommunityDraft()
        editorDraft = draft
        editorSession.recoveringText = false
        editorBaseline = CommunityEditorDraftBaseline(draft.id, null)
        editorPhotos = emptyList()
        pendingPhotoDiscards = emptySet()
        editorSaveState = "Новый материал ещё не сохранён"
        editorOpen = true
        section = CommunitySection.COMPOSE
    }
    fun openEditDraft(draft: CommunityDraft) {
        editorDraft = draft
        editorSession.recoveringText = false
        editorBaseline = CommunityEditorDraftBaseline(draft.id, draft)
        editorPhotos = draft.photoFileNames
        pendingPhotoDiscards = emptySet()
        editorSaveState = "Сохранено на устройстве"
        editorOpen = true
        section = CommunitySection.COMPOSE
    }
    fun closeEditor() {
        val cleanup = pendingPhotoDiscards + (editorPhotos.toSet() - editorDraft?.photoFileNames.orEmpty().toSet())
        editorSaveRevision++
        editorOpen = false
        editorDraft = null
        editorBaseline = null
        editorPhotos = emptyList()
        pendingPhotoDiscards = emptySet()
        screenError = null
        if (cleanup.isNotEmpty()) scope.launch(Dispatchers.IO) {
            draftWriteMutex.withLock { cleanup.forEach(repository::discardUnreferencedPhoto) }
        }
    }
    fun saveProfile() {
        val current = snapshot?.profile ?: return
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                repository.saveProfile(current.copy(displayName = name.takeUnless { it == current.visibleName } ?: current.displayName, bio = bio, region = region, interests = interests.toList(), visibility = profileVisibility))
            }
            applyCommunityWrite(result, { updated -> snapshot = updated; screenError = null }, { screenError = it })
        }
    }
    fun autoSaveEditorDraft(draft: CommunityDraft) {
        val baseline = editorBaseline?.takeIf { it.draftId == draft.id } ?: return
        if (!editorOpen || editorDraft?.id != draft.id) return
        val revision = ++editorSaveRevision
        editorSaveState = "Сохраняю локально…"
        scope.launch {
            draftWriteMutex.withLock {
                if (revision != editorSaveRevision || !editorOpen || editorBaseline !== baseline) return@withLock
                val saved = withContext(Dispatchers.IO) { repository.saveEditorDraft(draft, baseline.committed) }
                if (!editorOpen || editorBaseline !== baseline) return@withLock
                // A completed write may be superseded in the UI but is still this session's next baseline.
                val confirmed = baseline.observeConfirmed(saved)
                if (revision != editorSaveRevision) return@withLock
                when (saved) {
                    is CommunityWriteResult.Failure -> {
                        screenError = saved.message
                        editorSaveState = if (saved.uncertain) {
                            "Автосохранение не подтверждено · изменения пока в редакторе"
                        } else {
                            "Не сохранено · изменения остаются в редакторе"
                        }
                    }
                    is CommunityWriteResult.Saved -> {
                        snapshot = saved.snapshot
                        editorDraft = confirmed ?: draft
                        editorSaveState = "Автосохранено на устройстве"
                        screenError = null
                        val cleanup = pendingPhotoDiscards
                        pendingPhotoDiscards = emptySet()
                        cleanup.forEach { withContext(Dispatchers.IO) { repository.discardUnreferencedPhoto(it) } }
                    }
                }
            }
        }
    }
    fun saveEditorDraft(draft: CommunityDraft, prepare: Boolean, photoConfirmed: Boolean, coordinatesConfirmed: Boolean) {
        val baseline = editorBaseline?.takeIf { it.draftId == draft.id } ?: return
        if (!editorOpen) return
        val revision = ++editorSaveRevision
        editorSaveState = "Сохраняю локально…"
        scope.launch {
            draftWriteMutex.withLock {
                if (!editorOpen || editorBaseline !== baseline) return@withLock
                val forSave = draft.copy(photoFileNames = editorPhotos)
                val saved = withContext(Dispatchers.IO) { repository.saveEditorDraft(forSave, baseline.committed) }
                if (!editorOpen || editorBaseline !== baseline) return@withLock
                val confirmed = baseline.observeConfirmed(saved)
                if (revision != editorSaveRevision) return@withLock
                if (saved is CommunityWriteResult.Failure) {
                    screenError = saved.message
                    editorSaveState = if (saved.uncertain) {
                        "Не удалось подтвердить сохранение · проверь черновик перед повтором"
                    } else {
                        "Не сохранено · исходные данные оставлены без изменений"
                    }
                    return@withLock
                }
                val savedSnapshot = (saved as CommunityWriteResult.Saved).snapshot
                val savedDraft = confirmed
                if (savedDraft == null) {
                    screenError = "Сохранение подтвердилось, но черновик не найден при повторном чтении. Перечитай список перед повтором."
                    editorSaveState = "Нужно перечитать данные"
                    return@withLock
                }
                snapshot = savedSnapshot
                editorDraft = savedDraft
                val cleanup = pendingPhotoDiscards
                pendingPhotoDiscards = emptySet()
                cleanup.forEach { withContext(Dispatchers.IO) { repository.discardUnreferencedPhoto(it) } }
                val result = if (prepare) withContext(Dispatchers.IO) {
                    repository.markReady(savedDraft.id, photoConfirmed, coordinatesConfirmed, expectedUpdatedAt = savedDraft.updatedAt)
                } else saved
                if (revision != editorSaveRevision || editorBaseline !== baseline) return@withLock
                when (result) {
                    is CommunityWriteResult.Failure -> {
                        screenError = result.message
                        editorSaveState = when {
                            prepare && result.uncertain -> "Черновик сохранён; отметка «Подготовлено» не подтверждена"
                            prepare -> "Черновик сохранён; подготовка не завершена"
                            else -> "Не удалось подтвердить сохранение"
                        }
                    }
                    is CommunityWriteResult.Saved -> {
                        snapshot = result.snapshot
                        editorSaveState = if (prepare) "Подготовлено локально · отправки нет" else "Сохранено на устройстве"
                        editorOpen = false
                        editorDraft = null
                        editorBaseline = null
                        editorPhotos = emptyList()
                        screenError = null
                    }
                }
                if (revision != editorSaveRevision) return@withLock
            }
        }
    }
    val referenceSwiss = if (LocalDalveterAppearanceSettings.current.basePalette == AppearanceBasePalette.SWISS)
        communitySwissEditorialTokensOrNull() else null
    val referenceOverview = referenceSwiss != null && section == CommunitySection.OVERVIEW && snapshot != null && loadError == null
    Scaffold { padding ->
        Column(Modifier.fillMaxSize().padding(padding).then(if(referenceSwiss!=null) Modifier.background(referenceSwiss.canvas) else Modifier)) {
            if(referenceSwiss != null) {
                CommunitySwissReferenceMasthead(referenceSwiss,onBack)
                if(!referenceOverview) CommunitySwissReferenceTabs(section,referenceSwiss) { section=it }
            } else {
                DikoraModuleHeader("Сообщество", "Локальная подготовка · сетевые функции не подключены", androidx.compose.material.icons.Icons.Rounded.Person, onBack)
                BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutterCompact)) {
                    val tabWidth = maxWidth
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CommunitySection.entries.forEach { item ->
                            FilterChip(selected = section == item, onClick = { section = item },
                                modifier = Modifier.widthIn(max = tabWidth).heightIn(min = DikoraTokens.touchTarget)
                                    .testTag("community-section-${item.name}"),
                                label = { Text(item.title) })
                        }
                    }
                }
            }
            val current = snapshot
            if (loadError != null) {
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = DikoraTokens.pageGutter), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(loadError.orEmpty(), Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { retry++ }, modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget)) {
                        Text("Повторить чтение")
                    }
                }
            } else if (current != null) {
                val localDrafts = current.drafts.filter { it.status != CommunityDraftStatus.PUBLISHED }
                val readyDrafts = localDrafts.filter { it.status == CommunityDraftStatus.READY_FOR_PUBLICATION }.sortedByDescending(CommunityDraft::updatedAt)
                val now = System.currentTimeMillis()
                val filteredDrafts = sortCommunityDrafts(localDrafts.filter { draft ->
                    matchesCommunityDraft(draft, draftQuery) &&
                    matchesCommunityDraftStatus(draft.status, draftStatusFilter, readyOnly = section == CommunitySection.READY) &&
                    (draftTypeFilter == null || draft.type == draftTypeFilter) &&
                    (!draftsWithPhotosOnly || draft.photoFileNames.isNotEmpty()) &&
                    (!draftsWithLinksOnly || listOf(draft.outingId, draft.mapPlaceId, draft.gearItemId, draft.gearKitId, draft.knowledgeArticleId, draft.weatherObservationId).any { !it.isNullOrBlank() }) &&
                    when (draftPeriodFilter) {
                        CommunityDraftPeriod.ANY -> true
                        CommunityDraftPeriod.LAST_7_DAYS -> draft.updatedAt in (now - 7L * 24 * 60 * 60 * 1000)..now
                        CommunityDraftPeriod.LAST_30_DAYS -> draft.updatedAt in (now - 30L * 24 * 60 * 60 * 1000)..now
                        CommunityDraftPeriod.CURRENT_YEAR -> draft.updatedAt in currentCommunityYearStart()..now
                    }
                }, draftSort)
                val incompleteCount = localDrafts.count { it.status == CommunityDraftStatus.DRAFT || it.title.isBlank() || it.body.isBlank() }
                val profileFields = listOf(
                    current.profile.hasCustomName,
                    current.profile.bio.isNotBlank(), current.profile.region.isNotBlank(), current.profile.interests.isNotEmpty(),
                    current.profile.avatarFileName != null
                ).count { it }
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = if(referenceOverview) 0.dp else DikoraTokens.pageGutter)) {
                    if(referenceOverview) CommunitySwissReferencePhoto()
                    Column(Modifier.fillMaxWidth().padding(horizontal=if(referenceOverview)18.dp else 0.dp)) {
                    screenError?.let { CommunityNotice(it, error = true) }
                    when (section) {
                        CommunitySection.OVERVIEW -> {
                            val swiss = communitySwissEditorialTokensOrNull()
                            if (swiss != null) {
                                if(referenceOverview) CommunitySwissReferenceHero(swiss) else CommunitySwissEditorialHeading(swiss)
                                CommunitySwissCreateDraftAction(swiss, ::openNewDraft)
                                // Real local section destinations, not fictitious network feeds.
                                CommunitySwissSectionRow("Черновики", "Локальные материалы", DalveterIconKey.NOTES,
                                    "drafts", swiss) { section = CommunitySection.DRAFTS }
                                CommunitySwissSectionRow("Мои публикации", "Только подтверждённые сервером", DalveterIconKey.OFFLINE,
                                    "publications", swiss) { section = CommunitySection.PUBLICATIONS }
                                CommunitySwissSectionRow("Личные материалы", "Тексты и фото на устройстве", DalveterIconKey.PROFILE,
                                    "personal", swiss) { section = CommunitySection.PERSONAL }
                                if(referenceOverview) {
                                    CommunitySwissReferenceTabs(section,swiss) { section=it }
                                    CommunitySwissReferenceWorkshop(swiss)
                                }
                            } else {
                                CommunitySectionHeading("Мастерская материалов", "Локальные материалы и подготовка · публикация в интернете не подключена", v2Illustration = true)
                                DikoraPrimaryButton(onClick = ::openNewDraft,
                                    modifier = Modifier.fillMaxWidth().testTag("community-create-draft")) {
                                    DalveterStyledIcon(DalveterIconKey.ADD, contentDescription = null, modifier = Modifier.size(22.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("Создать черновик")
                                }
                            }
                            CommunityMetricGrid(listOf(
                                CommunityMetric("drafts", "Черновики", localDrafts.count { it.status == CommunityDraftStatus.DRAFT }.toString()),
                                CommunityMetric("prepared", "Подготовлено", readyDrafts.size.toString()),
                                CommunityMetric("unfinished", "Незавершено", incompleteCount.toString()),
                                CommunityMetric("profile", "Профиль", "$profileFields из 5")
                            ))
                            CommunityNotice("Локальный профиль: ${current.profile.visibleName.ifBlank { "без имени" }} · заполненность показывает только реальные поля. Подписчики, просмотры и лайки не рассчитываются.")
                            CommunitySectionHeading("Последние изменения", "Сортировка по сохранённой дате изменения")
                            val latestDrafts = localDrafts.sortedByDescending(CommunityDraft::updatedAt).take(3)
                            if (latestDrafts.isEmpty()) CommunityEmptyCard("Материалов пока нет", "Создай локальный черновик — он останется на устройстве.")
                            latestDrafts.forEach { draft ->
                                CommunityDraftCard(draft, references, onPreview = { previewDraft = draft }, onEdit = { openEditDraft(draft) },
                                    onDuplicate = { scope.launch(Dispatchers.IO) { val result = repository.duplicateDraft(draft.id); withContext(Dispatchers.Main) { applyCommunityWrite(result, { snapshot = it }, { screenError = it }) } } },
                                    onDelete = { deleteDraft = draft })
                            }
                            CommunitySectionHeading("Незавершённые материалы", "Черновики остаются личными до отдельной подготовки")
                            val unfinished = localDrafts.filter { it.status == CommunityDraftStatus.DRAFT || it.title.isBlank() || it.body.isBlank() }.sortedByDescending(CommunityDraft::updatedAt).take(3)
                            if (unfinished.isEmpty()) CommunityEmptyCard("Незавершённых материалов нет", "Это состояние описывает только сохранённые локальные записи.")
                            unfinished.forEach { draft ->
                                CommunityDraftCard(draft, references, onPreview = { previewDraft = draft }, onEdit = { openEditDraft(draft) },
                                    onDuplicate = {}, onDelete = { deleteDraft = draft }, showDuplicate = false)
                            }
                            TextButton(onClick = { section = CommunitySection.PROFILE },
                                modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget)) { Text("Перейти к локальному профилю") }
                        }
                        CommunitySection.PROFILE -> {
                            CommunitySectionHeading("Мой профиль", "Локальная карточка гостя · не аккаунт и не подтверждённая личность")
                            CommunityProfileCard(current.profile, name, bio, region, interests, profileVisibility,
                                onName = { name = it }, onBio = { bio = it }, onRegion = { region = it },
                                onInterest = { value -> interests = if (value in interests) interests - value else interests + value },
                                onVisibility = { profileVisibility = it },
                                onAvatar = { photoTarget = CommunityPhotoTarget.PROFILE; photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                onRemoveAvatar = {
                                    scope.launch {
                                        val result = withContext(Dispatchers.IO) { repository.saveProfile(current.profile.copy(avatarFileName = null, displayName = name.takeUnless { it == current.profile.visibleName } ?: current.profile.displayName, bio = bio, region = region, interests = interests.toList(), visibility = profileVisibility)) }
                                        applyCommunityWrite(result, { snapshot = it }, { screenError = it })
                                    }
                                },
                                onSave = ::saveProfile
                            )
                            CommunityNotice("Профиль хранится только на этом устройстве. Имя, регион и интересы не отправляются автоматически.")
                        }
                        CommunitySection.PUBLICATIONS -> {
                            CommunitySectionHeading("Мои публикации", "Здесь появятся только публикации, подтверждённые сервером")
                            NetworkUnavailableCard("Сетевая функция пока не подключена. Лента, чужие профили, лайки, комментарии и счётчики активности не загружаются и не имитируются.")
                            val confirmed = current.drafts.filter { it.status == CommunityDraftStatus.PUBLISHED && !it.serverPostId.isNullOrBlank() }
                            if (confirmed.isEmpty()) CommunityEmptyCard("Подтверждённых публикаций нет", "Локальные черновики не считаются опубликованными.")
                            confirmed.forEach { draft -> CommunityDraftCard(draft, references, onPreview = { previewDraft = draft }, onEdit = {}, onDuplicate = {}, onDelete = {}, showDuplicate = false, showDelete = false, showEdit = false) }
                        }
                        CommunitySection.DRAFTS -> {
                            CommunitySectionHeading("Черновики", "Локальные материалы · фильтруй по реальному статусу и полям")
                            DikoraPrimaryButton(onClick = ::openNewDraft, modifier = Modifier.fillMaxWidth()) {
                                DalveterStyledIcon(DalveterIconKey.ADD, contentDescription = null, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Создать локальный черновик")
                            }
                            CommunityDraftBrowseControls(draftQuery, { draftQuery = it.take(256) }, draftSort, { draftSort = it })
                            CommunityDraftFilterControls(
                                status = draftStatusFilter, onStatus = { draftStatusFilter = it },
                                type = draftTypeFilter, onType = { draftTypeFilter = it },
                                period = draftPeriodFilter, onPeriod = { draftPeriodFilter = it },
                                withPhotos = draftsWithPhotosOnly, onWithPhotos = { draftsWithPhotosOnly = it },
                                withLinks = draftsWithLinksOnly, onWithLinks = { draftsWithLinksOnly = it },
                                showStatus = true
                            )
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("Найдено: ${filteredDrafts.size} из ${localDrafts.size}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                                TextButton(onClick = {
                                    draftStatusFilter = CommunityDraftStatusFilter.ALL; draftTypeFilter = null
                                    draftPeriodFilter = CommunityDraftPeriod.ANY; draftsWithPhotosOnly = false; draftsWithLinksOnly = false
                                    draftQuery = ""; draftSort = CommunityDraftSort.UPDATED
                                }) { Text("Сбросить фильтры") }
                            }
                            if (localDrafts.isEmpty()) CommunityEmptyCard("Черновиков пока нет", "Создай личный материал. Он останется на устройстве.")
                            else if (filteredDrafts.isEmpty()) CommunityEmptyCard("По этим фильтрам ничего нет", "Измени запрос, тип, статус, дату или наличие фото и связей.")
                            filteredDrafts.forEach { draft ->
                                CommunityDraftCard(draft, references,
                                    onPreview = { previewDraft = draft }, onEdit = { openEditDraft(draft) },
                                    onDuplicate = {
                                        scope.launch(Dispatchers.IO) {
                                            val result = repository.duplicateDraft(draft.id)
                                            withContext(Dispatchers.Main) { applyCommunityWrite(result, { snapshot = it }, { screenError = it }) }
                                        }
                                    },
                                    onDelete = { deleteDraft = draft }
                                )
                            }
                        }
                        CommunitySection.READY -> {
                            CommunitySectionHeading("Готово к публикации", "Подготовлено только локально · отправка и сервер не подключены")
                            CommunityNotice("Подготовленные материалы не являются опубликованными. Перед будущим обменом повторно проверь текст, связи и фотографии.", warning = true)
                            CommunityDraftBrowseControls(draftQuery, { draftQuery = it.take(256) }, draftSort, { draftSort = it })
                            CommunityDraftFilterControls(
                                status = draftStatusFilter, onStatus = { draftStatusFilter = it },
                                type = draftTypeFilter, onType = { draftTypeFilter = it },
                                period = draftPeriodFilter, onPeriod = { draftPeriodFilter = it },
                                withPhotos = draftsWithPhotosOnly, onWithPhotos = { draftsWithPhotosOnly = it },
                                withLinks = draftsWithLinksOnly, onWithLinks = { draftsWithLinksOnly = it },
                                showStatus = false
                            )
                            val prepared = filteredDrafts
                            Text("Найдено: ${prepared.size} из ${readyDrafts.size}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            TextButton(onClick = {
                                draftTypeFilter = null
                                draftPeriodFilter = CommunityDraftPeriod.ANY; draftsWithPhotosOnly = false; draftsWithLinksOnly = false
                                draftQuery = ""; draftSort = CommunityDraftSort.UPDATED
                            }) { Text("Сбросить фильтры") }
                            if (readyDrafts.isEmpty()) CommunityEmptyCard("Подготовленных материалов нет", "Отредактируй черновик и пройди локальную проверку приватности.")
                            else if (prepared.isEmpty()) CommunityEmptyCard("По этим фильтрам ничего нет", "Измени запрос или сбрось фильтры.")
                            prepared.forEach { draft -> CommunityDraftCard(draft, references, onPreview = { previewDraft = draft }, onEdit = { openEditDraft(draft) }, onDuplicate = {}, onDelete = { deleteDraft = draft }, showDuplicate = false) }
                        }
                        CommunitySection.PERSONAL -> {
                            CommunitySectionHeading("Личные материалы", "Файлы и записи остаются в закрытом хранилище устройства")
                            current.profile.avatarFileName?.let { avatar ->
                                CommunityNotice("Фото профиля · приватное локальное изображение")
                                CommunityPhotoThumbnail(avatar, Modifier.size(96.dp), "Локальное фото профиля")
                            }
                            val materials = localDrafts.filter { it.photoFileNames.isNotEmpty() || it.title.isNotBlank() || it.body.isNotBlank() || it.tags.isNotEmpty() }.sortedByDescending(CommunityDraft::updatedAt)
                            if (materials.isEmpty() && current.profile.avatarFileName == null) CommunityEmptyCard("Личных материалов пока нет", "Сохранённые тексты, выбранные фотографии и локальные черновики появятся здесь.")
                            materials.forEach { draft ->
                                CommunityDraftCard(draft, references, onPreview = { previewDraft = draft }, onEdit = { openEditDraft(draft) }, onDuplicate = {}, onDelete = { deleteDraft = draft }, showDuplicate = false)
                                if (draft.photoFileNames.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    draft.photoFileNames.forEach { CommunityPhotoThumbnail(it, Modifier.size(72.dp), "Фото личного черновика ${draft.title}") }
                                }
                            }
                        }
                        CommunitySection.COMPOSE -> {
                            CommunitySectionHeading("Подготовить публикацию", "Ничего не отправляется в сеть · выбери ровно те связи, которые нужны")
                            DikoraPrimaryButton(onClick = ::openNewDraft, modifier = Modifier.fillMaxWidth()) {
                                DalveterStyledIcon(DalveterIconKey.ADD, contentDescription = null, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Создать локальный черновик")
                            }
                            editorDraft?.let { CommunityDraftCard(it.copy(photoFileNames = editorPhotos), references, onPreview = { previewDraft = it.copy(photoFileNames = editorPhotos) }, onEdit = { editorOpen = true }, onDuplicate = {}, onDelete = {}, showDuplicate = false, showDelete = false) }
                        }
                        CommunitySection.THEMES -> {
                            CommunitySectionHeading("Тематические сообщества", "Каталог категорий · это не список существующих клубов")
                            CommunityNotice("Выбранная тематика — личный интерес на устройстве, не подписка и не членство.")
                            CommunityTheme.entries.forEach { theme ->
                                val selected = theme in current.settings.selectedThemes
                                Card(Modifier.fillMaxWidth().padding(vertical = 3.dp), shape = communityCardShape(),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
                                    Row(Modifier.fillMaxWidth().padding(communityCardPadding(12.dp, 10.dp)),
                                        verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(checked = selected, onCheckedChange = { checked ->
                                            scope.launch {
                                                val result = withContext(Dispatchers.IO) { repository.updateSettings { settings -> settings.copy(selectedThemes = if (checked) (settings.selectedThemes + theme).distinct() else settings.selectedThemes - theme) } }
                                                applyCommunityWrite(result, { snapshot = it }, { screenError = it })
                                            }
                                        })
                                        Column(Modifier.weight(1f)) {
                                            Text(theme.label, fontWeight = FontWeight.SemiBold)
                                            Text("Тематическая категория · сетевой клуб не подключён", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                            NetworkUnavailableCard("Закрытые клубы, приглашения, доступ и управление участниками пока не работают. Участники и клубы не выдумываются.")
                        }
                        CommunitySection.RULES -> {
                            CommunitySectionHeading("Правила сообщества", "Локальная памятка будущего сообщества · сетевой модерации пока нет")
                            val rules = listOf(
                                "Публикуй только собственные материалы или материалы, на которые у тебя есть разрешение.",
                                "Не раскрывай чужие персональные данные без согласия.",
                                "Проверяй фотографии: EXIF и геометки могут сохраниться; приложение не обещает их очистить.",
                                "Не добавляй точные координаты рыбалки, охоты, стоянки или дома без отдельного осознанного решения.",
                                "Связь с JOURNAL, MAP, GEAR и WEATHER сама по себе не публикует исходную запись.",
                                "Сверяй юридические, медицинские и безопасностные утверждения с актуальными первичными источниками. KNOWLEDGE может содержать непроверенные материалы."
                            )
                            rules.forEachIndexed { index, rule -> NumberedRule(index + 1, rule) }
                            NetworkUnavailableCard("Реальная модерация и блокировка контента на платформе невозможны без сервера.")
                            OutlinedButton(onClick = { reportDialog = true }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Rounded.Report, null); Text("Сценарий жалобы · отправка недоступна") }
                        }
                        CommunitySection.PRIVACY -> {
                            CommunitySectionHeading("Настройки приватности", "Новые публикации личные по умолчанию")
                            NetworkUnavailableCard("Публичная видимость отключена. Она возможна только после будущей серверной отправки и подтверждения публикации.")
                            CommunityProfileVisibilityPicker(profileVisibility) { selected -> profileVisibility = selected }
                            Button(onClick = ::saveProfile, modifier = Modifier.fillMaxWidth()) { Text("Сохранить настройки профиля") }
                            CommunityNotice("Профиль остаётся локальным при любом выборе. «Подготовлен» не означает, что профиль опубликован или доступен другим.")
                            CommunityNotice("Связь с MAP ID хранится только как локальная ссылка и не добавляет точные координаты в предварительный просмотр. Для публикации можно скрыть место или оставить только общий регион.")
                            CommunityNotice("Координаты, вручную вписанные в текст, требуют отдельного подтверждения перед отметкой «Готово». Проверка формата не может обнаружить все способы записи координат.", warning = true)
                            CommunityNotice("EXIF у выбранных фотографий сохраняется. Проверь снимок вручную; приложение не обещает удаление геометок.", warning = true)
                            Text("Локальные фотографии: ${formatBytes(repository.photoBytes())} из ${formatBytes(CommunityPhotoStore.MAX_TOTAL_BYTES)}", modifier = Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Локальные нежелательные темы", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Это только личный список предпочтений. Сетевую выдачу он не блокирует.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(value = pendingBlockedTopic, onValueChange = { pendingBlockedTopic = it.take(60) }, label = { Text("Добавить тему") }, modifier = Modifier.weight(1f), singleLine = true)
                                TextButton(onClick = {
                                    val value = pendingBlockedTopic.trim()
                                    if (value.isNotEmpty()) scope.launch {
                                        val result = withContext(Dispatchers.IO) { repository.updateSettings { settings -> settings.copy(blockedTopics = settings.blockedTopics + value) } }
                                        applyCommunityWrite(result, { snapshot = it; pendingBlockedTopic = "" }, { screenError = it })
                                    }
                                }) { Text("Добавить") }
                            }
                            current.settings.blockedTopics.forEach { topic ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(topic, Modifier.weight(1f))
                                    TextButton(onClick = {
                                        scope.launch {
                                            val result = withContext(Dispatchers.IO) { repository.updateSettings { settings -> settings.copy(blockedTopics = settings.blockedTopics - topic) } }
                                            applyCommunityWrite(result, { snapshot = it }, { screenError = it })
                                        }
                                    }) { Text("Убрать") }
                                }
                            }
                        }
                    }
                    if (sourceWarnings.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text("Часть локальных ссылок временно недоступна:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        sourceWarnings.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                    }
                    Spacer(Modifier.height(DikoraTokens.pageGutter))
                    }
                }
            }
        }
    }

    if (editorOpen && editorDraft != null) {
        CommunityDraftEditorDialog(
            initial = editorDraft!!,
            recoveringText = editorSession.recoveringText,
            photoFileNames = editorPhotos,
            references = references,
            error = screenError,
            saveState = editorSaveState,
            onDismiss = ::closeEditor,
            onSaveState = { editorSaveState = it },
            onAutoSave = ::autoSaveEditorDraft,
            onAddPhoto = {
                if (editorPhotos.size < CommunityPhotoStore.MAX_PHOTOS_PER_DRAFT) {
                    photoTarget = CommunityPhotoTarget.DRAFT
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                } else screenError = "К черновику можно прикрепить не более ${CommunityPhotoStore.MAX_PHOTOS_PER_DRAFT} фото."
            },
            onRemovePhoto = { file ->
                pendingPhotoDiscards = pendingPhotoDiscards + file
                editorPhotos = editorPhotos - file
            },
            onSave = { draft -> saveEditorDraft(draft, false, false, false) },
            onPrepare = { draft, photoChecked, coordinateChecked -> saveEditorDraft(draft, true, photoChecked, coordinateChecked) }
        )
    }
    previewDraft?.let { draft -> CommunityPreviewDialog(draft, references, onDismiss = { previewDraft = null }, onEdit = { previewDraft = null; openEditDraft(draft) }) }
    deleteDraft?.let { draft ->
        AlertDialog(onDismissRequest = { deleteDraft = null }, title = { Text("Удалить локальный черновик?") },
            text = { Text("Будет удалена запись COMMUNITY и её отдельные приватные копии фотографий. Исходные записи JOURNAL, MAP, GEAR, KNOWLEDGE и WEATHER и их оригинальные фотографии не изменятся.") },
            confirmButton = { TextButton(onClick = {
                scope.launch {
                    val result = withContext(Dispatchers.IO) { repository.deleteDraft(draft.id) }
                    applyCommunityWrite(result, { snapshot = it; deleteDraft = null }, { screenError = it })
                }
            }) { Text("Удалить") } }, dismissButton = { TextButton(onClick = { deleteDraft = null }) { Text("Отмена") } })
    }
    if (reportDialog) ComplaintScenarioDialog(onDismiss = { reportDialog = false })
}

private fun applyCommunityWrite(result: CommunityWriteResult, onSuccess: (CommunitySnapshot) -> Unit, onFailure: (String) -> Unit) {
    when (result) {
        is CommunityWriteResult.Saved -> onSuccess(result.snapshot)
        is CommunityWriteResult.Failure -> onFailure(result.message)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CommunityProfileCard(
    profile: CommunityProfile, name: String, bio: String, region: String, interests: Set<CommunityInterest>, visibility: CommunityProfileVisibility,
    onName: (String) -> Unit, onBio: (String) -> Unit, onRegion: (String) -> Unit, onInterest: (CommunityInterest) -> Unit,
    onVisibility: (CommunityProfileVisibility) -> Unit, onAvatar: () -> Unit, onRemoveAvatar: () -> Unit, onSave: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val premium = isDalveterPremiumAppearance(LocalDalveterAppearanceSettings.current)
    Card(Modifier.fillMaxWidth().testTag("community-profile-card"), shape = communityCardShape(),
        colors = CardDefaults.cardColors(containerColor = colors.surface, contentColor = colors.onSurface),
        border = if (premium) null else BorderStroke(1.dp, colors.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = if (premium) 2.dp else 1.dp)) {
        Column(Modifier.fillMaxWidth().background(colors.surface).padding(communityCardPadding(14.dp, 12.dp)),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val avatar: @Composable () -> Unit = {
                if (profile.avatarFileName != null) CommunityPhotoThumbnail(profile.avatarFileName, Modifier.size(64.dp), "Локальное фото профиля")
                else CommunityDecorativeBadge(DalveterIconKey.PROFILE, 64.dp, "community-guest-avatar")
            }
            val identity: @Composable () -> Unit = {
                Text("Гостевой профиль DALVETER", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { heading() })
                Text("Без регистрации · не сетевой аккаунт", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                Text("Создан ${formatCommunityDate(profile.createdAt)}", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val stacked = LocalDensity.current.fontScale >= 1.3f || maxWidth < 260.dp
                if (stacked) {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        avatar()
                        identity()
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        avatar()
                        Column(Modifier.weight(1f).padding(start = 12.dp)) { identity() }
                    }
                }
            }
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = onAvatar,
                    modifier = Modifier.heightIn(min = DikoraTokens.touchTarget).testTag("community-profile-photo")) {
                    Icon(Icons.Rounded.Image, null); Text(if (profile.avatarFileName == null) "Добавить фото" else "Заменить фото")
                }
                if (profile.avatarFileName != null) TextButton(onClick = onRemoveAvatar,
                    modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)) { Text("Убрать") }
            }
            OutlinedTextField(value = name, onValueChange = { onName(it.take(80)) }, label = { Text("Отображаемое имя · необязательно") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = bio, onValueChange = { onBio(it.take(500)) }, label = { Text("Краткое описание · необязательно") }, minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = region, onValueChange = { onRegion(it.take(100)) }, label = { Text("Общий регион · необязательно") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Text("Интересы", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CommunityInterest.entries.forEach { interest ->
                    FilterChip(selected = interest in interests, onClick = { onInterest(interest) },
                        modifier = Modifier.heightIn(min = DikoraTokens.touchTarget), label = { Text(interest.label) })
                }
            }
            CommunityProfileVisibilityPicker(visibility, onVisibility)
            Text("Видимость влияет только на локальную подготовку профиля. Ни один вариант не создаёт сетевой аккаунт.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            DikoraPrimaryButton(onClick = onSave,
                modifier = Modifier.fillMaxWidth().testTag("community-profile-save")) { Text("Сохранить локальный профиль") }
        }
    }
}

@Composable
private fun CommunityProfileVisibilityPicker(value: CommunityProfileVisibility, onChange: (CommunityProfileVisibility) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        DikoraSecondaryButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            DalveterStyledIcon(DalveterIconKey.LOCK, contentDescription = null, modifier = Modifier.size(20.dp))
            Text("  Видимость профиля: ${value.label}")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            CommunityProfileVisibility.entries.forEach { option -> DropdownMenuItem(text = { Text(option.label) }, onClick = { onChange(option); expanded = false }) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CommunityDraftCard(draft: CommunityDraft, references: List<CommunityReference>, onPreview: () -> Unit, onEdit: () -> Unit, onDuplicate: () -> Unit, onDelete: () -> Unit, showDuplicate: Boolean = true, showDelete: Boolean = true, showEdit: Boolean = true) {
    val links = listOfNotNull(
        draft.outingId?.let { CommunityReferenceKind.OUTING to it },
        draft.mapPlaceId?.let { CommunityReferenceKind.MAP_PLACE to it },
        draft.gearItemId?.let { CommunityReferenceKind.GEAR_ITEM to it },
        draft.gearKitId?.let { CommunityReferenceKind.GEAR_KIT to it },
        draft.knowledgeArticleId?.let { CommunityReferenceKind.KNOWLEDGE_ARTICLE to it },
        draft.weatherObservationId?.let { CommunityReferenceKind.WEATHER_OBSERVATION to it }
    )
    val linkCount = links.size
    val unavailableLinks = links.count { (kind, id) -> references.none { it.kind == kind && it.id == id } }
    val colors = MaterialTheme.colorScheme
    val premium = isDalveterPremiumAppearance(LocalDalveterAppearanceSettings.current)
    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp), shape = communityCardShape(),
        colors = CardDefaults.cardColors(containerColor = colors.surface, contentColor = colors.onSurface),
        border = if (premium) null else BorderStroke(1.dp, colors.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = if (premium) 2.dp else 1.dp)) {
        Column(Modifier.padding(communityCardPadding(13.dp, 10.dp)), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(draft.title.ifBlank { "Без заголовка" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("${draft.type.label} · ${communityDraftStateLabel(draft)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            Text("Изменён ${formatCommunityDate(draft.updatedAt)} · фото: ${draft.photoFileNames.size} · выбранных связей: $linkCount", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (unavailableLinks > 0) Text("Часть исходных записей удалена или временно недоступна; их ID не удалён из черновика.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            if (draft.visibility == CommunityVisibility.PREPARED) Text("Только локально подготовлен. Ничего не отправлено.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onPreview,
                    modifier = Modifier.heightIn(min = DikoraTokens.touchTarget).testTag("community-draft-preview")) { Text("Просмотр") }
                if (showEdit) TextButton(onClick = onEdit,
                    modifier = Modifier.heightIn(min = DikoraTokens.touchTarget).testTag("community-draft-edit")) {
                    Icon(Icons.Rounded.Edit, null); Text("Изменить")
                }
                if (showDuplicate) TextButton(onClick = onDuplicate, modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)) {
                    Icon(Icons.Rounded.ContentCopy, null); Text("Копия")
                }
                if (showDelete) IconButton(onClick = onDelete,
                    modifier = Modifier.size(DikoraTokens.touchTarget).testTag("community-draft-delete")) {
                    Icon(Icons.Rounded.DeleteOutline, "Удалить черновик", tint = colors.error)
                }
            }
        }
    }
}

@Composable
private fun CommunityDraftEditorDialog(
    initial: CommunityDraft, recoveringText: Boolean, photoFileNames: List<String>, references: List<CommunityReference>, error: String?, saveState: String,
    onDismiss: () -> Unit, onSaveState: (String) -> Unit, onAutoSave: (CommunityDraft) -> Unit,
    onAddPhoto: () -> Unit, onRemovePhoto: (String) -> Unit, onSave: (CommunityDraft) -> Unit,
    onPrepare: (CommunityDraft, Boolean, Boolean) -> Unit
) {
    val context = LocalContext.current
    var title by rememberCommunityEditorInput(initial.id, initial.title)
    var body by rememberCommunityEditorInput(initial.id, initial.body)
    var type by rememberCommunityEditorInput(initial.id, initial.type)
    var tagsText by rememberCommunityEditorInput(initial.id, initial.tags.joinToString(", "))
    var happenedAt by rememberCommunityEditorInput(initial.id, initial.happenedAt)
    var outingId by rememberCommunityEditorInput(initial.id, initial.outingId)
    var mapPlaceId by rememberCommunityEditorInput(initial.id, initial.mapPlaceId)
    var gearItemId by rememberCommunityEditorInput(initial.id, initial.gearItemId)
    var gearKitId by rememberCommunityEditorInput(initial.id, initial.gearKitId)
    var knowledgeId by rememberCommunityEditorInput(initial.id, initial.knowledgeArticleId)
    var weatherId by rememberCommunityEditorInput(initial.id, initial.weatherObservationId)
    var region by rememberCommunityEditorInput(initial.id, initial.region)
    var disclosure by rememberCommunityEditorInput(initial.id, initial.placeDisclosure)
    var typeMenu by remember { mutableStateOf(false) }
    var disclosureMenu by remember { mutableStateOf(false) }
    var privacyReviewOpen by remember(initial.id) { mutableStateOf(false) }
    var confirmClose by remember(initial.id) { mutableStateOf(false) }
    var knowledgePickerOpen by remember(initial.id) { mutableStateOf(false) }
    val editorScroll = rememberScrollState()

    fun toDraft() = initial.copy(
        title = title, body = body, type = type, photoFileNames = photoFileNames,
        tags = tagsText.split(',').map(String::trim).filter(String::isNotEmpty).distinctBy { it.lowercase(Locale.ROOT) }.take(20),
        happenedAt = happenedAt, outingId = outingId, mapPlaceId = mapPlaceId, gearItemId = gearItemId, gearKitId = gearKitId,
        knowledgeArticleId = knowledgeId, weatherObservationId = weatherId, region = region, placeDisclosure = disclosure,
        visibility = CommunityVisibility.PERSONAL, status = CommunityDraftStatus.DRAFT
    )
    val draftSnapshot = toDraft()
    val hasUnsavedChanges = !sameCommunityDraftContent(initial, draftSnapshot)
    CommunityEditorAutosave(draftSnapshot, hasUnsavedChanges, recoveringText,
        onPending = { onSaveState("Изменения ещё сохраняются…") }, onAutoSave = onAutoSave)
    fun requestClose() {
        if (hasUnsavedChanges) confirmClose = true else onDismiss()
    }
    AlertDialog(
        onDismissRequest = { if (knowledgePickerOpen) knowledgePickerOpen = false else requestClose() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(if (knowledgePickerOpen) "Выбор материала" else if (initial.title.isBlank() && initial.body.isBlank()) "Новая публикация · локально" else "Редактировать черновик") },
        text = {
            if (knowledgePickerOpen) CommunityKnowledgeReferenceContent(knowledgeId, references) { id ->
                knowledgeId = id; knowledgePickerOpen = false
            } else Column(Modifier.fillMaxWidth(0.94f).heightIn(max = 680.dp).verticalScroll(editorScroll), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                CommunityNotice("По умолчанию это личный черновик. Создание или подготовка не отправляет его в сеть.")
                if (initial.status == CommunityDraftStatus.READY_FOR_PUBLICATION && hasUnsavedChanges) CommunityNotice("После изменения материал снова станет черновиком и потребует повторной проверки приватности.", warning = true)
                Text(saveState.ifBlank { "Изменения появятся на устройстве после автосохранения" }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Box {
                    OutlinedButton(onClick = { typeMenu = true }, modifier = Modifier.fillMaxWidth()) { Text("Тип: ${type.label}") }
                    DropdownMenu(expanded = typeMenu, onDismissRequest = { typeMenu = false }) { CommunityPostType.entries.forEach { option -> DropdownMenuItem(text = { Text(option.label) }, onClick = { type = option; typeMenu = false }) } }
                }
                OutlinedTextField(shape = RoundedCornerShape(ru.dikora.app.ui.theme.DalveterRadius.control), value = title, onValueChange = { title = it.take(120) }, label = { Text("Заголовок") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(shape = RoundedCornerShape(ru.dikora.app.ui.theme.DalveterRadius.control), value = body, onValueChange = { body = it.take(12_000) }, label = { Text("Текст") }, minLines = 4, maxLines = 10, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = tagsText, onValueChange = { tagsText = it.take(800) }, label = { Text("Теги через запятую · до 20") }, modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = {
                    val date = Instant.ofEpochMilli(happenedAt).atZone(ZoneId.systemDefault()).toLocalDate()
                    DatePickerDialog(context, { _, y, m, d -> happenedAt = java.time.LocalDate.of(y, m + 1, d).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() }, date.year, date.monthValue - 1, date.dayOfMonth).show()
                }, modifier = Modifier.fillMaxWidth()) { Text("Дата: ${formatCommunityDate(happenedAt)}") }
                Text("Связи с существующими записями · выбор ID не копирует и не публикует исходные данные", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                CommunityNotice("Для новой связи доступны завершённые выезды JOURNAL. Уже сохранённая ссылка на другой статус остаётся видимой и может быть удалена.")
                CommunityReferencePicker("Выезд JOURNAL", CommunityReferenceKind.OUTING, outingId, references, { outingId = it })
                CommunityReferencePicker("Место MAP · скрыто по умолчанию", CommunityReferenceKind.MAP_PLACE, mapPlaceId, references, { mapPlaceId = it })
                Box {
                    OutlinedButton(onClick = { disclosureMenu = true }, modifier = Modifier.fillMaxWidth()) { Text("Раскрытие места: ${disclosure.label}") }
                    DropdownMenu(expanded = disclosureMenu, onDismissRequest = { disclosureMenu = false }) {
                        CommunityPlaceDisclosure.entries.forEach { choice -> DropdownMenuItem(text = { Text(choice.label) }, onClick = { disclosure = choice; disclosureMenu = false }) }
                    }
                }
                if (disclosure == CommunityPlaceDisclosure.GENERAL_REGION) OutlinedTextField(value = region, onValueChange = { region = it.take(100) }, label = { Text("Общий регион · не точный адрес") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                CommunityReferencePicker("Предмет GEAR", CommunityReferenceKind.GEAR_ITEM, gearItemId, references, { gearItemId = it })
                CommunityReferencePicker("Комплект GEAR", CommunityReferenceKind.GEAR_KIT, gearKitId, references, { gearKitId = it })
                val selectedKnowledge = references.singleOrNull { it.kind == CommunityReferenceKind.KNOWLEDGE_ARTICLE && it.id == knowledgeId }
                OutlinedButton(onClick = { knowledgePickerOpen = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Материал KNOWLEDGE · ссылка, не копия фактов · " + (if (knowledgeId == null) "не выбрано" else selectedKnowledge?.title ?: "ссылка пока недоступна"),
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                CommunityReferencePicker("Наблюдение WEATHER · не прогноз", CommunityReferenceKind.WEATHER_OBSERVATION, weatherId, references, { weatherId = it })
                if (disclosure == CommunityPlaceDisclosure.HIDDEN) OutlinedTextField(value = region, onValueChange = { region = it.take(100) }, label = { Text("Регион · необязательно, только если сам укажешь") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                CommunityNotice("Только выбранные тобой фото копируются в приватное хранилище COMMUNITY для сохранения черновика. Оригиналы и фото JOURNAL/MAP/GEAR/WEATHER автоматически не копируются и не удаляются; EXIF сохраняется.", warning = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = onAddPhoto, enabled = photoFileNames.size < CommunityPhotoStore.MAX_PHOTOS_PER_DRAFT) { Icon(Icons.Rounded.Image, null); Text("Фото (${photoFileNames.size}/${CommunityPhotoStore.MAX_PHOTOS_PER_DRAFT})") }
                }
                photoFileNames.forEach { file ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CommunityPhotoThumbnail(file, Modifier.size(48.dp), "Фото черновика")
                        Text("Фото хранится приватно; EXIF может содержать геометки.", Modifier.weight(1f).padding(start = 8.dp), style = MaterialTheme.typography.labelSmall)
                        TextButton(onClick = { onRemovePhoto(file) }) { Text("Убрать") }
                    }
                }
                CommunityNotice("Перед локальной подготовкой откроется отдельная проверка текста, места, ссылок и выбранных фотографий. Автоматическая проверка может пропустить чувствительные данные.", warning = true)
                error?.let { CommunityNotice(it, error = true) }
            }
        },
        confirmButton = {
            if (knowledgePickerOpen) TextButton(onClick = { knowledgePickerOpen = false }) { Text("Закрыть выбор") }
            else Column(horizontalAlignment = Alignment.End) {
                TextButton(onClick = { confirmClose = false; onSave(draftSnapshot) }) { Text("Сохранить личный черновик") }
                TextButton(onClick = { privacyReviewOpen = true }, enabled = title.isNotBlank() && body.isNotBlank()) { Text("Проверить приватность") }
            }
        },
        dismissButton = {
            if (knowledgePickerOpen) TextButton(onClick = { knowledgeId = null; knowledgePickerOpen = false }) { Text("Не связывать") }
            else TextButton(onClick = ::requestClose) { Text("Закрыть") }
        }
    )
    if (privacyReviewOpen) CommunityPrivacyReviewDialog(
        draft = draftSnapshot,
        references = references,
        onDismiss = { privacyReviewOpen = false },
        onConfirm = { photosChecked, coordinatesChecked ->
            privacyReviewOpen = false
            onPrepare(draftSnapshot, photosChecked, coordinatesChecked)
        }
    )
    if (confirmClose) AlertDialog(
        onDismissRequest = { confirmClose = false },
        title = { Text("Сохранить изменения?") },
        text = { Text("Изменения сохраняются локально после паузы. Текущее состояние: ${saveState.ifBlank { "ожидает сохранения" }}. Можно сохранить сейчас или закрыть редактор без сохранения.") },
        confirmButton = { TextButton(onClick = { confirmClose = false; onSave(draftSnapshot) }, enabled = !saveState.startsWith("Сохраняю")) { Text(if (saveState.startsWith("Сохраняю")) "Сохранение…" else "Сохранить и закрыть") } },
        dismissButton = {
            Row {
                TextButton(onClick = { confirmClose = false }) { Text("Продолжить") }
                if (!saveState.startsWith("Сохраняю")) TextButton(onClick = { confirmClose = false; onDismiss() }) { Text("Закрыть без сохранения") }
            }
        }
    )
}

@Composable
private fun CommunityPrivacyReviewDialog(
    draft: CommunityDraft,
    references: List<CommunityReference>,
    onDismiss: () -> Unit,
    onConfirm: (photosChecked: Boolean, coordinatesChecked: Boolean) -> Unit
) {
    var photosChecked by remember(draft) { mutableStateOf(false) }
    var coordinatesChecked by remember(draft) { mutableStateOf(false) }
    var linksChecked by remember(draft) { mutableStateOf(false) }
    var textChecked by remember(draft) { mutableStateOf(false) }
    val selectedLinks = listOfNotNull(
        draft.outingId?.let { CommunityReferenceKind.OUTING to it }, draft.mapPlaceId?.let { CommunityReferenceKind.MAP_PLACE to it },
        draft.gearItemId?.let { CommunityReferenceKind.GEAR_ITEM to it }, draft.gearKitId?.let { CommunityReferenceKind.GEAR_KIT to it },
        draft.knowledgeArticleId?.let { CommunityReferenceKind.KNOWLEDGE_ARTICLE to it }, draft.weatherObservationId?.let { CommunityReferenceKind.WEATHER_OBSERVATION to it }
    )
    val referenceMap = references.associateBy { it.kind to it.id }
    val linkedLabels = selectedLinks.map { (kind, id) -> kind to referenceMap[kind to id] }
    val coordinateDetected = hasCommunityCoordinates(draft) || linkedLabels.any { (kind, reference) ->
        kind != CommunityReferenceKind.MAP_PLACE && reference != null && communityCoordinatePattern.containsMatchIn("${reference.title} ${reference.detail}")
    }
    val phoneCount = communityPhoneMatchCount(draft) + linkedLabels.filter { it.first != CommunityReferenceKind.MAP_PLACE }
        .sumOf { (_, reference) -> reference?.let { communityPhoneCountInText("${it.title} ${it.detail}") } ?: 0 }
    val photosOk = draft.photoFileNames.isEmpty() || photosChecked
    val coordinatesOk = !coordinateDetected || coordinatesChecked
    val linksOk = selectedLinks.isEmpty() || linksChecked
    val canConfirm = photosOk && coordinatesOk && linksOk && textChecked && phoneCount == 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Центр приватности") },
        text = {
            Column(Modifier.heightIn(max = 580.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                CommunityNotice("Это локальная проверка перед отметкой «Подготовлено». Сетевой публикации нет. Автоматическое распознавание может пропустить чувствительные данные.", warning = true)
                Text("Точное место", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                when {
                    draft.mapPlaceId == null -> Text("Связанное место MAP не выбрано.", style = MaterialTheme.typography.bodySmall)
                    draft.placeDisclosure == CommunityPlaceDisclosure.HIDDEN -> CommunityNotice("Выбрано личное место MAP: ${referenceMap[CommunityReferenceKind.MAP_PLACE to draft.mapPlaceId]?.title ?: "запись сейчас недоступна"}. Имя, координаты и ссылка не показываются в предварительном просмотре.")
                    draft.region.isNotBlank() -> CommunityNotice("В предварительном просмотре будет только введённый общий регион: ${draft.region}. Название MAP и точные координаты не показываются.")
                    else -> CommunityNotice("Выбран режим общего региона, но регион не заполнен. Имя MAP и точные координаты не показываются.")
                }
                if (coordinateDetected) {
                    CommunityNotice("В тексте, регионе или подписи связанного материала найден формат, похожий на координаты. Удаление точных координат — самый безопасный вариант; если оставляешь их, отметь осознанное решение.", warning = true)
                    CommunityConsent("Я проверил найденные координаты и осознанно оставляю их в локально подготовленном тексте.", coordinatesChecked) { coordinatesChecked = it }
                } else CommunityNotice("Автоматическая проверка не нашла распространённую запись пары координат. Это не гарантия отсутствия геоданных.")

                Text("Контакты и личные данные", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                if (phoneCount > 0) {
                    CommunityNotice("Найдено совпадений с форматом телефона: $phoneCount. Удали их из текста, тегов, региона или убери связанную запись перед подготовкой. Проверка может пропустить другие форматы.", error = true)
                } else CommunityNotice("Телефоноподобные последовательности в полях черновика не обнаружены. Автопроверка не распознаёт все контакты, адреса и личные сведения.")
                CommunityConsent("Я вручную проверил заголовок, текст, теги и регион на личные данные и случайные координаты.", textChecked) { textChecked = it }

                Text("Связанные материалы", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                if (selectedLinks.isEmpty()) Text("Связей с JOURNAL, MAP, GEAR, KNOWLEDGE или WEATHER нет.", style = MaterialTheme.typography.bodySmall)
                linkedLabels.forEach { (kind, reference) ->
                    if (reference == null) {
                        CommunityNotice("${kind.label}: исходная запись недоступна. Стабильный ID останется в черновике, данные другой записи не подставляются.", warning = true)
                    } else {
                        Text("${kind.label}: ${reference.title} · ${if (kind == CommunityReferenceKind.MAP_PLACE) "ссылка останется локальной и скрыта из превью" else "только название/подпись в превью; исходная запись не копируется"}", style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (selectedLinks.isNotEmpty()) CommunityConsent("Я проверил перечисленные ссылки и понимаю, какие названия видны в локальном предварительном просмотре.", linksChecked) { linksChecked = it }

                Text("Фотографии", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                if (draft.photoFileNames.isEmpty()) Text("Фотографии не выбраны.", style = MaterialTheme.typography.bodySmall)
                else {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        draft.photoFileNames.forEach { CommunityPhotoThumbnail(it, Modifier.size(76.dp), "Выбранная фотография для черновика") }
                    }
                    CommunityNotice("Показаны все ${draft.photoFileNames.size} выбранных фото. EXIF и геометки могут сохраниться; приложение не чистит их и не обещает очистку.", warning = true)
                    CommunityConsent("Я просмотрел каждое фото и проверил фон, метаданные и возможные геометки вручную.", photosChecked) { photosChecked = it }
                }
                CommunityNotice("«Подготовлено» не означает отправку или публикацию. Настройки и связи относятся только к этому черновику.")
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(photosChecked || draft.photoFileNames.isEmpty(), coordinatesChecked) }, enabled = canConfirm) { Text("Подготовить локально") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Вернуться к редактору") } }
    )
}

@Composable
private fun CommunityReferencePicker(label: String, kind: CommunityReferenceKind, selectedId: String?, references: List<CommunityReference>, onSelect: (String?) -> Unit) {
    var expanded by remember(kind) { mutableStateOf(false) }
    val allKindReferences = references.filter { it.kind == kind }
    val available = allKindReferences.filter { it.canSelect || it.id == selectedId }
    val selected = allKindReferences.singleOrNull { it.id == selectedId }
    Box {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text(if (selectedId == null) "$label · не выбрано" else "$label · ${selected?.title ?: "ссылка пока недоступна"}", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("Не связывать") }, onClick = { onSelect(null); expanded = false })
            available.forEach { item ->
                DropdownMenuItem(text = {
                    Column {
                        Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (item.detail.isNotBlank()) Text(item.detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }, enabled = item.canSelect, onClick = { onSelect(item.id); expanded = false })
            }
            if (available.isEmpty()) DropdownMenuItem(text = { Text("Доступных записей нет") }, enabled = false, onClick = { expanded = false })
        }
    }
}

/** Exclusive content inside the editor's existing dialog, avoiding overlapping windows. */
@Composable
private fun CommunityKnowledgeReferenceContent(selectedId: String?, references: List<CommunityReference>, onSelect: (String?) -> Unit) {
    var query by remember { mutableStateOf("") }
    var page by remember { mutableIntStateOf(0) }
    val kind = CommunityReferenceKind.KNOWLEDGE_ARTICLE
    val available = references.filter { it.kind == kind && (it.canSelect || it.id == selectedId) }
    fun normalize(value: String) = value.trim().lowercase(Locale.ROOT).replace('ё', 'е')
    val term = normalize(query)
    val matching = remember(available, term) {
        if (term.isEmpty()) available else available.filter { normalize(it.title).contains(term) }
    }
    val pageSize = 12
    val pageCount = ((matching.size + pageSize - 1) / pageSize).coerceAtLeast(1)
    val displayedPage = page.coerceIn(0, pageCount - 1)
    val pageRows = matching.drop(displayedPage * pageSize).take(pageSize)
    Column(Modifier.fillMaxWidth(0.94f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(query, { query = it.take(128); page = 0 },
            label = { Text("Поиск по названию") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("community-reference-search-${kind.name}"))
        Text("Найдено: ${matching.size} из ${available.size}", style = MaterialTheme.typography.labelMedium)
        when {
            available.isEmpty() -> Text("Доступных записей нет")
            matching.isEmpty() -> Text("Ничего не найдено")
            else -> key(term, displayedPage) {
                Column(Modifier.fillMaxWidth().heightIn(max = 280.dp).verticalScroll(rememberScrollState())) {
                    pageRows.forEach { item ->
                        DropdownMenuItem(text = {
                            Column {
                                Text(item.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                if (item.detail.isNotBlank()) Text(item.detail, style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }, enabled = item.canSelect, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            onClick = { onSelect(item.id) })
                    }
                }
            }
        }
        if (pageCount > 1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { page = displayedPage - 1 }, enabled = displayedPage > 0,
                modifier = Modifier.testTag("community-reference-page-prev")) { Text("Назад") }
            Text("Страница ${displayedPage + 1} из $pageCount", style = MaterialTheme.typography.labelMedium)
            TextButton(onClick = { page = displayedPage + 1 }, enabled = displayedPage < pageCount - 1,
                modifier = Modifier.testTag("community-reference-page-next")) { Text("Далее") }
        }
    }
}

@Composable
private fun CommunityPreviewDialog(draft: CommunityDraft, references: List<CommunityReference>, onDismiss: () -> Unit, onEdit: () -> Unit) {
    var shareTextOpen by remember(draft) { mutableStateOf(false) }
    if (shareTextOpen) {
        CommunityTextShareDialog(draft, onDismiss = { shareTextOpen = false })
        return
    }
    val refMap = references.associateBy { it.kind to it.id }
    val selectedLinks = listOfNotNull(
        draft.outingId?.let { CommunityReferenceKind.OUTING to it }, draft.mapPlaceId?.let { CommunityReferenceKind.MAP_PLACE to it },
        draft.gearItemId?.let { CommunityReferenceKind.GEAR_ITEM to it }, draft.gearKitId?.let { CommunityReferenceKind.GEAR_KIT to it },
        draft.knowledgeArticleId?.let { CommunityReferenceKind.KNOWLEDGE_ARTICLE to it }, draft.weatherObservationId?.let { CommunityReferenceKind.WEATHER_OBSERVATION to it }
    )
    val unavailableLinks = selectedLinks.count { (kind, id) -> references.none { it.kind == kind && it.id == id } }
    val refs = listOfNotNull(
        draft.outingId?.let { refMap[CommunityReferenceKind.OUTING to it]?.let { item -> "JOURNAL: ${item.title}" } },
        draft.gearItemId?.let { refMap[CommunityReferenceKind.GEAR_ITEM to it]?.let { item -> "GEAR: ${item.title}" } },
        draft.gearKitId?.let { refMap[CommunityReferenceKind.GEAR_KIT to it]?.let { item -> "Комплект: ${item.title}" } },
        draft.knowledgeArticleId?.let { refMap[CommunityReferenceKind.KNOWLEDGE_ARTICLE to it]?.let { item -> "KNOWLEDGE: ${item.title} · ${item.detail}" } },
        draft.weatherObservationId?.let { refMap[CommunityReferenceKind.WEATHER_OBSERVATION to it]?.let { item -> "WEATHER: ${item.title} · личное наблюдение" } }
    )
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Предварительный просмотр") },
        text = {
            Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                CommunityNotice("${communityDraftStateLabel(draft)} · ${draft.visibility.label}. Это локальный макет; серверу ничего не отправлено.")
                Text(draft.title.ifBlank { "Без заголовка" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("${draft.type.label} · ${formatCommunityDate(draft.happenedAt)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(draft.body.ifBlank { "Текст не добавлен." }, style = MaterialTheme.typography.bodyMedium)
                if (draft.tags.isNotEmpty()) Text(draft.tags.joinToString("  ") { "#$it" }, color = MaterialTheme.colorScheme.primary)
                if (draft.placeDisclosure == CommunityPlaceDisclosure.GENERAL_REGION && draft.region.isNotBlank()) {
                    Text("Общий регион: ${draft.region}")
                } else if (draft.mapPlaceId != null || draft.region.isNotBlank()) {
                    CommunityNotice("Сведения о месте скрыты. Связь MAP ID, название и координаты не показаны в превью.")
                }
                refs.forEach { Text("Связь: $it", style = MaterialTheme.typography.bodySmall) }
                if (unavailableLinks > 0) CommunityNotice("$unavailableLinks связь(и) ведёт к записи, которая сейчас недоступна. Она не считается скопированной в публикацию.", warning = true)
                if (draft.photoFileNames.isNotEmpty()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { draft.photoFileNames.forEach { CommunityPhotoThumbnail(it, Modifier.size(88.dp), "Фото предварительного просмотра") } }
                    CommunityNotice("Фото может содержать EXIF и геометки. COMMUNITY не обещает их удаление.", warning = true)
                }
                OutlinedButton(onClick = { shareTextOpen = true }, enabled = draft.title.isNotBlank() && draft.body.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Поделиться только текстом") }
                Text("Гостевой профиль не является сетевой учётной записью.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = onEdit) { Text("Редактировать") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } }
    )
}

@Composable
private fun ComplaintScenarioDialog(onDismiss: () -> Unit) {
    var reason by remember { mutableStateOf("Нарушение правил") }
    var expanded by remember { mutableStateOf(false) }
    var description by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Подготовить жалобу") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CommunityNotice("Это только локальный сценарий. Отправка жалобы, блокировка пользователя и модерация пока недоступны.", warning = true)
                Box {
                    OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) { Text(reason) }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        listOf("Нарушение правил", "Чужие персональные данные", "Опасное раскрытие координат", "Спам или нежелательный материал").forEach { item -> DropdownMenuItem(text = { Text(item) }, onClick = { reason = item; expanded = false }) }
                    }
                }
                OutlinedTextField(value = description, onValueChange = { description = it.take(1000) }, label = { Text("Личное описание ситуации · не отправляется") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = onDismiss, enabled = false) { Text("Отправить · недоступно") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } }
    )
}

@Composable
private fun CommunityPhotoThumbnail(fileName: String, modifier: Modifier = Modifier, description: String) {
    val context = LocalContext.current
    val preview = localPreviewState(fileName, 480) { CommunityPhotoStore(context).file(fileName) }
    if (preview is LocalPreview.Ready) {
        Image(preview.bitmap.asImageBitmap(), contentDescription = description, modifier = modifier,
            contentScale = androidx.compose.ui.layout.ContentScale.Crop)
    } else {
        Surface(modifier, shape = DikoraTokens.controlRadius, color = MaterialTheme.colorScheme.surfaceVariant) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Image, if (preview == LocalPreview.Loading) "Загрузка фото" else "Фото недоступно",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun CommunityNotice(text: String, error: Boolean = false, warning: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val background = when { error -> colors.errorContainer; warning -> colors.tertiaryContainer; else -> colors.surfaceContainerHigh }
    val foreground = when { error -> colors.onErrorContainer; warning -> colors.onTertiaryContainer; else -> colors.onSurfaceVariant }
    Card(Modifier.fillMaxWidth().padding(vertical = 3.dp), shape = DikoraTokens.cardRadius,
        colors = CardDefaults.cardColors(containerColor = background, contentColor = foreground)) {
        Row(Modifier.padding(11.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            if (warning || error) Icon(Icons.Rounded.Info, null, modifier = Modifier.size(18.dp), tint = foreground)
            else DalveterStyledIcon(DalveterIconKey.LOCK, contentDescription = null, modifier = Modifier.size(18.dp), tint = foreground)
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = foreground)
        }
    }
}

@Composable
private fun CommunityConsent(text: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onChecked)
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CommunityDraftBrowseControls(query: String, onQuery: (String) -> Unit, sort: CommunityDraftSort, onSort: (CommunityDraftSort) -> Unit) {
    OutlinedTextField(value = query, onValueChange = onQuery, singleLine = true,
        label = { Text("Поиск по тексту, тегам, региону") }, modifier = Modifier.fillMaxWidth(),
        trailingIcon = { if (query.isNotEmpty()) TextButton(onClick = { onQuery("") }) { Text("Очистить") } })
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        CommunityDraftSort.entries.forEach { choice ->
            FilterChip(selected = sort == choice, onClick = { onSort(choice) }, label = { Text(choice.label) })
        }
    }
}

@Composable
private fun CommunityDraftFilterControls(
    status: CommunityDraftStatusFilter, onStatus: (CommunityDraftStatusFilter) -> Unit,
    type: CommunityPostType?, onType: (CommunityPostType?) -> Unit,
    period: CommunityDraftPeriod, onPeriod: (CommunityDraftPeriod) -> Unit,
    withPhotos: Boolean, onWithPhotos: (Boolean) -> Unit,
    withLinks: Boolean, onWithLinks: (Boolean) -> Unit,
    showStatus: Boolean
) {
    if (showStatus) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CommunityDraftStatusFilter.entries.forEach { option ->
            FilterChip(modifier = Modifier.heightIn(min = 48.dp), selected = status == option, onClick = { onStatus(option) }, label = { Text(option.label) })
        }
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(modifier = Modifier.heightIn(min = 48.dp), selected = type == null, onClick = { onType(null) }, label = { Text("Все типы") })
        CommunityPostType.entries.forEach { option ->
            FilterChip(modifier = Modifier.heightIn(min = 48.dp), selected = type == option, onClick = { onType(if (type == option) null else option) }, label = { Text(option.label) })
        }
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CommunityDraftPeriod.entries.forEach { option ->
            FilterChip(modifier = Modifier.heightIn(min = 48.dp), selected = period == option, onClick = { onPeriod(option) }, label = { Text(option.label) })
        }
        FilterChip(modifier = Modifier.heightIn(min = 48.dp), selected = withPhotos, onClick = { onWithPhotos(!withPhotos) }, label = { Text("Есть фото") })
        FilterChip(modifier = Modifier.heightIn(min = 48.dp), selected = withLinks, onClick = { onWithLinks(!withLinks) }, label = { Text("Есть связи") })
    }
}

/** Only ordinary local-content cards use the chosen shape/density. Semantic notices stay opaque. */
@Composable
private fun communityCardShape(): androidx.compose.ui.graphics.Shape {
    val appearance = LocalDalveterAppearanceSettings.current
    return if (isDalveterPremiumAppearance(appearance)) {
        RoundedCornerShape(if (appearance.cardShape == AppearanceCardShape.ROUNDED) 32.dp else 24.dp)
    } else if (appearance.cardShape == AppearanceCardShape.ROUNDED) RoundedCornerShape(24.dp)
    else DikoraTokens.cardRadius
}

@Composable
private fun communityCardPadding(normal: androidx.compose.ui.unit.Dp, compact: androidx.compose.ui.unit.Dp) =
    if (LocalDalveterAppearanceSettings.current.density == AppearanceDensity.COMPACT) compact else normal

/** An original decorative icon only; actual saved photographs never go through glass chrome. */
@Composable
private fun CommunityDecorativeBadge(key: DalveterIconKey, size: androidx.compose.ui.unit.Dp, tag: String? = null) {
    val colors = MaterialTheme.colorScheme
    val appearance = LocalDalveterAppearanceSettings.current
    val premium = isDalveterPremiumAppearance(appearance)
    val finish = when (appearance.glassMode) {
        AppearanceGlassMode.OFF -> ru.dikora.app.ui.theme.DalveterGlassFinish.OFF
        AppearanceGlassMode.FROST -> ru.dikora.app.ui.theme.DalveterGlassFinish.FROST
        AppearanceGlassMode.CLEAR -> ru.dikora.app.ui.theme.DalveterGlassFinish.CLEAR
    }
    ru.dikora.app.ui.theme.DalveterGlassChrome(
        modifier = Modifier.size(size).then(if (tag == null) Modifier else Modifier.testTag(tag)),
        shape = if (premium) RoundedCornerShape(if (size >= 64.dp) {
            if (appearance.cardShape == AppearanceCardShape.ROUNDED) 22.dp else 18.dp
        } else if (appearance.cardShape == AppearanceCardShape.ROUNDED) 16.dp else 13.dp) else CircleShape,
        containerColor = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
        outlineColor = colors.primary.copy(alpha = if (premium) 0.18f else 0.20f),
        effectsEnabled = true,
        depth = ru.dikora.app.ui.theme.DalveterGlassDepth.BADGE,
        backdropColor = colors.surface,
        glassMode = finish,
        intensity = appearance.glassIntensity,
    ) {
        DalveterStyledIcon(key, contentDescription = null,
            modifier = Modifier.align(Alignment.Center).size(if (size >= 64.dp) 32.dp else 26.dp),
            tint = androidx.compose.material3.LocalContentColor.current)
    }
}

private data class CommunityMetric(val key: String, val label: String, val value: String)

@Composable
private fun CommunityMetricGrid(metrics: List<CommunityMetric>) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        val columns = if (LocalDensity.current.fontScale >= 1.3f || maxWidth < 300.dp) 1 else 2
        Column(Modifier.fillMaxWidth()) {
            metrics.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { metric -> CommunityMetricCard(metric, Modifier.weight(1f).fillMaxHeight()) }
                }
            }
        }
    }
}

@Composable
private fun CommunityMetricCard(metric: CommunityMetric, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val appearance = LocalDalveterAppearanceSettings.current
    val premium = isDalveterPremiumAppearance(appearance)
    val shape = if (premium) RoundedCornerShape(if (appearance.cardShape == AppearanceCardShape.ROUNDED) 20.dp else 14.dp) else communityCardShape()
    val v2 = resolveDalveterV2Presentation(appearance, colors)?.takeIf { it.strength > 0f }
    Card(modifier.padding(vertical = 4.dp).then(if (premium) Modifier.heightIn(min = 88.dp) else Modifier)
        .testTag("community-metric-${metric.key}").dalveterV2PanelChrome(v2, shape),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = if (v2 != null) Color.Transparent
            else if (premium) colors.surfaceContainerHigh else colors.surface, contentColor = colors.onSurface),
        border = if (v2 != null || premium) null else BorderStroke(1.dp, colors.outlineVariant),
        elevation = if (premium) CardDefaults.cardElevation() else CardDefaults.cardElevation(defaultElevation = 1.dp)) {
        Column(Modifier.fillMaxWidth().padding(communityCardPadding(13.dp, 10.dp))) {
            Text(metric.value, style = MaterialTheme.typography.headlineSmall, color = colors.primary, fontWeight = FontWeight.Bold)
            Text(metric.label, style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun NetworkUnavailableCard(text: String) {
    val colors = MaterialTheme.colorScheme
    Card(Modifier.fillMaxWidth().padding(vertical = 6.dp), shape = DikoraTokens.cardRadius,
        colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant, contentColor = colors.onSurfaceVariant)) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
            DalveterStyledIcon(DalveterIconKey.OFFLINE, contentDescription = null, modifier = Modifier.size(24.dp), tint = colors.onSurfaceVariant)
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun CommunityEmptyCard(title: String, message: String) {
    val colors = MaterialTheme.colorScheme
    val appearance = LocalDalveterAppearanceSettings.current
    val premium = isDalveterPremiumAppearance(appearance)
    val shape = communityCardShape()
    val v2 = resolveDalveterV2Presentation(appearance, colors)?.takeIf { it.strength > 0f }
    val font = LocalDensity.current.fontScale
    val decorativeEdges = v2 != null && font.isFinite() && font > 0f && font < 1.3f
    Card(Modifier.fillMaxWidth().padding(vertical = 8.dp)
        .then(if (v2 != null) Modifier.testTag("community-v2-empty-panel") else Modifier)
        .dalveterV2PanelChrome(v2, shape), shape = shape,
        colors = CardDefaults.cardColors(containerColor = if (v2 != null) Color.Transparent else colors.surface, contentColor = colors.onSurface),
        border = if (v2 != null || premium) null else BorderStroke(1.dp, colors.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = if (premium) 2.dp else 1.dp)) {
        Column(Modifier.fillMaxWidth().then(if (v2 == null) Modifier.background(colors.surface) else Modifier)
            .padding(communityCardPadding(16.dp, 12.dp)),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Existing local NOTES badge remains central. Abstract decorative
            // edges never imply a participant, photograph, post or network result.
            if (decorativeEdges) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DalveterV2DecorativeMotif(Modifier.size(12.dp, 36.dp).testTag("community-v2-empty-left"))
                    CommunityDecorativeBadge(DalveterIconKey.NOTES, 48.dp, tag = "community-v2-empty-badge")
                    DalveterV2DecorativeMotif(Modifier.size(12.dp, 36.dp).testTag("community-v2-empty-right"))
                }
            } else CommunityDecorativeBadge(DalveterIconKey.NOTES, 48.dp)
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(message, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}

/** Explicit opt-in; profile and network truth are independent from appearance. */
@Composable
internal fun communitySwissEditorialTokensOrNull(): DalveterSwissTokens? {
    if (LocalDalveterVisualGrammar.current != DalveterVisualGrammar.SWISS) return null
    val appearance = LocalDalveterAppearanceSettings.current
    val config = LocalConfiguration.current
    val font = LocalDensity.current.fontScale
    val canonical = appearance.basePalette == AppearanceBasePalette.SWISS
    if (appearance.basePalette !in setOf(
            AppearanceBasePalette.SWISS, AppearanceBasePalette.TAIGA_V2, AppearanceBasePalette.MARBLE_V2,
            AppearanceBasePalette.AURORA_V2, AppearanceBasePalette.GRAPHITE_V2,
            AppearanceBasePalette.WOOD_V2, AppearanceBasePalette.LAKE_V2, AppearanceBasePalette.STONE_V2
        ) || (!canonical && (appearance.glassMode == AppearanceGlassMode.OFF || appearance.glassIntensity <= 0)) ||
        config.screenWidthDp < 360 || config.screenHeightDp < 640 ||
        !font.isFinite() || font <= 0f || font > 1.15f
    ) return null
    return resolveDalveterSwissPresentation(MaterialTheme.colorScheme, appearance)
}

/** Canonical reference masthead. The right action is the existing Back route, not a fictional menu. */
@Composable
private fun CommunitySwissReferenceMasthead(tokens: DalveterSwissTokens,onBack:()->Unit) {
    Column(Modifier.fillMaxWidth().background(tokens.canvas).padding(horizontal=18.dp)) {
        Column(Modifier.fillMaxWidth().testTag("community-swiss-masthead").padding(top=8.dp,bottom=8.dp)) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Text("DALVETER",modifier=Modifier.width(180.dp),fontSize=32.sp,lineHeight=36.sp,fontWeight=FontWeight.Black,color=tokens.ink)
                Canvas(Modifier.size(43.dp,32.dp)) {
                    val p=Path().apply {
                        moveTo(0f,size.height);lineTo(size.width*.25f,size.height*.33f)
                        lineTo(size.width*.39f,size.height*.55f);lineTo(size.width*.59f,0f)
                        lineTo(size.width,size.height);lineTo(size.width*.71f,size.height)
                        lineTo(size.width*.49f,size.height*.45f);lineTo(size.width*.36f,size.height*.68f)
                        lineTo(size.width*.26f,size.height*.49f);lineTo(size.width*.13f,size.height);close()
                    }
                    drawPath(p,tokens.accent)
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick=onBack,modifier=Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack,contentDescription="Назад",tint=tokens.accentText)
                }
            }
            Text("АУТДОР · ПУТЕШЕСТВИЯ",modifier=Modifier.fillMaxWidth(),fontSize=11.sp,lineHeight=15.sp,letterSpacing=0.8.sp,color=tokens.ink)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(tokens.hairline))
        Text("Сообщество",modifier=Modifier.fillMaxWidth().padding(top=5.dp).semantics{heading()},
            fontSize=31.sp,lineHeight=36.sp,fontWeight=FontWeight(780),color=tokens.ink)
        Text("Локальная подготовка · сетевые функции не подключены",modifier=Modifier.fillMaxWidth().padding(bottom=6.dp),
            fontSize=12.sp,lineHeight=16.sp,color=tokens.mutedInk)
    }
}

@Composable
private fun CommunitySwissReferenceTabs(section:CommunitySection,tokens:DalveterSwissTokens,onSelect:(CommunitySection)->Unit) {
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    BoxWithConstraints(Modifier.fillMaxWidth().background(tokens.canvas)) {
        // Keep the 48dp explicit scroll action outside the bounded, gesture-scrollable rail.
        val tabWidth = (maxWidth - 48.dp).coerceAtLeast(72.dp)
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Row(Modifier.weight(1f).horizontalScroll(scroll),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                CommunitySection.entries.forEach { item ->
                    val isSelected=section==item
                    Column(Modifier.widthIn(min=72.dp,max=tabWidth).heightIn(min=48.dp)
                        .clickable(role=Role.Tab,onClick={onSelect(item)}).semantics { selected=isSelected }
                        .testTag("community-section-${item.name}"),
                        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Bottom) {
                        Text(item.title,modifier=Modifier.padding(horizontal=12.dp,vertical=12.dp),
                            style=MaterialTheme.typography.labelLarge,fontWeight=if(isSelected)FontWeight.Bold else FontWeight.Medium,
                            color=if(isSelected)tokens.accentText else tokens.ink)
                        Box(Modifier.width(32.dp).height(3.dp).then(if(isSelected)
                            Modifier.background(tokens.accent).testTag("community-swiss-tab-accent-${item.name}") else Modifier))
                    }
                }
            }
            val forward = scroll.canScrollForward
            IconButton(
                onClick={ scope.launch { scroll.scrollTo(if (scroll.canScrollForward) scroll.maxValue else 0) } },
                modifier=Modifier.size(48.dp).testTag("community-swiss-tabs-scroll"),
                enabled=forward || scroll.canScrollBackward
            ) {
                Icon(
                    if (forward) Icons.AutoMirrored.Rounded.ArrowForward else Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription=if (forward) "Последние разделы" else "Первые разделы",
                    tint=tokens.accentText
                )
            }
        }
    }
}

@Composable
private fun CommunitySwissReferencePhoto() {
    DikoraAssetImage("images/dalveter/swiss/community/forest.webp",contentDescription=null,
        modifier=Modifier.fillMaxWidth().height(if (androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.5f) 96.dp else 187.dp).testTag("community-swiss-photo"),
        shape=RoundedCornerShape(0.dp),maxEdge=640)
}

@Composable
private fun CommunitySwissReferenceHero(tokens:DalveterSwissTokens) {
    Column(Modifier.fillMaxWidth().background(tokens.canvas).padding(bottom=8.dp)) {
        Text("Иллюстрация · не публикация",modifier=Modifier.fillMaxWidth().padding(top=4.dp),
            style=MaterialTheme.typography.labelSmall,color=tokens.mutedInk)
        Text("Фото: Andrey Efenstor Pivovarov · CC0",modifier=Modifier.fillMaxWidth(),
            style=MaterialTheme.typography.labelSmall,color=tokens.mutedInk)
        Text("Локальные материалы",modifier=Modifier.fillMaxWidth().padding(top=10.dp),
            style=MaterialTheme.typography.labelLarge.copy(fontSize=14.sp,lineHeight=19.sp,letterSpacing=0.6.sp),
            color=tokens.accentText,fontWeight=FontWeight.ExtraBold)
        Text("Люди, маршруты и опыт.",modifier=Modifier.fillMaxWidth().padding(top=4.dp),
            style=MaterialTheme.typography.headlineMedium.copy(fontSize=26.sp,lineHeight=32.sp),color=tokens.ink,fontWeight=FontWeight.Black)
    }
}

/** Existing workshop title and complete network limitation remain readable below editorial routes. */
@Composable
private fun CommunitySwissReferenceWorkshop(tokens:DalveterSwissTokens) {
    Column(Modifier.fillMaxWidth().padding(top=12.dp,bottom=8.dp)) {
        Text("Мастерская материалов",modifier=Modifier.fillMaxWidth().semantics{heading()},
            style=MaterialTheme.typography.headlineMedium.copy(fontSize=26.sp,lineHeight=32.sp),fontWeight=FontWeight.Black,color=tokens.ink)
        Text("Локальные материалы и подготовка · публикация в интернете не подключена",
            modifier=Modifier.fillMaxWidth().padding(top=4.dp,bottom=10.dp),style=MaterialTheme.typography.bodyMedium,color=tokens.mutedInk)
    }
}

/** The approved reference uses the credited CC0 forest photograph; no user,
 * post, active community, actual location or personal photograph is inferred. */
@Composable
private fun CommunitySwissEditorialHeading(tokens: DalveterSwissTokens) {
    val palette = LocalDalveterAppearanceSettings.current.basePalette
    val canonical = palette == AppearanceBasePalette.SWISS
    val photo = if (canonical) "images/dalveter/swiss/community/forest.webp"
        else requireNotNull(dalveterV2ThemeArtworkPath(palette))
    Column(Modifier.fillMaxWidth().background(tokens.canvas).padding(top = 12.dp, bottom = 8.dp)
        .testTag("community-swiss-heading")) {
        Text("Мастерская материалов", modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp, lineHeight = 32.sp),
            fontWeight = FontWeight.Black, color = tokens.ink)
        Text("Локальные материалы и подготовка · публикация в интернете не подключена",
            modifier = Modifier.padding(top = 4.dp, bottom = 10.dp), style = MaterialTheme.typography.bodyMedium,
            color = tokens.mutedInk)
        DikoraAssetImage(photo, contentDescription = null,
            modifier = Modifier.fillMaxWidth().height(if (androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.5f) 96.dp else 187.dp).testTag("community-swiss-photo"),
            shape = RoundedCornerShape(0.dp), maxEdge = if (canonical) 640 else 384)
        Text("Иллюстрация · не публикация", modifier = Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.labelSmall, color = tokens.mutedInk)
        if (canonical) Text("Фото: Andrey Efenstor Pivovarov · CC0", style = MaterialTheme.typography.labelSmall,
            color = tokens.mutedInk)
        Text("Локальные материалы", modifier = Modifier.padding(top = 10.dp),
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, lineHeight = 19.sp, letterSpacing = 0.6.sp),
            color = tokens.accentText, fontWeight = FontWeight.ExtraBold)
        Text("Люди, маршруты и опыт.", modifier = Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp, lineHeight = 32.sp),
            color = tokens.ink, fontWeight = FontWeight.Black)
    }
}

@Composable
private fun CommunitySwissCreateDraftAction(tokens: DalveterSwissTokens, onCreate: () -> Unit) {
    val font = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        Button(onClick = onCreate, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .testTag("community-create-draft"), shape = dalveterSwissActionShape(maxWidth.value, font),
            colors = ButtonDefaults.buttonColors(containerColor = tokens.actionFill, contentColor = tokens.actionInk),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 24.dp, top = 8.dp, bottom = 8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Создать черновик", modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, lineHeight = 26.sp), fontWeight = FontWeight.Bold)
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(24.dp))
            }
        }
    }
}

@Composable
private fun CommunitySwissSectionRow(title: String, subtitle: String, icon: DalveterIconKey, tag: String,
    tokens: DalveterSwissTokens, onOpen: () -> Unit) {
    val surfaces = rememberDalveterSurfaces()
    val compact = LocalDensity.current.fontScale > 1.4f
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(tokens.divider))
        Row(Modifier.fillMaxWidth().heightIn(min = 68.dp).clickable(role = Role.Button, onClick = onOpen)
            .testTag("community-swiss-row-$tag").padding(horizontal = 4.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (compact) {
                DalveterStyledIcon(icon, contentDescription = null, modifier = Modifier.size(24.dp), tint = tokens.iconInk)
            } else {
                Surface(
                    modifier = Modifier.size(40.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = surfaces.cardSubtle,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        DalveterStyledIcon(icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = tokens.iconInk)
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = tokens.ink)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = tokens.mutedInk)
            }
            if (compact) {
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(20.dp),
                    tint = tokens.accentText)
            } else {
                Surface(
                    modifier = Modifier.size(32.dp),
                    shape = CircleShape,
                    color = surfaces.cardSubtle,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null,
                            modifier = Modifier.size(18.dp), tint = tokens.accentText)
                    }
                }
            }
        }
    }
}

@Composable
private fun CommunitySectionHeading(title: String, caption: String, v2Illustration: Boolean = false) {
    val appearance = LocalDalveterAppearanceSettings.current
    val colors = MaterialTheme.colorScheme
    val v2 = if (v2Illustration) resolveDalveterV2Presentation(appearance, colors)?.takeIf { it.strength > 0f } else null
    val font = LocalDensity.current.fontScale
    Column(Modifier.fillMaxWidth().padding(top = communityCardPadding(DikoraTokens.spaceMedium, 12.dp),
        bottom = communityCardPadding(DikoraTokens.spaceSmall, 6.dp))) {
        if (v2 != null && font.isFinite() && font > 0f && font < 1.3f) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (maxWidth >= 340.dp) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(title, modifier = Modifier.weight(1f).semantics { heading() },
                            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        // Original tiny decorative generated crop from approved board:
                        // assets/images/dalveter/README.md. Never a real post or location.
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            DikoraAssetImage("images/dalveter/season_winter.webp", contentDescription = null,
                                modifier = Modifier.size(64.dp, 36.dp).testTag("community-v2-overview-art"),
                                shape = RoundedCornerShape(8.dp), contentScale = ContentScale.FillBounds, maxEdge = 128)
                            DalveterV2DecorativeMotif(Modifier.size(12.dp, 36.dp).testTag("community-v2-overview-motif"))
                        }
                    }
                } else Text(title, modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
        } else Text(title, modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(caption, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun NumberedRule(number: Int, text: String) {
    val colors = MaterialTheme.colorScheme
    val premium = isDalveterPremiumAppearance(LocalDalveterAppearanceSettings.current)
    Card(Modifier.fillMaxWidth().padding(vertical = 3.dp), shape = communityCardShape(),
        colors = CardDefaults.cardColors(containerColor = if (premium) colors.surfaceContainerHigh else colors.surface, contentColor = colors.onSurface),
        border = if (premium) null else BorderStroke(1.dp, colors.outlineVariant)) {
        Row(Modifier.padding(communityCardPadding(12.dp, 10.dp)), verticalAlignment = Alignment.Top) {
            Text("$number.", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Text(text, Modifier.weight(1f).padding(start = 8.dp), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private fun sameCommunityDraftContent(first: CommunityDraft, second: CommunityDraft): Boolean {
    fun comparable(draft: CommunityDraft) = draft.copy(
        id = "", title = draft.title.trim(), body = draft.body.trim(), region = draft.region.trim(),
        tags = draft.tags.map(String::trim).filter(String::isNotEmpty).distinctBy { it.lowercase(Locale.ROOT) },
        status = CommunityDraftStatus.DRAFT, visibility = CommunityVisibility.PERSONAL,
        photoPrivacyConfirmed = false, coordinateDisclosureConfirmed = false, serverPostId = null,
        createdAt = 0L, updatedAt = 0L
    )
    return comparable(first) == comparable(second)
}

private fun communityPersonalText(draft: CommunityDraft): List<String> = listOf(draft.title, draft.body, draft.tags.joinToString(" "), draft.region)
private fun hasCommunityCoordinates(draft: CommunityDraft): Boolean = communityDraftContainsCoordinates(draft)
private fun communityPhoneCountInText(text: String): Int {
    val withoutCoordinatePairs = communityCoordinatePattern.replace(text, " ")
    return COMMUNITY_PHONE_PATTERN.findAll(withoutCoordinatePairs).count { !COMMUNITY_ISO_DATE_PATTERN.matches(it.value) }
}
private fun communityPhoneMatchCount(draft: CommunityDraft): Int = communityPersonalText(draft).sumOf(::communityPhoneCountInText)
private fun hasCommunityPhoneLikeText(draft: CommunityDraft): Boolean = communityPhoneMatchCount(draft) > 0

private fun communityDraftStateLabel(draft: CommunityDraft): String = when {
    draft.status == CommunityDraftStatus.PUBLISHED && !draft.serverPostId.isNullOrBlank() -> "Опубликовано · сервер подтвердил"
    draft.status == CommunityDraftStatus.READY_FOR_PUBLICATION -> "Подготовлено · только локально"
    draft.title.isBlank() || draft.body.isBlank() -> "Не готово · добавь заголовок и текст"
    (draft.photoFileNames.isNotEmpty() && !draft.photoPrivacyConfirmed) ||
        (hasCommunityCoordinates(draft) && !draft.coordinateDisclosureConfirmed) || hasCommunityPhoneLikeText(draft) -> "Требует проверки приватности"
    else -> "Черновик"
}

private fun currentCommunityYearStart(): Long = java.time.LocalDate.now().withDayOfYear(1)
    .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

private val COMMUNITY_PHONE_PATTERN = Regex("(?<!\\w)(?:\\+?\\d[\\d\\s().-]{5,}\\d)(?!\\w)")
private val COMMUNITY_ISO_DATE_PATTERN = Regex("\\d{4}-\\d{2}-\\d{2}")

private fun formatCommunityDate(time: Long): String = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale("ru")).withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(time))
private fun formatBytes(bytes: Long): String = if (bytes < 1024L * 1024L) "${bytes / 1024L} KiB" else String.format(Locale.ROOT, "%.1f MiB", bytes.toDouble() / (1024.0 * 1024.0))
