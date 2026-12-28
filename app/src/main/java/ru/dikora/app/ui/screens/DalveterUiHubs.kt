package ru.dikora.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backpack
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Constraints
import kotlin.math.ceil
import ru.dikora.app.R
import ru.dikora.app.ui.theme.DalveterAssetIcon
import ru.dikora.app.ui.theme.DalveterSwissTokens
import ru.dikora.app.ui.theme.DalveterVisualGrammar
import ru.dikora.app.ui.theme.LocalDalveterVisualGrammar
import ru.dikora.app.ui.theme.resolveDalveterSwissPresentation
import ru.dikora.app.ui.theme.dalveterSwissActionShape
import ru.dikora.app.ui.theme.dalveterSwissContrast
import ru.dikora.app.ui.theme.resolveDalveterV2ThemeArtwork
import ru.dikora.app.ui.theme.DalveterV2PresentationTokens
import ru.dikora.app.ui.theme.DalveterV2DecorativeMotif
import ru.dikora.app.ui.theme.dalveterV2PanelChrome
import ru.dikora.app.ui.theme.resolveDalveterV2Presentation
import ru.dikora.app.ui.theme.DikoraAssetImage
import ru.dikora.app.ui.theme.DalveterIconKey
import ru.dikora.app.ui.theme.DalveterStyledIcon
import ru.dikora.app.ui.theme.LocalAppearanceIconStyle
import ru.dikora.app.data.appearance.AppearanceIconStyle
import ru.dikora.app.data.appearance.AppearanceCardShape
import ru.dikora.app.data.appearance.AppearanceDensity
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.ui.theme.DalveterGlassChrome
import ru.dikora.app.ui.theme.DalveterGlassDepth
import ru.dikora.app.ui.theme.DalveterGlassFinish
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.dikoraTileColumns
import ru.dikora.app.ui.theme.isDalveterPremiumAppearance
import ru.dikora.app.ui.theme.dvTestTag

