package ru.dikora.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.knowledge.KnowledgeArticle
import ru.dikora.app.data.knowledge.KnowledgeCategory
import ru.dikora.app.data.knowledge.KnowledgeEntry
import ru.dikora.app.data.knowledge.fallbackVisualAssetForCategory
import ru.dikora.app.data.knowledge.findLinkedTrackOrMammal
import ru.dikora.app.data.knowledge.findMushroomLookalikes
import ru.dikora.app.data.knowledge.birdPassportFor
import ru.dikora.app.data.knowledge.fishPassportFor
import ru.dikora.app.data.knowledge.arthropodPassportFor
import ru.dikora.app.data.knowledge.findReptileLookalikes
import ru.dikora.app.data.knowledge.plantPassportFor
import ru.dikora.app.data.knowledge.reptileAmphibianPassportFor
import ru.dikora.app.data.knowledge.fungiPassportFor
import ru.dikora.app.data.knowledge.mammalPassportFor
import ru.dikora.app.ui.theme.DikoraAssetImage
import ru.dikora.app.ui.theme.DikoraTokens

@Composable
internal fun KnowledgeCategoryVisualCover(article: KnowledgeArticle) {
    val asset = remember(article.category) { fallbackVisualAssetForCategory(article.category) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(148.dp)
            .clip(DikoraTokens.cardRadiusLarge)
    ) {
        DikoraAssetImage(
            assetPath = asset,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            maxEdge = 640
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.15f), Color.Black.copy(alpha = 0.72f))
                    )
                )
        )
        Column(
            modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                article.category.label,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.88f),
                fontWeight = FontWeight.SemiBold
            )
            Text(
                "Иллюстративная обложка раздела · фото вида в работе",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.72f)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun KnowledgeDomainPassportCard(
    article: KnowledgeArticle,
    allEntries: List<KnowledgeEntry>,
    onOpenEntry: (KnowledgeEntry) -> Unit,
    onCompareWith: ((KnowledgeEntry) -> Unit)?,
    onOpenSafety: () -> Unit
) {
    when (article.category) {
        KnowledgeCategory.FUNGI -> {
            val passport = remember(article) { fungiPassportFor(article) }
            val lookalikes = remember(article, allEntries) { findMushroomLookalikes(article, allEntries) }
            PassportFrame(title = "Полевой паспорт гриба") {
                passport.latinFallback?.let { latin ->
                    if (article.scientificName.isNullOrBlank()) {
                        Text(latin, style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PassportPill("Гименофор: ${passport.hymenophore}")
                    PassportPill("Среда: ${passport.treesAndHabitat}")
                    PassportPill("Срез: ${passport.cutReaction}")
                }
                if (lookalikes.isNotEmpty()) {
                    Text(
                        "С чем можно спутать (проверь отличия перед сбором)",
                        modifier = Modifier.padding(top = 6.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold
                    )
                    lookalikes.forEach { twin ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onOpenEntry(twin) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text(twin.article.title)
                            }
                            if (onCompareWith != null) {
                                FilledTonalButton(
                                    onClick = { onCompareWith(twin) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Сравнить")
                                }
                            }
                        }
                    }
                }
            }
        }
        KnowledgeCategory.FISH -> {
            val passport = remember(article) { fishPassportFor(article) }
            PassportFrame(title = "Полевой паспорт рыбы") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PassportPill("Питание: ${passport.diet}")
                    PassportPill("Водоём: ${passport.waterType}")
                    PassportPill("Горизонт: ${passport.depthLayer}")
                    PassportPill(if (passport.winterFishing) "Зимняя ловля: да" else "Сезон: открытая вода")
                }
                Text(
                    passport.spawningReminder,
                    modifier = Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        KnowledgeCategory.MAMMALS, KnowledgeCategory.TRACKS -> {
            val linked = remember(article, allEntries) { findLinkedTrackOrMammal(article, allEntries) }
            val passport = remember(article) { if (article.category == KnowledgeCategory.MAMMALS) mammalPassportFor(article) else null }
            if (passport == null && linked == null) return
            PassportFrame(title = if (article.category == KnowledgeCategory.MAMMALS) "Полевой паспорт животного" else "Связь с видом") {
                passport?.let { p ->
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        PassportPill("Активность: ${p.activityCycle}")
                        PassportPill("Зима: ${p.winterBehavior}")
                    }
                    p.encounterProtocol?.let { protocol ->
                        Surface(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(protocol, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                                OutlinedButton(
                                    onClick = onOpenSafety,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                ) {
                                    Text("Открыть памятку безопасности / 112")
                                }
                            }
                        }
                    }
                }
                linked?.let { other ->
                    FilledTonalButton(
                        onClick = { onOpenEntry(other) },
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp).heightIn(min = 48.dp)
                    ) {
                        Text(
                            if (article.category == KnowledgeCategory.MAMMALS) {
                                "Следы вида: ${other.article.title}"
                            } else {
                                "Карточка вида: ${other.article.title}"
                            }
                        )
                    }
                }
            }
        }
        KnowledgeCategory.BIRDS -> {
            val passport = remember(article) { birdPassportFor(article) }
            PassportFrame(title = "Полевой паспорт птицы") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PassportPill("Статус: ${passport.migration}")
                    PassportPill("Среда: ${passport.habitat}")
                    PassportPill("Питание: ${passport.diet}")
                }
            }
        }
        KnowledgeCategory.PLANTS -> {
            val passport = remember(article) { plantPassportFor(article) }
            PassportFrame(title = "Полевой паспорт растения") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PassportPill("Форма: ${passport.lifeForm}")
                    PassportPill("Среда: ${passport.habitat}")
                    if (passport.cautionFlag) PassportPill("Осторожность: возможна токсичность / ожог")
                }
            }
        }
        KnowledgeCategory.REPTILES, KnowledgeCategory.AMPHIBIANS -> {
            val passport = remember(article) { reptileAmphibianPassportFor(article) }
            val lookalikes = remember(article, allEntries) { findReptileLookalikes(article, allEntries) }
            PassportFrame(title = if (article.category == KnowledgeCategory.REPTILES) "Полевой паспорт рептилии" else "Полевой паспорт амфибии") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PassportPill(passport.riskLabel)
                    PassportPill("Среда: ${passport.habitat}")
                }
                passport.safetyProtocol?.let { protocol ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(protocol, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                            OutlinedButton(
                                onClick = onOpenSafety,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text("Открыть памятку безопасности / 112")
                            }
                        }
                    }
                }
                if (lookalikes.isNotEmpty()) {
                    Text(
                        "С чем можно спутать",
                        modifier = Modifier.padding(top = 4.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold
                    )
                    lookalikes.forEach { twin ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onOpenEntry(twin) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text(twin.article.title) }
                            if (onCompareWith != null) {
                                FilledTonalButton(
                                    onClick = { onCompareWith(twin) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) { Text("Сравнить") }
                            }
                        }
                    }
                }
            }
        }
        KnowledgeCategory.INSECTS, KnowledgeCategory.ARACHNIDS -> {
            val passport = remember(article) { arthropodPassportFor(article) }
            PassportFrame(title = if (article.category == KnowledgeCategory.ARACHNIDS) "Полевой паспорт паукообразного" else "Полевой паспорт насекомого") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PassportPill(passport.riskLabel)
                    PassportPill("Активность: ${passport.seasonPeak}")
                }
                Text(
                    passport.protectionTip,
                    modifier = Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        else -> Unit
    }
}

@Composable
private fun PassportFrame(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        shape = DikoraTokens.cardRadius,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun PassportPill(text: String) {
    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            fontWeight = FontWeight.Medium
        )
    }
}
