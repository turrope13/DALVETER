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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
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

/** Scoped only to the actual compact editorial body: no global appearance change. */
internal val LocalHomeSwissCompactInfo = staticCompositionLocalOf { false }

internal val LocalHomeSwissExactReference = staticCompositionLocalOf { false }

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
        // Native wide canonical first viewport; narrow, medium/large text and other
        // palette layouts retain the previously verified natural scroll presentation.
        val firstViewport = canonical && artworkAllowed && panelWidthDp >= 380f &&
            LocalConfiguration.current.screenHeightDp >= 800 && font > 0f && font <= 1.05f
        if (firstViewport && LocalHomeSwissExactReference.current) HomeSwissExactReferenceBlock(tag,title,iconKey,actionLabel,onAction,primary,actionEnabled,subtitle,body,tokens,panelWidthDp,font)
        else if (firstViewport) HomeSwissCompactDashboardBlock(tag,title,iconKey,actionLabel,onAction,primary,actionEnabled,
            subtitle,body,tokens,panelWidthDp,font)
        else Column(Modifier.fillMaxWidth().testTag("home-swiss-$tag").dalveterSwissPanelChrome(tokens),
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

/** Exact approved 390-wide editorial hierarchy, only when the root confirms ordinary safe
 * guest/create content. Real data and warnings use the existing natural-height presentation. */
@Composable
private fun HomeSwissExactReferenceBlock(tag:String,title:String,iconKey:DalveterIconKey,actionLabel:String,
    onAction:()->Unit,primary:Boolean,actionEnabled:Boolean,subtitle:String?,body:@Composable ColumnScope.()->Unit,
    tokens:DalveterSwissTokens,panelWidthDp:Float,font:Float) {
    Column(Modifier.fillMaxWidth().background(tokens.panel).testTag("home-swiss-$tag")) {
        when(tag) {
            "weather" -> {
                HomeSwissIllustration("images/dalveter/swiss/weather_panorama.webp","weather",
                    "Иллюстрация · не текущая погода",Modifier.fillMaxWidth(),(panelWidthDp*407f/852f).dp,
                    tokens,diagonal=false,originalSwissMask=false,showCaption=false)
                Row(Modifier.fillMaxWidth().heightIn(min=171.dp).padding(horizontal=16.dp,vertical=12.dp),
                    horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1.05f),verticalArrangement=Arrangement.spacedBy(1.dp)) {
                        HomeSwissCompactTitle(title,tag,tokens,19.sp,24.sp)
                        Text(subtitle.orEmpty(),style=MaterialTheme.typography.bodyMedium.copy(fontSize=13.sp,lineHeight=16.sp),color=tokens.ink)
                        Text("—",modifier=Modifier.semantics{contentDescription="Температура неизвестна"},
                            style=MaterialTheme.typography.headlineLarge.copy(fontSize=82.sp,lineHeight=88.sp,fontWeight=FontWeight.Black),color=tokens.ink)
                    }
                    Box(Modifier.width(1.dp).height(136.dp).background(tokens.hairline))
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(1.dp)) {
                        DalveterStyledIcon(iconKey,contentDescription=null,modifier=Modifier.size(48.dp).testTag("home-expressive-icon-$tag"),tint=tokens.iconInk)
                        CompositionLocalProvider(LocalHomeSwissCompactInfo provides true){Column(Modifier.fillMaxWidth(),content=body)}
                        HomeSwissAction(tag,actionLabel,actionEnabled,onAction,tokens,(panelWidthDp-62f)/2f,font,primary,compactEditorial=true)
                        Text("Иллюстрация · не прогноз",style=MaterialTheme.typography.labelSmall.copy(fontSize=10.sp,lineHeight=12.sp),color=tokens.mutedInk)
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(tokens.hairline))
            }
            "outing" -> {
                // Root guarantees that no urgent warning/retry exists before choosing this branch;
                // the original body is still rendered (it is empty in this exact safe layout).
                CompositionLocalProvider(LocalHomeSwissCompactInfo provides true){Column(Modifier.fillMaxWidth(),content=body)}
                Column(Modifier.fillMaxWidth().padding(horizontal=13.dp)) {
                    Spacer(Modifier.height(16.dp))
                    HomeSwissAction(tag,actionLabel,actionEnabled,onAction,tokens,panelWidthDp-26f,font,primary,compactEditorial=true)
                    Spacer(Modifier.height(17.dp))
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(tokens.hairline))
            }
            "community" -> {
                val artWidth=(panelWidthDp*275f/390f).dp
                Box(Modifier.fillMaxWidth().heightIn(min=204.dp).padding(top=4.dp)) {
                    HomeSwissIllustration("images/dalveter/swiss/community_hikers.webp","community","Иллюстрация",
                        Modifier.align(Alignment.TopEnd).width(artWidth),(artWidth.value*433f/602f).dp,tokens,
                        diagonal=true,originalSwissMask=true,showCaption=false)
                    Column(Modifier.align(Alignment.TopStart).width(151.dp).padding(start=16.dp,top=10.dp),
                        verticalArrangement=Arrangement.spacedBy(3.dp)) {
                        HomeSwissCompactTitle(title,tag,tokens,18.sp,22.sp)
                        Text("Люди,\nмаршруты\nи опыт",style=MaterialTheme.typography.headlineSmall.copy(fontSize=25.sp,
                            lineHeight=26.sp,fontWeight=FontWeight.Black),color=tokens.ink)
                        Button(onClick=onAction,enabled=actionEnabled,modifier=Modifier.width(104.dp).heightIn(min=48.dp)
                            .testTag("home-cta-community").semantics{contentDescription=actionLabel},shape=RectangleShape,
                            colors=ButtonDefaults.buttonColors(containerColor=tokens.panel,contentColor=tokens.ink),
                            contentPadding=PaddingValues(0.dp)) {
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                                DalveterStyledIcon(iconKey,contentDescription=null,modifier=Modifier.size(32.dp).testTag("home-expressive-icon-$tag"),tint=tokens.iconInk)
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward,contentDescription=null,modifier=Modifier.size(28.dp).testTag("home-forward-chevron-$tag"),tint=tokens.accentText)
                            }
                        }
                    }
                }
                // The next fully scrollable region contains the real original status text, not a cropped peek.
                Spacer(Modifier.height(18.dp))
                Column(Modifier.fillMaxWidth().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(2.dp)) {
                    Text("Иллюстрация",style=MaterialTheme.typography.labelSmall,color=tokens.mutedInk)
                    subtitle?.let{Text(it,style=MaterialTheme.typography.bodySmall,color=tokens.mutedInk)}
                    CompositionLocalProvider(LocalHomeSwissCompactInfo provides true){Column(Modifier.fillMaxWidth(),content=body)}
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(tokens.hairline))
            }
        }
    }
}