/** An actual destination supplied by the navigation owner; no synthetic status or unavailable action. */
data class DalveterHubAction(
    val label: String,
    val subtitle: String? = null,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

data class DalveterHubSection(
    val title: String,
    val actions: List<DalveterHubAction>,
)

/** Decoration belongs to a specific real direct-field action, not its filtered index or label. */
private data class FieldKitArtwork(val key: String, val assetPath: String)

/**
 * Common field hub layout. All text may wrap, the final unpaired action occupies the whole row,
 * and narrow/enlarged layouts use a single column. No data fetching or navigation state lives here.
 */
@Composable
fun DalveterHubScreen(
    title: String,
    subtitle: String? = null,
    sections: List<DalveterHubSection>,
    modifier: Modifier = Modifier,
    headerContent: (@Composable () -> Unit)? = null,
) = DalveterHubScreenLayout(title, subtitle, sections, modifier, headerContent = headerContent)

/** Presentation-only layout choices; retain the public generic hub API and all actual actions. */
@Composable
private fun DalveterHubScreenLayout(
    title: String,
    subtitle: String?,
    sections: List<DalveterHubSection>,
    modifier: Modifier = Modifier,
    primaryAction: DalveterHubAction? = null,
    fullWidthRows: Boolean = false,
    centerCardCopy: Boolean = false,
    v2Header: HubV2Header? = null,
    swissTokens: DalveterSwissTokens? = null,
    fieldKitArtwork: Map<DalveterHubAction, FieldKitArtwork> = emptyMap(),
    moreSectionArtUnfiltered: Boolean = false,
    headerContent: (@Composable () -> Unit)? = null,
) {
    if (swissTokens != null && v2Header != null) {
        SwissHubLayout(title, subtitle, sections, modifier, primaryAction, v2Header, swissTokens, fieldKitArtwork, moreSectionArtUnfiltered, headerContent)
        return
    }
    val fontScale = LocalDensity.current.fontScale
    val appearance = LocalDalveterAppearanceSettings.current
    val premium = isDalveterPremiumAppearance(appearance)
    val compact = appearance.density == AppearanceDensity.COMPACT
    val gridGap = if (compact) 6.dp else DikoraTokens.spaceSmall
    val sectionGap = if (premium) { if (compact) 14.dp else 18.dp } else { if (compact) 16.dp else 20.dp }
    val visibleSections = sections.filter { it.actions.isNotEmpty() }
    // Scope the shared V2 visual treatment to the three explicit hubs only.
    val v2Tokens = v2Header?.let { resolveDalveterV2Presentation(appearance, MaterialTheme.colorScheme) }
    // V2 active only. Old palettes/OFF retain their original presentation.
    val homeStyle = v2Tokens != null && v2Tokens.strength > 0f
    val centerCopyForHub = centerCardCopy || homeStyle

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                horizontal = DikoraTokens.pageGutter,
                vertical = if (compact) 12.dp else DikoraTokens.spaceMedium,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BoxWithConstraints(Modifier.widthIn(max = 760.dp).fillMaxWidth()) {
            val columns = dikoraTileColumns(
                widthDp = maxWidth.value,
                fontScale = fontScale,
                maximum = if (fontScale >= 1.3f) 1 else 2,
                minimumCellDp = 148f,
                gapDp = gridGap.value,
            )
            val density = LocalDensity.current
            val fullWidthPx = with(density) { maxWidth.roundToPx() }
            // Only active legacy V2 Tools: preserve narrow/enlarged and OFF cards exactly.
            val legacyArtwork = if (v2Header == HubV2Header.TOOLS && homeStyle && columns == 2 &&
                maxWidth.value >= 320f && fontScale.isFinite() && fontScale > 0f && fontScale <= 1.15f)
                fieldKitArtwork else emptyMap()
            val gapPx = with(density) { gridGap.roundToPx() }
            val tilePaddingPx = with(density) { (if (compact) 12.dp else 14.dp).roundToPx() }
            // Weight-based peer cells may differ by one raster pixel. Measure the
            // conservative narrower cell; the actual text still wraps to its own width.
            val peerWidthPx = ((fullWidthPx - gapPx * (columns - 1)) / columns).coerceAtLeast(1)
            val singleTextWidthPx = (fullWidthPx - 2 * tilePaddingPx).coerceAtLeast(1)
            val peerTextWidthPx = (peerWidthPx - 2 * tilePaddingPx).coerceAtLeast(1)
            val titleMeasurer = if (centerCopyForHub) rememberTextMeasurer() else null
            val centeredTitleStyle = hubTileTitleStyle(homeStyle).copy(textAlign = TextAlign.Center)
            // Only a configured full-width row becomes a list-style card. Narrow and
            // large-font layouts preserve the full-width text beneath the two anchors.
            val horizontalSingles = fullWidthRows && fontScale.isFinite() && fontScale > 0f && fontScale < 1.3f && maxWidth.value >= 280f
            // The horizontal row reserves both actual 44dp anchors and both actual gaps.
            // Use this narrower width for the same measured multiline text guarantees.
            val anchorPx = with(density) { 44.dp.roundToPx() }
            val horizontalGapPx = with(density) { DikoraTokens.spaceSmall.roundToPx() }
            val rowTextWidthPx = (singleTextWidthPx - 2 * anchorPx - 2 * horizontalGapPx).coerceAtLeast(1)
            // Preserve the full heading at 320 dp and doubled text without capping
            // system font scale. Longer arbitrary titles may still wrap naturally.
            val titleStyle = when {
                fontScale >= 1.3f && maxWidth.value < 320f -> MaterialTheme.typography.titleMedium
                fontScale >= 1.3f || maxWidth.value < 300f -> MaterialTheme.typography.titleLarge
                homeStyle -> MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, lineHeight = 28.sp,
                    letterSpacing = 0.sp)
                else -> MaterialTheme.typography.headlineSmall
            }
            // Capture the BoxWithConstraints receiver before entering ColumnScope.
            val headerWideEnough = maxWidth.value >= 340f
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(sectionGap),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceTight)) {
                    val showHeaderArt = v2Header != null && v2Tokens != null && v2Tokens.strength > 0f &&
                        fontScale.isFinite() && fontScale > 0f && fontScale < 1.3f && headerWideEnough
                    if (showHeaderArt) {
                        // Only the title row reserves a tiny illustrated edge. The explanatory
                        // text keeps its original full width; large text never loses width.
                        val headerArt = requireNotNull(v2Header)
                        val artWidth = 64.dp + 12.dp + DikoraTokens.spaceSmall
                        val headingWidth = (fullWidthPx - with(density) { artWidth.roundToPx() }).coerceAtLeast(1)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)) {
                            DalveterHubCompleteText(
                                text = title,
                                modifier = Modifier.weight(1f).semantics { heading() },
                                style = titleStyle.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground,
                                widthPx = headingWidth,
                            )
                            HubV2DecorativeEdge(headerArt)
                        }
                    } else {
                        DalveterHubCompleteText(
                            text = title,
                            modifier = Modifier.semantics { heading() },
                            style = titleStyle.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                            widthPx = fullWidthPx,
                        )
                    }
                    subtitle?.takeIf { it.isNotBlank() }?.let {
                        DalveterHubCompleteText(
                            text = it,
                            style = if (homeStyle) hubHomeBodyStyle()
                                else if (premium) hubCompactBodyStyle() else MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            widthPx = fullWidthPx,
                        )
                    }
                }

                headerContent?.invoke()

                // Caption starts at the first decorated section; map/offline cards above it
                // retain the same positions and their original content.
                val firstLegacyArtSection = visibleSections.indexOfFirst { section ->
                    section.actions.any { legacyArtwork.containsKey(it) }
                }
                visibleSections.forEachIndexed { sectionIndex, section ->
                    Column(verticalArrangement = Arrangement.spacedBy(gridGap)) {
                        if (sectionIndex == firstLegacyArtSection) {
                            DalveterHubCompleteText(
                                text = "Иллюстрации · не текущие условия",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                widthPx = fullWidthPx,
                                modifier = Modifier.dvTestTag("tools-legacy-photo-caption"),
                            )
                        }
                        if (section.title.isNotBlank()) {
                            DalveterHubCompleteText(
                                text = section.title,
                                modifier = Modifier.semantics { heading() },
                                style = if (homeStyle) MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold, letterSpacing = 0.sp)
                                    else MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground,
                                widthPx = fullWidthPx,
                            )
                        }
                        section.actions.chunked(columns).forEachIndexed { rowIndex, row ->
                            val firstIndex = rowIndex * columns
                            if (row.size == 1) {
                                DalveterHubTile(
                                    action = row.single(),
                                    tag = "dalveter-hub-section-$sectionIndex-action-$firstIndex",
                                    modifier = Modifier.fillMaxWidth(),
                                    textWidthPx = if (horizontalSingles) rowTextWidthPx else singleTextWidthPx,
                                    primary = row.single() === primaryAction,
                                    horizontal = horizontalSingles,
                                    centerCopy = centerCopyForHub,
                                    v2Tokens = v2Tokens,
                                    artwork = legacyArtwork[row.single()],
                                )
                            } else {
                                // Reserve the taller actual title before laying out either subtitle.
                                // Only Tools/More opt in; generic/Outing retain their existing typography.
                                val peerTitleHeightPx = titleMeasurer?.let { measurer ->
                                    row.maxOf { action -> hubMeasuredTextHeightPx(measurer, action.label,
                                        centeredTitleStyle, peerTextWidthPx) }
                                } ?: 0
                                // The tallest wrapped tile determines the row height; neither text
                                // clipping nor a fixed number of lines is used to align the cards.
                                Row(
                                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                                    horizontalArrangement = Arrangement.spacedBy(gridGap),
                                ) {
                                    row.forEachIndexed { columnIndex, action ->
                                        DalveterHubTile(
                                            action = action,
                                            tag = "dalveter-hub-section-$sectionIndex-action-" + (firstIndex + columnIndex),
                                            modifier = Modifier.weight(1f).fillMaxHeight(),
                                            textWidthPx = peerTextWidthPx,
                                            primary = action === primaryAction,
                                            centerCopy = centerCopyForHub,
                                            peerTitleHeightPx = peerTitleHeightPx,
                                            v2Tokens = v2Tokens,
                                            artwork = legacyArtwork[action],
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Explicit Swiss presentation only. The caller owns the persisted selection and actual callbacks. */
@Composable
private fun SwissHubLayout(
    title: String, subtitle: String?, sections: List<DalveterHubSection>, modifier: Modifier,
    primaryAction: DalveterHubAction?, header: HubV2Header, swiss: DalveterSwissTokens,
    fieldKitArtwork: Map<DalveterHubAction, FieldKitArtwork>,
    moreSectionArtUnfiltered: Boolean,
    headerContent: (@Composable () -> Unit)?,
) {
    val density = LocalDensity.current
    val font = density.fontScale
    val config = LocalConfiguration.current
    val appearance = LocalDalveterAppearanceSettings.current
        val measurer = rememberTextMeasurer()
    Column(modifier.fillMaxSize().background(swiss.canvas).verticalScroll(rememberScrollState())
        .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        BoxWithConstraints(Modifier.widthIn(max = 760.dp).fillMaxWidth()) {
            val pageWidth = (maxWidth - 36.dp).coerceAtLeast(1.dp)
            val widthPx = with(density) { pageWidth.roundToPx() }
            val gap = 8.dp
            val columns = if (header != HubV2Header.TOOLS) 1 else dikoraTileColumns(
                widthDp = pageWidth.value, fontScale = font, maximum = if (font >= 1.3f) 1 else 2,
                minimumCellDp = 148f, gapDp = gap.value)
            val titleStyle = MaterialTheme.typography.titleLarge.copy(fontSize = if (font >= 1.3f) 22.sp else 31.sp,
                lineHeight = if (font >= 1.3f) 28.sp else 36.sp, fontWeight = FontWeight(780), letterSpacing = if (font >= 1.3f) 0.sp else (-1.2).sp)
            val bodyStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp, lineHeight = 16.sp,
                letterSpacing = 0.sp)
            // Six original authored atlas textures, one passive band per complete More
            // section. Never depict current conditions or personal data. Other grammar,
            // filtered results, compact and enlarged layouts retain their exact prior rows.
            val moreArtEligible = header == HubV2Header.MORE && moreSectionArtUnfiltered &&
                appearance.basePalette == AppearanceBasePalette.SWISS &&
                appearance.accentHex == null && appearance.navigationAccentHex == null &&
                appearance.density == AppearanceDensity.COMFORTABLE &&
                swiss.canvas == Color.White && swiss.panel.alpha == 1f && swiss.mutedInk.alpha == 1f &&
                dalveterSwissContrast(swiss.mutedInk, swiss.canvas) >= 4.5f &&
                dalveterSwissContrast(swiss.mutedInk, swiss.panel) >= 4.5f &&
                pageWidth >= 354.dp && config.screenWidthDp >= 390 && config.screenHeightDp >= 844 &&
                font.isFinite() && font > 0f && font <= 1.15f &&
                sections.map { it.title to it.actions.size } == listOf(
                    "Виды активности" to 1, "Знания и поиск" to 2, "Сообщество" to 1,
                    "Профиль" to 1, "Данные и офлайн" to 2, "Настройки" to 1)
            val moreArt = if (moreArtEligible) mapOf(
                "Виды активности" to FieldKitArtwork("activities", "images/dalveter/themes-v2/stone.webp"),
                "Знания и поиск" to FieldKitArtwork("knowledge", "images/dalveter/themes-v2/taiga.webp"),
                "Сообщество" to FieldKitArtwork("community", "images/dalveter/themes-v2/wood.webp"),
                "Профиль" to FieldKitArtwork("profile", "images/dalveter/themes-v2/marble.webp"),
                "Данные и офлайн" to FieldKitArtwork("data", "images/dalveter/themes-v2/graphite.webp"),
                "Настройки" to FieldKitArtwork("settings", "images/dalveter/themes-v2/aurora.webp"),
            ) else emptyMap()
            Column(Modifier.fillMaxWidth().dvTestTag("${header.rootTag}-swiss"),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.padding(horizontal = 18.dp)) {
                        SwissHubMasthead(header.rootTag, swiss, pageWidth.value, font)
                        DalveterHubCompleteText(title, titleStyle, swiss.ink, widthPx, Modifier.semantics { heading() })
                        subtitle?.takeIf { it.isNotBlank() }?.let {
                            DalveterHubCompleteText(it, bodyStyle, swiss.mutedInk, widthPx)
                        }
                    }
                    // Selected theme artwork is an independent opaque decorative band; Tools has no photo.
                    // Canonical uses exact approved trip and lake images; other V2 themes use their atlas. Never a real route/weather claim.
                    val canonical = appearance.basePalette == AppearanceBasePalette.SWISS
                    // Canonical Swiss photography is part of the layout, not glass or motion.
                    // Older seven V2 palette decorations still honor the existing OFF/zero policy.
                    val artAllowed = (canonical || (appearance.glassMode != AppearanceGlassMode.OFF && appearance.glassIntensity > 0)) &&
                        config.screenWidthDp >= 360 && config.screenHeightDp >= 640 && font.isFinite() && font > 0f && font <= 1.15f
                    val artPath = if (!artAllowed || header == HubV2Header.TOOLS) null else if (canonical) {
                        if (header == HubV2Header.OUTING) "images/planner_hero.jpg" else "images/dalveter/themes-v2/lake.webp"
                    } else resolveDalveterV2ThemeArtwork(appearance,config.screenWidthDp,config.screenHeightDp,font)
                    if (artPath != null) {
                        DikoraAssetImage(assetPath = artPath, contentDescription = null,
                            modifier = Modifier.fillMaxWidth().height(if (header == HubV2Header.OUTING) 160.dp else 130.dp).background(swiss.panel)
                                .dvTestTag("${header.rootTag}-swiss-photo"),
                            contentScale = ContentScale.Crop, shape = RectangleShape,
                            maxEdge = if (canonical && header == HubV2Header.OUTING) 780 else 384)
                    }
                    headerContent?.let { Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) { it() } }
                }
                sections.filter { it.actions.isNotEmpty() }.forEachIndexed { sectionIndex, section ->
                    Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(if (header == HubV2Header.TOOLS) gap else 0.dp)) {
                        val headingStyle = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight(780), letterSpacing = 0.8.sp)
                        val caption = "Иллюстрации · не текущие условия"
                        val captionStyle = bodyStyle.copy(fontSize = 11.sp, lineHeight = 15.sp)
                        // Light, dark and custom Swiss use the same measured direct-kit geometry.
                        // Keep art opaque and the shared caption readable on the resolved canvas;
                        // filtering, large type and other hubs retain their existing layouts.
                        val kitEligible = header == HubV2Header.TOOLS && columns == 2 &&
                            appearance.basePalette == AppearanceBasePalette.SWISS &&
                            swiss.canvas.alpha == 1f && swiss.panel.alpha == 1f && swiss.mutedInk.alpha == 1f &&
                            dalveterSwissContrast(swiss.mutedInk, swiss.canvas) >= 4.5f &&
                            dalveterSwissContrast(swiss.mutedInk, swiss.panel) >= 4.5f &&
                            pageWidth >= 354.dp && config.screenHeightDp >= 844 &&
                            font.isFinite() && font > 0f && font <= 1.15f &&
                            section.actions.size == 8 && section.actions.all { fieldKitArtwork.containsKey(it) }
                        val captionMeasure = if (kitEligible) measurer.measure(AnnotatedString(caption), style = captionStyle,
                            constraints = Constraints(maxWidth = widthPx)) else null
                        val captionWidth = (captionMeasure?.size?.width ?: 0) + 2
                        val headingWidth = widthPx - captionWidth - with(density) { gap.roundToPx() }
                        val headingMeasure = if (kitEligible && headingWidth > 0) measurer.measure(AnnotatedString(section.title),
                            style = headingStyle, constraints = Constraints(maxWidth = headingWidth)) else null
                        val showInsets = kitEligible &&
                            captionMeasure?.let { it.lineCount == 1 && !it.didOverflowWidth && !it.didOverflowHeight } == true &&
                            headingMeasure?.let { it.lineCount == 1 && !it.didOverflowWidth && !it.didOverflowHeight } == true
                        if (section.title.isNotBlank()) {
                            if (showInsets) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(gap)) {
                                    DalveterHubCompleteText(section.title, headingStyle, swiss.accentText,
                                        headingWidth, Modifier.weight(1f).semantics { heading() })
                                    DalveterHubCompleteText(caption, captionStyle, swiss.mutedInk, captionWidth,
                                        Modifier.width(with(density) { captionWidth.toDp() }).dvTestTag("tools-fieldkit-photo-caption"))
                                }
                            } else DalveterHubCompleteText(section.title, headingStyle, swiss.accentText,
                                widthPx, Modifier.semantics { heading() })
                        }
                        section.actions.chunked(columns).forEachIndexed { rowIndex, row ->
                            val base = rowIndex * columns
                            val peerWidthPx = if (row.size == 1) widthPx else
                                (widthPx - with(density) { gap.roundToPx() }) / 2
                            val horizontal = row.size == 1 && font < 1.3f && pageWidth.value >= 280f
                            val textWidthPx = (peerWidthPx - with(density) {
                                (if (horizontal) 100.dp else 12.dp).roundToPx() }).coerceAtLeast(1)
                            val itemStyle = MaterialTheme.typography.titleMedium.copy(fontSize = if (header == HubV2Header.TOOLS) 15.sp else 16.sp,
                                lineHeight = 22.sp, fontWeight = if(header == HubV2Header.TOOLS) FontWeight.Bold else FontWeight(690), letterSpacing = 0.sp)
                            val peerTitleHeightPx = if (row.size == 1) 0 else row.maxOf {
                                hubMeasuredTextHeightPx(measurer, it.label, itemStyle, textWidthPx)
                            }
                            if (row.size == 1) SwissHubActionRow(row.single(), "dalveter-hub-section-$sectionIndex-action-$base",
                                Modifier.fillMaxWidth(), row.single() === primaryAction, horizontal, textWidthPx,
                                peerTitleHeightPx, itemStyle, bodyStyle.copy(fontSize=11.sp,lineHeight=15.sp), swiss, pageWidth.value, font,
                                if (header == HubV2Header.OUTING) 66.dp else if (header == HubV2Header.MORE) 61.dp else 119.dp)
                            else Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(gap)) {
                                row.forEachIndexed { index, action ->
                                    SwissHubActionRow(action, "dalveter-hub-section-$sectionIndex-action-${base + index}",
                                        Modifier.weight(1f).fillMaxHeight(), action === primaryAction, false,
                                        textWidthPx, peerTitleHeightPx, itemStyle, bodyStyle.copy(fontSize=11.sp,lineHeight=15.sp), swiss, pageWidth.value, font,
                                        if (header == HubV2Header.OUTING) 66.dp else if (header == HubV2Header.MORE) 61.dp else 119.dp,
                                        artwork = if (showInsets) fieldKitArtwork[action] else null)
                                }
                            }
                        }
                        moreArt[section.title]?.let { artwork ->
                            // Sibling of the original action rows: no click or image overlay.
                            if (sectionIndex == 0) DalveterHubCompleteText(
                                "Иллюстрации · не текущие условия", captionStyle, swiss.mutedInk,
                                widthPx, Modifier.dvTestTag("more-section-photo-caption"))
                            DikoraAssetImage(assetPath = artwork.assetPath, contentDescription = null,
                                modifier = Modifier.fillMaxWidth().height(72.dp).background(swiss.panel)
                                    .dvTestTag("more-section-photo-${artwork.key}"),
                                contentScale = ContentScale.Crop, shape = RectangleShape, maxEdge = 384)
                        }
                    }
                }
            }
        }
    }
}

