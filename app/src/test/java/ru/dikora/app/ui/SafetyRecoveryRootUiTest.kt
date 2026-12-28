package ru.dikora.app.ui

import android.Manifest
import android.app.Application
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.File
import java.lang.reflect.Field
import java.lang.reflect.Modifier
import java.nio.file.Files
import java.nio.file.LinkOption
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runners.model.Statement
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.MainActivity
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PreferenceWriteResult
import ru.dikora.app.data.ai.SharedPreferencesAiStorage
import ru.dikora.app.data.appearance.*
import ru.dikora.app.data.backup.*
import ru.dikora.app.data.journal.JournalDatabase
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage
import ru.dikora.app.data.safety.*
import ru.dikora.app.data.weather.SharedPreferencesWeatherStorage

/** Actual MainActivity startup gate → Home → Tools → Safety. Only synthetic owned metadata,
 * no injected status, bypass, real dialing, permission, plan edits or restore. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SafetyRecoveryRootUiTest {
    private val compose = createAndroidComposeRule<MainActivity>()
    private var ownedJournal: FreshJournalFixture? = null
    private var fixture: RootFixture? = null
    private var rootReadWitness = false

    /** Prepare the owned guest and terminal journal BEFORE the actual activity is launched.
     * The inner Compose ActivityScenario disposes first; only then close our verified Room. */
    @get:Rule val rules: RuleChain = RuleChain.outerRule(TestRule { statement, description ->
        object : Statement() {
            override fun evaluate() {
                var primary: Throwable? = null
                try {
                    val large = description.methodName == "pendingRecoveryStatusAcrossActualRootLarge"
                    prepareBeforeActivity(if (large) "11001" else "11000")
                    statement.evaluate()
                } catch (failure: Throwable) {
                    primary = failure
                    throw failure
                } finally {
                    try {
                        try { cleanupAfterActivity() } finally { releaseOwnedJournal() }
                    } catch (cleanupFailure: Throwable) {
                        val first = primary
                        if (first == null) throw cleanupFailure
                        if (first !== cleanupFailure) first.addSuppressed(cleanupFailure)
                    }
                }
            }
        }
    }).around(compose)

    private val dock = hasTestTag("dv_nav_swiss_surface")
    private val tab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
    private val button = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
    private val statusTag = "safety-recovery-status"
    private val title = "Напоминания не подтверждены"
    private val body = "Не рассчитывайте на уведомление, пока проверка не завершена."

    @Test fun pendingRecoveryStatusAcrossActualRootNormal() = render("normal",390,844,1f)
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun pendingRecoveryStatusAcrossActualRootLarge() = render("large",320,760,2f)

    private class RootFixture(
        val app: Application,
        val appearance: AppearanceSettings,
        val expectedRaw: String,
        val oldAppearance: String?,
        val oldAppearancePresent: Boolean,
        val oldWelcome: Boolean?,
        val oldDark: Boolean?,
        val legacy: String?,
        val legacyPresent: Boolean,
        val places: String?,
        val placesPresent: Boolean,
        val mapConsentPresent: Boolean,
        val journal: FreshJournalFixture,
        val recoveryEvidence: Pair<Map<String,List<Byte>>,Map<String,List<Byte>>>,
        val priorLaunch: android.content.Intent?,
        val priorNotifications: List<android.app.Notification>
    )

    private fun recoveryEvidence(context: Context): Pair<Map<String,List<Byte>>,Map<String,List<Byte>>> {
        val root = File(context.noBackupFilesDir, "safety-deferred-v1")
        val journal = context.filesDir.listFiles()!!.filter { it.name.startsWith("restore-operation.state") }
            .associate { it.name to it.readBytes().toList() }
        val marker = root.listFiles()!!.associate { it.name to it.readBytes().toList() }
        return journal to marker
    }

    private fun prepareBeforeActivity(caseBits: String) {
        val context = RuntimeEnvironment.getApplication()
        assertTrue(context.javaClass == Application::class.java)
        val sandbox = RuntimeEnvironment.getTempDirectory().basePath.toFile().canonicalFile
        val appData = context.dataDir.canonicalFile
        assertTrue(Files.isDirectory(sandbox.toPath(), LinkOption.NOFOLLOW_LINKS) && contained(sandbox, appData))
        assertTrue(ordinaryCanonicalPath(context.filesDir) && ordinaryCanonicalPath(context.noBackupFilesDir))
        assertTrue(contained(appData, context.filesDir.canonicalFile) && contained(appData, context.noBackupFilesDir.canonicalFile))
        val expectedRaw = "4|swiss|default|outline|off|50|normal|comfortable|inherit|system|flat"
        val appearance = AppearanceCodec.decode(expectedRaw)
        assertEquals(AppearanceBasePalette.SWISS, appearance.basePalette)
        val prefs = context.getSharedPreferences(AppearancePreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val key = AppearancePreferences.DOCUMENT_KEY
        val local = context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE)
        val map = context.getSharedPreferences("map_network", Context.MODE_PRIVATE)
        val oldAppearance = prefs.getString(key, null)
        val oldAppearancePresent = prefs.contains(key)
        val oldWelcome = if (local.contains("welcome_complete")) local.getBoolean("welcome_complete",false) else null
        val oldDark = if (local.contains("dark_theme")) local.getBoolean("dark_theme",false) else null
        val legacy = local.getString("journal_entries",null)
        val legacyPresent = local.contains("journal_entries")
        val places = local.getString("saved_places",null)
        val placesPresent = local.contains("saved_places")
        val mapConsentPresent = map.contains("enabled")
        assertTrue(legacy == null || legacy == "[]"); assertTrue(places == null || places == "[]")
        assertFalse(map.getBoolean("enabled",false))
        assertFalse(local.contains("home_region_id_v1"))
        assertPrivateGuestEmpty(context)
        assertEmptyPlanner(context)

        val journal = prepareFreshJournal(context,caseBits,false)
        assertEmptyJournal(context,journal,JournalGuardPhase.BEFORE_ROOT,false)
        val recoveryJournal = RestoreOperationJournal(context.filesDir)
        val markerRoot = File(context.noBackupFilesDir,"safety-deferred-v1")
        assertTrue(Files.notExists(markerRoot.toPath(),LinkOption.NOFOLLOW_LINKS))
        assertFalse(inspectRestoreJournalPaths(context.filesDir.toPath()).anyPresent)
        val preparing = recoveryJournal.begin()
        assertEquals(RestoreJournalPhase.PREPARING,preparing.state)
        val deferred = SafetyDeferredMarkerStore(context)
        assertEquals(SafetyDeferredMarkOutcome.CREATED,deferred.mark(SafetyDeferredReason.UNSAFE_JOURNAL))
        val terminal = RestoreStartupPolicy.abortInterruptedPreparation(recoveryJournal,RestoreStartupPolicy.inspect(recoveryJournal))
        assertEquals(RestoreJournalPhase.ABORTED,terminal.state)
        assertEquals(terminal,recoveryJournal.readForRecovery())
        assertEquals(RestoreStartupDecision.NO_PENDING_OPERATION,RestoreStartupPolicy.inspect(recoveryJournal).decision)
        assertEquals(SafetyRecoveryProjectionState.PENDING,SafetyRecoveryProjection(context).observe())
        assertTrue(requireNotNull(deferred.noticeCandidate()).requested.not())
        val evidence = recoveryEvidence(context)

        shadowOf(context).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val alarms = requireNotNull(context.getSystemService(AlarmManager::class.java))
        val manager = requireNotNull(context.getSystemService(NotificationManager::class.java))
        assertTrue(shadowOf(alarms).scheduledAlarms.isEmpty())
        val priorNotices = shadowOf(manager).allNotifications.toList()
        assertTrue(priorNotices.isEmpty())
        val priorLaunch = shadowOf(context).peekNextStartedActivity()
        fixture = RootFixture(context,appearance,expectedRaw,oldAppearance,oldAppearancePresent,
            oldWelcome,oldDark,legacy,legacyPresent,places,placesPresent,mapConsentPresent,journal,evidence,priorLaunch,priorNotices)
        val store = LocalStore(context)
        assertEquals(PreferenceWriteResult.CONFIRMED,store.saveWelcome(true))
        assertEquals(PreferenceWriteResult.CONFIRMED,store.saveDarkTheme(false))
        assertEquals(PreferenceWriteResult.CONFIRMED,AppearancePreferences.save(context,appearance))
        assertReadyGuest(requireNotNull(fixture),JournalGuardPhase.PREPARED_BEFORE_ROOT)
    }

    private fun assertPrivateGuestEmpty(context: Context) {
        for (name in listOf("dikora_planner","dikora_planner_favorites","dikora_planner_gear_prep",
            "dikora_planner_trip_links","dikora_journal_preferences","dikora_journal_gear","dikora_gear","dikora_place_visits"))
            assertTrue("Only empty synthetic domain namespaces",context.getSharedPreferences(name,Context.MODE_PRIVATE).all.isEmpty())
        for ((namespace,key) in listOf("dikora_safety" to "safety_v1","dikora_community" to "community_v1",
            SharedPreferencesAiStorage.PREFERENCES_NAME to SharedPreferencesAiStorage.SNAPSHOT_KEY,
            SharedPreferencesWeatherStorage.PREFERENCES_NAME to "weather_v1","dikora_knowledge_personal" to "personal_v1"))
            assertFalse("No private document may be created",context.getSharedPreferences(namespace,Context.MODE_PRIVATE).contains(key))
    }

    private fun assertRawUnchanged(f: RootFixture) {
        val context = f.app
        val local = context.getSharedPreferences("dikora_local",Context.MODE_PRIVATE)
        val map = context.getSharedPreferences("map_network",Context.MODE_PRIVATE)
        assertTrue(LocalStore(context).homeRegionId == null && !local.contains("home_region_id_v1"))
        assertFalse(map.getBoolean("enabled",false)); assertEquals(f.mapConsentPresent,map.contains("enabled"))
        assertTrue(local.getString("journal_entries",null)==f.legacy && local.contains("journal_entries")==f.legacyPresent)
        assertTrue(local.getString("saved_places",null)==f.places && local.contains("saved_places")==f.placesPresent)
        assertPrivateGuestEmpty(context)
        assertEquals(f.recoveryEvidence,recoveryEvidence(context))
        assertEquals(SafetyRecoveryProjectionState.PENDING,SafetyRecoveryProjection(context).observe())
        assertFalse(SafetyReminderScheduler(context).runtimeNotificationPermissionGranted())
        val alarms = requireNotNull(context.getSystemService(AlarmManager::class.java))
        val manager = requireNotNull(context.getSystemService(NotificationManager::class.java))
        assertTrue(shadowOf(alarms).scheduledAlarms.isEmpty())
        val notices = shadowOf(manager).allNotifications
        assertEquals(f.priorNotifications.size,notices.size)
        assertTrue(f.priorNotifications.all { old -> notices.any { it===old } })
        assertSame(f.priorLaunch,shadowOf(context).peekNextStartedActivity())
    }

    private fun assertReadyGuest(f: RootFixture,phase: JournalGuardPhase = JournalGuardPhase.ROOT_READY) {
        assertRawUnchanged(f);assertEmptyPlanner(f.app);assertEmptyJournal(f.app,f.journal,phase,rootReadWitness)
        val prefs = f.app.getSharedPreferences(AppearancePreferences.PREFERENCES_NAME,Context.MODE_PRIVATE)
        assertEquals(f.expectedRaw,prefs.getString(AppearancePreferences.DOCUMENT_KEY,null))
        assertEquals(f.appearance,AppearancePreferences.read(f.app));assertFalse(LocalStore(f.app).isDarkTheme)
    }

    private fun cleanupAfterActivity() {
        val f = fixture ?: return
        try {
            assertRawUnchanged(f);assertEmptyPlanner(f.app)
            assertEmptyJournal(f.app,f.journal,JournalGuardPhase.AFTER_CLEANUP,rootReadWitness)
        } finally {
            // Only our synthetic guest setup is restored, after the real activity disposed.
            val prefs = f.app.getSharedPreferences(AppearancePreferences.PREFERENCES_NAME,Context.MODE_PRIVATE)
            val edit = prefs.edit()
            if(f.oldAppearance==null)edit.remove(AppearancePreferences.DOCUMENT_KEY) else edit.putString(AppearancePreferences.DOCUMENT_KEY,f.oldAppearance)
            assertTrue(edit.commit());assertEquals(f.oldAppearancePresent,prefs.contains(AppearancePreferences.DOCUMENT_KEY))
            val local = f.app.getSharedPreferences("dikora_local",Context.MODE_PRIVATE)
            val localEdit = local.edit()
            if(f.oldWelcome==null)localEdit.remove("welcome_complete") else localEdit.putBoolean("welcome_complete",f.oldWelcome)
            if(f.oldDark==null)localEdit.remove("dark_theme") else localEdit.putBoolean("dark_theme",f.oldDark)
            assertTrue(localEdit.commit())
            assertEquals(f.oldWelcome!=null,local.contains("welcome_complete"));assertEquals(f.oldDark!=null,local.contains("dark_theme"))
        }
    }

    private fun render(scope:String,expectedWidth:Int,expectedHeight:Int,expectedFont:Float) {
        val f = requireNotNull(fixture)
        assertSame(f.app,compose.activity.applicationContext)
        compose.runOnIdle {
            val configuration=compose.activity.resources.configuration
            assertEquals(expectedWidth,configuration.screenWidthDp);assertEquals(expectedHeight,configuration.screenHeightDp)
            assertEquals(expectedFont,configuration.fontScale,0f)
            assertEquals(1f,compose.activity.resources.displayMetrics.density,0f)
        }
        val deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(60)
        await(bottomTab("Главная"),deadline).assertIsDisplayed().assertIsSelected()
        compose.onNodeWithText("Защита данных").assertDoesNotExist()
        val home=await(hasTestTag("home-journal-CREATE"),deadline).assertIsDisplayed()
        home.performScrollToNode(hasText("Начать выезд"));await(hasText("Начать выезд"),deadline).assertIsDisplayed()
        rootReadWitness=true;assertReadyGuest(f)
        openSafety(deadline)
        val safetyDeadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(60)
        await(hasTestTag("swiss-safety-overview"),safetyDeadline).assertIsDisplayed()
        await(hasText(SafetyReminderState.NO_ACTIVE_DEADLINE.label),safetyDeadline).assertExists()
        // Real baseline controls before the sole missing-status assertion; no false visibility claim.
        for(id in listOf("contacts","reminders","guides"))
            compose.onNodeWithTag("swiss-safety-overview-$id").assertExists().assertHasClickAction()
        compose.onNodeWithText("Экстренная связь 112 — открыть телефон").assertHasClickAction()
        compose.onNodeWithTag("swiss-safety-back").assertHasClickAction()
        assertReadyGuest(f)
        // Actual backend PENDING is proven above; wait only for a bounded semantic settle.
        compose.waitForIdle()
        var count=compose.onAllNodesWithTag(statusTag,useUnmergedTree=true).fetchSemanticsNodes().size
        if(count==0) {
            // On GREEN, asynchronous projection may appear after ordinary Safety load.
            // Treat a completed bounded wait for an absent node as the exact desired RED.
            try { compose.waitUntil(5_000){compose.onAllNodesWithTag(statusTag,useUnmergedTree=true).fetchSemanticsNodes().size==1} }
            catch (_: androidx.compose.ui.test.ComposeTimeoutException) { }
            count=compose.onAllNodesWithTag(statusTag,useUnmergedTree=true).fetchSemanticsNodes().size
        }
        assertReadyGuest(f)
        println("SAFETY_PHASE4F1_OBSERVED scope=$scope actualMainActivity=true actualToolsSafety=true genuinePending=true originalControls=true statusCount=$count writes=0 alarms=0 notices=0 launches=0")
        assertEquals("SAFETY_PHASE4F1_STATUS_UNAVAILABLE $scope",1,count)

        assertStatusPanel(scope)
        val reminders=compose.onNodeWithTag("swiss-safety-overview-reminders").performScrollTo().assertIsDisplayed().assertHasClickAction()
        assertTouch(reminders);reminders.performTouchInput { click(center) }
        selectSection("plans","Планы");assertStatusPanel(scope)
        val emergency=compose.onNodeWithText("Экстренная связь 112 — открыть телефон").performScrollTo().assertIsDisplayed().assertHasClickAction()
        assertTouch(emergency) // NEVER click or dial.
        selectSection("contacts","Контакты");assertStatusPanel(scope)
        compose.onNodeWithText("Добавить контакт").assertHasClickAction()
        selectSection("checklists","Чек-листы");assertStatusPanel(scope)
        compose.onNodeWithText("Добавить недостающие резервные пункты").assertHasClickAction()
        selectSection("guides","Памятки");assertStatusPanel(scope)
        compose.onNodeWithText("Потерялся в лесу или незнакомой местности").assertExists()
        val back=compose.onNodeWithTag("swiss-safety-back").assertIsDisplayed().assertHasClickAction()
        assertTouch(back);back.performTouchInput { click(center) }
        await(hasTestTag("swiss-safety-overview"),safetyDeadline).assertIsDisplayed();assertStatusPanel(scope)
        compose.onNodeWithTag("swiss-safety-back").assertIsDisplayed().performTouchInput { click(center) }
        await(hasTestTag("dalveter-hub-tools"),safetyDeadline).assertIsDisplayed()
        await(bottomTab("Инструменты"),safetyDeadline).assertIsSelected()
        compose.onNodeWithTag(statusTag,useUnmergedTree=true).assertDoesNotExist()
        openSafety(safetyDeadline);assertStatusPanel(scope)
        assertReadyGuest(f)
        println("SAFETY_PHASE4F1_EFFECT scope=$scope glyphs=true contrast=true polite=true noninteractive=true tabs=true emergencyReachable=true backAndReentry=true writes=0 alarms=0 notices=0 launches=0")
    }

    private fun openSafety(deadline:Long) {
        val tools=await(bottomTab("Инструменты"),deadline).assertIsDisplayed().assertHasClickAction()
        if(tools.fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected)!=true) {
            assertTouch(tools);tools.performTouchInput { click(center) }
        }
        await(bottomTab("Инструменты"),deadline).assertIsSelected()
        await(hasTestTag("dalveter-hub-tools"),deadline).assertIsDisplayed()
        val safety=await(button and hasText("Безопасность") and hasClickAction() and
            hasAnyAncestor(hasTestTag("dalveter-hub-tools")),deadline).performScrollTo().assertIsDisplayed().assertIsEnabled()
        assertTouch(safety);safety.performTouchInput { click(center) }
        await(hasTestTag("swiss-safety-header"),deadline).assertIsDisplayed()
    }

    private fun assertStatusPanel(scope:String) {
        val panel=compose.onNodeWithTag(statusTag,useUnmergedTree=true).assertIsDisplayed().assertHasNoClickAction()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion,LiveRegionMode.Polite))
        compose.onAllNodes(hasAnyAncestor(hasTestTag(statusTag)) and hasClickAction(),useUnmergedTree=true).assertCountEquals(0)
        for(label in listOf(title,body)) {
            val node=compose.onNode(hasText(label) and hasAnyAncestor(hasTestTag(statusTag)) and
                SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),useUnmergedTree=true)
                .assertExists().assertHasNoClickAction()
            val result=mutableListOf<TextLayoutResult>()
            node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(result)) }
            val layout=result.single()
            assertEquals(label,layout.layoutInput.text.text)
            // Diagnostic-only: measure the actual native TextLayoutResult before the unchanged
            // combined overflow assertion. Label identity is ordinal; never print text.
            val labelIndex=if(label==title)0 else 1
            val actualNode=node.fetchSemanticsNode()
            val clipped=actualNode.boundsInRoot
            val full=node.getUnclippedBoundsInRoot()
            val density=actualNode.layoutInfo.density
            val constraints=layout.layoutInput.constraints
            val visibleEnd=if(layout.lineCount>0)layout.getLineEnd(layout.lineCount-1,visibleEnd=true) else -1
            val logicalEnd=if(layout.lineCount>0)layout.getLineEnd(layout.lineCount-1,visibleEnd=false) else -1
            val lineLeft=if(layout.lineCount>0)(0 until layout.lineCount).minOf(layout::getLineLeft) else 0f
            val lineRight=if(layout.lineCount>0)(0 until layout.lineCount).maxOf(layout::getLineRight) else 0f
            val lineBottom=if(layout.lineCount>0)layout.getLineBottom(layout.lineCount-1) else 0f
            fun milli(value:Float):Int=if(value.isFinite()&&value in -100000f..100000f)
                kotlin.math.round(value*1000f).toInt() else -100000001
            println("SAFETY_PHASE4F1_M1_TEXT scope=$scope label=$labelIndex overflowH=${layout.didOverflowHeight} overflowW=${layout.didOverflowWidth} exceed=${layout.multiParagraph.didExceedMaxLines} lines=${layout.lineCount} visibleEnd=$visibleEnd logicalEnd=$logicalEnd expectedEnd=${label.length}")
            println("SAFETY_PHASE4F1_M1_GEOMETRY scope=$scope label=$labelIndex layoutW=${layout.size.width} layoutH=${layout.size.height} minW=${constraints.minWidth} maxW=${constraints.maxWidth} minH=${constraints.minHeight} maxH=${constraints.maxHeight} paragraphW=${milli(layout.multiParagraph.width)} paragraphH=${milli(layout.multiParagraph.height)} lineLeft=${milli(lineLeft)} lineRight=${milli(lineRight)} lineBottom=${milli(lineBottom)} clippedL=${milli(clipped.left)} clippedT=${milli(clipped.top)} clippedR=${milli(clipped.right)} clippedB=${milli(clipped.bottom)} fullL=${milli(with(density){full.left.toPx()})} fullT=${milli(with(density){full.top.toPx()})} fullR=${milli(with(density){full.right.toPx()})} fullB=${milli(with(density){full.bottom.toPx()})}")
            assertFalse(layout.didOverflowHeight||layout.didOverflowWidth||layout.multiParagraph.didExceedMaxLines)
            assertEquals(label.length,layout.getLineEnd(layout.lineCount-1,visibleEnd=true))
            if(node.fetchSemanticsNode().boundsInRoot.height<layout.size.height-1f)node.performScrollTo()
            node.assertIsDisplayed()
            val visible=node.fetchSemanticsNode().boundsInRoot
            assertTrue("Complete status text reachable",visible.height>=layout.size.height-1f)
            val ink=layout.layoutInput.style.color
            assertTrue(ink!=Color.Unspecified && ink.alpha==1f)
            val bounds=panel.fetchSemanticsNode().boundsInWindow
            val background=compose.runOnIdle {
                val decor=compose.activity.window.decorView
                val bitmap=Bitmap.createBitmap(decor.width,decor.height,Bitmap.Config.ARGB_8888)
                try {
                    decor.draw(Canvas(bitmap))
                    val x=(bounds.left+4f).toInt();val y=(bounds.top+4f).toInt()
                    assertTrue(x in 0 until bitmap.width && y in 0 until bitmap.height)
                    Color(bitmap.getPixel(x,y))
                } finally { bitmap.recycle() }
            }
            assertEquals(1f,background.alpha,0f)
            val ratio=(maxOf(ink.luminance(),background.luminance())+.05f)/(minOf(ink.luminance(),background.luminance())+.05f)
            println("SAFETY_PHASE4F1_M1_CONTRAST scope=$scope label=$labelIndex ratio=${milli(ratio)} inkAlpha=${milli(ink.alpha)} panelAlpha=${milli(background.alpha)}")
            assertTrue("Actual opaque status contrast $scope",ratio>=4.5f)
        }
    }

    private fun bottomTab(label:String)=tab and (hasText(label) or hasContentDescription(label)) and hasAnyAncestor(dock)
    private fun await(matcher:SemanticsMatcher,deadline:Long):SemanticsNodeInteraction {
        val remaining=deadline-System.nanoTime();check(remaining>0)
        compose.waitUntil(minOf(20_000L,TimeUnit.NANOSECONDS.toMillis(remaining).coerceAtLeast(1L))) {
            compose.onAllNodes(matcher).fetchSemanticsNodes().size==1
        }
        return compose.onNode(matcher)
    }
    private fun assertTouch(node:SemanticsNodeInteraction) {
        val actual=node.fetchSemanticsNode();val bounds=actual.touchBoundsInRoot
        val min=with(actual.layoutInfo.density){48.dp.toPx()}
        assertTrue(bounds.width>=min);assertTrue(bounds.height>=min)
    }
    private fun selectSection(id:String,label:String) {
        val node=compose.onNodeWithTag("swiss-safety-section-$id").performScrollTo().assertIsDisplayed().assertIsEnabled().assertTextContains(label)
        assertTouch(node)
        if(node.fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected)!=true)node.performTouchInput { click(center) }
        node.assertIsSelected()
    }

    /** The caller requires the complete raw Planner namespace to be empty first.
     * Retain the independent read-only empty-Plan result proof; never accept load failure. */
    private fun assertEmptyPlanner(context: Context) {
        val empty = runBlocking {
            withContext(Dispatchers.IO) {
                val plan = SharedPreferencesPlannerStorage(context).load()
                plan is PlannerLoadResult.Success && plan.plans.isEmpty()
            }
        }
        assertTrue("Only empty readable synthetic Planner data may be captured", empty)
    }

    private enum class JournalGuardPhase { BEFORE_ROOT, PREPARED_BEFORE_ROOT, ROOT_READY, AFTER_CLEANUP }

    /** The old singleton is held only as an opaque reference. Never cast it,
     * inspect its database, query it, or close it. Only this verified fresh named
     * synthetic fixture can be queried/closed. */
    private class FreshJournalFixture(
        val singleton: Field,
        val previous: Any?,
        val database: JournalDatabase,
        val handle: SupportSQLiteDatabase,
        val expectedPath: File,
        val caseBits: String,
        val night: Boolean,
    ) {
        var installed: Boolean = false
    }

    private fun bit(value: Boolean) = if (value) 1 else 0

    /** Fixed scalar checks only. A successful result requires all three tables
     * zero; never materialize an entity or expose a path/row/count value. */
    private fun allJournalCountsZero(query: (String) -> android.database.Cursor): Boolean =
        listOf("journal_outings", "journal_events", "journal_photos").all { table ->
            query("SELECT COUNT(*) FROM $table").use { cursor ->
                cursor.moveToFirst() && cursor.getLong(0) == 0L && !cursor.moveToNext()
            }
        }

    private fun journalPaths(file: File): List<java.nio.file.Path> =
        listOf("", "-wal", "-shm", "-journal").map { suffix -> File(file.path + suffix).toPath() }

    private fun absentJournal(file: File): Boolean = journalPaths(file).all { path ->
        // Unlike !exists, notExists is false for an indeterminate/unreadable path.
        Files.notExists(path, LinkOption.NOFOLLOW_LINKS)
    }

    private fun contained(root: File, child: File): Boolean =
        child != root && child.toPath().startsWith(root.toPath())

    private fun ordinaryCanonicalPath(file: File): Boolean =
        file.isAbsolute && file.toPath().toAbsolutePath().normalize() == file.canonicalFile.toPath()

    private fun regularJournal(file: File): Boolean =
        ordinaryCanonicalPath(file) && Files.isRegularFile(file.toPath(), LinkOption.NOFOLLOW_LINKS) &&
            journalPaths(file).drop(1).all { path -> Files.notExists(path, LinkOption.NOFOLLOW_LINKS) ||
                Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) }

    /** Robolectric gives each method a new TempDirectory, but may reuse the
     * classloader containing JournalDatabase.instance. Existing BackupArchiveTest
     * documents exactly this behavior and installs a fresh named Room fixture.
     * Reproduce that project pattern only after the current generic Application,
     * current test sandbox, exact canonical name, and absence are proved. Do not
     * query/open the previous singleton. Creating schema/guards is permitted only
     * in this new, empty, current synthetic database. */
    private fun prepareFreshJournal(context: Context, caseBits: String, night: Boolean): FreshJournalFixture {
        check(caseBits in V2_CASE_BITS)
        check(ownedJournal == null)
        val result = runBlocking {
            withContext(Dispatchers.IO) {
                var contextExact = false
                var sandbox = false
                var expected = false
                var absent = false
                var fieldShape = false
                var freshUnopened = false
                var helperName = false
                var opened = false
                var pathMatch = false
                var regular = false
                var aggregateQueried = false
                var aggregateZero = false
                var installed = false
                val prepared = runCatching {
                    contextExact = context.javaClass == Application::class.java && context === RuntimeEnvironment.getApplication()
                    if (!contextExact) return@runCatching null
                    val sandboxRoot = RuntimeEnvironment.getTempDirectory().basePath.toFile().canonicalFile
                    val appData = context.dataDir.canonicalFile
                    val info = context.applicationInfo
                    // Robolectric 4.16.1 AndroidTestEnvironment creates these
                    // exact credential/device directories under the current temp
                    // root on API24+. Avoid hidden ApplicationInfo fields.
                    val storage = (listOf(appData, File(sandboxRoot, "userDataDir").canonicalFile,
                        File(sandboxRoot, "deviceDataDir").canonicalFile) + listOfNotNull(info.dataDir,
                        info.deviceProtectedDataDir).map { File(it).canonicalFile }).distinct()
                    sandbox = Files.isDirectory(sandboxRoot.toPath(), LinkOption.NOFOLLOW_LINKS) &&
                        storage.all { contained(sandboxRoot, it) && Files.isDirectory(it.toPath(), LinkOption.NOFOLLOW_LINKS) }
                    if (!sandbox) return@runCatching null
                    val file = context.getDatabasePath("dikora_journal.db")
                    val canonical = file.canonicalFile
                    expected = ordinaryCanonicalPath(file) && canonical.name == "dikora_journal.db" &&
                        contained(appData, canonical) && canonical.parentFile == File(appData, "databases").canonicalFile
                    if (!expected) return@runCatching null
                    // Also rule out the named DB/sidecars under the current app's
                    // credential/device/default storage roots; no directory scan or
                    // arbitrary file read. Unknown paths/symlinks fail closed.
                    val candidates = (listOf(canonical) + storage.flatMap { root ->
                        listOf(File(root, "databases/dikora_journal.db"), File(root, "no_backup/dikora_journal.db"))
                    }).distinct()
                    absent = candidates.all { ordinaryCanonicalPath(it) && contained(sandboxRoot, it.canonicalFile) && absentJournal(it) }
                    if (!absent) return@runCatching null
                    val singleton = JournalDatabase::class.java.getDeclaredField("instance")
                    fieldShape = singleton.type == JournalDatabase::class.java && Modifier.isStatic(singleton.modifiers) &&
                        Modifier.isPrivate(singleton.modifiers) && Modifier.isVolatile(singleton.modifiers) && !Modifier.isFinal(singleton.modifiers)
                    if (!fieldShape) return@runCatching null
                    singleton.isAccessible = true
                    // Only save the previous pointer, matching the existing test
                    // precedent. No method is called on this unknown object.
                    synchronized(JournalDatabase.Companion) {
                        val previous = singleton.get(null)
                        val database = JournalDatabase.create(context, "dikora_journal.db")
                        freshUnopened = !database.isOpen
                        helperName = freshUnopened && database.openHelper.databaseName == "dikora_journal.db"
                        if (!helperName || !candidates.all(::absentJournal)) return@synchronized null
                        // First opening is intentionally limited to the proven
                        // absent synthetic current path. It runs only the normal
                        // empty schema/create/open guards, never imports legacy rows.
                        val handle = database.openHelper.readableDatabase
                        opened = database.isOpen && handle.isOpen
                        val actual = handle.path
                        pathMatch = opened && actual != null && File(actual).isAbsolute && File(actual).canonicalFile == canonical &&
                            ordinaryCanonicalPath(File(actual))
                        regular = pathMatch && regularJournal(canonical)
                        if (!regular) return@synchronized null
                        // Ownership becomes eligible for close only after the
                        // open handle is verified as this exact new file.
                        val fixture = FreshJournalFixture(singleton, previous, database, handle, canonical, caseBits, night)
                        ownedJournal = fixture
                        aggregateZero = allJournalCountsZero { sql -> handle.query(sql) }
                        aggregateQueried = true
                        if (!aggregateZero) return@synchronized null
                        singleton.set(null, database)
                        fixture.installed = true
                        installed = singleton.get(null) === database
                        if (installed) fixture else null
                    }
                }.getOrNull()
                val diagnostic = "STAGE2_JOURNAL_FIXTURE caseBits=$caseBits night=${bit(night)} context=${bit(contextExact)} " +
                    "sandbox=${bit(sandbox)} expected=${bit(expected)} absent=${bit(absent)} fieldShape=${bit(fieldShape)} " +
                    "freshUnopened=${bit(freshUnopened)} helperName=${bit(helperName)} opened=${bit(opened)} " +
                    "pathMatch=${bit(pathMatch)} regular=${bit(regular)} aggregateQueried=${bit(aggregateQueried)} " +
                    "aggregateZero=${bit(aggregateZero)} installed=${bit(installed)} accepted=${bit(prepared != null)}"
                prepared to diagnostic
            }
        }
        println(result.second)
        assertTrue(result.second, result.first != null)
        return requireNotNull(result.first)
    }

    /** Before real root and after actual Ready/cleanup, demand the same installed
     * singleton, its same still-open helper/handle and exact current canonical
     * DB path, plus all three scalar zero counts. Never reopen/close here. */
    private fun assertEmptyJournal(context: Context, fixture: FreshJournalFixture, phase: JournalGuardPhase, rootReadWitness: Boolean) {
        check(phase != JournalGuardPhase.BEFORE_ROOT || !rootReadWitness)
        check(phase != JournalGuardPhase.PREPARED_BEFORE_ROOT || !rootReadWitness)
        check(phase != JournalGuardPhase.ROOT_READY || rootReadWitness)
        val result = runBlocking {
            withContext(Dispatchers.IO) {
                val file = context.getDatabasePath("dikora_journal.db")
                val exists = Files.exists(file.toPath(), LinkOption.NOFOLLOW_LINKS)
                val regular = exists && regularJournal(file)
                val sidecar = journalPaths(file).drop(1).any { Files.exists(it, LinkOption.NOFOLLOW_LINKS) }
                val orphan = !exists && sidecar
                var roomOpen = false
                var handleOpen = false
                var pathPresent = false
                var pathAbsolute = false
                var pathMemory = false
                var pathMatch = false
                var singletonSame = false
                var handleSame = false
                var helperName = false
                var aggregateQueried = false
                var aggregateZero = false
                if (regular && !orphan && file.canonicalFile == fixture.expectedPath) {
                    runCatching {
                        // Check the raw static reference first, so get() can never
                        // create/retrieve an unexpected replacement object.
                        singletonSame = fixture.installed && fixture.singleton.get(null) === fixture.database &&
                            JournalDatabase.get(context) === fixture.database
                        if (singletonSame) {
                            val room = fixture.database
                            roomOpen = room.isOpen
                            helperName = roomOpen && room.openHelper.databaseName == "dikora_journal.db"
                            // Read the held handle, not a new connection. Root uses
                            // this same singleton and its same cached helper handle.
                            handleOpen = helperName && fixture.handle.isOpen
                            handleSame = handleOpen && room.openHelper.readableDatabase === fixture.handle
                            if (handleSame) {
                                val actualPath = fixture.handle.path
                                pathPresent = actualPath != null
                                pathAbsolute = actualPath != null && File(actualPath).isAbsolute
                                pathMemory = actualPath == ":memory:"
                                pathMatch = actualPath != null && ordinaryCanonicalPath(File(actualPath)) &&
                                    File(actualPath).canonicalFile == fixture.expectedPath
                                if (pathMatch) {
                                    aggregateZero = allJournalCountsZero { sql -> fixture.handle.query(sql) }
                                    aggregateQueried = true
                                }
                            }
                        }
                    }
                }
                val accepted = regular && !orphan && singletonSame && roomOpen && helperName && handleOpen && handleSame &&
                    pathMatch && aggregateQueried && aggregateZero
                val diagnostic = "STAGE2_JOURNAL_GUARD caseBits=${fixture.caseBits} night=${bit(fixture.night)} phase=${phase.name} rootWitness=${bit(rootReadWitness)} " +
                    "preFile=0 file=${bit(exists)} regular=${bit(regular)} sidecar=${bit(sidecar)} orphan=${bit(orphan)} " +
                    "roomOpen=${bit(roomOpen)} handleOpen=${bit(handleOpen)} pathPresent=${bit(pathPresent)} pathAbsolute=${bit(pathAbsolute)} " +
                    "pathMemory=${bit(pathMemory)} pathMatch=${bit(pathMatch)} directAttempted=0 directReadOnly=0 directQueried=0 directZero=0 " +
                    "aggregateQueried=${bit(aggregateQueried)} aggregateZero=${bit(aggregateZero)} singletonSame=${bit(singletonSame)} " +
                    "handleSame=${bit(handleSame)} helperName=${bit(helperName)} accepted=${bit(accepted)}"
                accepted to diagnostic
            }
        }
        println(result.second)
        assertTrue(result.second, result.first)
    }

    /** Called only by the outer JUnit rule after the inner Compose/activity
     * teardown. Restore the exact previous opaque pointer ONLY if this fixture
     * still owns the static slot, and close ONLY the verified new database. */
    private fun releaseOwnedJournal() {
        val fixture = ownedJournal ?: return
        val result = runBlocking {
            withContext(Dispatchers.IO) {
                var staticSame = false
                var restored = false
                var closed = false
                runCatching {
                    synchronized(JournalDatabase.Companion) {
                        staticSame = if (fixture.installed) fixture.singleton.get(null) === fixture.database
                            else fixture.singleton.get(null) === fixture.previous
                        if (staticSame) {
                            if (fixture.installed) fixture.singleton.set(null, fixture.previous)
                            restored = fixture.singleton.get(null) === fixture.previous
                        }
                    }
                }
                runCatching {
                    fixture.database.close()
                    closed = !fixture.database.isOpen
                }
                val accepted = staticSame && restored && closed
                val diagnostic = "STAGE2_JOURNAL_FIXTURE_RELEASE caseBits=${fixture.caseBits} night=${bit(fixture.night)} " +
                    "installed=${bit(fixture.installed)} staticSame=${bit(staticSame)} restored=${bit(restored)} " +
                    "closed=${bit(closed)} accepted=${bit(accepted)}"
                accepted to diagnostic
            }
        }
        ownedJournal = null
        println(result.second)
        assertTrue(result.second, result.first)
    }

    private companion object { val V2_CASE_BITS=listOf("11000","11001") }
}