/** Canonical editorial layout for a genuine wide first viewport. All body slots and
 * actual controls still render; only passive padding/placement changes. */
@Composable
private fun HomeSwissCompactDashboardBlock(tag:String,title:String,iconKey:DalveterIconKey,actionLabel:String,
    onAction:()->Unit,primary:Boolean,actionEnabled:Boolean,subtitle:String?,body:@Composable ColumnScope.()->Unit,
    tokens:DalveterSwissTokens,panelWidthDp:Float,font:Float) {
    val contentWidth=(panelWidthDp-36f).coerceAtLeast(1f)
    val artWidth=(panelWidthDp*.56f).dp
    Column(Modifier.fillMaxWidth().background(tokens.panel).testTag("home-swiss-$tag"),
        verticalArrangement=Arrangement.spacedBy(3.dp)) {
        when(tag) {
            "weather" -> {
                HomeSwissIllustration("images/dalveter/swiss/weather_panorama.webp","weather",
                    "Иллюстрация · не текущая погода",Modifier.fillMaxWidth(),(panelWidthDp*407f/852f).dp,
                    tokens,diagonal=false,originalSwissMask=false)
                Column(Modifier.fillMaxWidth().padding(horizontal=18.dp,vertical=3.dp),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
                        horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            HomeSwissCompactTitle(title,tag,tokens,18.sp,22.sp)
                            subtitle?.let {
                                val numeric=Regex("^[+−-]?[0-9]+(?:[.,][0-9]+)? °C$").matches(it)
                                Text(it,style=MaterialTheme.typography.titleMedium.copy(fontSize=if(numeric)60.sp else 22.sp,
                                    lineHeight=if(numeric)66.sp else 26.sp,fontWeight=FontWeight.Bold),color=tokens.ink)
                            }
                        }
                        Box(Modifier.width(1.dp).height(48.dp).background(tokens.hairline))
                        DalveterStyledIcon(iconKey,contentDescription=null,modifier=Modifier.size(48.dp)
                            .testTag("home-expressive-icon-$tag"),tint=tokens.iconInk)
                    }
                    CompositionLocalProvider(LocalHomeSwissCompactInfo provides true) { Column(Modifier.fillMaxWidth(),content=body) }
                    HomeSwissAction(tag,actionLabel,actionEnabled,onAction,tokens,contentWidth,font,primary,compactEditorial=true)
                }
            }
            "outing" -> {
                Column(Modifier.fillMaxWidth().padding(horizontal=18.dp,vertical=3.dp),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
                        horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        HomeSwissCompactTitle(title,tag,tokens,15.sp,20.sp)
                        subtitle?.let { Text(it,modifier=Modifier.weight(1f),style=MaterialTheme.typography.bodySmall.copy(
                            fontSize=12.sp,lineHeight=16.sp),color=tokens.mutedInk) }
                    }
                    // Real safety warning/retry/shortcuts all remain before the primary action.
                    CompositionLocalProvider(LocalHomeSwissCompactInfo provides true) { Column(Modifier.fillMaxWidth(),content=body) }
                    HomeSwissAction(tag,actionLabel,actionEnabled,onAction,tokens,contentWidth,font,primary,compactEditorial=true)
                }
            }
            "community" -> {
                Column(Modifier.fillMaxWidth().padding(horizontal=18.dp,vertical=3.dp),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.Top) {
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
                            HomeSwissCompactTitle(title,tag,tokens,15.sp,20.sp)
                            Text("Люди, маршруты и опыт",style=MaterialTheme.typography.headlineSmall.copy(fontSize=22.sp,
                                lineHeight=26.sp,fontWeight=FontWeight.Bold),color=tokens.ink)
                            subtitle?.let {Text(it,style=MaterialTheme.typography.bodySmall.copy(fontSize=12.sp,lineHeight=16.sp),color=tokens.mutedInk)}
                            HomeSwissAction(tag,actionLabel,actionEnabled,onAction,tokens,contentWidth-artWidth.value-8f,font,primary,compactEditorial=true)
                        }
                        HomeSwissIllustration("images/dalveter/swiss/community_hikers.webp","community","Иллюстрация",Modifier.width(artWidth),
                            (artWidth.value*433f/602f).dp,tokens,diagonal=true,originalSwissMask=true)
                    }
                    // The actual local draft count, errors and network availability are never lost;
                    // they follow the photo+action in the same passive Home block and can scroll.
                    CompositionLocalProvider(LocalHomeSwissCompactInfo provides true){Column(Modifier.fillMaxWidth(),content=body)}
                }
            }
            else -> {
                Column(Modifier.fillMaxWidth().padding(horizontal=18.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    HomeSwissCompactTitle(title,tag,tokens,18.sp,22.sp)
                    subtitle?.let{Text(it,color=tokens.ink)}
                    body()
                    HomeSwissAction(tag,actionLabel,actionEnabled,onAction,tokens,contentWidth,font,primary,compactEditorial=true)
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(tokens.hairline))
    }
}