/** Passive editorial masthead: there is no menu action on the hub model. */
@Composable
internal fun SwissHubMasthead(tag: String, swiss: DalveterSwissTokens, widthDp: Float, font: Float) {
    val compact = widthDp < 320f || !font.isFinite() || font > 1.15f
    Column(Modifier.fillMaxWidth().dvTestTag("$tag-swiss-masthead")) {
        if (compact) {
            Text("DALVETER", Modifier.fillMaxWidth().dvTestTag("$tag-swiss-wordmark"),
                color = swiss.ink, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Black)
        } else {
            Row(Modifier.fillMaxWidth().heightIn(min = 40.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("DALVETER", Modifier.dvTestTag("$tag-swiss-wordmark"), color = swiss.ink,
                    fontSize = 31.sp, lineHeight = 36.sp, fontWeight = FontWeight.Black)
                Canvas(Modifier.size(37.dp, 27.dp).dvTestTag("$tag-swiss-mark")) {
                    val mountain = Path().apply {
                        moveTo(0f, size.height); lineTo(size.width*.25f, size.height*.33f)
                        lineTo(size.width*.39f, size.height*.55f); lineTo(size.width*.59f, 0f)
                        lineTo(size.width, size.height); lineTo(size.width*.71f, size.height)
                        lineTo(size.width*.49f, size.height*.45f); lineTo(size.width*.36f, size.height*.68f)
                        lineTo(size.width*.26f, size.height*.49f); lineTo(size.width*.13f, size.height); close()
                    }
                    drawPath(mountain, swiss.accent)
                }
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(27.dp, 4.dp).background(swiss.accent).dvTestTag("$tag-swiss-dash"))
            }
        }
        Text("АУТДОР / ПУТЕШЕСТВИЯ", color = swiss.ink,
            fontSize = 10.sp, lineHeight = 15.sp, letterSpacing = 0.6.sp)
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(swiss.hairline)
            .dvTestTag("$tag-swiss-masthead-rule"))
    }
}

