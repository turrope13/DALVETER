package ru.dikora.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.grounds.HuntingGround
import ru.dikora.app.data.grounds.HuntingGroundCatalog
import ru.dikora.app.data.grounds.HuntingGroundCoordinates
import ru.dikora.app.data.grounds.HuntingGroundPrice
import ru.dikora.app.ui.theme.DalveterBackAction
import ru.dikora.app.ui.theme.DalveterEditorialCard
import ru.dikora.app.ui.theme.DalveterNoticeCard
import ru.dikora.app.ui.theme.DalveterRadius
import ru.dikora.app.ui.theme.DalveterSearchBar
import ru.dikora.app.ui.theme.DalveterSpacing
import ru.dikora.app.ui.theme.DalveterStatusChip
import ru.dikora.app.ui.theme.DalveterStroke
import ru.dikora.app.ui.theme.rememberDalveterSurfaces

/** Local operator directory; does not transmit searches or load any remote page on rendering. */
@Composable
internal fun ReleaseV1HuntingGroundsScreen(
    onOpenMap: ((String, HuntingGroundCoordinates) -> Unit)? = null,
) {
    val context = LocalContext.current.applicationContext
    val catalog = remember(context) { runCatching { HuntingGroundCatalog.load(context) }.getOrNull() }
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss
    var query by rememberSaveable { mutableStateOf("") }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = catalog?.entries?.firstOrNull { it.id == selectedId }
    BackHandler(enabled = selected != null) { selectedId = null }

    if (catalog == null) {
        DalveterNoticeCard(
            text = "Справочник угодий сейчас недоступен. Данные не удалось прочитать.",
            modifier = Modifier.padding(DalveterSpacing.lg),
        )
        return
    }
    if (selected != null) {
        GroundDetails(selected, onBack = { selectedId = null }, onOpenMap = onOpenMap)
        return
    }
    val matches = remember(catalog, query) { catalog.search(query) }
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = DalveterSpacing.screenHorizontal),
        verticalArrangement = Arrangement.spacedBy(DalveterSpacing.sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Угодья и хозяйства",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = tokens.ink,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            DalveterStatusChip(text = "${catalog.entries.size}")
        }
        Text(
            text = "Начальный каталог: ${catalog.entries.size} хозяйств. Не является полным реестром.",
            style = MaterialTheme.typography.bodySmall,
            color = tokens.mutedInk,
        )
        DalveterSearchBar(
            value = query,
            onValueChange = { query = it.take(100) },
            label = "Название или регион",
            modifier = Modifier.testTag("v1-grounds-search"),
        )
        if (matches.isEmpty()) {
            DalveterNoticeCard(
                text = "Нет совпадений в каталоге. Это не означает, что в регионе нет хозяйств.",
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(matches, key = { it.id }) { ground ->
                    DalveterEditorialCard(
                        modifier = Modifier.testTag("v1-ground-${ground.id}"),
                        elevated = true,
                        onClick = { selectedId = ground.id },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = ground.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.ink,
                                )
                                Text(
                                    text = ground.region,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.mutedInk,
                                )
                            }
                            if (LocalDensity.current.fontScale <= 1.3f) {
                                ReleaseV103Chevron()
                            }
                        }
                        val price = ground.prices.firstOrNull { it.qualifier != "HISTORICAL" }
                        HorizontalDivider(color = tokens.hairline, thickness = DalveterStroke.hairline)
                        if (price != null) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = priceText(price),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.ink,
                                )
                                Text(
                                    text = "${price.label} · уточнить условия у хозяйства",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.mutedInk,
                                )
                                Text(
                                    text = "Период: ${price.period} · проверено ${price.checkedAt}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.mutedInk,
                                    modifier = Modifier.testTag("v124-ground-preview-evidence-${ground.id}"),
                                )
                            }
                        } else {
                            Text(
                                text = "Актуальная цена не подтверждена · уточнить у хозяйства",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.mutedInk,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroundDetails(
    ground: HuntingGround,
    onBack: () -> Unit,
    onOpenMap: ((String, HuntingGroundCoordinates) -> Unit)?,
) {
    val uriHandler = LocalUriHandler.current
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss
    // The catalog already validates that every evidence URL belongs to sourceUrls.
    // Keep website first so its number agrees with the existing source ordering.
    val sources = listOf(ground.website) + ground.sourceUrls.filter { it != ground.website }
    fun sourceNumber(url: String): Int = sources.indexOf(url) + 1
    var linkFailed by remember { mutableStateOf(false) }
    fun openLink(url: String) {
        linkFailed = runCatching { uriHandler.openUri(url) }.isFailure
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = DalveterSpacing.screenHorizontal, vertical = DalveterSpacing.md),
        verticalArrangement = Arrangement.spacedBy(DalveterSpacing.sm),
    ) {
        DalveterBackAction(
            label = "Назад к списку",
            onClick = onBack,
            modifier = Modifier.testTag("v1-ground-back"),
        )

        DalveterEditorialCard(elevated = true) {
            Text(
                text = ground.name,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = tokens.ink,
                modifier = Modifier.semantics { heading() },
            )
            Text(ground.region, style = MaterialTheme.typography.titleMedium, color = tokens.accentText)
            Text(ground.locality, style = MaterialTheme.typography.bodyMedium, color = tokens.ink)
            Text(ground.operator, style = MaterialTheme.typography.bodySmall, color = tokens.mutedInk)
            DalveterStatusChip(text = "Проверено: ${ground.checkedAt}")
        }

        DalveterNoticeCard(
            text = "Данные опубликованы хозяйством. Статус угодий в государственном реестре не подтверждён. Перед выездом уточните разрешения, границы и условия.",
        )

        val point = ground.coordinates
        DalveterNoticeCard(
            text = if (point != null) {
                "Офис, не граница угодья. Координаты опубликованы в контактах хозяйства."
            } else {
                "Точные координаты не подтверждены. Уточните место у хозяйства."
            },
        )

        if (point != null) {
            Text(
                text = "Проверено ${point.checkedAt} · источник ${sourceNumber(point.sourceUrl)}",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.mutedInk,
                modifier = Modifier.testTag("v124-ground-office-evidence"),
            )
        }

        if (point != null && onOpenMap != null) {
            ReleaseV103PrimaryAction(
                label = "Показать офис на карте",
                onClick = { onOpenMap(ground.name, point) },
                modifier = Modifier.testTag("v1-ground-open-map"),
            )
        }

        DalveterEditorialCard(elevated = true) {
            Text("Ориентировочные цены", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = tokens.ink)
            Text(
                text = "Это не предложение о продаже и не окончательная стоимость. Возможны сборы, доплаты и изменение условий.",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.mutedInk,
            )
            if (ground.prices.isEmpty()) {
                Text("Цены не опубликованы.", style = MaterialTheme.typography.bodyMedium, color = tokens.mutedInk)
            } else {
                ground.prices.forEachIndexed { idx, price ->
                    if (idx > 0) HorizontalDivider(color = tokens.hairline)
                    Text(price.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = tokens.ink)
                    Text(priceText(price), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = tokens.accentText)
                    Text(
                        text = "${price.period} · проверено ${price.checkedAt} · источник ${sourceNumber(price.sourceUrl)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.mutedInk,
                        modifier = Modifier.testTag("v124-ground-price-evidence-$idx"),
                    )
                }
            }
        }

        DalveterEditorialCard(elevated = true) {
            Text("Контакты", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = tokens.ink)
            ground.contacts.forEachIndexed { index, contact ->
                SelectionContainer {
                    Text(
                        text = if (contact.kind == "phone") "Телефон: ${contact.value}" else "Электронная почта: ${contact.value}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.ink,
                    )
                }
                Text(
                    text = "Источник ${sourceNumber(contact.sourceUrl)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.mutedInk,
                    modifier = Modifier.testTag("v124-ground-contact-evidence-$index"),
                )
            }
        }

        DalveterEditorialCard {
            Text("Источники", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = tokens.ink)
            sources.forEachIndexed { index, url ->
                if (index == 0) {
                    Text("Источник 1: ${java.net.URI(url).host}", style = MaterialTheme.typography.bodySmall, color = tokens.mutedInk)
                }
                TextButton(
                    onClick = { openLink(url) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("v124-ground-source-${index + 1}"),
                ) {
                    if (index == 0) {
                        Text("Открыть сайт хозяйства", fontWeight = FontWeight.SemiBold)
                    } else {
                        Text("Источник ${index + 1}: ${java.net.URI(url).host}")
                    }
                }
            }
            if (linkFailed) {
                Text("Не удалось открыть источник. Проверьте браузер и подключение.", color = MaterialTheme.colorScheme.error)
            }
        }
        Spacer(Modifier.height(DalveterSpacing.md))
    }
}

private fun priceText(price: HuntingGroundPrice): String {
    val amount = price.amountRub.toString().reversed().chunked(3).joinToString(" ").reversed()
    val prefix = when (price.qualifier) {
        "FROM" -> "от "
        "HISTORICAL" -> "Архивная цена: "
        else -> ""
    }
    return "$prefix$amount ₽ / ${price.unit}"
}