@Composable
private fun HomeSwissCompactTitle(title:String,tag:String,tokens:DalveterSwissTokens,
    size:androidx.compose.ui.unit.TextUnit,line:androidx.compose.ui.unit.TextUnit) {
    Text(title.uppercase(Locale.ROOT),modifier=Modifier.semantics{heading()}.testTag("home-swiss-title-$tag"),
        style=MaterialTheme.typography.titleMedium.copy(fontSize=size,lineHeight=line,fontWeight=FontWeight(780),letterSpacing=0.sp),
        color=tokens.accentText)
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
    tokens: DalveterSwissTokens, widthDp: Float, font: Float, primary: Boolean, compactEditorial: Boolean = false) {
    Button(onClick=click, enabled=enabled,
        modifier=Modifier.fillMaxWidth().heightIn(min=if(compactEditorial) { if(primary)72.dp else 48.dp } else 56.dp).testTag("home-cta-$tag"),
        shape=if(primary) dalveterSwissActionShape(widthDp,font) else RectangleShape,
        colors=ButtonDefaults.buttonColors(containerColor=if(primary) tokens.actionFill else tokens.panel,
            contentColor=if(primary) tokens.actionInk else tokens.ink),
        border=if(primary || compactEditorial) null else BorderStroke(1.dp,tokens.divider),
        contentPadding=if(compactEditorial)PaddingValues(horizontal=if(primary)18.dp else 0.dp,vertical=if(primary)8.dp else 4.dp)
            else PaddingValues(horizontal=18.dp,vertical=10.dp)) {
        // Equal left/right anchors preserve centered real label and click target.
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            if(!compactEditorial) Spacer(Modifier.size(24.dp))
            Text(label,modifier=Modifier.weight(1f),textAlign=if(compactEditorial)TextAlign.Start else TextAlign.Center,
                style=MaterialTheme.typography.labelLarge.copy(
                    fontSize=if(compactEditorial) { if(primary) { if(label=="Начать выезд") { if(LocalHomeSwissExactReference.current)34.sp else 30.sp } else 24.sp } else if(tag=="community")12.sp else 14.sp }
                        else if(primary)20.sp else 16.sp,
                    lineHeight=if(compactEditorial) { if(primary) { if(label=="Начать выезд") { if(LocalHomeSwissExactReference.current)40.sp else 36.sp } else 30.sp } else if(tag=="community")16.sp else 18.sp }
                        else if(primary)26.sp else 22.sp,fontWeight=FontWeight.Bold))
            Icon(Icons.AutoMirrored.Rounded.ArrowForward,contentDescription=null,
                modifier=Modifier.size(if(compactEditorial && primary && LocalHomeSwissExactReference.current)30.dp else if(compactEditorial && !primary)21.dp else 24.dp).testTag("home-forward-chevron-$tag"),
                tint=if(compactEditorial && !primary && enabled)tokens.accentText else androidx.compose.material3.LocalContentColor.current)
        }
    }
}

/** Real original bundled photograph only. Actual cache/decode readiness;
 * no opacity, scrim, fake image, location reading, account photo or user post.
 * The caption exists only with actual decoded image readiness. */
@Composable
private fun HomeSwissIllustration(path: String, tag: String, caption: String,
    modifier: Modifier, height: Dp, tokens: DalveterSwissTokens, diagonal: Boolean, originalSwissMask: Boolean, showCaption:Boolean=true) {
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
                if(showCaption) Text(caption,modifier=Modifier.padding(horizontal=4.dp),
                    style=MaterialTheme.typography.labelSmall,color=tokens.mutedInk)
            }
        }
    }
}