@Composable
private fun SwissHubActionRow(action: DalveterHubAction, tag: String, modifier: Modifier,
    primary: Boolean, horizontal: Boolean, textWidthPx: Int, peerTitleHeightPx: Int,
    itemStyle: TextStyle, bodyStyle: TextStyle, swiss: DalveterSwissTokens,
    widthDp: Float, font: Float, minFace: androidx.compose.ui.unit.Dp,
    artwork: FieldKitArtwork? = null) {
    val fill = if (primary) swiss.actionFill else swiss.panel
    val ink = if (primary) swiss.actionInk else swiss.ink
    val detail = if (primary) swiss.actionInk else swiss.mutedInk
    val glyph = if (primary) swiss.actionInk else swiss.iconInk
    val arrowInk = if (primary) swiss.actionInk else swiss.accentText
    val shape = if (primary) dalveterSwissActionShape(widthDp, font) else RectangleShape
    val icon: @Composable () -> Unit = {
        Box(Modifier.size(32.dp).dvTestTag("$tag-icon"), contentAlignment = Alignment.Center) {
            val asset = dalveterHubIconResource(action.icon)
            val key = dalveterHubIconKey(action.icon)
            if (key != null && LocalAppearanceIconStyle.current == AppearanceIconStyle.ROUNDED)
                DalveterStyledIcon(key = key, modifier = Modifier.size(if (horizontal) 26.dp else 31.dp), tint = glyph)
            else if(asset != null) DalveterAssetIcon(resource = asset, modifier = Modifier.size(if (horizontal) 26.dp else 31.dp), tint = glyph)
            else Icon(action.icon, contentDescription = null, modifier = Modifier.size(if (horizontal) 26.dp else 31.dp), tint = glyph)
        }
    }
    val direction: @Composable () -> Unit = {
        Box(Modifier.size(32.dp).dvTestTag("$tag-arrow"), contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(if (primary) 24.dp else 21.dp), tint = arrowInk)
        }
    }
    val copy: @Composable (Modifier) -> Unit = { m ->
        Column(m, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            DalveterHubCompleteText(action.label, if (primary) itemStyle.copy(fontSize=20.sp,lineHeight=26.sp,fontWeight=FontWeight(750)) else itemStyle, ink, textWidthPx,
                minimumContentHeightPx = peerTitleHeightPx)
            action.subtitle?.takeIf { it.isNotBlank() }?.let { DalveterHubCompleteText(it, bodyStyle, detail, textWidthPx) }
        }
    }
    Column(modifier.dvTestTag(tag).heightIn(min = maxOf(48.dp, if(primary) 53.dp else minFace)).clip(shape).background(fill)
        .clickable(role = Role.Button, onClick = action.onClick)) {
        if (!primary) Box(Modifier.fillMaxWidth().height(1.dp).background(swiss.hairline))
        if (horizontal) Row(Modifier.fillMaxWidth().padding(start=6.dp, end=14.dp, top=6.dp, bottom=6.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            icon(); copy(Modifier.weight(1f)); direction()
        } else Column(Modifier.fillMaxWidth().then(if (artwork == null) Modifier.padding(6.dp)
            else Modifier.padding(start = 6.dp, end = 6.dp, top = 2.dp, bottom = 6.dp)),
            verticalArrangement = Arrangement.spacedBy(if (artwork == null) 4.dp else 2.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                icon()
                if (artwork != null) DikoraAssetImage(
                    assetPath = artwork.assetPath, contentDescription = null,
                    modifier = Modifier.size(80.dp, 38.dp).background(swiss.panel)
                        .dvTestTag("tools-fieldkit-photo-${artwork.key}"),
                    contentScale = ContentScale.Crop, shape = RectangleShape, maxEdge = 384,
                )
                direction()
            }
            copy(Modifier.fillMaxWidth())
        }
    }
}

/**
 * Tiny original generated decorative crops from the owner's previously approved
 * «Главная и навигация» board (assets/images/dalveter/README.md).
 * Their fixed size respects the original ~65×36 px, and they are never meant to
 * identify a location, time, season, weather or species. No data binding.
 */
private enum class HubV2Header(val rootTag: String, val asset: String) {
    OUTING("dalveter-hub-outing", "images/dalveter/season_spring.webp"),
    TOOLS("dalveter-hub-tools", "images/dalveter/season_summer.webp"),
    MORE("dalveter-hub-more", "images/dalveter/season_autumn.webp"),
}

@Composable
private fun HubV2DecorativeEdge(header: HubV2Header) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        DikoraAssetImage(
            assetPath = header.asset,
            contentDescription = null,
            modifier = Modifier.size(64.dp, 36.dp).dvTestTag("${header.rootTag}-v2-art"),
            // Match the source illustration's near-exact aspect ratio, retaining
            // all original pixels without magnifying subjective texture.
            contentScale = ContentScale.FillBounds,
            shape = RoundedCornerShape(8.dp),
            maxEdge = 128,
        )
        DalveterV2DecorativeMotif(
            modifier = Modifier.width(12.dp).height(36.dp).dvTestTag("${header.rootTag}-v2-motif"),
        )
    }
}

@Composable
private fun DalveterHubTile(
    action: DalveterHubAction,
    tag: String,
    textWidthPx: Int,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    horizontal: Boolean = false,
    centerCopy: Boolean = false,
    peerTitleHeightPx: Int = 0,
    v2Tokens: DalveterV2PresentationTokens? = null,
    artwork: FieldKitArtwork? = null,
) {
    val colors = MaterialTheme.colorScheme
    val appearance = LocalDalveterAppearanceSettings.current
    val compact = appearance.density == AppearanceDensity.COMPACT
    val premium = isDalveterPremiumAppearance(appearance)
    val homeStyle = v2Tokens != null && v2Tokens.strength > 0f
    // Reuse the exact already approved Home resolver. Do not fork palette or
    // text colors; the active theme supplies authoritative semantic roles.
    val homeChrome = remember(colors, appearance.glassMode, appearance.glassIntensity, homeStyle) {
        if (homeStyle) homeDashboardChromeTokens(colors, appearance.glassMode, appearance.glassIntensity) else null
    }
    val shape = if (homeStyle) RoundedCornerShape(
        if (appearance.cardShape == AppearanceCardShape.ROUNDED) 32.dp else 26.dp)
        else if (appearance.cardShape == AppearanceCardShape.ROUNDED) RoundedCornerShape(24.dp)
        else if (premium) RoundedCornerShape(20.dp) else DikoraTokens.tileRadius
    val badgeFinish = when (appearance.glassMode) {
        AppearanceGlassMode.OFF -> DalveterGlassFinish.OFF
        AppearanceGlassMode.FROST -> DalveterGlassFinish.FROST
        AppearanceGlassMode.CLEAR -> DalveterGlassFinish.CLEAR
    }
    val badgeIntensity = appearance.glassIntensity.coerceIn(0, 100)
    val badgeShape = if (homeStyle) RoundedCornerShape(
        if (appearance.cardShape == AppearanceCardShape.ROUNDED) 15.dp else 13.dp) else CircleShape
    val badgeShadow = if (homeStyle || badgeFinish == DalveterGlassFinish.OFF || badgeIntensity == 0)
        Modifier.shadow(1.dp, badgeShape, clip = false) else Modifier
    val titleColor = if (primary) colors.onPrimary else colors.onSurface
    val subtitleColor = if (primary) colors.onPrimary else colors.onSurfaceVariant
    // The approved soft surface treatment uses actual theme roles, not a hardcoded
    // palette: a bright upper face in light mode, a lifted dark upper face in dark mode.
    // Keep the primary action completely opaque and the contrast-tested text unchanged.
    val dark = colors.background.luminance() < 0.5f
    val top = if (dark) {
        // Some premium dark palettes intentionally alias High to Surface. Choose
        // their next existing opaque tonal role to avoid a flat, indistinct card.
        if (premium && colors.surfaceContainerHigh == colors.surface) colors.surfaceContainerHighest
        else colors.surfaceContainerHigh
    } else colors.surface
    val bottom = if (dark) colors.surface else colors.surfaceContainerLow
    val rim = if (premium) colors.outlineVariant.copy(alpha = if (dark) 0.30f else 0.14f) else colors.outlineVariant
    val fill = if (primary) Modifier.background(colors.primary) else if (premium) Modifier.background(Brush.verticalGradient(
        0f to top,
        1f to bottom,
    )) else Modifier.background(Brush.verticalGradient(
        0f to colors.surfaceContainerHigh,
        0.34f to colors.surface,
        1f to colors.surfaceContainerLow,
    ))
    val badge: @Composable () -> Unit = {
        // The shared opaque glass fallback is confined to this decorative badge,
        // never applied to text, the navigation target, or the map surface.
        DalveterGlassChrome(
            modifier = Modifier.size(44.dp).dvTestTag("$tag-icon").then(badgeShadow),
            shape = badgeShape,
            containerColor = colors.primaryContainer,
            contentColor = colors.onPrimaryContainer,
            outlineColor = colors.primary.copy(alpha = 0.20f),
            depth = DalveterGlassDepth.BADGE,
            backdropColor = if (primary) colors.primary else colors.surfaceContainerHigh,
            glassMode = badgeFinish,
            intensity = badgeIntensity,
            softDecorativeRim = premium,
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val asset = dalveterHubIconResource(action.icon)
                val key = dalveterHubIconKey(action.icon)
                // The default keeps each pre-existing asset ID exactly, including Tabler's
                // canonical filenames rather than the navigation aliases. Only known keys vary.
                if (key != null && LocalAppearanceIconStyle.current == AppearanceIconStyle.ROUNDED) {
                    DalveterStyledIcon(
                        key = key,
                        modifier = Modifier.size(26.dp),
                        tint = colors.onPrimaryContainer,
                    )
                } else if (asset != null) {
                    DalveterAssetIcon(
                        resource = asset,
                        modifier = Modifier.size(26.dp),
                        tint = colors.onPrimaryContainer,
                    )
                } else {
                    Icon(
                        imageVector = action.icon,
                        contentDescription = null,
                        modifier = Modifier.size(26.dp),
                        tint = colors.onPrimaryContainer,
                    )
                }
            }
        }
    }
    val direction: @Composable () -> Unit = {
        // Equal 44dp visual anchors keep the icon and direction affordance aligned.
        // Use the glass treatment only on the exactly known opaque primary fill.
        Box(Modifier.size(44.dp).dvTestTag("$tag-arrow"), contentAlignment = Alignment.Center) {
            if (premium && !primary) {
                // Match the Home's tonal action container without turning the
                // decorative arrow into a second click target.
                val arrowSurface = if (homeStyle) colors.primaryContainer else colors.surface
                val arrowInk = if (homeStyle) colors.onPrimaryContainer else subtitleColor
                Box(Modifier.size(ru.dikora.app.ui.theme.DikoraForwardChevronBadgeSize)
                    .background(arrowSurface, CircleShape), contentAlignment = Alignment.Center) {
                    ru.dikora.app.ui.theme.DikoraForwardChevron(tint = arrowInk, backdropColor = arrowSurface)
                }
            } else ru.dikora.app.ui.theme.DikoraForwardChevron(
                tint = subtitleColor, backdropColor = if (primary) colors.primary else null,
            )
        }
    }
    val baseTitleStyle = hubTileTitleStyle(homeStyle)
    val baseSubtitleStyle = if (homeStyle) hubHomeBodyStyle()
        else if (premium) hubCompactBodyStyle() else MaterialTheme.typography.bodyMedium
    val titleStyle = if (centerCopy) baseTitleStyle.copy(textAlign = TextAlign.Center) else baseTitleStyle
    val subtitleStyle = if (centerCopy) baseSubtitleStyle.copy(textAlign = TextAlign.Center) else baseSubtitleStyle
    val copy: @Composable (Modifier) -> Unit = { copyModifier ->
        Column(modifier = copyModifier, verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceTight)) {
            DalveterHubCompleteText(
                text = action.label,
                style = titleStyle,
                color = titleColor,
                widthPx = textWidthPx,
                minimumContentHeightPx = peerTitleHeightPx,
            )
            action.subtitle?.takeIf { it.isNotBlank() }?.let {
                DalveterHubCompleteText(
                    text = it,
                    style = subtitleStyle,
                    color = subtitleColor,
                    widthPx = textWidthPx,
                )
            }
        }
    }
    Column(
        modifier = modifier.dvTestTag(tag)
            .heightIn(min = DikoraTokens.touchTarget)
            .shadow(if (homeStyle) 4.dp else if (premium) 3.dp else 2.dp, shape = shape, clip = false)
            .clip(shape)
            .then(when {
                // Exact Home three-stop fill and soft dual rim, not speculative
                // transparency or copied screenshot. Primary action stays opaque.
                !primary && homeChrome != null -> Modifier.background(Brush.verticalGradient(
                    0f to homeChrome.top, 0.34f to homeChrome.center, 1f to homeChrome.bottom))
                    .border(1.dp, Brush.verticalGradient(listOf(homeChrome.rimTop, homeChrome.rimCenter, homeChrome.rimBottom)), shape)
                !primary && v2Tokens != null -> Modifier.dalveterV2PanelChrome(v2Tokens, shape)
                else -> fill.border(1.dp, if (primary) colors.primary else rim, shape)
            })
            .clickable(role = Role.Button, onClick = action.onClick)
            .padding(horizontal = if (compact) 12.dp else 14.dp, vertical = if (compact) 10.dp else 12.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else DikoraTokens.spaceSmall),
    ) {
        if (horizontal) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)) {
                badge()
                copy(Modifier.weight(1f))
                direction()
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                badge()
                direction()
            }
            // Separate opaque crop, not a clickable child and never behind text.
            if (artwork != null) DikoraAssetImage(
                assetPath = artwork.assetPath,
                contentDescription = null,
                modifier = Modifier.fillMaxWidth().height(72.dp).background(colors.surface)
                    .dvTestTag("tools-legacy-photo-${artwork.key}"),
                contentScale = ContentScale.Crop,
                shape = RectangleShape,
                maxEdge = 384,
            )
            copy(Modifier)
        }
    }
}


