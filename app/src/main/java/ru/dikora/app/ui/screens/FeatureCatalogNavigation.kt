package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import ru.dikora.app.ui.theme.DikoraModuleHeader
import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.R
import ru.dikora.app.ui.theme.DalveterAssetIcon

@Composable
internal fun HomeDrawerCatalogEntry(onClick: () -> Unit) {
    NavigationDrawerItem(
        label = { Text("Все разделы") },
        selected = false,
        icon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        onClick = onClick,
    )
}

@Composable
internal fun HomeDrawerAssistantEntry(onClick: () -> Unit) {
    NavigationDrawerItem(
        label = { Text("ИИ-помощник") },
        selected = false,
        icon = { DalveterAssetIcon(R.drawable.dv_tabler_book) },
        onClick = onClick,
    )
}

@Composable
internal fun FeatureCatalogChrome(onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize()) {
        DikoraModuleHeader(
            title = "Все возможности DALVETER",
            subtitle = "Единый каталог инструментов экосистемы",
            icon = Icons.Rounded.Search,
            onBack = onBack,
        )
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth()
                .verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter),
            content = content,
        )
    }
}
