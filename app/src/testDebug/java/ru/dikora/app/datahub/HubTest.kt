package ru.dikora.app.datahub

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.*
import org.json.JSONObject
import androidx.compose.ui.text.TextLayoutResult
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.*
import ru.dikora.app.data.map.*
import ru.dikora.app.data.knowledge.*
import java.io.File
import java.security.*
import java.security.interfaces.ECPublicKey
import java.security.spec.X509EncodedKeySpec
import java.time.LocalDate
import java.util.concurrent.CancellationException

@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "ru-rRU-sw320dp-w320dp-h844dp-mdpi", fontScale = 2f)
class HubTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val dir = System.getProperty("d001.fixtures")?.let { File(it) }
    private val pair by lazy { KeyPairGenerator.getInstance("EC").apply { initialize(256) }.generateKeyPair() }
    private val trusted by lazy {
        (dir?.let { KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(File(it, "trusted-public.der").readBytes())) }
            ?: pair.public) as ECPublicKey
    }

    private fun packet(n: Int): HubPacket {
        dir?.let {
            fun bytes(name: String) = File(it, "$n/$name").readBytes()
            return HubPacket(bytes("manifest.json"), bytes("payload.json"), bytes("signature.der"))
        }
        fun fixture(name: String) = javaClass.getResourceAsStream("/d001/$n-$name.json")!!.use { it.readBytes() }
        val manifest = fixture("manifest")
        val sig = Signature.getInstance("SHA256withECDSA").run { initSign(pair.private); update(manifest); sign() }
        return HubPacket(manifest, fixture("payload"), sig)
    }

    @Test fun upgradeArchiveRecoverAndPreserveUserState() {
        val ctx = compose.activity
        val personal = SharedPreferencesKnowledgePersonalStorage(ctx)
        val records = listOf("lab-perch", "lab-pike").map { KnowledgePersonalRecord(it, true, "Заметка") }
        check(personal.update { records } == KnowledgeWriteResult.Updated)
        LocalStore(ctx).apply { saveDarkTheme(true); saveHomeRegion("RU-TOM") }
        val settings = ctx.getSharedPreferences("dikora_local", 0)
        val snapshot = settings.all.toMap()
        check(snapshot.size >= 2)
        val routes = RouteStore(ctx)
        val route = SavedRoute("route", "Путь", listOf(
            RouteStop("a", "Старт", PlaceCoordinates(51.0, 40.0)),
            RouteStop("b", "Финиш", PlaceCoordinates(52.0, 41.0))))
        routes.save(route).getOrThrow()
        var day = LocalDate.parse("2026-01-16")
        fun reopen() = HubCatalog(ctx, trusted) { day }
        val hub = reopen()
        val builtIn = hub.status().version
        val original = AssetKnowledgeCatalogProvider(ctx).load().getOrThrow()
        check(original.revision == builtIn && original.articles.size == 1000)
        val primary = SharedPreferencesKnowledgeCatalogStorage(ctx)
        check(primary.replace(original) == KnowledgeWriteResult.Updated)
        hub.install(packet(62))
        val delta = packet(63)
        Assert.assertThrows(IllegalArgumentException::class.java) { hub.install(delta.copy(payload = byteArrayOf(1))) }
        Assert.assertThrows(CancellationException::class.java) { hub.install(delta) { throw CancellationException() } }
        check(reopen().status().version == 62)
        hub.install(delta)
        hub.install(packet(64))
        val entries = (reopen().load() as KnowledgeLoadResult.Success).entries
        val baseline = original.articles.associateBy { it.id }
        check(entries.size == baseline.size + 2)
        check(entries.map { it.article }.filter { it.id in baseline }.associateBy { it.id } == baseline)
        check((primary.load() as KnowledgeCatalogLoadResult.Success).catalog == original)
        records.forEach { saved ->
            val entry = entries.single { it.article.id == saved.articleId }
            check(entry.personal == saved)
            check(entry.article.sourceUrl == "https://example.org/d001/fixture")
            check(entry.article.verifiedAt == 1768435200000L)
            if (saved.articleId == "lab-pike") check(entry.article.isArchived)
            else check(entry.article.title == "Окунь речной")
        }
        check(snapshot == settings.all && routes.load().getOrThrow() == listOf(route))
        hub.rollback()
        check(reopen().status().version == 63)
        Assert.assertThrows(IllegalArgumentException::class.java) { hub.install(packet(64)) }
        day = LocalDate.parse("2028-01-01")
        check(reopen().status().version == builtIn)
    }

    @Test fun damagedCurrentSlotFallsBackAndUnknownSignerIsRejected() {
        val ctx = compose.activity
        val day = LocalDate.parse("2026-01-16")
        val hub = HubCatalog(ctx, trusted) { day }
        val first = packet(62)
        val stranger = KeyPairGenerator.getInstance("EC").apply { initialize(256) }.generateKeyPair()
        val rejection = runCatching { first.verify(stranger.public as ECPublicKey, day) }.exceptionOrNull()
        check(rejection is IllegalArgumentException || rejection is SignatureException)
        Assert.assertThrows(IllegalArgumentException::class.java) { first.verify(trusted, day.minusDays(2)) }
        val initial = hub.status().version
        hub.install(first)
        hub.install(packet(63))
        check(ctx.getSharedPreferences("d001.slot.1", 0).edit().clear().commit())
        check(hub.status().version == 62)
        check(ctx.getSharedPreferences("d001.slot.0", 0).edit().clear().commit())
        check(hub.status().version == initial)
    }

    @Test fun missingPointerAndInterruptedWriteCannotPromoteOrReplay() {
        val ctx = compose.activity
        val day = LocalDate.parse("2026-01-16")
        fun reopen() = HubCatalog(ctx, trusted) { day }
        val pointer = File(ctx.noBackupFilesDir, "d001.json")
        val hub = reopen()
        hub.install(packet(62))
        Assert.assertThrows(CancellationException::class.java) {
            hub.install(packet(63)) { throw CancellationException() }
        }
        check(pointer.delete())
        check(reopen().status().version == 62)
        reopen().install(packet(63))
        pointer.writeText("{")
        check(reopen().status().version == 63)
        reopen().rollback()
        check(pointer.delete())
        check(reopen().status().version == 62)
        Assert.assertThrows(IllegalArgumentException::class.java) { reopen().install(packet(63)) }
        check(File(ctx.noBackupFilesDir, "d003.commit").delete())
        check(reopen().status().version == 61 && reopen().status().warning != null)
        Assert.assertThrows(IllegalStateException::class.java) { reopen().install(packet(62)) }
    }

    @Test fun legacyStateMigratesAndBrokenCommitCannotResetHigh() {
        val ctx = compose.activity
        val day = LocalDate.parse("2026-01-16")
        fun reopen() = HubCatalog(ctx, trusted) { day }
        reopen().install(packet(62))
        val pointer = File(ctx.noBackupFilesDir, "d001.json")
        val legacy = JSONObject(pointer.readText()).apply {
            remove("journal")
            getJSONObject("active").remove("source")
        }
        pointer.writeText(legacy.toString())
        val record = File(ctx.noBackupFilesDir, "d003.commit")
        check(record.delete())
        check(reopen().status().version == 62)
        reopen().install(packet(63))
        check(record.exists())
        record.writeText("{}")
        check(reopen().status().version == 61)
        Assert.assertThrows(org.json.JSONException::class.java) { reopen().install(packet(62)) }
    }

    @Test fun newerBundleRequiresFullUpdateAndKeepsNewContentAndNotes() {
        val ctx = compose.activity
        val day = LocalDate.parse("2026-01-16")
        val original = AssetKnowledgeCatalogProvider(ctx).load().getOrThrow()
        val user = SharedPreferencesKnowledgePersonalStorage(ctx)
        val note = KnowledgePersonalRecord("lab-perch", true, "Черновик")
        check(user.update { listOf(note) } == KnowledgeWriteResult.Updated)
        val settings = ctx.getSharedPreferences("dikora_local", 0)
        LocalStore(ctx).apply { saveHomeRegion("RU-TOM"); saveDarkTheme(true) }
        check(settings.edit().putString("lab-extra", "keep").commit())
        val saved = settings.all.toMap()
        val key = pair.public as ECPublicKey
        fun full(version: Int): HubPacket {
            val template = packet(62)
            val manifest = JSONObject(String(template.manifest)).put("version", version).toString().toByteArray()
            val signature = Signature.getInstance("SHA256withECDSA").run {
                initSign(pair.private)
                update(manifest)
                sign()
            }
            return template.copy(manifest = manifest, signature = signature)
        }
        HubCatalog(ctx, key) { day }.install(full(62))
        val extra = original.articles.first().copy(id = "new-builtin", catalogRevision = 63)
        fun upgraded(article: KnowledgeArticle) = HubCatalog(ctx, key, KnowledgeCatalogProvider {
            Result.success(KnowledgeCatalog(63, original.articles + article))
        }) { day }
        val delta = packet(63)
        val deltaSignature = Signature.getInstance("SHA256withECDSA").run {
            initSign(pair.private)
            update(delta.manifest)
            sign()
        }
        Assert.assertThrows(IllegalArgumentException::class.java) {
            HubCatalog(ctx, key, KnowledgeCatalogProvider {
                Result.success(KnowledgeCatalog(62, original.articles))
            }) { day }.install(delta.copy(signature = deltaSignature))
        }
        val hub = upgraded(extra)
        check(hub.status().version == 63 && hub.status().warning != null)
        Assert.assertThrows(IllegalArgumentException::class.java) {
            upgraded(extra.copy(id = "lab-perch")).install(full(65))
        }
        Assert.assertThrows(IllegalArgumentException::class.java) { hub.install(full(62)) }
        hub.install(full(65))
        val result = upgraded(extra).load() as KnowledgeLoadResult.Success
        check(result.entries.single { it.article.id == extra.id }.article == extra)
        check(result.entries.single { it.article.id == note.articleId }.personal == note)
        check(result.entries.size == 1003 && settings.all == saved)
        hub.rollback()
        check(hub.status().version == 63)
    }

    @Test fun lightDates() = dates(false)
    @Test fun darkDates() = dates(true)

    private fun dates(dark: Boolean) {
        val ctx = compose.activity
        check(ctx.resources.configuration.fontScale == 2f && ctx.resources.configuration.screenWidthDp == 320)
        val hub = HubCatalog(ctx, trusted) { LocalDate.parse("2026-01-16") }
        hub.install(packet(62))
        hub.install(packet(63))
        val status = HubCatalog(ctx, trusted) { LocalDate.parse("2026-01-16") }.status()
        var clicks = 0
        compose.setContent {
            MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
                HubStatusCard(status, deferred = 2) { clicks++ }
            }
        }
        val mode = if (dark) "dark" else "light"
        capture("status-$mode")
        compose.onNodeWithText("Опубликовано 2026-01-10").assertDoesNotExist()
        val more = compose.onNodeWithText("Источник и ограничения")
        val deferred = compose.onNodeWithText("На проверке у редактора · 2")
        deferred.performScrollTo().assertIsDisplayed()
        val button = compose.onNodeWithText("Проверить обновления")
        val a = deferred.getUnclippedBoundsInRoot()
        val b = button.getUnclippedBoundsInRoot()
        check(a.bottom <= b.top && b.bottom <= more.getUnclippedBoundsInRoot().top)
        more.performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        val notice = compose.onNodeWithText("Только локальные материалы. Справка не разрешает охоту или рыбалку.")
        notice.performScrollTo().assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        notice.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
        println("D003 layout dark=$dark lines=${layouts.single().lineCount} overflow=${layouts.single().hasVisualOverflow} bounds=$a / $b")
        check(layouts.single().lineCount > 1 && !layouts.single().hasVisualOverflow)
        compose.onNodeWithText("Источник · https://example.org/d001/fixture").performScrollTo().assertIsDisplayed()
        capture("details-$mode")
        listOf("База · версия 63", "Пакет проверен 2026-01-16", "Даты материала «Окунь речной»",
            "Опубликовано 2026-01-10", "Источник проверен 2026-01-15", "Действует с 2026-01-14").forEach {
            compose.onNodeWithText(it).performScrollTo().assertIsDisplayed()
        }
        compose.onNodeWithText("Проверить обновления").performScrollTo().assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp).assertHasClickAction().performClick()
        compose.runOnIdle { check(clicks == 1) }
    }

    @Test fun localCheckAction() {
        var calls = 0
        compose.setContent { HubStatusCard(HubStatus(63, "2026-01-16", "Окунь речной")) { calls++ } }
        compose.onNodeWithText("Пакет проверен 2026-01-16").assertIsDisplayed()
        compose.onNodeWithText("Проверить обновления").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        compose.runOnIdle { check(calls == 1) }
    }
    private fun capture(name: String) {
        val dir = System.getProperty("datahub.capture") ?: return
        compose.waitForIdle()
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            val frame = android.graphics.Bitmap.createBitmap(view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888)
            try {
                view.draw(android.graphics.Canvas(frame))
                val colors = mutableSetOf<Int>()
                for (y in 0 until frame.height step 5) for (x in 0 until frame.width step 5) colors += frame.getPixel(x, y)
                check(frame.width == 320 && colors.size > 64)
                File(dir, "$name.png").outputStream().use {
                    check(frame.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
                }
            } finally { frame.recycle() }
        }
    }

    private fun awaitLabel(label: String) {
        compose.waitUntil(5_000) { compose.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(label).performScrollTo().assertIsDisplayed()
    }

    @Test fun panelRequiresExplicitInstallAndKeepsReviewedBytes() {
        val hub = HubCatalog(compose.activity, trusted) { LocalDate.parse("2026-01-16") }
        val original = packet(62)
        var available = false
        compose.setContent {
            MaterialTheme(colorScheme = lightColorScheme()) {
                androidx.compose.material3.Surface {
                    LocalHubPanel(hub) { if (available) original else null }
                }
            }
        }
        awaitLabel("Локальная база")
        compose.onNodeWithText("Проверить обновления").performScrollTo().performClick()
        awaitLabel("Пакет недоступен")
        check(hub.status().version == 61)
        available = true
        compose.onNodeWithText("Проверить обновления").performScrollTo().performClick()
        awaitLabel("Обновление доступно")
        check(hub.status().version == 61)
        capture("available")
        original.payload.fill(0)
        compose.onNodeWithText("Установить версию 62").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        awaitLabel("База обновлена")
        check(hub.status().version == 62 && hub.status().details.size == 2)
        capture("installed")
        compose.onNodeWithText("Источник и ограничения").performScrollTo().performClick()
        compose.onAllNodesWithText("Источник · https://example.org/d001/fixture").assertCountEquals(2)
    }

    @Test fun previewIsReadOnlyAndStaleContentDisplaysFallback() {
        var day = LocalDate.parse("2026-01-16")
        val hub = HubCatalog(compose.activity, trusted) { day }
        val full = packet(62)
        check(hub.preview(full).changes.size == 2 && hub.status().version == 61)
        Assert.assertThrows(IllegalArgumentException::class.java) { hub.preview(packet(63)) }
        hub.install(full)
        Assert.assertThrows(IllegalArgumentException::class.java) { hub.preview(full) }
        day = LocalDate.parse("2028-01-01")
        val status = hub.status()
        check(status.version == 61 && status.details.isEmpty())
        compose.setContent { MaterialTheme(colorScheme = darkColorScheme()) { HubStatusCard(status) {} } }
        compose.onNodeWithText("Резервная версия").assertIsDisplayed()
        compose.onNodeWithText("Срок проверки истёк. Показана резервная версия.").performScrollTo().assertIsDisplayed()
        capture("fallback")
    }

    @Test fun busyPanelDisablesAction() {
        compose.setContent { HubStatusCard(HubStatus(61, null, "Встроенная база"), phase = HubPhase.CHECKING) {} }
        compose.onNodeWithText("Идёт проверка").assertIsDisplayed()
        compose.onNodeWithText("Проверить обновления").performScrollTo().assertIsNotEnabled()
    }
}