/** Active V2 hubs inherit Home's zero-tracking family and medium subtitle.
 * Pair cards use a proportionate 18sp title rather than a full-width 22sp Home heading.
 * The same style is used in the existing measured peer title reserve. */
@Composable
private fun hubTileTitleStyle(homeStyle: Boolean): TextStyle =
    if (homeStyle) MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, lineHeight = 24.sp,
        letterSpacing = 0.sp, fontWeight = FontWeight.SemiBold)
    else MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)

@Composable
private fun hubHomeBodyStyle(): TextStyle = MaterialTheme.typography.bodySmall.copy(
    fontSize = 13.sp, lineHeight = 17.sp, letterSpacing = 0.sp, fontWeight = FontWeight.Medium)

/** Local 14sp body scale, retaining the current theme's family and user font scaling. */
@Composable
private fun hubCompactBodyStyle(): TextStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp)

/** Measure actual paragraph and line extents, not a rounded intrinsic size.
 * Supply an explicit full-width Text and a minimum (never fixed) height with a
 * small raster reserve, matching the proven navigation label strategy. This
 * keeps wrapped peer cards intrinsically aligned without clipping final lines. */
@Composable
private fun DalveterHubCompleteText(
    text: String,
    style: TextStyle,
    color: Color,
    widthPx: Int,
    modifier: Modifier = Modifier,
    minimumContentHeightPx: Int = 0,
) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val contentHeightPx = hubMeasuredTextHeightPx(measurer, text, style, widthPx)
    val minimumHeight = with(density) { maxOf(contentHeightPx, minimumContentHeightPx).toDp() + 2.dp }
    Text(text = text, modifier = modifier.fillMaxWidth().heightIn(min = minimumHeight), style = style, color = color)
}

private fun hubMeasuredTextHeightPx(measurer: TextMeasurer, text: String, style: TextStyle, widthPx: Int): Int {
    val measured = measurer.measure(AnnotatedString(text), style = style,
        constraints = Constraints(maxWidth = widthPx.coerceAtLeast(1)))
    val lastLineBottom = if (measured.lineCount > 0) measured.getLineBottom(measured.lineCount - 1) else 0f
    return ceil(maxOf(measured.size.height.toFloat(), measured.multiParagraph.height, lastLineBottom)).toInt()
}

/** Never approximate a specialized nature or other unverified custom glyph. */
private fun dalveterHubIconKey(icon: ImageVector): DalveterIconKey? = when (icon) {
    Icons.Rounded.Map -> DalveterIconKey.NAV_MAP
    Icons.Rounded.Backpack -> DalveterIconKey.NAV_OUTING
    Icons.Rounded.Build -> DalveterIconKey.NAV_TOOLS
    Icons.Rounded.Cloud -> DalveterIconKey.WEATHER
    Icons.AutoMirrored.Rounded.MenuBook -> DalveterIconKey.BOOK
    Icons.Rounded.Security -> DalveterIconKey.SAFETY
    Icons.Rounded.Person -> DalveterIconKey.PROFILE
    Icons.Rounded.Settings -> DalveterIconKey.SETTINGS
    Icons.Rounded.Explore -> DalveterIconKey.COMPASS
    else -> null
}

/** Map only verified equivalent graphics; arbitrary caller icons keep their original vector. */
private fun dalveterHubIconResource(icon: ImageVector): Int? = when (icon) {
    Icons.Rounded.Map -> R.drawable.dv_modern_nav_map
    Icons.Rounded.Backpack -> R.drawable.dv_modern_nav_outing
    Icons.Rounded.Build -> R.drawable.dv_modern_nav_tools
    Icons.Rounded.Cloud -> R.drawable.dv_rework_cloud_rain
    Icons.AutoMirrored.Rounded.MenuBook -> R.drawable.dv_rework_book
    Icons.Rounded.Security -> R.drawable.dv_rework_shield
    Icons.Rounded.Person -> R.drawable.dv_rework_profile
    Icons.Rounded.Settings -> R.drawable.dv_rework_settings
    Icons.Rounded.Terrain -> R.drawable.dv_rework_mountain
    Icons.Rounded.Explore -> R.drawable.dv_rework_compass
    else -> null
}

private enum class DalveterOutingSegment(val label: String, val tag: String) {
    PLANNED("Запланированные", "dalveter-outing-segment-planned"),
    ACTIVE("Активный", "dalveter-outing-segment-active"),
    HISTORY("История", "dalveter-outing-segment-history"),
}

