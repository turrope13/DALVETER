package ru.dikora.app.ui.screens

import android.graphics.Bitmap
import java.util.Locale
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.ui.theme.DalveterIconKey
import ru.dikora.app.ui.theme.DalveterStyledIcon
import ru.dikora.app.ui.theme.DalveterSwissTokens
import ru.dikora.app.ui.theme.DikoraAssetBitmapCache
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.dalveterSwissActionShape
import ru.dikora.app.ui.theme.dalveterSwissPanelChrome
import ru.dikora.app.ui.theme.dalveterV2ThemeArtworkPath
import ru.dikora.app.ui.theme.resolveDalveterSwissPresentation

private val SwissCommunityPhotoShape: Shape = GenericShape { size, _ ->
    moveTo(size.width * .16f, 0f)
    lineTo(size.width, 0f)
    lineTo(size.width, size.height)
    lineTo(0f, size.height)
    close()
}

@Composable
internal fun HomeSwissDashboardBlock(
    tag: String,
    title: String,
    iconKey: DalveterIconKey,
    actionLabel: String,
    onAction: () -> Unit,
    primary: Boolean,
    actionEnabled: Boolean,
    subtitle: String?,
    body: @Composable ColumnScope.() -> Unit
) {
    val appearance = LocalDalveterAppearanceSettings.current
    val tokens = resolveDalveterSwissPresentation(MaterialTheme.colorScheme, appearance)
    val font = LocalDensity.current.fontScale
    val canonical = appearance.basePalette == AppearanceBasePalette.SWISS
    // Editorial panels, no inherited card gloss. Real content is unmodified;
    // weather remains its stored state, outing its state machine, community its local status.
    BoxWithConstraints(Modifier.widthIn(max = 600.dp).fillMaxWidth().testTag("home-block-$tag")) {
        // The canonical Swiss photo is editorial content, not glass. A normal
        // opaque design selection must not disappear merely because glass is OFF.
        val artworkAllowed = maxWidth >= 324.dp && font.isFinite() && font <= 1.15f &&
            (canonical || (appearance.glassMode != AppearanceGlassMode.OFF && appearance.glassIntensity > 0))
        val panelWidthDp = maxWidth.value
        val communityPhotoWidth = (panelWidthDp*0.52f).dp
        Column(Modifier.fillMaxWidth().testTag("home-swiss-$tag").dalveterSwissPanelChrome(tokens),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (tag == "weather" && artworkAllowed) {
                // Wide opaque editorial photo, emphatically separate from real forecast.
                val themePhoto=if(canonical) "images/dalveter/swiss/weather_panorama.webp"
                    else dalveterV2ThemeArtworkPath(appearance.basePalette) ?: "images/weather_hero.jpg"
                HomeSwissIllustration(themePhoto, "weather",
                    "Иллюстрация · не текущая погода", Modifier.fillMaxWidth(), (panelWidthDp*407f/852f).dp,
                    tokens, diagonal = false, originalSwissMask = false)
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (tag == "community" && artworkAllowed) {
                    // A true split editorial layout; no text over imagery.
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            HomeSwissTitle(title, iconKey, tag, tokens, showIcon = false)
                            Text("Люди, маршруты и опыт",
                                style=MaterialTheme.typography.headlineSmall.copy(fontSize=24.sp,lineHeight=29.sp,
                                    fontWeight=FontWeight.Bold,letterSpacing=0.sp),color=tokens.ink)
                            subtitle?.let {
                                Text(it, style = MaterialTheme.typography.bodyMedium, color=tokens.mutedInk)
                            }
                            DalveterStyledIcon(iconKey,contentDescription=null,
                                modifier=Modifier.size(32.dp).testTag("home-expressive-icon-$tag"),tint=tokens.iconInk)
                        }
                        HomeSwissIllustration(if(canonical) "images/dalveter/swiss/community_hikers.webp" else "images/community_hero.jpg",
                            "community", "Иллюстрация", Modifier.width(communityPhotoWidth),
                            if(canonical) (communityPhotoWidth.value*433f/602f).dp else 154.dp,
                            tokens, diagonal = true, originalSwissMask = canonical)
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            HomeSwissTitle(title, iconKey, tag, tokens, showIcon = false)
                            subtitle?.let {
                                // The large editorial temperature is only shown
                                // for the actual caller's localized numeric °C value.
                                val numericWeather=tag=="weather" && Regex("^[+−-]?[0-9]+(?:[.,][0-9]+)? °C$").matches(it)
                                Text(it, style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize=if(numericWeather) 40.sp else if(tag=="weather") 22.sp else 18.sp,
                                    lineHeight=if(numericWeather) 46.sp else if(tag=="weather") 28.sp else 23.sp,
                                    fontWeight=FontWeight.Bold), color=tokens.ink)
                            }
                        }
                        // General module glyph, never a fake condition/sensor icon.
                        DalveterStyledIcon(iconKey, contentDescription=null,
                            modifier=Modifier.size(40.dp).testTag("home-expressive-icon-$tag"), tint=tokens.iconInk)
                    }
                }
                // Existing production content slot: real warnings, statuses and
                // independent plan/gear/diary shortcuts remain as the caller supplied.
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp), content=body)
                HomeSwissAction(tag, actionLabel, actionEnabled, onAction, tokens,
                    panelWidthDp-24f, font, primary)
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(tokens.hairline))
        }
    }
}

