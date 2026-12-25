package ru.dikora.app.ui.screens

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import java.util.concurrent.atomic.AtomicInteger
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.*
import ru.dikora.app.data.knowledge.*
import ru.dikora.app.ui.theme.DikoraAppearanceTheme

/** Actual native KnowledgeScreen; a small immutable synthetic catalogue, not the owner's library.
 * This direct screen capture does not enter the app's account, maps, collections or real stores. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f,
    application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterKnowledgeCatalogueCaptureTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val writes = AtomicInteger()

    @After fun noCatalogueOrPersonalWrites() { assertEquals(0, writes.get()) }

    @Test fun knowledgeCatalogueLight() = render(false, "redesign-knowledge-catalogue-light")
    @Test fun knowledgeCatalogueDark() = render(true, "redesign-knowledge-catalogue-dark")
    @Test fun knowledgePremiumLight() = render(false, "redesign-knowledge-premium-light", AppearanceBasePalette.PEARL)
    @Test fun knowledgePremiumDark() = render(true, "redesign-knowledge-premium-dark", AppearanceBasePalette.NATURE)

    private fun render(dark: Boolean, name: String, base: AppearanceBasePalette = AppearanceBasePalette.NEUTRAL) {
        fun article(id: String, title: String, category: KnowledgeCategory, offline: Boolean, archived: Boolean = false) = KnowledgeArticle(
            id, title, category, "Синтетическое описание", "Синтетический текст", null,
            "", "", "Локальная тестовая запись", null, KnowledgeSourceStatus.REFERENCE, null, offline, 1,
            isArchived = archived)
        val catalogue = KnowledgeCatalog(1, listOf(
            article("preview-fish", "Тестовая запись о рыбе", KnowledgeCategory.FISH, true),
            article("preview-guide", "Тестовая справочная запись", KnowledgeCategory.GUIDES, false),
            article("preview-retired", "Тестовая архивная запись", KnowledgeCategory.GUIDES, true, archived = true)))
        val catalogueStorage = object : KnowledgeCatalogStorage {
            override fun load() = KnowledgeCatalogLoadResult.Success(catalogue)
            override fun replace(catalog: KnowledgeCatalog): KnowledgeWriteResult = unexpectedWrite()
        }
        val personalStorage = object : KnowledgePersonalStorage {
            override fun load() = KnowledgePersonalLoadResult.Success(emptyList())
            override fun update(transform: (List<KnowledgePersonalRecord>) -> List<KnowledgePersonalRecord>): KnowledgeWriteResult = unexpectedWrite()
        }
        val collectionStorage = object : KnowledgeCollectionStorage {
            override fun load() = CollectionLoadResult.Success(CollectionDocument())
            override fun update(transform: (CollectionDocument) -> CollectionDocument): CollectionWriteResult = unexpectedWrite()
        }
        val repository = KnowledgeRepository(catalogueStorage, personalStorage,
            KnowledgeCatalogProvider { Result.success(catalogue) })
        val collections = KnowledgeCollectionRepository(collectionStorage)
        val premium = base == AppearanceBasePalette.PEARL || base == AppearanceBasePalette.NATURE
        val appearance = AppearanceSettings(basePalette = base,
            iconStyle = AppearanceIconStyle.ROUNDED, cardShape = AppearanceCardShape.ROUNDED,
            density = AppearanceDensity.COMPACT, motion = AppearanceMotion.OFF,
            glassMode = if (premium) AppearanceGlassMode.FROST else AppearanceGlassMode.OFF,
            glassIntensity = if (premium) 75 else 50)
        compose.activityRule.scenario.onActivity { it.enableEdgeToEdge() }
        var width = 0
        var height = 0
        var density = 0f
        var font = 0f
        compose.setContent {
            val configuration = LocalConfiguration.current
            val localDensity = LocalDensity.current
            SideEffect {
                width = configuration.screenWidthDp
                height = configuration.screenHeightDp
                density = localDensity.density
                font = localDensity.fontScale
            }
            DikoraAppearanceTheme(darkTheme = dark, appearance = appearance) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                        KnowledgeScreen(repository, collections, onBack = { error("Unexpected navigation") })
                    }
                }
            }
        }
        val hero = await(hasTestTag("knowledge-catalogue-hero"))
        compose.runOnIdle {
            assertEquals(390, width)
            assertEquals(844, height)
            assertEquals(1f, density, 0f)
            assertEquals(1f, font, 0f)
        }
        listOf("knowledge-catalogue-back", "knowledge-catalogue-search").forEach { tag ->
            val control = compose.onNodeWithTag(tag).assertIsDisplayed()
                .assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp).assertHasClickAction()
            assertUnclipped(control, tag)
        }
        hero.assertIsDisplayed().assertWidthIsEqualTo(358.dp)
        assertUnclipped(hero, "Catalogue hero")
        compose.onNodeWithTag("knowledge-catalogue-book", useUnmergedTree = true)
            .assertIsDisplayed().assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp)
            .assert(hasClickAction().not())
        await(hasText("База знаний")).assertIsDisplayed()
        await(hasText("2 материалов · 1 офлайн")).assertIsDisplayed()
        await(hasText("Статус проверки указан в каждой статье.")).assertIsDisplayed()
        val identifier = compose.onNodeWithTag("knowledge-catalogue-identifier").assertIsDisplayed()
            .assertIsEnabled().assertHasClickAction().assertHeightIsAtLeast(56.dp)
        assertUnclipped(identifier, "Identifier CTA")
        await(hasText("Совпадения в каталоге не подтверждают вид или съедобность.")).assertIsDisplayed()
        // First viewport only. No scroll stitching or action that could change content.
        capture(name)
    }

    private fun unexpectedWrite(): Nothing {
        writes.incrementAndGet()
        error("Read-only synthetic capture fixture")
    }

    private fun await(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        compose.waitUntil(20_000) { compose.onAllNodes(matcher).fetchSemanticsNodes().size == 1 }
        return compose.onNode(matcher)
    }

    private fun assertUnclipped(node: SemanticsNodeInteraction, label: String) {
        val visible = node.getBoundsInRoot()
        val full = node.getUnclippedBoundsInRoot()
        assertEquals("$label clipped width", (full.right - full.left).value, (visible.right - visible.left).value, 1f)
        assertEquals("$label clipped height", (full.bottom - full.top).value, (visible.bottom - visible.top).value, 1f)
    }

    private fun capture(name: String) {
        check(name in CAPTURE_NAMES)
        val output = System.getProperty("dalveter.previewDir") ?: return
        val directory = File(output)
        check(directory.isDirectory)
        compose.waitForIdle()
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            check(view.width == 390 && view.height == 844) { "Expected exact 390x844 host" }
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                val sampledColors = mutableSetOf<Int>()
                for (y in 20 until bitmap.height step 20) for (x in 20 until bitmap.width step 20) {
                    sampledColors.add(bitmap.getPixel(x, y))
                }
                check(sampledColors.size >= 6) { "Capture has insufficient pixel variation" }
                Files.newOutputStream(File(directory, "$name.png").toPath(),
                    StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE).use {
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            } finally { bitmap.recycle() }
        }
    }

    private companion object {
        val CAPTURE_NAMES = setOf("redesign-knowledge-catalogue-light", "redesign-knowledge-catalogue-dark",
            "redesign-knowledge-premium-light", "redesign-knowledge-premium-dark")
    }
}
