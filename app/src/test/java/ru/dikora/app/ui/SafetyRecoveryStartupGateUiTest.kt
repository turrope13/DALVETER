package ru.dikora.app.ui

import android.app.Application
import android.app.AlarmManager
import android.app.NotificationManager
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runners.model.Statement
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.MainActivity
import ru.dikora.app.data.backup.*

/** Genuine startup protection gate before app root; owned synthetic journal only. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi",fontScale=1f,application=Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SafetyRecoveryStartupGateUiTest {
    private val compose=createAndroidComposeRule<MainActivity>()
    private lateinit var app:Application
    private lateinit var journal:RestoreOperationJournal
    private lateinit var pinned:Map<String,List<Byte>>
    private lateinit var alarms:AlarmManager
    private lateinit var notices:NotificationManager
    private val statusTag="safety-recovery-status"
    private val title="Напоминания не подтверждены"
    private val body="Не рассчитывайте на уведомление, пока проверка не завершена."

    @get:Rule val rules:RuleChain=RuleChain.outerRule(TestRule { statement,description ->
        object:Statement() {
            override fun evaluate() {
                prepare(description.methodName)
                statement.evaluate()
            }
        }
    }).around(compose)

    @Test fun preparedGateShowsReminderWarningAndRetryReinspects() = render("prepared")
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun applyingGateShowsReminderWarningWithoutAbort() = render("applying")
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun corruptGateShowsReminderWarningWithoutAbort() = render("corrupt")

    private fun prepare(method:String) {
        app=RuntimeEnvironment.getApplication()
        assertTrue(app.javaClass==Application::class.java)
        val sandbox=RuntimeEnvironment.getTempDirectory().basePath.toFile().canonicalFile
        val appData=app.dataDir.canonicalFile
        assertTrue(Files.isDirectory(sandbox.toPath(),LinkOption.NOFOLLOW_LINKS) &&
            appData!=sandbox && appData.toPath().startsWith(sandbox.toPath()))
        val files=checkedRestoreRoot(app.filesDir)
        val noBackup=checkedRestoreRoot(app.noBackupFilesDir)
        assertEquals(appData.toPath(),files.parent);assertEquals(appData.toPath(),noBackup.parent)
        requireDisjointRestoreRoots(files,noBackup)
        assertFalse(inspectRestoreJournalPaths(files).anyPresent)
        assertTrue(snapshot().isEmpty())
        journal=RestoreOperationJournal(app.filesDir)
        val expected=when(method) {
            "preparedGateShowsReminderWarningAndRetryReinspects" -> {
                val prepared=journal.transitionForRecovery(journal.begin(),RestoreJournalPhase.PREPARED)
                assertEquals(prepared,journal.readForRecovery())
                RestoreStartupDecision.PREPARATION_INTERRUPTED
            }
            "applyingGateShowsReminderWarningWithoutAbort" -> {
                val prepared=journal.transitionForRecovery(journal.begin(),RestoreJournalPhase.PREPARED)
                val applying=journal.transitionForRecovery(prepared,RestoreJournalPhase.APPLYING)
                assertEquals(applying,journal.readForRecovery())
                RestoreStartupDecision.RECOVERY_REQUIRED
            }
            "corruptGateShowsReminderWarningWithoutAbort" -> {
                val file=File(app.filesDir,"restore-operation.state")
                assertTrue(file.createNewFile())
                file.writeBytes("synthetic-corrupt".toByteArray())
                RestoreStartupDecision.JOURNAL_UNREADABLE
            }
            else -> error("Unknown synthetic gate fixture")
        }
        assertEquals(expected,RestoreStartupPolicy.inspect(journal).decision)
        pinned=snapshot()
        assertTrue(pinned.keys.all { it.startsWith("files/restore-operation.state") })
        assertTrue(pinned.isNotEmpty())
        alarms=requireNotNull(app.getSystemService(AlarmManager::class.java))
        notices=requireNotNull(app.getSystemService(NotificationManager::class.java))
        assertNoEffects()
    }

    private fun snapshot():Map<String,List<Byte>> {
        val result=linkedMapOf<String,List<Byte>>()
        for((kind,dir) in listOf("files" to app.filesDir,"noBackup" to app.noBackupFilesDir,
            "prefs" to File(app.dataDir,"shared_prefs"),"db" to File(app.dataDir,"databases"))) {
            if(!dir.exists())continue
            assertFalse(Files.isSymbolicLink(dir.toPath()))
            val items=dir.walkTopDown().maxDepth(4).drop(1).toList()
            assertTrue(items.size<=32)
            for(item in items) {
                assertFalse(Files.isSymbolicLink(item.toPath()))
                val key=kind+"/"+item.relativeTo(dir).invariantSeparatorsPath
                if(item.isDirectory)result[key+"/"]=emptyList()
                else {
                    assertTrue(item.isFile && item.length()<=128*1024)
                    result[key]=item.readBytes().toList()
                }
            }
        }
        return result
    }

    private fun assertNoEffects() {
        assertEquals(pinned,snapshot())
        assertTrue(shadowOf(alarms).scheduledAlarms.isEmpty())
        assertTrue(shadowOf(notices).allNotifications.isEmpty())
        assertNull(shadowOf(app).peekNextStartedActivity())
        assertEquals(0,LocalRestoreWriteBarrier.instance.state().writers)
        assertFalse(LocalRestoreWriteBarrier.instance.state().exclusive)
    }

    private fun gateCopy(scope:String)=when(scope) {
        "prepared" -> "Обнаружена незавершённая подготовка восстановления."
        "applying" -> "Обнаружена незавершённая операция восстановления."
        else -> requireNotNull(RestoreStartupPolicy.inspect(journal).problem).userMessage
    }
    private fun control(label:String)=compose.onNode(hasText(label) and hasClickAction())
    private fun assertBlocked(scope:String) {
        val copy=gateCopy(scope)
        compose.waitUntil(20_000) { compose.onAllNodesWithText(copy).fetchSemanticsNodes().size==1 }
        compose.onNodeWithText("Защита данных").assertExists()
        compose.onNodeWithText(copy).assertExists()
        control("Повторить проверку").assertExists().assertIsEnabled().assertHasClickAction()
        if(scope=="prepared")control("Отменить подготовку").assertExists().assertIsEnabled().assertHasClickAction()
        else compose.onAllNodesWithText("Отменить подготовку").assertCountEquals(0)
        compose.onAllNodesWithTag("dv_nav_swiss_surface").assertCountEquals(0)
        compose.onAllNodesWithTag("dalveter-hub-tools").assertCountEquals(0)
        compose.onAllNodesWithText("Проверить напоминания").assertCountEquals(0)
        assertNoEffects()
    }

    private fun render(scope:String) {
        assertSame(app,compose.activity.applicationContext)
        assertBlocked(scope)
        val count=compose.onAllNodesWithTag(statusTag,useUnmergedTree=true).fetchSemanticsNodes().size
        println("SAFETY_GATE_OBSERVED $scope blocked=true retry=true abort=${scope=="prepared"} statusCount=$count zeroEffects=true")
        assertEquals("SAFETY_GATE_WARNING_UNAVAILABLE $scope",1,count)
        assertWarning()
        reachableControl("Повторить проверку")
        if(scope=="prepared")reachableControl("Отменить подготовку")
        assertNoEffects()

        // Only fixture-owned journal transition, not product Abort/restore. Retry must
        // detect the new actual unsafe phase without changing any bytes itself.
        val next=if(scope=="prepared") {
            val current=requireNotNull(journal.readForRecovery())
            assertEquals(RestoreJournalPhase.PREPARED,current.state)
            val applying=journal.transitionForRecovery(current,RestoreJournalPhase.APPLYING)
            assertEquals(applying,journal.readForRecovery())
            pinned=snapshot()
            "applying"
        } else scope
        control("Повторить проверку").let { if(!it.isDisplayed())it.performScrollTo();it.performClick() }
        assertBlocked(next)
        assertWarning()
        reachableControl("Повторить проверку")
        assertNoEffects()
        println("SAFETY_GATE_EFFECT $scope actualGate=true warning=true glyphs=true contrast=true polite=true noninteractive=true controls48=true retryBlocked=true zeroEffects=true fixtureTransition=${scope=="prepared"}")
    }

    private fun reachableControl(label:String) {
        val node=control(label)
        if(!node.isDisplayed())node.performScrollTo()
        node.assertIsDisplayed().assertIsEnabled().assertHasClickAction()
        val actual=node.fetchSemanticsNode();val min=with(actual.layoutInfo.density){48.dp.toPx()}
        assertTrue(actual.touchBoundsInRoot.width>=min && actual.touchBoundsInRoot.height>=min)
    }

    private fun assertWarning() {
        val panel=compose.onNodeWithTag(statusTag,useUnmergedTree=true).assertExists().assertHasNoClickAction()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion,LiveRegionMode.Polite))
        compose.onAllNodes(hasAnyAncestor(hasTestTag(statusTag)) and hasClickAction(),useUnmergedTree=true).assertCountEquals(0)
        for(label in listOf(title,body)) {
            val node=compose.onNode(hasText(label) and hasAnyAncestor(hasTestTag(statusTag)) and
                SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),useUnmergedTree=true)
                .assertExists().assertHasNoClickAction()
            val out=mutableListOf<TextLayoutResult>()
            node.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(out))}
            val layout=out.single()
            assertEquals(label,layout.layoutInput.text.text)
            assertFalse(layout.didOverflowHeight||layout.didOverflowWidth||layout.multiParagraph.didExceedMaxLines)
            assertEquals(label.length,layout.getLineEnd(layout.lineCount-1,visibleEnd=true))
            if(node.fetchSemanticsNode().boundsInRoot.height<layout.size.height-1f)node.performScrollTo()
            node.assertIsDisplayed()
            assertTrue(node.fetchSemanticsNode().boundsInRoot.height>=layout.size.height-1f)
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
            assertTrue(ratio>=4.5f)
        }
    }
}
