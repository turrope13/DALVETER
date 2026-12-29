package ru.dikora.app

import android.content.Context
import androidx.compose.runtime.*
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.appearance.AppearancePreferences
import ru.dikora.app.data.knowledge.AssetKnowledgeCatalogProvider
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.knowledge.SharedPreferencesKnowledgeCatalogStorage
import ru.dikora.app.data.knowledge.SharedPreferencesKnowledgePersonalStorage
import ru.dikora.app.ui.map.V1FieldMapScreen
import ru.dikora.app.ui.map.V1MapGroundSelection
import ru.dikora.app.ui.screens.*
import ru.dikora.app.ui.theme.DikoraAppearanceTheme

/** Separate first-release navigation: no full-shell modules are constructed here. */
@Composable
internal fun ReleaseV1App(context: Context, store: LocalStore) {
    val appContext = context.applicationContext
    val repository = remember(appContext) {
        KnowledgeRepository(
            SharedPreferencesKnowledgeCatalogStorage(appContext),
            SharedPreferencesKnowledgePersonalStorage(appContext),
            AssetKnowledgeCatalogProvider(appContext)
        )
    }
    val appearance = remember(appContext) { AppearancePreferences.readForRoot(appContext) }
    var selectedGround by remember { mutableStateOf<V1MapGroundSelection?>(null) }
    DikoraAppearanceTheme(store.isDarkTheme, appearance) {
        ReleaseV1Shell(
            repository = repository,
            mapContent = { openGrounds ->
                V1FieldMapScreen(selectedGround = selectedGround, onOpenGrounds = openGrounds)
            },
            groundsContent = { openMap ->
                ReleaseV1HuntingGroundsScreen(onOpenMap = { name, coordinates ->
                    selectedGround = V1MapGroundSelection(name,
                        PlaceCoordinates(coordinates.latitude, coordinates.longitude), coordinates.kind)
                    openMap()
                })
            },
            preparationContent = { ReleaseV1PreparationScreen() },
            animalRulesContent = { ReleaseV1HuntingRules(it) },
            fishRulesContent = { ReleaseV1FishingRules(it) },
        )
    }
}