/** All choices stay available at large text; no clipped or horizontally hidden segment. */
@Composable
private fun DalveterOutingSegmentSelector(
    selected: DalveterOutingSegment,
    onSelect: (DalveterOutingSegment) -> Unit,
    swissTokens: DalveterSwissTokens? = null,
) {
    val density = LocalDensity.current
    val fontScale = density.fontScale
    val style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
    val measurer = rememberTextMeasurer()
    val colors = MaterialTheme.colorScheme
    val appearance = LocalDalveterAppearanceSettings.current
    val premium = isDalveterPremiumAppearance(appearance)
    val shape = if (appearance.cardShape == AppearanceCardShape.ROUNDED)
        RoundedCornerShape(24.dp) else DikoraTokens.cardRadius
    BoxWithConstraints(
        Modifier.fillMaxWidth()
            .then(if (swissTokens != null) Modifier.background(swissTokens.panel)
                else Modifier.background(colors.surfaceContainerHigh, shape)
                    .border(1.dp, if (premium) colors.outlineVariant.copy(alpha = 0.22f) else colors.outlineVariant, shape))
            .padding(DikoraTokens.spaceTight),
    ) {
        val horizontalEligible = fontScale.isFinite() && fontScale > 0f && fontScale < 1.3f
        // The labels have different lengths. Give each its measured text width, both paddings,
        // and a small rounding reserve rather than forcing three equal-width cells.
        val minimumWidths = DalveterOutingSegment.entries.map { segment ->
            if (horizontalEligible) {
                val textWidth = with(density) {
                    measurer.measure(AnnotatedString(segment.label), style, maxLines = 1, softWrap = false).size.width.toDp()
                }
                maxOf(DikoraTokens.touchTarget,
                    textWidth + DikoraTokens.spaceSmall + DikoraTokens.spaceSmall + 2.dp)
            } else DikoraTokens.touchTarget
        }
        val requiredWidth = minimumWidths.fold(0.dp) { total, width -> total + width } +
            (DikoraTokens.spaceTight.value * (minimumWidths.size - 1)).dp
        val horizontal = horizontalEligible && requiredWidth <= maxWidth
        val horizontalPaddingPx = with(density) { DikoraTokens.spaceSmall.roundToPx() }
        val stackedTextWidthPx = (with(density) { maxWidth.roundToPx() } - 2 * horizontalPaddingPx).coerceAtLeast(1)
        if (horizontal) {
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(DikoraTokens.spaceTight),
            ) {
                DalveterOutingSegment.entries.forEachIndexed { index, segment ->
                    DalveterOutingSegmentButton(
                        segment = segment,
                        selected = selected == segment,
                        onClick = { onSelect(segment) },
                        swissTokens = swissTokens,
                        modifier = Modifier.weight(minimumWidths[index].value).fillMaxHeight(),
                        textWidthPx = (with(density) { minimumWidths[index].roundToPx() } - 2 * horizontalPaddingPx).coerceAtLeast(1),
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth().selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceTight),
            ) {
                DalveterOutingSegment.entries.forEach { segment ->
                    DalveterOutingSegmentButton(
                        segment = segment,
                        selected = selected == segment,
                        onClick = { onSelect(segment) },
                        swissTokens = swissTokens,
                        modifier = Modifier.fillMaxWidth(),
                        textWidthPx = stackedTextWidthPx,
                    )
                }
            }
        }
    }
}

@Composable
private fun DalveterOutingSegmentButton(
    segment: DalveterOutingSegment,
    selected: Boolean,
    onClick: () -> Unit,
    textWidthPx: Int,
    modifier: Modifier = Modifier,
    swissTokens: DalveterSwissTokens? = null,
) {
    val colors = MaterialTheme.colorScheme
    val appearance = LocalDalveterAppearanceSettings.current
    val premium = isDalveterPremiumAppearance(appearance)
    val shape = if (appearance.cardShape == AppearanceCardShape.ROUNDED)
        RoundedCornerShape(16.dp) else DikoraTokens.controlRadius
    if (swissTokens != null) {
        Column(modifier.heightIn(min = DikoraTokens.touchTarget).dvTestTag(segment.tag)
            .background(swissTokens.panel)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
            verticalArrangement = Arrangement.SpaceBetween) {
            DalveterHubCompleteText(segment.label,
                MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center),
                if (selected) swissTokens.accentText else swissTokens.ink, textWidthPx,
                Modifier.padding(horizontal = DikoraTokens.spaceSmall, vertical = DikoraTokens.spaceSmall))
            Box(Modifier.fillMaxWidth().height(if (selected) 2.dp else 1.dp)
                .background(if (selected) swissTokens.accent else swissTokens.hairline)
                .dvTestTag("${segment.tag}-swiss-rule"))
        }
        return
    }
    Box(
        modifier = modifier
            .heightIn(min = DikoraTokens.touchTarget)
            .dvTestTag(segment.tag)
            .clip(shape)
            .background(if (selected) colors.primary else colors.surface)
            .then(if (selected) Modifier else Modifier.border(1.dp,
                if (premium) colors.outlineVariant.copy(alpha = 0.20f) else colors.outlineVariant, shape))
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = DikoraTokens.spaceSmall, vertical = DikoraTokens.spaceSmall),
        contentAlignment = Alignment.Center,
    ) {
        DalveterHubCompleteText(
            text = segment.label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center),
            color = if (selected) colors.onPrimary else colors.onSurface,
            widthPx = textWidthPx,
        )
    }
}

/** Action groups, not a claim that a real outing is currently active or has been loaded. */
@Composable
fun OutingHubScreen(
    onOpenDiary: () -> Unit,
    onCreateOuting: () -> Unit,
    onOpenPlanner: () -> Unit,
    onCreatePlan: () -> Unit,
    onOpenFieldMode: () -> Unit,
    onOpenGear: () -> Unit,
    onOpenSafety: () -> Unit,
    onOpenWeather: () -> Unit,
) {
    val swissTokens = if (LocalDalveterVisualGrammar.current == DalveterVisualGrammar.SWISS)
        resolveDalveterSwissPresentation(MaterialTheme.colorScheme, LocalDalveterAppearanceSettings.current) else null
    var segmentKey by rememberSaveable { mutableStateOf(DalveterOutingSegment.PLANNED.name) }
    val selected = DalveterOutingSegment.entries.firstOrNull { it.name == segmentKey }
        ?: DalveterOutingSegment.PLANNED
    val actions = when (selected) {
        DalveterOutingSegment.PLANNED -> listOf(
            DalveterHubAction("Мои планы", "Планировщик и чек-листы", Icons.Rounded.CalendarMonth, onOpenPlanner),
            DalveterHubAction("Создать план", "Подготовка следующей поездки", Icons.Rounded.Add, onCreatePlan),
            // Start the existing outing flow directly from the default segment.
            DalveterHubAction("Начать выезд", null, Icons.Rounded.Explore, onCreateOuting),
        )
        DalveterOutingSegment.ACTIVE -> listOf(
            DalveterHubAction("Начать выезд", "Открыть оформление выезда", Icons.Rounded.Explore, onCreateOuting),
            DalveterHubAction("Дневник выезда", "Текущий выезд, если он начат", Icons.AutoMirrored.Rounded.MenuBook, onOpenDiary),
            DalveterHubAction("Полевой режим", "Инструменты и запись событий", Icons.Rounded.Terrain, onOpenFieldMode),
            DalveterHubAction("Снаряжение", "Комплекты и список вещей", Icons.Rounded.Backpack, onOpenGear),
            DalveterHubAction("Безопасность", "План и контрольное время", Icons.Rounded.Security, onOpenSafety),
            DalveterHubAction("Погода", "Прогноз и наблюдения", Icons.Rounded.Cloud, onOpenWeather),
        )
        DalveterOutingSegment.HISTORY -> listOf(
            DalveterHubAction("История и статистика", "Завершённые выезды и сводки в дневнике", Icons.Rounded.History, onOpenDiary),
        )
    }
    DalveterHubScreenLayout(
        title = "Выезд",
        subtitle = null,
        // The selected tab already names this section; do not repeat it below the selector.
        sections = listOf(DalveterHubSection("", actions)),
        modifier = Modifier.dvTestTag("dalveter-hub-outing"),
        // Presentation only; emphasize the already-wired creation action, never
        // claim a plan exists or change the callback or the selected segment.
        primaryAction = actions.firstOrNull { selected == DalveterOutingSegment.PLANNED && it.label == "Создать план" },
        v2Header = HubV2Header.OUTING,
        swissTokens = swissTokens,
        headerContent = {
            DalveterOutingSegmentSelector(
                selected = selected,
                onSelect = { segmentKey = it.name },
                swissTokens = swissTokens,
            )
        },
    )
}