@Composable
private fun HomeSwissTitle(title: String, iconKey: DalveterIconKey, tag: String,
    tokens: DalveterSwissTokens, showIcon: Boolean) {
    // Swiss editorial uppercase uses the actual localized section words,
    // a real heading, not a raster copy or duplicated hidden label.
    Row(horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically) {
        if(showIcon) DalveterStyledIcon(iconKey,contentDescription=null,
            modifier=Modifier.size(32.dp),tint=tokens.iconInk)
        Text(title.uppercase(Locale.ROOT), modifier=Modifier.semantics { heading() }.testTag("home-swiss-title-$tag"),
            style=MaterialTheme.typography.titleLarge.copy(fontSize=if(tag=="community")18.sp else 22.sp,
                lineHeight=if(tag=="community")24.sp else 28.sp,
                fontWeight=FontWeight.Bold,letterSpacing=0.sp),color=tokens.accentText)
    }
}

@Composable
private fun HomeSwissAction(tag: String, label: String, enabled: Boolean, click: () -> Unit,
    tokens: DalveterSwissTokens, widthDp: Float, font: Float, primary: Boolean) {
    Button(onClick=click, enabled=enabled,
        modifier=Modifier.fillMaxWidth().heightIn(min=56.dp).testTag("home-cta-$tag"),
        shape=if(primary) dalveterSwissActionShape(widthDp,font) else RectangleShape,
        colors=ButtonDefaults.buttonColors(containerColor=if(primary) tokens.actionFill else tokens.panel,
            contentColor=if(primary) tokens.actionInk else tokens.ink),
        border=if(primary) null else BorderStroke(1.dp,tokens.divider),
        contentPadding=PaddingValues(horizontal=18.dp,vertical=10.dp)) {
        // Equal left/right anchors preserve centered real label and click target.
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Spacer(Modifier.size(24.dp))
            Text(label,modifier=Modifier.weight(1f),textAlign=TextAlign.Center,
                style=MaterialTheme.typography.labelLarge.copy(fontSize=if(primary)20.sp else 16.sp,
                    lineHeight=if(primary)26.sp else 22.sp,fontWeight=FontWeight.Bold))
            Icon(Icons.AutoMirrored.Rounded.ArrowForward,contentDescription=null,
                modifier=Modifier.size(24.dp).testTag("home-forward-chevron-$tag"))
        }
    }
}

/** Real original bundled photograph only. Actual cache/decode readiness;
 * no opacity, scrim, fake image, location reading, account photo or user post.
 * The caption exists only with actual decoded image readiness. */
@Composable
private fun HomeSwissIllustration(path: String, tag: String, caption: String,
    modifier: Modifier, height: Dp, tokens: DalveterSwissTokens, diagonal: Boolean, originalSwissMask: Boolean) {
    val edge=if(path.startsWith("images/dalveter/themes-v2/"))384 else 640
    val cacheKey=DikoraAssetBitmapCache.key(path,edge)
    key(cacheKey) {
        val context=LocalContext.current
        val cached=remember(cacheKey) { DikoraAssetBitmapCache.get(cacheKey) }
        val bitmap by produceState<Bitmap?>(initialValue=cached,key1=cacheKey) {
            if(cached==null) value=withContext(Dispatchers.IO) {
                DikoraAssetBitmapCache.prefetch(context,path,edge)
            }
        }
        val image=bitmap
        Column(modifier,verticalArrangement=Arrangement.spacedBy(3.dp)) {
            if(image!=null) {
                val imageModifier=Modifier.fillMaxWidth().height(height)
                    .then(if(diagonal && !originalSwissMask) Modifier.clip(SwissCommunityPhotoShape) else Modifier)
                    .testTag("home-swiss-photo-$tag")
                Image(bitmap=remember(image){image.asImageBitmap()}, contentDescription=null,
                    modifier=imageModifier,contentScale=if(originalSwissMask) ContentScale.Fit else ContentScale.Crop)
                Text(caption,modifier=Modifier.padding(horizontal=4.dp),
                    style=MaterialTheme.typography.labelSmall,color=tokens.mutedInk)
            }
        }
    }
}
