package ru.dikora.app.ui.screens

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.data.knowledge.*
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import java.util.UUID

/** Actual standalone shell and real bundled repository; the other product destinations are not mounted. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-sw390dp-w390dp-h703dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EncyclopediaInterfacePreviewV505Test {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val context:Context get()=compose.activity.applicationContext
    private val prefix="synthetic-v505-"+UUID.randomUUID()
    private fun repository()=KnowledgeRepository(
        SharedPreferencesKnowledgeCatalogStorage(context.getSharedPreferences(prefix+"-catalog",Context.MODE_PRIVATE)),
        SharedPreferencesKnowledgePersonalStorage(context.getSharedPreferences(prefix+"-personal",Context.MODE_PRIVATE)),
        AssetKnowledgeCatalogProvider(context),
    )
    private fun catalog()=AssetKnowledgeCatalogProvider(context).load().getOrThrow()
    private fun entries(catalog:KnowledgeCatalog)=catalog.articles.map{KnowledgeEntry(it,KnowledgePersonalRecord(it.id))}
    private fun node(tag:String,unmerged:Boolean=false)=compose.onNodeWithTag(tag,useUnmergedTree=unmerged)
    private fun await(tag:String,unmerged:Boolean=false) {
        compose.waitUntil(30_000){compose.onAllNodesWithTag(tag,useUnmergedTree=unmerged).fetchSemanticsNodes().isNotEmpty()}
    }
    private fun enabled(tag:String) {
        compose.waitUntil(30_000){compose.onAllNodes(hasTestTag(tag) and isEnabled()).fetchSemanticsNodes().isNotEmpty()}
        node(tag).assertIsEnabled()
    }
    private fun mount(repo:KnowledgeRepository=repository()) {
        val appearance=AppearanceSettings(basePalette=AppearanceBasePalette.SWISS)
        compose.setContent { DikoraAppearanceTheme(false,appearance) { EncyclopediaInterfacePreviewShell(repo) } }
        await("encyclopedia-interface-preview")
        await("a002-root-grid")
    }
    private fun tab(name:String)=node("release-v102-tab-"+name)
    private fun hub(hub:EncyclopediaHub) {
        node("a002-hub-card-"+hub.name).performScrollTo().assertHasClickAction().performClick()
        await("a002-hub-screen-"+hub.name)
    }
    private fun route(route:EncyclopediaSubsection) {
        node("a002-sub-card-"+route.name).performScrollTo().assertHasClickAction().performClick()
        if(route==EncyclopediaSubsection.HUNT_GROUNDS) await("a002-grounds-route")
        else await("a002-list-screen-"+route.name)
    }
    private fun openArticle(id:String) {
        await("a002-list-lazy")
        node("a002-list-lazy").performScrollToNode(hasTestTag("a002-article-"+id))
        node("a002-article-"+id).assertIsDisplayed().assertHasClickAction().performClick()
        await("a002-detail-"+id)
    }
    private fun reselect() {
        // The real screen blocks dock-reset during pending personal/history writes. Wait for
        // that confirmed UI boundary on healthy details, not a timed sleep or a forced reset.
        if (compose.onAllNodesWithTag("a002-favorite-btn").fetchSemanticsNodes().isNotEmpty()) enabled("a002-favorite-btn")
        tab("REFERENCE").assertIsSelected().performClick()
        await("a002-root-grid")
    }
    private fun back(){compose.runOnIdle{compose.activity.onBackPressedDispatcher.onBackPressed()}}
    private fun artworkReady(tags:List<String>) {
        compose.waitUntil(40_000){tags.all{tag->compose.onAllNodesWithTag(tag+"-artwork-ready",useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty()}}
    }
    private fun assertLabel(tag:String,title:String) {
        val label=node(tag+"-title",true)
        label.assertExists()
        val actual=label.fetchSemanticsNode().config[SemanticsProperties.Text].joinToString(" "){it.text}
        assertEquals(title,actual.replace(Regex("\\s+")," ").trim())
    }

    @Test fun exactR64SixRealRootCardsAndOnlyReferenceDockIsReachable() {
        val catalog=catalog()
        assertEquals(64,catalog.revision)
        assertEquals(1009,catalog.articles.size)
        val active=catalog.articles.filter{!it.isArchived && it.sourceStatus!=KnowledgeSourceStatus.WITHDRAWN}
        assertEquals(1008,active.size)
        assertEquals(1009,catalog.articles.map{it.id}.toSet().size)
        assertEquals(999,active.count{it.sourceStatus==KnowledgeSourceStatus.PARTIALLY_VERIFIED})
        assertEquals(9,active.count{it.sourceStatus==KnowledgeSourceStatus.REFERENCE})
        assertTrue(active.all{it.isOfflineAvailable})
        assertEquals(603,catalog.articles.count{!it.imageAssetPath.isNullOrBlank()})
        mount()
        node("ency-preview-brand").assertIsDisplayed().assertContentDescriptionEquals("DALVETER")
        val hubs=EncyclopediaHub.entries
        assertEquals(6,hubs.size)
        val tags=hubs.map{"a002-hub-card-"+it.name}
        artworkReady(tags)
        hubs.forEach { h ->
            val tag="a002-hub-card-"+h.name
            node(tag).assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            assertLabel(tag,h.title)
        }
        tab("REFERENCE").assertIsSelected().assertIsEnabled()
        for(other in listOf("HOME","MAP","COMMUNITY","SETTINGS")){
            tab(other).assertExists().assertIsNotEnabled().assertIsNotSelected()
            tab(other).performTouchInput{click()}
            node("a002-root-grid").assertExists()
            tab("REFERENCE").assertIsSelected()
        }
        node("release-v2-home").assertDoesNotExist()
        node("v102-settings-screen").assertDoesNotExist()
        node("release-v102-reference-ANIMALS").assertDoesNotExist()
        node("release-v1-search").assertDoesNotExist()
    }

    @Test fun allThirtySixNamedRoutesOpenRealListsOrGroundsAndReturn() {
        val catalog=catalog()
        val all=entries(catalog)
        val ids=all.filter{!it.article.isArchived && it.article.sourceStatus!=KnowledgeSourceStatus.WITHDRAWN}.map{it.article.id}.toSet()
        assertEquals(ids,EncyclopediaSubsection.entries.flatMap{articlesForSubsection(all,it)}.map{it.article.id}.toSet())
        mount()
        val reached=mutableSetOf<EncyclopediaSubsection>()
        for(h in EncyclopediaHub.entries){
            hub(h)
            val sub=subsectionsFor(h)
            assertEquals(6,sub.size)
            artworkReady(sub.map{"a002-sub-card-"+it.name})
            sub.forEach{assertLabel("a002-sub-card-"+it.name,it.title)}
            for(r in sub){
                route(r)
                assertTrue(reached.add(r))
                if(r==EncyclopediaSubsection.HUNT_GROUNDS){
                    await("v1-grounds-search")
                    compose.onNodeWithText("Это не государственный реестр.",substring=true).assertExists()
                    node("v1-grounds-search").performTextInput("Кожинское")
                    await("v1-ground-kozhinskoe")
                    node("v1-ground-kozhinskoe").assertIsDisplayed().performClick()
                    compose.onNodeWithText("Офис, не граница угодья",substring=true).assertExists()
                    node("v1-ground-open-map").assertDoesNotExist()
                    node("v1-ground-back").performScrollTo().performClick()
                    node("a002-grounds-exit").performClick()
                }else{
                    await("a002-list-lazy")
                    val candidates=articlesForSubsection(all,r)
                    if(candidates.isEmpty()) node("a002-empty-state").assertExists()
                    else {
                        val row="a002-article-"+candidates.first().article.id
                        node("a002-list-lazy").performScrollToNode(hasTestTag(row))
                        node(row).assertIsDisplayed().assertHasClickAction()
                    }
                    node("a002-list-back").performClick()
                }
                await("a002-hub-screen-"+h.name)
            }
            node("a002-hub-back").performScrollTo().performClick()
            await("a002-root-grid")
        }
        assertEquals(36,reached.size)
        assertEquals(EncyclopediaSubsection.entries.toSet(),reached)
    }

    @Test fun fourReviewedExemplarIllustrationsSwitchToRealDecodedPhotosAndExactCredits() {
        val catalog=catalog()
        mount()
        val examples=listOf(
            Triple(EncyclopediaHub.HUNTING,EncyclopediaSubsection.HUNT_ANIMALS_BIRDS,"mammal-moose"),
            Triple(EncyclopediaHub.FISHING,EncyclopediaSubsection.FISH_SPECIES,"fish-perch-eu"),
            Triple(EncyclopediaHub.MUSHROOMS,EncyclopediaSubsection.MUSH_CATALOG,"fungi-porcini"),
            Triple(EncyclopediaHub.PLANTS,EncyclopediaSubsection.PLANT_BERRIES,"plants-lingonberry"),
        )
        for((h,r,id) in examples){
            hub(h);route(r);openArticle(id)
            val article=catalog.articles.single{it.id==id}
            node("a002-detail-title").assertTextEquals(article.title)
            await("a002-preview-illustration-ready",true)
            compose.onNodeWithText("Иллюстрация").assertExists()
            node("a002-photo-pager").assertDoesNotExist()
            node("a002-show-real-photo").performScrollTo().assertHasClickAction().assertHeightIsAtLeast(48.dp).performClick()
            await("a002-photo-0-ready",true)
            node("a002-preview-illustration-block").assertDoesNotExist()
            node("a002-photo-0-unavailable",true).assertDoesNotExist()
            node("a002-photo-0-ready",true).performScrollTo().assertIsDisplayed()
            val gallery=BundledKnowledgePhotoCredits.gallery(context,id,requireNotNull(article.imageAssetPath))
            assertTrue(gallery.photos.isNotEmpty())
            assertEquals(0,gallery.omittedCount)
            if(gallery.photos.size>1)node("a002-photo-dots").assertExists() else node("a002-photo-dots").assertDoesNotExist()
            node("a002-credits-toggle").performScrollTo().performClick()
            val photo=gallery.photos.first()
            compose.onNodeWithText("Фото: ${photo.author} · ${photo.license}").assertExists()
            compose.onNodeWithText("Страница фото").assertHasClickAction()
            compose.onNodeWithText("Лицензия").assertHasClickAction()
            if(id=="mammal-moose"){
                assertEquals(3,gallery.photos.size)
                node("a002-photo-0").performScrollTo().performClick()
                compose.onNodeWithText("1 / 3").assertExists()
                compose.onNodeWithText("Далее").performClick()
                compose.onNodeWithText("2 / 3").assertExists()
                compose.onNodeWithContentDescription("Закрыть").performClick()
                await("a002-photo-1-ready",true)
            }
            node("a002-show-illustration").performScrollTo().performClick()
            await("a002-preview-illustration-ready",true)
            node("a002-photo-pager").assertDoesNotExist()
            node("a002-preview-tab-1").performScrollTo().performClick()
            node("a002-preview-tab-1").assertIsSelected()
            node("a002-description-card").assertExists()
            node("a002-preview-tab-0").performScrollTo().performClick()
            node("a002-preview-tab-0").assertIsSelected()
            reselect()
        }
    }

    @Test fun selectedEcologicalRegionIsRealAndNeverBecomesAnUnchosenLegalRegion() {
        val all=entries(catalog())
        mount()
        hub(EncyclopediaHub.HUNTING)
        node("a002-region-pill").performClick()
        compose.onNodeWithText(KnowledgeRegion.CENTRAL.label).performScrollTo().performClick()
        node("a002-region-pill").assertTextContains(KnowledgeRegion.CENTRAL.label,substring=true)
        route(EncyclopediaSubsection.HUNT_ANIMALS_BIRDS)
        node("a002-list-region-btn").assertTextContains(KnowledgeRegion.CENTRAL.label,substring=true)
        val central=applyEncyclopediaRegionScope(articlesForSubsection(all,EncyclopediaSubsection.HUNT_ANIMALS_BIRDS),
            EncyclopediaRegionScope.Specific(KnowledgeRegion.CENTRAL))
        assertTrue(central.entries.any{it.article.id=="mammal-moose"})
        openArticle("mammal-moose")
        node("a002-region-restrictions-toggle").performScrollTo().performClick()
        node("a002-region-restrictions-body").assertExists()
        node("a002-detail-back").performScrollTo().performClick()
        node("a002-list-region-btn").performClick()
        node("a002-region-opt-UNKNOWN").performClick()
        await("a002-unknown-only-banner")
        node("a002-list-region-btn").assertTextContains("Регион не указан",substring=true)
        reselect()
        hub(EncyclopediaHub.FISHING)
        node("a002-region-pill").assertTextContains("Без региона",substring=true)
        node("a002-region-pill").performClick()
        node("a002-region-opt-ALL").performClick()
        route(EncyclopediaSubsection.FISH_SPECIES)
        node("a002-list-region-btn").assertTextContains("Вся Россия",substring=true)
        openArticle("fish-perch-eu")
        node("a002-preview-official-rules").performScrollTo().performClick()
        node("a002-region-restrictions-body").assertExists()
        node("v1-fishing-place-open").assertTextContains("Выбрать регион или водоём",substring=true)
        compose.onNodeWithText("Это не означает, что лов разрешён.",substring=true).assertExists()
        node("v1-fishing-place-open").performScrollTo().performClick()
        node("v1-fishing-place-search").performTextInput("Московская область")
        await("v1-fishing-place-RU-MOS")
        node("v1-fishing-place-RU-MOS").performScrollTo().performClick()
        node("v1-fishing-place-open").assertTextContains("Московская область",substring=true)
    }

    @Test fun actualFavoriteNoteOfflineBookmarkAndHistoryPersistAcrossRealRepositoryInstances() {
        val repo=repository()
        val id="fish-perch-eu"
        val note="Синтетическая заметка V505"
        mount(repo)
        hub(EncyclopediaHub.FISHING);route(EncyclopediaSubsection.FISH_SPECIES);openArticle(id)
        enabled("a002-favorite-btn")
        node("a002-favorite-btn").performClick()
        compose.waitUntil(30_000){repo.loadPersonalRecord(id).getOrThrow().isFavorite}
        enabled("a002-note-edit")
        node("a002-note-edit").performScrollTo().performClick()
        node("a002-note-field").performScrollTo().performTextReplacement(note)
        node("a002-note-save").performScrollTo().performClick()
        compose.waitUntil(30_000){repo.loadPersonalRecord(id).getOrThrow().note==note}
        compose.waitUntil(30_000){compose.onAllNodesWithTag("a002-note-field").fetchSemanticsNodes().isEmpty()}
        enabled("a002-offline-save")
        node("a002-offline-save").performScrollTo().performClick()
        compose.waitUntil(30_000){repo.loadPersonalRecord(id).getOrThrow().isSavedOffline}
        enabled("a002-offline-save") // wait confirmed personal reload before dock reselect
        val saved=repository().loadPersonalRecord(id).getOrThrow()
        assertTrue(saved.isFavorite)
        assertTrue(saved.isSavedOffline)
        assertEquals(note,saved.note)
        assertTrue((saved.lastViewedAt?:0L)>0L)
        reselect()
        node("a002-personal-open").performScrollTo().performClick()
        await("a002-personal-list")
        for(mode in listOf("FAVORITES","NOTES","SAVED_OFFLINE","RECENT")){
            node("a002-personal-filter-"+mode).performClick()
            node("a002-personal-filter-"+mode).assertIsSelected()
            await("a002-personal-row-"+id)
            node("a002-personal-row-"+id).assertIsDisplayed().assertHasClickAction()
        }
        assertEquals(saved,repository().loadPersonalRecord(id).getOrThrow())
        node("a002-personal-back").performClick()
        await("a002-root-grid")
    }

    @Test fun activeDockReselectDoesNotDiscardDraftAndSystemBackTraversesTheRealStack() {
        val repo=repository()
        val id="fish-perch-eu"
        mount(repo)
        hub(EncyclopediaHub.FISHING);route(EncyclopediaSubsection.FISH_SPECIES);openArticle(id)
        enabled("a002-note-edit")
        node("a002-note-edit").performScrollTo().performClick()
        node("a002-note-field").performScrollTo().performTextReplacement("Несохранённый черновик V505")
        tab("REFERENCE").performClick()
        await("a002-personal-error")
        node("a002-detail-"+id).assertExists()
        node("a002-note-field").assertTextContains("Несохранённый черновик V505")
        compose.onNodeWithText("Сначала сохраните или отмените заметку.").assertExists()
        assertEquals("",repository().loadPersonalRecord(id).getOrThrow().note)
        compose.onNodeWithText("Отмена").performScrollTo().performClick()
        node("a002-note-field").assertDoesNotExist()
        back();await("a002-list-screen-FISH_SPECIES")
        node("a002-article-"+id).assertIsDisplayed()
        back();await("a002-hub-screen-FISHING")
        back();await("a002-root-grid")
        hub(EncyclopediaHub.FISHING);route(EncyclopediaSubsection.FISH_SPECIES)
        reselect()
        node("a002-list-screen-FISH_SPECIES").assertDoesNotExist()
        assertEquals("",repository().loadPersonalRecord(id).getOrThrow().note)
    }

    @Test fun tourismChecklistAndIceWarningsAreActualLocalControlsNotOtherModules() {
        mount()
        hub(EncyclopediaHub.TOURISM);route(EncyclopediaSubsection.TOUR_TRIP_TYPES);openArticle("guide-first-outing")
        node("a002-detail-title").assertTextEquals("Подготовка к походу")
        await("a002-preview-illustration-ready",true)
        node("a002-show-real-photo").assertDoesNotExist()
        for(i in 0..2){
            val check=node("a002-preview-check-"+i)
            check.performScrollTo().assertHeightIsAtLeast(48.dp)
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"Не отмечено"))
            check.performClick().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"Отмечено"))
        }
        node("a002-fulltext-toggle").performScrollTo().performClick()
        node("a002-fulltext-toggle").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"Развёрнуто"))
        node("a002-preview-gear").performScrollTo().performClick()
        compose.onNodeWithText("Отдельный перечень в этой карточке не подтверждён.",substring=true).assertExists()
        node("a002-article-source-toggle").performScrollTo().performClick()
        node("a002-article-source-link").assertHasClickAction()
        reselect()
        hub(EncyclopediaHub.SAFETY);route(EncyclopediaSubsection.SAFE_WATER_ICE);openArticle("safety-ice-thaw")
        node("a002-detail-title").assertTextEquals("Безопасность на льду")
        await("a002-preview-illustration-ready",true)
        node("a002-caution-strip").assertExists()
        node("a002-preview-ice-weather").performScrollTo().performClick()
        compose.onNodeWithText("Оценка погодных условий не подтверждает безопасность льда.").assertExists()
        node("a002-preview-ice-return").performScrollTo().performClick()
        compose.onNodeWithText("При неизвестной прочности льда отложите выход.",substring=true).assertExists()
        node("a002-region-restrictions-toggle").performScrollTo().performClick()
        node("a002-region-restrictions-body").assertExists()
        tab("HOME").assertIsNotEnabled()
        tab("MAP").assertIsNotEnabled()
    }
}
