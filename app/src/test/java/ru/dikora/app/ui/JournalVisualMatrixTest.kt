package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.InternalPlacePhotoStorage
import ru.dikora.app.data.LocalPlaceRepository
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.data.gear.*
import ru.dikora.app.data.journal.*
import ru.dikora.app.data.planner.*
import ru.dikora.app.ui.screens.JournalScreen
import ru.dikora.app.ui.theme.DikoraTheme
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest

/** Synthetic in-memory Journal; no APK/device, photos, account, or data imports. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w840dp-h1000dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class JournalVisualMatrixTest {
    @get:Rule val compose = createComposeRule()
    private val output = System.getProperty("dalveter.screenshotDir")?.let { File(it, "journal") }
    private data class Frame(val orientation: String, val width: Int, val height: Int, val scale: Int)
    private val frames = listOf(100, 200).flatMap { scale ->
        listOf(Frame("portrait", 360, 760, scale), Frame("landscape", 760, 360, scale))
    }
    private val active = OutingEntity(id = "journal-visual-fixture", kind = OutingKind.REST,
        title = "Синтетический выезд", startedAt = 1_800_000_000_000L, updatedAt = 1_800_000_000_000L)
    private val emptyTitle = "Записей выездов пока нет"

    @Test fun emptyLight() = exercise(null, dark = false)
    @Test fun emptyDark() = exercise(null, dark = true)
    @Test fun activeLight() = exercise(OutingStatus.ACTIVE, dark = false)
    @Test fun activeDark() = exercise(OutingStatus.ACTIVE, dark = true)
    @Test fun pausedLight() = exercise(OutingStatus.PAUSED, dark = false)
    @Test fun pausedDark() = exercise(OutingStatus.PAUSED, dark = true)

    private fun exercise(status: OutingStatus?, dark: Boolean) {
        val fixture = status?.let {
            active.copy(status = it, pausedAt = if (it == OutingStatus.PAUSED) active.startedAt + 60_000L else null)
        }
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, JournalDatabase::class.java).build()
        val places = LocalPlaceRepository(LocalStore(ctx), InternalPlacePhotoStorage(ctx))
        val visits = PlaceVisitStore(ctx)
        val journal = JournalRepository(db, InternalJournalPhotoStore(ctx), visits)
        val gear = GearRepository(object : GearStorage {
            override fun load() = GearLoadResult.Success(GearSnapshot(emptyList(), emptyList()))
            override fun update(transform: (GearSnapshot) -> GearSnapshot): GearUpdateResult = error("No gear writes")
        }, InternalGearPhotoStorage(ctx))
        val journalGear = JournalGearRepository(object : JournalGearStorage {
            override fun load() = JournalGearListResult.Success(emptyMap())
            override fun update(transform: (Map<String, JournalGearSelection>) -> Map<String, JournalGearSelection>): JournalGearUpdateResult =
                error("No Journal gear writes")
        })
        val planner = PlannerRepository(object : PlannerStorage {
            override fun load() = PlannerLoadResult.Success(emptyList())
            override fun update(transform: (List<PlannerPlan>) -> List<PlannerPlan>): PlannerUpdateResult =
                error("No Planner writes")
        })
        val favorites = JournalFavoriteStore(ctx)
        val current = mutableStateOf(frames.first())
        val attached = mutableStateOf(true)
        lateinit var host: android.view.View
        val surface = (status?.name?.lowercase(java.util.Locale.ROOT) ?: "empty") + (if (dark) "-dark" else "-light")
        val table = mutableListOf("file\torientation\twidth\theight\tscale\tlayouts\toverflow\tcolors\tsha256")
        val violations = mutableListOf<String>()
        if (fixture != null) runBlocking { db.journalDao().insertOuting(fixture) }
        try {
            compose.setContent {
                host = LocalView.current
                val frame = current.value
                val font = frame.scale / 100f
                val config = Configuration(LocalConfiguration.current).apply {
                    orientation = if (frame.orientation == "portrait") Configuration.ORIENTATION_PORTRAIT
                        else Configuration.ORIENTATION_LANDSCAPE
                    screenWidthDp = frame.width
                    screenHeightDp = frame.height
                    smallestScreenWidthDp = minOf(frame.width, frame.height)
                    fontScale = font
                }
                CompositionLocalProvider(LocalDensity provides Density(1f, font), LocalConfiguration provides config) {
                    key(frame.orientation, frame.scale) {
                        DikoraTheme(darkTheme = dark) {
                            Box(Modifier.size(frame.width.dp, frame.height.dp).testTag("journal-visual-viewport")) {
                                Surface(Modifier.fillMaxSize()) {
                                    if (attached.value) JournalScreen(journal, gear, journalGear, places, visits,
                                        favorites, planner, onOpenPlan = {}, onOpenGearCatalog = {})
                                }
                            }
                        }
                    }
                }
            }

            for (frame in frames) {
                compose.runOnIdle { current.value = frame }
                compose.waitForIdle()
                compose.onNodeWithTag("journal-visual-viewport")
                    .assertWidthIsEqualTo(frame.width.dp).assertHeightIsEqualTo(frame.height.dp)
                val historyList = compose.onNode(hasScrollToIndexAction())
                val title = fixture?.title ?: emptyTitle
                compose.waitUntil(15_000L) {
                    runCatching { historyList.performScrollToNode(hasText(title)) }.isSuccess
                }
                compose.onNodeWithText(title).performScrollTo().assertIsDisplayed()
                if (fixture != null) {
                    // Point at the actual controls without triggering a data change.
                    val buttonRole = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
                    val details = hasText("Подробнее", substring = false) and hasClickAction() and buttonRole
                    historyList.performScrollToNode(details)
                    val detailsNode = compose.onNode(details).performScrollTo().assertIsDisplayed().assertIsEnabled().fetchSemanticsNode()
                    val toggle = hasText(if (status == OutingStatus.PAUSED) "Продолжить" else "Пауза") and hasClickAction() and buttonRole
                    val toggleNode = compose.onNode(toggle).performScrollTo().assertIsDisplayed().assertIsEnabled().fetchSemanticsNode()
                    assertTrue(detailsNode.size.height >= 56 && toggleNode.size.height >= 56)
                    val xDifference = detailsNode.positionInRoot.x - toggleNode.positionInRoot.x
                    when {
                        frame.width == 360 && frame.scale == 200 -> assertEquals("Narrow large-text actions should stack", 0f, xDifference, 1f)
                        frame.width == 760 -> assertTrue("Wide views retain two adjacent actions", xDifference > 100f)
                    }
                } else {
                    val start = hasText("Начать выезд", substring = false) and hasClickAction()
                    historyList.performScrollToNode(start)
                    compose.onNode(start).performScrollTo().assertIsDisplayed().assertIsEnabled()
                }
                historyList.performScrollToNode(hasText(title))
                compose.onNodeWithText(title).performScrollTo().assertIsDisplayed()
                compose.waitForIdle()
                capture(host, frame, surface, "state", table, violations)

                historyList.performScrollToIndex(0)
                val role = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
                compose.onNode(hasText("История") and role).assertIsSelected()
                compose.onNode(hasText("Аналитика") and role).assertIsNotSelected()
                compose.onAllNodes(role and hasClickAction(), useUnmergedTree = true).assertCountEquals(2)
                compose.waitForIdle()
                capture(host, frame, surface, "header", table, violations)
            }

            assertEquals(listOfNotNull(fixture), runBlocking { db.journalDao().getAllOutingsForBackup() })
            assertTrue(runBlocking { db.journalDao().getAllEventsForBackup() }.isEmpty())
            assertTrue(runBlocking { db.journalDao().getAllPhotosForBackup() }.isEmpty())
            assertTrue(violations.joinToString("\n"), violations.isEmpty())
        } finally {
            output?.let { dir ->
                dir.mkdirs()
                File(dir, "$surface.tsv").writeText(table.joinToString("\n", postfix = "\n"))
                File(dir, "$surface-overflow.txt").writeText(violations.joinToString("\n"))
            }
            try {
                compose.runOnIdle { attached.value = false }
                compose.waitForIdle()
            } finally {
                db.close()
            }
        }
    }

    private fun capture(host: android.view.View, frame: Frame, surface: String, phase: String,
        table: MutableList<String>, violations: MutableList<String>) {
        val name = "$surface-${frame.orientation}-${frame.scale}-$phase.png"
        val nodes = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
            useUnmergedTree = true).fetchSemanticsNodes()
        val layouts = mutableListOf<TextLayoutResult>()
        compose.runOnIdle {
            for (node in nodes) if (!node.boundsInRoot.isEmpty) {
                node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
            }
        }
        val clipped = layouts.filter { l ->
            l.multiParagraph.didExceedMaxLines || l.multiParagraph.height > l.size.height + 1f ||
                (0 until l.lineCount).any { i ->
                    l.isLineEllipsized(i) || l.getLineRight(i) - l.getLineLeft(i) > l.size.width + 1f
                }
        }
        assertTrue("$name does not expose measurable visible text", layouts.size >= 2)
        clipped.forEach { violations += "$name: ${it.layoutInput.text.text.take(100)} (layout ${it.size})" }
        val bitmap = Bitmap.createBitmap(frame.width, frame.height, Bitmap.Config.ARGB_8888)
        val (colors, png) = try {
            compose.runOnIdle { host.draw(Canvas(bitmap)) }
            val palette = mutableSetOf<Int>()
            var solid = 0
            var checks = 0
            for (y in 0 until bitmap.height step 4) for (x in 0 until bitmap.width step 4) {
                val c = bitmap.getPixel(x, y)
                palette += c
                if (Color.alpha(c) == 255) solid++
                checks++
            }
            assertTrue("$name PNG unexpectedly blank or transparent", palette.size >= 8 && solid >= checks * 9 / 10)
            palette.size to ByteArrayOutputStream().use { stream ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream))
                stream.toByteArray()
            }
        } finally { bitmap.recycle() }
        val sha = MessageDigest.getInstance("SHA-256").digest(png).joinToString("") { "%02x".format(it.toInt() and 0xff) }
        val row = listOf(name, frame.orientation, frame.width, frame.height, frame.scale, layouts.size, clipped.size, colors, sha)
            .joinToString("\t")
        table += row
        output?.let { dir -> dir.mkdirs(); File(dir, name).writeBytes(png) }
    }
}