/** Filter only already-wired destinations. Text and pins remain screen state, never domain data. */
@Composable
private fun SearchableDalveterHubScreen(
    title: String,
    subtitle: String,
    sections: List<DalveterHubSection>,
    rootTag: String,
    searchLabel: String,
    allowFavorites: Boolean = false,
    fullWidthRows: Boolean = false,
    v2Header: HubV2Header,
    swissTokens: DalveterSwissTokens?,
    searchAliases: Map<String, List<String>> = emptyMap(),
    compactFieldKitFavorites: Boolean = false,
    fieldKitArtwork: Map<DalveterHubAction, FieldKitArtwork> = emptyMap(),
) {
    val appearance = LocalDalveterAppearanceSettings.current
    val colors = MaterialTheme.colorScheme
    val premium = isDalveterPremiumAppearance(appearance)
    val compact = appearance.density == AppearanceDensity.COMPACT
    val searchShape = if (swissTokens != null) RectangleShape else if (appearance.cardShape == AppearanceCardShape.ROUNDED) RoundedCornerShape(20.dp)
        else DikoraTokens.controlRadius
    var query by rememberSaveable { mutableStateOf("") }
    // ArrayList<String> is Bundle-saveable; no repository write or durable favorites is implied.
    var pinnedLabels by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var editingFavorites by rememberSaveable { mutableStateOf(false) }
    val allActions = sections.flatMap { it.actions }
    val words = query.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    val filtered = sections.map { section ->
        section.copy(actions = section.actions.filter { action ->
            val searchable = listOf(section.title, action.label, action.subtitle.orEmpty()) + searchAliases[action.label].orEmpty()
            (!allowFavorites || !favoritesOnly || action.label in pinnedLabels) &&
                words.all { word -> searchable.any { text -> text.contains(word, ignoreCase = true) } }
        })
    }.filter { it.actions.isNotEmpty() }

    DalveterHubScreenLayout(
        title = title,
        subtitle = subtitle,
        sections = filtered,
        modifier = Modifier.dvTestTag(rootTag),
        fullWidthRows = fullWidthRows,
        centerCardCopy = true,
        v2Header = v2Header,
        swissTokens = swissTokens,
        fieldKitArtwork = fieldKitArtwork,
        moreSectionArtUnfiltered = v2Header == HubV2Header.MORE && query.isBlank(),
        headerContent = {
            Column(verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else DikoraTokens.spaceSmall)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it.take(160) },
                    label = { Text(searchLabel) },
                    singleLine = true,
                    shape = searchShape,
                    // A true input keeps its visible outline/focus affordance. Only the
                    // surface is softened; no reduction of input discoverability or touch.
                    colors = if (swissTokens != null) OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = swissTokens.panel, unfocusedContainerColor = swissTokens.panel,
                        focusedBorderColor = swissTokens.accent, unfocusedBorderColor = swissTokens.hairline,
                        focusedTextColor = swissTokens.ink, unfocusedTextColor = swissTokens.ink,
                        focusedLabelColor = swissTokens.accentText, unfocusedLabelColor = swissTokens.mutedInk,
                    ) else if (premium) OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.surface,
                        unfocusedContainerColor = colors.surfaceContainerLow,
                    ) else OutlinedTextFieldDefaults.colors(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget).dvTestTag("$rootTag-search"),
                    leadingIcon = if (swissTokens != null) {
                        { Icon(Icons.Rounded.Search, contentDescription = null, tint = swissTokens.iconInk) }
                    } else null,
                    trailingIcon = if (query.isNotEmpty()) {
                        {
                            IconButton(
                                onClick = { query = "" },
                                modifier = Modifier.dvTestTag("$rootTag-clear-search"),
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Очистить поиск")
                            }
                        }
                    } else null,
                )

                if (allowFavorites) {
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val density = LocalDensity.current
                        val font = density.fontScale
                        val fullTextWidthPx = with(density) { maxWidth.roundToPx() }
                        val horizontalHeader = font.isFinite() && font > 0f && font < 1.2f && maxWidth.value >= 300f
                        val directCompactFavorites = compactFieldKitFavorites && swissTokens != null && horizontalHeader
                        val headingText: @Composable (Modifier) -> Unit = { headingModifier ->
                            if (premium) BoxWithConstraints(headingModifier) {
                                DalveterHubCompleteText(
                                    text = "Избранное",
                                    modifier = Modifier.semantics { heading() },
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = colors.onBackground,
                                    widthPx = with(density) { maxWidth.roundToPx() },
                                )
                            } else Text(
                                text = "Избранное",
                                modifier = headingModifier.semantics { heading() },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                        val editButton: @Composable (Modifier) -> Unit = { editModifier ->
                            // Explicit tonal secondary action, distinct from the filled plan
                            // action. Narrow/large text keeps the original stacked order.
                            if (premium || swissTokens != null) FilledTonalButton(
                                onClick = { editingFavorites = !editingFavorites },
                                modifier = editModifier.heightIn(min = DikoraTokens.touchTarget)
                                    .dvTestTag("$rootTag-edit-favorites"),
                                shape = if (swissTokens != null) RectangleShape else RoundedCornerShape(16.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = swissTokens?.selectionFill ?: colors.primaryContainer,
                                    contentColor = swissTokens?.selectionInk ?: colors.onPrimaryContainer,
                                ),
                            ) {
                                BoxWithConstraints(Modifier.fillMaxWidth()) {
                                    DalveterHubCompleteText(
                                        text = if (editingFavorites) "Готово" else if (directCompactFavorites) "Избранное" else "Настроить избранное",
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, lineHeight = 20.sp,
                                            fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center),
                                        color = swissTokens?.selectionInk ?: colors.onPrimaryContainer,
                                        widthPx = with(density) { maxWidth.roundToPx() },
                                    )
                                }
                            } else TextButton(
                                onClick = { editingFavorites = !editingFavorites },
                                modifier = editModifier.heightIn(min = DikoraTokens.touchTarget)
                                    .dvTestTag("$rootTag-edit-favorites"),
                            ) {
                                Text(if (editingFavorites) "Готово" else "Настроить избранное")
                            }
                        }
                        Column(Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else DikoraTokens.spaceSmall)) {
                            if (directCompactFavorites) {
                                // No hidden or nested actions: the two existing controls share one compact row.
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    editButton(Modifier.weight(0.43f))
                                    DalveterHubLocalToggle(
                                        label = "Только избранное", checked = favoritesOnly,
                                        onToggle = { favoritesOnly = it }, swissTokens = swissTokens,
                                        modifier = Modifier.weight(0.57f).dvTestTag("$rootTag-only-favorites"),
                                    )
                                }
                                if (editingFavorites) {
                                    DalveterHubCompleteText(
                                        text = "Закрепления временные, только для этого экрана",
                                        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                                        widthPx = fullTextWidthPx,
                                    )
                                }
                            } else {
                                if (horizontalHeader) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)) {
                                        headingText(Modifier.weight(1f))
                                        editButton(Modifier.widthIn(max = if (premium) 188.dp else 180.dp))
                                    }
                                } else headingText(Modifier.fillMaxWidth())
                                if (premium) DalveterHubCompleteText(
                                    text = "Закрепления временные, только для этого экрана",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                    widthPx = fullTextWidthPx,
                                ) else Text(
                                    text = "Закрепления временные, только для этого экрана",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                DalveterHubLocalToggle(
                                    label = "Только избранное",
                                    checked = favoritesOnly,
                                    onToggle = { favoritesOnly = it },
                                    swissTokens = swissTokens,
                                    modifier = Modifier.dvTestTag("$rootTag-only-favorites"),
                                )
                                if (!horizontalHeader) editButton(Modifier.fillMaxWidth())
                            }
                            if (editingFavorites) {
                                allActions.forEach { action ->
                                    val pinned = action.label in pinnedLabels
                                    DalveterHubLocalToggle(
                                        label = "Закрепить: " + action.label,
                                        checked = pinned,
                                        swissTokens = swissTokens,
                                        onToggle = { enabled ->
                                            pinnedLabels = ArrayList(
                                                if (enabled) (pinnedLabels + action.label).distinct()
                                                else pinnedLabels.filterNot { it == action.label },
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    val emptyFavorites = allowFavorites && favoritesOnly &&
                        allActions.none { it.label in pinnedLabels }
                    Text(
                        text = if (emptyFavorites) "Нет закреплённых инструментов" else "Ничего не найдено",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
    )
}

/** Independent toggle targets avoid nested interactive controls in navigation cards. */
@Composable
private fun DalveterHubLocalToggle(
    label: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    swissTokens: DalveterSwissTokens? = null,
) {
    val colors = MaterialTheme.colorScheme
    val appearance = LocalDalveterAppearanceSettings.current
    val compact = appearance.density == AppearanceDensity.COMPACT
    val premium = isDalveterPremiumAppearance(appearance)
    val shape = if (swissTokens != null) RectangleShape else if (appearance.cardShape == AppearanceCardShape.ROUNDED) RoundedCornerShape(20.dp)
        else DikoraTokens.controlRadius
    Row(
        modifier = modifier.fillMaxWidth()
            .heightIn(min = DikoraTokens.touchTarget)
            .clip(shape)
            .background(if (swissTokens != null) { if (checked) swissTokens.selectionFill else swissTokens.panel } else if (premium) { if (checked) colors.primaryContainer else colors.surfaceContainerHigh } else colors.surfaceContainerLow)
            .border(1.dp, swissTokens?.hairline ?: if (premium) colors.outlineVariant.copy(alpha = 0.22f) else colors.outlineVariant, shape)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onToggle)
            .padding(if (compact) 6.dp else DikoraTokens.spaceSmall),
        horizontalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        if (premium || swissTokens != null) BoxWithConstraints(Modifier.weight(1f)) {
            val density = LocalDensity.current
            DalveterHubCompleteText(
                text = label,
                style = hubCompactBodyStyle(),
                color = if (swissTokens != null) { if (checked) swissTokens.selectionInk else swissTokens.ink } else if (checked) colors.onPrimaryContainer else colors.onSurface,
                widthPx = with(density) { maxWidth.roundToPx() },
            )
        } else Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

/** Direct non-map tool destinations. Root provides an actual handler before activating the field kit. */
enum class DalveterDirectFieldTool { COMPASS, ALTITUDE, DISTANCE, SUN, MOON }

@Composable
fun ToolsHubScreen(
    onOpenCatalog: () -> Unit,
    onOpenKnowledge: () -> Unit,
    onOpenAi: () -> Unit,
    onOpenGear: () -> Unit,
    onOpenSafety: () -> Unit,
    onOpenWeather: () -> Unit,
    onOpenOfflineCenter: () -> Unit,
    onOpenFieldMode: (() -> Unit)? = null,
    onOpenPlaces: (() -> Unit)? = null,
    onOpenDirectFieldTool: ((DalveterDirectFieldTool) -> Unit)? = null,
) {
    val swissTokens = if (LocalDalveterVisualGrammar.current == DalveterVisualGrammar.SWISS)
        resolveDalveterSwissPresentation(MaterialTheme.colorScheme, LocalDalveterAppearanceSettings.current) else null
    val navigationActions = buildList {
        onOpenPlaces?.let { open ->
            add(DalveterHubAction("Карта и места", "Точки и маршруты", Icons.Rounded.Map, open))
        }
        add(DalveterHubAction("Офлайн-карты", "Пакеты территорий и состояние данных", Icons.Rounded.CloudOff, onOpenOfflineCenter))
    }
    val fieldAction = onOpenFieldMode?.let { open ->
        DalveterHubAction("Полевые расчёты", "Измерения в полевом режиме", Icons.Rounded.Build, open)
    }
    val gearAction = DalveterHubAction("Снаряжение", "Комплекты и расчёт веса", Icons.Rounded.Backpack, onOpenGear)
    val calculationActions = listOfNotNull(fieldAction, gearAction)
    // Existing callers without a real direct tool handler retain their complete original screen.
    if (swissTokens != null && onOpenDirectFieldTool != null) {
        val kit = listOf(
            DalveterHubAction("Компас", "Направление", Icons.Rounded.Explore) { onOpenDirectFieldTool(DalveterDirectFieldTool.COMPASS) } to
                FieldKitArtwork("compass", "images/dalveter/themes-v2/taiga.webp"),
            DalveterHubAction("Высота", "Барометрическая оценка", Icons.Rounded.Terrain) { onOpenDirectFieldTool(DalveterDirectFieldTool.ALTITUDE) } to
                FieldKitArtwork("altitude", "images/dalveter/themes-v2/stone.webp"),
            DalveterHubAction("Расстояние", "По прямой и азимут", Icons.Rounded.Straighten) { onOpenDirectFieldTool(DalveterDirectFieldTool.DISTANCE) } to
                FieldKitArtwork("distance", "images/dalveter/themes-v2/lake.webp"),
            DalveterHubAction("Солнце", "Восход / закат", Icons.Rounded.WbSunny) { onOpenDirectFieldTool(DalveterDirectFieldTool.SUN) } to
                FieldKitArtwork("sun", "images/dalveter/themes-v2/lake.webp"),
            DalveterHubAction("Луна", "Фазы", Icons.Rounded.DarkMode) { onOpenDirectFieldTool(DalveterDirectFieldTool.MOON) } to
                FieldKitArtwork("moon", "images/dalveter/themes-v2/aurora.webp"),
            DalveterHubAction("Погода", "Ветер / давление", Icons.Rounded.Cloud, onOpenWeather) to
                FieldKitArtwork("weather", "images/weather_hero.jpg"),
            DalveterHubAction("Природа", "Справочник и определитель", Icons.Rounded.Eco, onOpenKnowledge) to
                FieldKitArtwork("nature", "images/dalveter/swiss/community/forest.webp"),
            DalveterHubAction("Безопасность", "План и памятки", Icons.Rounded.Security, onOpenSafety) to
                FieldKitArtwork("safety", "images/dalveter/themes-v2/wood.webp"),
        )
        SearchableDalveterHubScreen(
            title = "Инструменты",
            subtitle = "Всё необходимое на природе",
            sections = listOf(
                DalveterHubSection("Полевой набор", kit.map { it.first }),
                DalveterHubSection("Навигация", navigationActions),
                DalveterHubSection("Расчёты", calculationActions),
                DalveterHubSection("Помощник", listOf(
                    DalveterHubAction("Локальный помощник", "Ответы и анализ доступных материалов", Icons.Rounded.AutoAwesome, onOpenAi),
                )),
                DalveterHubSection("Все возможности", listOf(
                    DalveterHubAction("Каталог инструментов", "Поиск по функциям приложения", Icons.Rounded.Search, onOpenCatalog),
                )),
            ),
            rootTag = "dalveter-hub-tools",
            searchLabel = "Поиск по инструментам",
            allowFavorites = true,
            v2Header = HubV2Header.TOOLS,
            swissTokens = swissTokens,
            searchAliases = mapOf(
                "Погода" to listOf("Погода и астрономия", "Прогноз и небесные явления", "Погода, наблюдения, восход и закат"),
                "Природа" to listOf("Справочник", "Виды, статьи и определители"),
                "Безопасность" to listOf("План безопасности", "Контрольное время и памятки"),
            ),
            compactFieldKitFavorites = true,
            fieldKitArtwork = kit.toMap(),
        )
        return
    }
    // Only the seven existing non-map legacy destinations receive the authored atlas.
    // These are decoration identities bound to actual action objects, never filtered indices.
    val weatherAction = DalveterHubAction("Прогноз и небесные явления", "Погода, наблюдения, восход и закат", Icons.Rounded.Cloud, onOpenWeather)
    val knowledgeAction = DalveterHubAction("Справочник", "Виды, статьи и определители", Icons.AutoMirrored.Rounded.MenuBook, onOpenKnowledge)
    val aiAction = DalveterHubAction("Локальный помощник", "Ответы и анализ доступных материалов", Icons.Rounded.AutoAwesome, onOpenAi)
    val safetyAction = DalveterHubAction("План безопасности", "Контрольное время и памятки", Icons.Rounded.Security, onOpenSafety)
    val catalogAction = DalveterHubAction("Каталог инструментов", "Поиск по функциям приложения", Icons.Rounded.Search, onOpenCatalog)
    val legacyArtwork = if (swissTokens == null) buildMap {
        put(weatherAction, FieldKitArtwork("weather", "images/dalveter/themes-v2/lake.webp"))
        fieldAction?.let { put(it, FieldKitArtwork("field", "images/dalveter/themes-v2/graphite.webp")) }
        put(gearAction, FieldKitArtwork("gear", "images/dalveter/themes-v2/wood.webp"))
        put(knowledgeAction, FieldKitArtwork("knowledge", "images/dalveter/themes-v2/taiga.webp"))
        put(aiAction, FieldKitArtwork("ai", "images/dalveter/themes-v2/aurora.webp"))
        put(safetyAction, FieldKitArtwork("safety", "images/dalveter/themes-v2/stone.webp"))
        put(catalogAction, FieldKitArtwork("catalog", "images/dalveter/themes-v2/marble.webp"))
    } else emptyMap()
    SearchableDalveterHubScreen(
        title = "Инструменты",
        subtitle = "Навигация, условия и полезные помощники",
        sections = listOf(
            DalveterHubSection("Навигация", navigationActions),
            DalveterHubSection("Погода и астрономия", listOf(weatherAction)),
            DalveterHubSection("Расчёты", calculationActions),
            DalveterHubSection("Природа", listOf(knowledgeAction, aiAction)),
            DalveterHubSection("Безопасность", listOf(safetyAction)),
            DalveterHubSection("Все возможности", listOf(catalogAction)),
        ),
        rootTag = "dalveter-hub-tools",
        searchLabel = "Поиск по инструментам",
        allowFavorites = true,
        v2Header = HubV2Header.TOOLS,
        swissTokens = swissTokens,
        fieldKitArtwork = legacyArtwork,
    )
}

@Composable
fun MoreHubScreen(
    onOpenProfile: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenCommunity: () -> Unit,
    onOpenControlCenter: () -> Unit,
    onOpenOfflineCenter: () -> Unit,
    onOpenBackupCenter: () -> Unit,
    onOpenCatalog: () -> Unit,
    onOpenKnowledge: (() -> Unit)? = null,
) {
    val swissTokens = if (LocalDalveterVisualGrammar.current == DalveterVisualGrammar.SWISS)
        resolveDalveterSwissPresentation(MaterialTheme.colorScheme, LocalDalveterAppearanceSettings.current) else null
    val knowledgeActions = buildList {
        onOpenKnowledge?.let { open ->
            add(DalveterHubAction("Справочник", "Природа и полезные знания", Icons.AutoMirrored.Rounded.MenuBook, open))
        }
        add(DalveterHubAction("Поиск по приложению", "Найти материалы и личные записи", Icons.Rounded.Search, onOpenSearch))
    }
    SearchableDalveterHubScreen(
        title = "Ещё",
        subtitle = "Личные разделы, знания и управление приложением",
        sections = listOf(
            DalveterHubSection("Виды активности", listOf(
                DalveterHubAction("Все разделы", "Рыбалка, охота, туризм и другие возможности", Icons.Rounded.Explore, onOpenCatalog),
            )),
            DalveterHubSection("Знания и поиск", knowledgeActions),
            DalveterHubSection("Сообщество", listOf(
                DalveterHubAction("Черновики и публикации", "Локальные материалы и отчёты", Icons.Rounded.Work, onOpenCommunity),
            )),
            DalveterHubSection("Профиль", listOf(
                DalveterHubAction("Личный профиль", "Открыть профиль и личные настройки", Icons.Rounded.Person, onOpenProfile),
            )),
            DalveterHubSection("Данные и офлайн", listOf(
                DalveterHubAction("Офлайн-центр", "Пакеты и диагностика хранилища", Icons.Rounded.CloudOff, onOpenOfflineCenter),
                DalveterHubAction("Резервное копирование", "Создание и проверка архивов", Icons.Rounded.CloudUpload, onOpenBackupCenter),
            )),
            DalveterHubSection("Настройки", listOf(
                DalveterHubAction("Центр управления", "Настройки и состояние модулей", Icons.Rounded.Settings, onOpenControlCenter),
            )),
        ),
        rootTag = "dalveter-hub-more",
        searchLabel = "Поиск по разделам",
        fullWidthRows = true,
        v2Header = HubV2Header.MORE,
        swissTokens = swissTokens,
    )
}
