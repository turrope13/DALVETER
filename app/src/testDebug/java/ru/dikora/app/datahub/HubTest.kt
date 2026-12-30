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
                HubStatusCard(status) { clicks++ }
            }
        }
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
        compose.onNodeWithText("Проверить обновления").assertHeightIsAtLeast(48.dp).performClick()
        compose.runOnIdle { check(calls == 1) }
    }
}
