package ru.dikora.app

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.knowledge.AssetKnowledgeCatalogProvider
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.knowledge.SharedPreferencesKnowledgeCatalogStorage
import ru.dikora.app.data.knowledge.SharedPreferencesKnowledgePersonalStorage
import ru.dikora.app.ui.map.V1FieldMapScreen
import ru.dikora.app.ui.map.V1MapGroundSelection
import ru.dikora.app.ui.screens.*
import ru.dikora.app.ui.theme.DalveterBackAction
import ru.dikora.app.ui.theme.DikoraAppearanceTheme

/** Next pilot only. Retains the V1 package and local stores without initializing unrelated modules. */
@Composable
internal fun ReleaseV102App(context: Context, store: LocalStore) {
    val appContext = context.applicationContext
    val repository = remember(appContext) {
        KnowledgeRepository(
            SharedPreferencesKnowledgeCatalogStorage(appContext),
            SharedPreferencesKnowledgePersonalStorage(appContext),
            AssetKnowledgeCatalogProvider(appContext),
        )
    }
    val settings = rememberReleaseV102SettingsState(appContext, store)
    var selectedGround by remember { mutableStateOf<V1MapGroundSelection?>(null) }
    DikoraAppearanceTheme(settings.darkTheme, settings.appearance) {
        ReleaseV102Shell(
            homeContent = { openPreparation -> ReleaseV2HomeScreen(onOpenPreparation = openPreparation) },
            mapContent = { openGrounds ->
                V1FieldMapScreen(selectedGround = selectedGround, onOpenGrounds = openGrounds)
            },
            groundsContent = { openMap ->
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        DalveterBackAction(label = "К карте", onClick = openMap)
                    }
                    Box(Modifier.fillMaxWidth().weight(1f)) {
                        ReleaseV1HuntingGroundsScreen(onOpenMap = { name, coordinates ->
                            selectedGround = V1MapGroundSelection(
                                name,
                                PlaceCoordinates(coordinates.latitude, coordinates.longitude),
                                coordinates.kind,
                            )
                            openMap()
                        })
                    }
                }
            },
            communityContent = { goHome -> ReleaseV102CommunityTab(repository, onBack = goHome) },
            referenceContent = { section ->
                when (section) {
                    ReleaseV102Reference.ANIMALS -> ReleaseV102SpeciesBrowser(
                        repository, ReleaseV1Tab.ANIMALS, settings.homeRegionId,
                    ) { article -> ReleaseV1HuntingRules(article, settings.homeRegionId) }
                    ReleaseV102Reference.FISH -> ReleaseV102SpeciesBrowser(
                        repository, ReleaseV1Tab.FISH, settings.homeRegionId,
                    ) { article -> ReleaseV1FishingRules(article, settings.homeRegionId) }
                    ReleaseV102Reference.GENERAL -> ReleaseV102GeneralReference()
                }
            },
            settingsContent = { ReleaseV102SettingsScreen(settings) },
            preparationContent = { close ->
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        DalveterBackAction(label = "На главную", onClick = close)
                    }
                    Box(Modifier.fillMaxWidth().weight(1f)) { ReleaseV1PreparationScreen() }
                }
            },
        )
    }
}
