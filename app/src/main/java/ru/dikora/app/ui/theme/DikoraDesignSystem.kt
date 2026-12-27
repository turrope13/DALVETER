package ru.dikora.app.ui.theme

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.data.appearance.AppearanceMotion
import ru.dikora.app.data.appearance.AppearanceSettings

object DikoraPalette {
    val ForestGreen = Color(0xFF1F3D2E) // Reference primary deep pine green (#1E3A2B / #243927)
    val NatureGreen = Color(0xFF3B7057)
    val LimeAccent = Color(0xFFB8D3C0)
    val LakeBlue = Color(0xFF144B6B)
    val Sand = Color(0xFFD9C9B0)
    val Copper = Color(0xFFB86A3E)
    val WarmIvory = Color(0xFFF7F5EF) // Reference screen background (#F4F0E8)
    val PaleSage = Color(0xFFE2ECE0) // Reference module quick access background (#E2ECE0)
    val SageBadge = Color(0xFFCFDFBD) // Reference days status badge (#CFDFBD)
    val DarkQuickAction = Color(0xFF28462D) // Reference quick action tile (#28462D)
    val DeepInk = Color(0xFF17261F) // Reference headline text (#1E201F)
    val DarkBackground = Color(0xFF101E17)
    val DarkSurface = Color(0xFF192D23)
    val DarkElevatedSurface = Color(0xFF263E30)
    val DarkSurfaceVariant = Color(0xFF263E30)
    val LightSurface = Color(0xFFFFFCF6)
    val LightElevatedSurface = Color(0xFFFFFCF6)
    val LightBorder = Color(0xFFC9BAA1)
    val MutedGreen = Color(0xFF55685B)
    val LandscapeSky = Color(0xFF567B76)
    val LandscapeHorizon = Color(0xFFB5B998)
    val LandscapeSun = Color(0xFFE6D49A)
    val LandscapeRidge = Color(0xFF6B816B)
    val LandscapeForest = Color(0xFF294F3C)
    val OverlayInk = Color(0xFF001B12)
    val SoftIvory = Color(0xFFE8EFE5)
    val MistGreen = Color(0xFFB5C9A8)
}

object DikoraTokens {
    val pageGutter = 16.dp
    val pageGutterCompact = 12.dp
    val headerGutter = 16.dp
    val spaceTight = 4.dp
    val spaceSmall = 8.dp
    val spaceMedium = 16.dp
    val spaceLarge = 24.dp
    val spaceXLarge = 32.dp
    val controlHeight = 56.dp
    val heroMinimumHeight = 192.dp
    val touchTarget = 48.dp
    val iconSmall = 18.dp
    val iconMedium = 24.dp
    val iconLarge = 28.dp
    val cardRadius = RoundedCornerShape(16.dp)
    val cardRadiusLarge = RoundedCornerShape(24.dp)
    val tileRadius = RoundedCornerShape(16.dp)
    val controlRadius = RoundedCornerShape(12.dp)
    val subtleRadius = RoundedCornerShape(12.dp)
    val heroRadius = RoundedCornerShape(24.dp)
    val pillRadius = CircleShape

    /** Scrim over photographic hero cards: keeps white labels legible in light and dark themes. */
    val heroScrimColors = listOf(Color(0xB3102119), Color(0xEE102119))

    /** Scrim over compact asset tiles (76dp rows). */
    val tileScrimColors = listOf(Color(0xB3102119), Color(0xE6102119))
}

@Composable
fun DikoraModuleHeader(title: String, subtitle: String, icon: ImageVector, onBack: () -> Unit, modifier: Modifier = Modifier, fullWidthTitle: Boolean = false) {
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    BoxWithConstraints(modifier.fillMaxWidth().padding(horizontal = DikoraTokens.headerGutter, vertical = DikoraTokens.spaceSmall)) {
        val showIcon = showDikoraModuleHeaderIcon(maxWidth.value, fontScale)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.size(DikoraTokens.touchTarget)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад")
            }
            Column(Modifier.weight(1f).padding(start = DikoraTokens.spaceTight)) {
                Text(title, modifier = (if (fullWidthTitle) Modifier.fillMaxWidth() else Modifier).semantics { heading() }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, letterSpacing = 0.sp)
                if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (showIcon) Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(DikoraTokens.iconMedium))
        }
    }
}

/** Compact photographic module header; controls remain outside the image. */
@Composable
fun DikoraExpeditionHeader(title: String, subtitle: String, icon: ImageVector, assetPath: String, onBack: () -> Unit) {
    val screenHeightDp = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val showBanner = showDikoraExpeditionBanner(maxWidth.value, screenHeightDp, fontScale)
        Column(Modifier.fillMaxWidth()) {
            DikoraModuleHeader(title, subtitle, icon, onBack)
            if (showBanner) {
                Box(Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutter, vertical = 6.dp).clip(RoundedCornerShape(20.dp))) {
                    DikoraAssetImage(assetPath = assetPath, contentDescription = null,
                        modifier = Modifier.fillMaxWidth().height(104.dp), shape = RoundedCornerShape(20.dp))
                    Box(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(Color(0xF0173B2A), Color(0xB3173B2A)))))
                    Row(Modifier.align(Alignment.CenterStart).padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        DikoraNatureMark(Modifier.size(44.dp), Color.White)
                        Text("DALVETER", style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 2.sp), fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun DikoraScenicHeading(title: String, subtitle: String, assetPath: String, modifier: Modifier = Modifier) {
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    BoxWithConstraints(modifier.fillMaxWidth()) {
        if (stackDikoraSection(maxWidth.value, fontScale)) {
            Column(Modifier.fillMaxWidth().padding(vertical = DikoraTokens.spaceSmall),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).heightIn(min = 132.dp)) {
                DikoraAssetImage(assetPath, null, Modifier.matchParentSize(), shape = RoundedCornerShape(22.dp))
                Box(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(Color(0xF5102B1C), Color(0xB8102B1C)))))
                Column(Modifier.align(Alignment.BottomStart).padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(title, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.White)
                    if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                }
            }
        }
    }
}

@Composable
fun DikoraPageHeading(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(top = DikoraTokens.spaceLarge, bottom = DikoraTokens.spaceMedium)) {
        Text(title, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun DikoraSectionHeading(title: String, modifier: Modifier = Modifier, caption: String = "") {
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    BoxWithConstraints(modifier.fillMaxWidth()) {
        if (stackDikoraSection(maxWidth.value, fontScale)) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (caption.isNotBlank()) {
                    Text(caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(title, modifier = Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (caption.isNotBlank()) {
                    Spacer(Modifier.size(DikoraTokens.spaceSmall))
                    Text(caption, modifier = Modifier.weight(0.65f, fill = false), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun DikoraInputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    singleLine: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 5,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth().heightIn(min = adaptiveControlHeight()),
        enabled = enabled,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        keyboardOptions = keyboardOptions,
        leadingIcon = leadingIcon,
        label = { Text(label) },
        shape = DikoraTokens.controlRadius,
        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface
        )
    )
}

@Composable
fun DikoraSearchField(value: String, onValueChange: (String) -> Unit, label: String, modifier: Modifier = Modifier) {
    val focusManager = LocalFocusManager.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth().heightIn(min = adaptiveControlHeight()),
        singleLine = true,
        label = { Text(label) },
        shape = DikoraTokens.controlRadius,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        trailingIcon = if (value.isNotEmpty()) {
            { IconButton(onClick = { onValueChange("") }) {
                Icon(Icons.Rounded.Close, contentDescription = "Очистить: $label")
            } }
        } else null,
        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface
        )
    )
}

/** Keep shared controls comfortable when Android accessibility text is enlarged. */
@Composable
private fun adaptiveControlHeight(): Dp {
    val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    return dikoraControlHeightDp(scale).dp
}

@Composable
fun DikoraPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    content: @Composable RowScope.() -> Unit
) {
    Button(onClick, modifier.heightIn(min = adaptiveControlHeight()), enabled = enabled, colors = colors, shape = DikoraTokens.controlRadius, content = content)
}

@Composable
fun DikoraSecondaryButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    OutlinedButton(onClick, modifier.heightIn(min = adaptiveControlHeight()), enabled = enabled, shape = DikoraTokens.controlRadius, content = content)
}

@Composable
fun DikoraDestructiveButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    Button(
        onClick,
        modifier.heightIn(min = adaptiveControlHeight()),
        enabled = enabled,
        shape = DikoraTokens.controlRadius,
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
        content = content
    )
}

@Composable
fun DikoraConfirmationDialog(title: String, message: String, confirmLabel: String, destructive: Boolean = false, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, modifier = Modifier.semantics { heading() }) },
        text = { Text(message) },
        confirmButton = {
            if (destructive) DikoraDestructiveButton(onClick = onConfirm) { Text(confirmLabel) }
            else TextButton(onClick = onConfirm, modifier = Modifier.heightIn(min = adaptiveControlHeight())) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = adaptiveControlHeight())) { Text("Отмена") } }
    )
}

@Composable
fun DikoraEmptyState(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier) {
    DikoraCard(modifier) {
        Column(Modifier.fillMaxWidth().padding(DikoraTokens.spaceLarge), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(56.dp).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.pillRadius), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.size(DikoraTokens.spaceSmall))
            Text(title, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(body, modifier = Modifier.padding(top = DikoraTokens.spaceTight), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

/** Empty state with a decorative photograph and an optional next step. */
@Composable
fun DikoraIllustratedEmptyState(
    title: String,
    body: String,
    assetPath: String,
    fallbackIcon: ImageVector,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    DikoraCard(modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(DikoraTokens.spaceMedium),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val configuration = androidx.compose.ui.platform.LocalConfiguration.current
            if (configuration.screenHeightDp >= 480 && showDikoraDecorativeHeader(configuration.screenWidthDp, androidx.compose.ui.platform.LocalDensity.current.fontScale)) {
                DikoraAssetImage(assetPath = assetPath, contentDescription = null,
                    contentScale = if (assetPath.startsWith("visual/dv_state_")) ContentScale.Fit else ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(110.dp), shape = DikoraTokens.subtleRadius, fallbackIcon = fallbackIcon)
            } else {
                Icon(fallbackIcon, contentDescription = null, modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.size(DikoraTokens.spaceSmall))
            Text(title, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(
                body,
                modifier = Modifier.padding(top = DikoraTokens.spaceTight),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (action != null) {
                Spacer(Modifier.size(DikoraTokens.spaceSmall))
                action()
            }
        }
    }
}

@Composable
fun DikoraLoadingState(modifier: Modifier = Modifier, label: String = "Загружаем…") {
    Column(modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }.padding(DikoraTokens.spaceLarge), horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(modifier = Modifier.size(DikoraTokens.iconMedium), strokeWidth = 2.dp)
        Spacer(Modifier.size(DikoraTokens.spaceSmall))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
fun DikoraErrorState(message: String, modifier: Modifier = Modifier, retryLabel: String = "Повторить", onRetry: (() -> Unit)? = null) {
    Card(modifier = modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, shape = DikoraTokens.cardRadius,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Column(Modifier.fillMaxWidth().padding(DikoraTokens.spaceMedium), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Не удалось выполнить действие", modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
            if (onRetry != null) OutlinedButton(onClick = onRetry, modifier = Modifier.heightIn(min = adaptiveControlHeight()), shape = DikoraTokens.controlRadius, border = BorderStroke(1.dp, MaterialTheme.colorScheme.onErrorContainer)) { Text(retryLabel, color = MaterialTheme.colorScheme.onErrorContainer) }
        }
    }
}

@Composable
fun DikoraCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier = modifier, shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), content = content)
}

@Composable
fun DikoraClickableCard(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(onClick = onClick, modifier = modifier.heightIn(min = adaptiveControlHeight()), shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), content = content)
}

// ==========================================
// UNIFIED DESIGN SYSTEM (STAGE 38 / 45)
// ==========================================

@Composable
fun LogoMark(size: Dp, inverse: Boolean = false, modifier: Modifier = Modifier) {
    val background = if (inverse) DikoraPalette.WarmIvory else DikoraPalette.ForestGreen
    val foreground = if (inverse) DikoraPalette.ForestGreen else DikoraPalette.WarmIvory
    Box(
        modifier = modifier
            .size(size)
            .background(background, RoundedCornerShape(size * 0.29f)),
        contentAlignment = Alignment.Center
    ) {
        DikoraNatureMark(Modifier.size(size * 0.78f), foreground)

    }
}

/** Scalable brand artwork, independent of bitmap density. */
@Composable
fun DikoraNatureMark(modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.primary) {
    Icon(
        painter = androidx.compose.ui.res.painterResource(ru.dikora.app.R.drawable.ic_dalveter_mark),
        contentDescription = null,
        modifier = modifier,
        tint = tint
    )
}

@Composable
fun PineTreeIcon(modifier: Modifier = Modifier, tint: Color = Color.White) {
    Canvas(modifier = modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.5f, h * 0.08f)
            lineTo(w * 0.76f, h * 0.36f)
            lineTo(w * 0.65f, h * 0.36f)
            lineTo(w * 0.86f, h * 0.62f)
            lineTo(w * 0.73f, h * 0.62f)
            lineTo(w * 0.94f, h * 0.86f)
            lineTo(w * 0.56f, h * 0.86f)
            lineTo(w * 0.56f, h * 0.98f)
            lineTo(w * 0.44f, h * 0.98f)
            lineTo(w * 0.44f, h * 0.86f)
            lineTo(w * 0.06f, h * 0.86f)
            lineTo(w * 0.27f, h * 0.62f)
            lineTo(w * 0.14f, h * 0.62f)
            lineTo(w * 0.35f, h * 0.36f)
            lineTo(w * 0.24f, h * 0.36f)
            close()
        }
        drawPath(path, color = tint)
    }
}

@Composable
fun LeafIcon(modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.primary) {
    Canvas(modifier = modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.8f, h * 0.12f)
            cubicTo(w * 0.7f, h * 0.12f, w * 0.32f, h * 0.22f, w * 0.18f, h * 0.5f)
            cubicTo(w * 0.08f, h * 0.7f, w * 0.14f, h * 0.86f, w * 0.32f, h * 0.94f)
            cubicTo(w * 0.52f, h * 1.0f, w * 0.78f, h * 0.92f, w * 0.9f, h * 0.7f)
            cubicTo(w * 1.02f, h * 0.48f, w * 0.96f, h * 0.22f, w * 0.8f, h * 0.12f)
            close()
        }
        drawPath(path, color = tint, style = Stroke(width = 2.dp.toPx()))
        val vein = Path().apply {
            moveTo(w * 0.22f, h * 0.88f)
            quadraticTo(w * 0.48f, h * 0.58f, w * 0.78f, h * 0.22f)
        }
        drawPath(vein, color = tint, style = Stroke(width = 1.8.dp.toPx()))
    }
}

@Composable
fun AppHeader(title: String, subtitle: String, icon: ImageVector, onBack: () -> Unit, modifier: Modifier = Modifier) =
    DikoraModuleHeader(title, subtitle, icon, onBack, modifier)

@Composable
fun AppHeader(
    modifier: Modifier = Modifier,
    onNotificationClick: (() -> Unit)? = null,
    hasUnreadNotifications: Boolean = false,
    actionIcon: ImageVector = Icons.Rounded.Notifications,
    actionDescription: String = "Уведомления"
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = DikoraTokens.pageGutter, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LogoMark(size = 36.dp)
        Spacer(Modifier.width(10.dp))
        Text(
            "DALVETER",
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 1.2.sp),
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.primary
        )
        if (onNotificationClick != null)
        Box {
            IconButton(
                onClick = onNotificationClick,
                modifier = Modifier.size(48.dp).semantics { if (hasUnreadNotifications) stateDescription = "Есть непрочитанные" }
            ) {
                Icon(
                    actionIcon,
                    contentDescription = actionDescription,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(24.dp)
                )
            }
            if (hasUnreadNotifications) Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 10.dp)
                    .size(8.dp)
                    .background(DikoraPalette.NatureGreen, CircleShape)
            )
        }
    }
}

@Composable
fun PageHeader(title: String, subtitle: String, modifier: Modifier = Modifier) =
    DikoraPageHeading(title, subtitle, modifier)

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    caption: String = "",
    actionText: String = "",
    onActionClick: (() -> Unit)? = null
) {
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    val headingContent: @Composable () -> Unit = {
        Text(title, modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        if (caption.isNotBlank()) Text(caption, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    val action: @Composable () -> Unit = {
        if (actionText.isNotBlank()) {
            if (onActionClick != null) {
                TextButton(onClick = onActionClick, modifier = Modifier.heightIn(min = adaptiveControlHeight())) {
                    Text(actionText, style = MaterialTheme.typography.labelLarge)
                }
            } else {
                Text(actionText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        if (stackDikoraSection(maxWidth.value, fontScale)) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceTight)) {
                Column { headingContent() }
                action()
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceTight)) { headingContent() }
                if (actionText.isNotBlank()) Box(Modifier.weight(0.65f, fill = false), contentAlignment = Alignment.CenterEnd) { action() }
            }
        }
    }
}

@Composable
fun PrimaryButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) =
    DikoraPrimaryButton(onClick, modifier, enabled, content = content)

@Composable
fun SecondaryButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) =
    DikoraSecondaryButton(onClick, modifier, enabled, content = content)

@Composable
fun SearchField(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier, label: String = "Поиск") =
    DikoraSearchField(value, onValueChange, label, modifier)

@Composable
fun EmptyState(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier) =
    DikoraEmptyState(icon, title, body, modifier)

@Composable
fun LoadingState(modifier: Modifier = Modifier, label: String = "Загружаем…") =
    DikoraLoadingState(modifier = modifier, label = label)

@Composable
fun ErrorState(message: String, modifier: Modifier = Modifier, retryLabel: String = "Повторить", onRetry: (() -> Unit)? = null) =
    DikoraErrorState(message = message, modifier = modifier, retryLabel = retryLabel, onRetry = onRetry)

@Composable
fun ConfirmationDialog(title: String, message: String, confirmLabel: String, destructive: Boolean = false, onConfirm: () -> Unit, onDismiss: () -> Unit) =
    DikoraConfirmationDialog(title, message, confirmLabel, destructive, onConfirm, onDismiss)

@Composable
fun ModuleCard(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        shape = DikoraTokens.cardRadius,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        modifier = modifier.heightIn(min = adaptiveControlHeight())
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(DikoraTokens.iconLarge)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                maxLines = Int.MAX_VALUE,
                overflow = TextOverflow.Clip
            )
        }
    }
}

@Composable
fun ModuleCard(
    title: String,
    subtitle: String,
    moduleTag: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    DikoraClickableCard(onClick = onClick, modifier = modifier) {
        DikoraAdaptiveCardBody(icon = icon, accent = false, arrow = false) {
            Text(title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyLarge)
            if (moduleTag.isNotBlank()) {
                Surface(shape = RoundedCornerShape(4.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)) {
                    Text(moduleTag, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                }
            }
            if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DikoraAdaptiveCardBody(icon: ImageVector, accent: Boolean, arrow: Boolean, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth().padding(DikoraTokens.spaceMedium)) {
        val stacked = preferStackedStatusPanel(maxWidth.value, fontScale)
        val symbol: @Composable () -> Unit = {
            Box(Modifier.size(44.dp).background(
                if (accent) colors.primary.copy(alpha = 0.15f) else colors.secondary.copy(alpha = 0.12f),
                DikoraTokens.controlRadius), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(22.dp))
            }
        }
        if (stacked) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceTight)) {
                symbol()
                content()
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                symbol()
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceTight), content = content)
                if (arrow) Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null,
                    tint = colors.onSurfaceVariant.copy(alpha = 0.6f), modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun DetailCard(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String = "",
    content: @Composable ColumnScope.() -> Unit
) {
    DikoraCard(modifier = modifier) {
        Column(Modifier.fillMaxWidth().padding(DikoraTokens.spaceMedium)) {
            Text(title, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (subtitle.isNotBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
            }
            content()
        }
    }
}

object DikoraAssetBitmapCache {
    private val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }
    fun get(path: String): Bitmap? = synchronized(cache) { cache.get(path) }
    fun put(path: String, bitmap: Bitmap) {
        synchronized(cache) {
            // An oversized bitmap would evict the entire useful cache before evicting itself.
            if (bitmap.allocationByteCount <= cache.maxSize()) cache.put(path, bitmap)
        }
    }
    fun drop(cacheKey: String) { synchronized(cache) { cache.remove(cacheKey) } }
    fun clear() { synchronized(cache) { cache.evictAll() } }
    fun key(assetPath: String, maxEdge: Int) = "${boundedDikoraImageEdge(maxEdge)}:$assetPath"
    suspend fun prefetch(context: android.content.Context, assetPath: String, maxEdge: Int): Bitmap? =
        getOrDecode(key(assetPath, maxEdge)) { decodeDikoraAsset(context, assetPath, boundedDikoraImageEdge(maxEdge)) }
    private val decodeLocks = Array(16) { kotlinx.coroutines.sync.Mutex() }
    suspend fun getOrDecode(path: String, decode: () -> Bitmap?): Bitmap? {
        get(path)?.let { return it }
        val lock = decodeLocks[(path.hashCode() and Int.MAX_VALUE) % decodeLocks.size]
        lock.lock()
        try {
            get(path)?.let { return it }
            return dikoraImageDecodeLimiter.run {
                ru.dikora.app.data.core.PerformanceMonitor.session.measure("Декодирование изображения") {
                    decode()?.also { put(path, it) }
                }
            }
        } finally {
            lock.unlock()
        }
    }
}

/** Bundled species photos are already capped at 1024 px, so the list can skip a bounds pass. */
internal fun decodeDikoraAsset(context: android.content.Context, assetPath: String, decodeEdge: Int): Bitmap? = try {
    val sample = if (assetPath.startsWith("knowledge/photos/")) {
        dikoraImageSampleSize(1024, 1024, decodeEdge)
    } else {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        dikoraImageSampleSize(bounds.outWidth, bounds.outHeight, decodeEdge)
    }
    val options = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = if (assetPath.startsWith("knowledge/photos/") && decodeEdge <= KNOWLEDGE_THUMBNAIL_EDGE) {
            Bitmap.Config.RGB_565
        } else Bitmap.Config.ARGB_8888
    }
    context.assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, options) }?.let { decoded ->
        if (!dikoraDecodedImageFits(decoded.width, decoded.height, decoded.allocationByteCount, decodeEdge)) {
            decoded.recycle()
            return null
        }
        // Five tiles share a visible sheet divider at row 222 of 243.
        when (assetPath) {
            "visual/gear_binoculars.webp", "visual/gear_compass.webp",
            "visual/gear_flashlight.webp", "visual/gear_gps_receiver.webp",
            "visual/gear_headlamp.webp" -> Bitmap.createBitmap(
                decoded, 0, 0, decoded.width, (decoded.height * 221 / 243).coerceAtLeast(1)
            ).also { if (it !== decoded) decoded.recycle() }
            else -> decoded
        }
    }
} catch (_: OutOfMemoryError) {
    DikoraAssetBitmapCache.clear()
    null
} catch (cancelled: kotlinx.coroutines.CancellationException) {
    throw cancelled
} catch (_: Exception) {
    null
}

@Composable
fun DikoraAssetImage(
    assetPath: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    shape: androidx.compose.ui.graphics.Shape = DikoraTokens.cardRadius,
    fallbackIcon: ImageVector? = null,
    maxEdge: Int = 1600
) {
    val cacheKey = DikoraAssetBitmapCache.key(assetPath, maxEdge)
    androidx.compose.runtime.key(cacheKey) {
    val context = LocalContext.current
    val cachedBitmap = remember(cacheKey) { DikoraAssetBitmapCache.get(cacheKey) }
    val bitmap by produceState<Bitmap?>(initialValue = cachedBitmap, key1 = cacheKey) {
        if (cachedBitmap != null) {
            value = cachedBitmap
            return@produceState
        }
        val loaded = withContext(Dispatchers.IO) {
            DikoraAssetBitmapCache.prefetch(context, assetPath, maxEdge)
        }
        value = loaded
    }

    val image = bitmap
    if (image != null) {
        Image(
            bitmap = remember(image) { image.asImageBitmap() },
            contentDescription = contentDescription,
            modifier = modifier.clip(shape),
            contentScale = contentScale
        )
    } else if (fallbackIcon != null) {
        Box(
            modifier = modifier
                .clip(shape)
                .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                fallbackIcon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(DikoraTokens.iconMedium)
            )
        }
    } else {
        Box(
            modifier = modifier
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
        )
    }
    }
}

// ==========================================
// UNIFIED EXTENDED SYSTEM (STAGE 43)
// ==========================================

enum class StatusBadgeTone {
    ACTIVE,
    PAUSED,
    COMPLETED,
    WARNING,
    ERROR,
    SAGE
}

@Composable
fun StatusBadge(
    text: String,
    tone: StatusBadgeTone,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape
) {
    val (containerColor, contentColor) = when (tone) {
        StatusBadgeTone.ACTIVE -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        StatusBadgeTone.PAUSED -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        StatusBadgeTone.COMPLETED -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        StatusBadgeTone.WARNING -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        StatusBadgeTone.ERROR -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        StatusBadgeTone.SAGE -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    }
    StatusBadge(text = text, modifier = modifier, containerColor = containerColor, contentColor = contentColor, shape = shape)
}

@Composable
fun StatusBadge(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
    contentColor: Color = MaterialTheme.colorScheme.primary,
    shape: Shape = CircleShape
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = containerColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun SectionDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = DikoraTokens.spaceSmall)
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
    )
}

@Composable
fun FormField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    singleLine: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 5,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    leadingIcon: (@Composable () -> Unit)? = null
) = DikoraInputField(
    value = value,
    onValueChange = onValueChange,
    label = label,
    modifier = modifier,
    enabled = enabled,
    singleLine = singleLine,
    minLines = minLines,
    maxLines = maxLines,
    keyboardOptions = keyboardOptions,
    leadingIcon = leadingIcon
)

@Composable
fun ActionCard(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconContent: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = DikoraTokens.tileRadius,
        colors = CardDefaults.cardColors(
            containerColor = DikoraPalette.DarkQuickAction
        ),
        modifier = modifier.heightIn(min = adaptiveControlHeight())
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (iconContent != null) {
                iconContent()
            } else if (icon != null) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(DikoraTokens.iconMedium)
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                title,
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = Int.MAX_VALUE,
                overflow = TextOverflow.Clip
            )
        }
    }
}

@Composable
fun InformationBanner(
    modifier: Modifier = Modifier,
    title: String = "ЛИЧНАЯ ЭКОСИСТЕМА",
    subtitle: String = "ДИКОЙ ПРИРОДЫ",
    assetPath: String = "images/knowledge_hero.jpg",
    onClick: (() -> Unit)? = null
) {
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    val bannerModifier = modifier.fillMaxWidth().heightIn(min = 68.dp)
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    val content: @Composable ColumnScope.() -> Unit = {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutter, vertical = DikoraTokens.spaceSmall)) {
            val stacked = stackDikoraSection(maxWidth.value, fontScale)
            val illustration = showDikoraContainerIllustration(maxWidth.value, fontScale)
            if (stacked) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary)
                    if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (onClick != null) Icon(Icons.Rounded.ChevronRight, contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                }
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)) {
                    Box(Modifier.size(38.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), CircleShape),
                        contentAlignment = Alignment.Center) {
                        LeafIcon(tint = MaterialTheme.colorScheme.primary)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary)
                        if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (illustration) {
                        DikoraAssetImage(assetPath = assetPath, contentDescription = null,
                            modifier = Modifier.size(width = 72.dp, height = 52.dp), shape = DikoraTokens.controlRadius)
                    }
                    if (onClick != null) Icon(Icons.Rounded.ChevronRight, contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
    if (onClick != null) Card(onClick = onClick, modifier = bannerModifier,
        shape = DikoraTokens.cardRadius, colors = colors, content = content)
    else Card(modifier = bannerModifier, shape = DikoraTokens.cardRadius, colors = colors, content = content)
}

@Composable
fun ActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Boolean = false
) {
    DikoraClickableCard(onClick = onClick, modifier = modifier) {
        DikoraAdaptiveCardBody(icon = icon, accent = accent, arrow = true) {
            Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
            if (subtitle.isNotBlank()) Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun ActionCard(
    modifier: Modifier,
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    ActionCard(title = title, subtitle = subtitle, icon = icon, onClick = onClick, modifier = modifier)
}

@Composable
fun PhotoCard(
    modifier: Modifier = Modifier,
    photoFile: File? = null,
    assetPath: String? = null,
    title: String? = null,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null
) {
    val photoContent: @Composable ColumnScope.() -> Unit = {
        Column {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
            ) {
                if (assetPath != null) {
                    DikoraAssetImage(
                        assetPath = assetPath,
                        contentDescription = null,
                        modifier = Modifier.matchParentSize(),
                        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                    )
                } else {
                    val bitmap by androidx.compose.runtime.key(photoFile?.absolutePath) {
                        produceState<Bitmap?>(initialValue = null, photoFile) {
                            value = withContext(Dispatchers.IO) {
                                photoFile?.let { file ->
                                    dikoraImageDecodeLimiter.run {
                                    try {
                                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                                        BitmapFactory.decodeFile(file.absolutePath, bounds)
                                        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) null
                                        else {
                                            val sample = dikoraImageSampleSize(bounds.outWidth, bounds.outHeight)
                                            BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply {
                                                inSampleSize = sample
                                                inPreferredConfig = Bitmap.Config.ARGB_8888
                                            })?.let { decoded ->
                                                if (dikoraDecodedImageFits(decoded.width, decoded.height, decoded.allocationByteCount, DIKORA_IMAGE_MAX_EDGE)) decoded
                                                else { decoded.recycle(); null }
                                            }
                                        }
                                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                        throw cancelled
                                    } catch (_: Exception) {
                                        null
                                    }
                                    }
                                }
                            }
                        }
                    }
                    val decoded = bitmap
                    if (decoded != null) {
                        Image(
                            bitmap = decoded.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier.matchParentSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Box(
                            Modifier
                                .matchParentSize()
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.PhotoCamera,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                }
            }
            if (!title.isNullOrBlank() || !subtitle.isNullOrBlank()) {
                Column(Modifier.padding(DikoraTokens.spaceMedium)) {
                    if (!title.isNullOrBlank()) {
                        Text(
                            title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (!subtitle.isNullOrBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
    if (onClick != null) {
        DikoraClickableCard(onClick = onClick, modifier = modifier, content = photoContent)
    } else {
        DikoraCard(modifier = modifier, content = photoContent)
    }
}

@Composable
internal fun DikoraBottomNavigation(
    selectedTab: ru.dikora.app.AppTab,
    onSelectTab: (ru.dikora.app.AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val appearance = LocalDalveterAppearanceSettings.current
    val baseColors = MaterialTheme.colorScheme
    // Keep an independent navigation accent contrast-corrected by the same palette
    // resolver as the rest of the app; null inherits the current theme exactly.
    val colors = remember(baseColors, appearance.navigationAccentHex) {
        appearanceColorScheme(baseColors, appearance.navigationAccentHex,
            dark = baseColors.background.luminance() < 0.5f)
    }
    val active = colors.primary
    val inactive = colors.onSurfaceVariant
    val animateIndicator = appearance.motion == AppearanceMotion.SYSTEM && dikoraAnimationsEnabled()
    val premium = isDalveterPremiumAppearance(appearance)
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    // Preserve restored legacy root destinations while presenting the approved five-item shell.
    val visibleSelected = when (selectedTab) {
        ru.dikora.app.AppTab.DIARY -> ru.dikora.app.AppTab.OUTING
        ru.dikora.app.AppTab.PROFILE -> ru.dikora.app.AppTab.MORE
        else -> selectedTab
    }
    // The map's own selected shell and every legacy presentation retain byte-identical rendering.
    val swiss = LocalDalveterVisualGrammar.current == DalveterVisualGrammar.SWISS &&
        visibleSelected != ru.dikora.app.AppTab.PLACES
    val swissTokens = if (swiss) resolveDalveterSwissPresentation(colors,
        appearance.copy(accentHex = appearance.navigationAccentHex ?: appearance.accentHex)) else null
    val items = listOf(
        NavigationDestination("Главная", DalveterIconKey.NAV_HOME,
            visibleSelected == ru.dikora.app.AppTab.HOME) { onSelectTab(ru.dikora.app.AppTab.HOME) },
        NavigationDestination("Карта", DalveterIconKey.NAV_MAP,
            visibleSelected == ru.dikora.app.AppTab.PLACES) { onSelectTab(ru.dikora.app.AppTab.PLACES) },
        NavigationDestination("Выезд", DalveterIconKey.NAV_OUTING,
            visibleSelected == ru.dikora.app.AppTab.OUTING) { onSelectTab(ru.dikora.app.AppTab.OUTING) },
        NavigationDestination("Инструменты", DalveterIconKey.NAV_TOOLS,
            visibleSelected == ru.dikora.app.AppTab.TOOLS) { onSelectTab(ru.dikora.app.AppTab.TOOLS) },
        NavigationDestination("Ещё", DalveterIconKey.NAV_MORE,
            visibleSelected == ru.dikora.app.AppTab.MORE) { onSelectTab(ru.dikora.app.AppTab.MORE) }
    )
    DalveterShellNavigationChrome(swissTokens, colors, appearance, baseColors.background, modifier) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val widthDp = maxWidth.value
            val compactLabels = preferStackedDikoraContent(widthDp.toInt(), fontScale)
            val policyIconsOnly = useIconOnlyDikoraNavigation(widthDp, fontScale, items.size)
            val referenceDock=swiss && appearance.basePalette==ru.dikora.app.data.appearance.AppearanceBasePalette.SWISS && widthDp>=390f && fontScale>0f && fontScale<=1.05f
            val preferredStyle = if(referenceDock) MaterialTheme.typography.labelMedium.copy(fontSize=13.sp,lineHeight=16.sp)
                else if (compactLabels) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium
            val density = androidx.compose.ui.platform.LocalDensity.current
            val textMeasurer = rememberTextMeasurer(cacheSize = items.size * 4)
            // Equal cells are the interaction geometry. Only labels may extend into spare inter-label
            // space, never move an icon or a touch target, and never overlap an adjacent label.
            // Measure both selection weights so a bold selection cannot reflow the bar.
            fun labelExtent(layout: androidx.compose.ui.text.TextLayoutResult): Pair<Int, Int> {
                // The integer layout size can be rounded down relative to the paragraph or glyph line.
                // Use the largest actual unconstrained extent instead of imposing an exact rounded height.
                val lineWidth = if (layout.lineCount > 0) layout.getLineRight(0) - layout.getLineLeft(0) else 0f
                val lineBottom = if (layout.lineCount > 0) layout.getLineBottom(0) else 0f
                return kotlin.math.ceil(maxOf(layout.size.width.toFloat(), layout.multiParagraph.width, lineWidth)).toInt() to
                    kotlin.math.ceil(maxOf(layout.size.height.toFloat(), layout.multiParagraph.height, lineBottom)).toInt()
            }
            fun measureLabels(style: TextStyle) = items.map { item ->
                val medium = labelExtent(textMeasurer.measure(AnnotatedString(item.title),
                    style = style.copy(fontWeight = FontWeight.Medium, textAlign = TextAlign.Center), softWrap = false, maxLines = 1))
                val bold = labelExtent(textMeasurer.measure(AnnotatedString(item.title),
                    style = style.copy(fontWeight = FontWeight.Bold, textAlign = TextAlign.Center), softWrap = false, maxLines = 1))
                maxOf(medium.first, bold.first) to maxOf(medium.second, bold.second)
            }
            // Use the narrowest possible integer cell, four dp of final visual gap, two dp of
            // label-width headroom per pair and two pixels for centering/rounding.
            val cellWidthPx = if (policyIconsOnly) 0 else with(density) { maxWidth.roundToPx() } / items.size
            val clearancePx = with(density) { 6.dp.toPx() } + 2f
            fun labelsFit(sizes: List<Pair<Int, Int>>): Boolean {
                if (sizes.size != items.size || cellWidthPx <= 0) return false
                if ((cellWidthPx - sizes.first().first) / 2f < clearancePx ||
                    (cellWidthPx - sizes.last().first) / 2f < clearancePx) return false
                return sizes.zipWithNext().all { (left, right) ->
                    cellWidthPx - (left.first + right.first) / 2f >= clearancePx
                }
            }
            val preferredSizes = if (policyIconsOnly) emptyList() else measureLabels(preferredStyle)
            // Use one uniform smaller type size if the full preferred labels do not fit. Do not
            // abbreviate or squeeze just the long word. Large text policy remains icons-only.
            val useSmallLabels = !policyIconsOnly && !labelsFit(preferredSizes) && preferredStyle.fontSize.value > 11f
            val labelStyle = if (useSmallLabels) preferredStyle.copy(fontSize = 11.sp) else preferredStyle
            val labelSizes = if (useSmallLabels) measureLabels(labelStyle) else preferredSizes
            val iconsOnly = policyIconsOnly || !labelsFit(labelSizes)
            val labelHeight = if (iconsOnly) 0.dp else with(density) { labelSizes.maxOf { it.second }.toDp() + 4.dp }
            val tabHeight = if (iconsOnly) 48.dp else maxOf(if(referenceDock)66.dp else 64.dp, 28.dp + 12.dp + labelHeight)
            // The approved floating pill is wider only where the equal cells can safely fit it.
            // Compact / large-font navigation retains the established 40dp decorative slot.
            val visualPillWidth = if (premium && !iconsOnly && widthDp >= 340f) 52.dp else 40.dp
            val visualIconSize = if (premium && visualPillWidth > 40.dp) 23.dp else 22.dp
            val contentWidth = dikoraNavigationContentWidth(widthDp, items.size).dp
            val navigationRow = if (contentWidth > maxWidth) Modifier.horizontalScroll(rememberScrollState()).width(contentWidth) else Modifier.fillMaxWidth()
            Row(navigationRow.selectableGroup(),
                verticalAlignment = Alignment.CenterVertically) {
                items.forEachIndexed { index, item ->
                    // Selection, accessible names, contrast-safe glyph tint and click targets
                    // update immediately. Only the decorative fill of the incoming pill eases in.
                    val indicatorOpacity = if (animateIndicator && !swiss) {
                        animateFloatAsState(targetValue = if (item.selected) 1f else 0.62f,
                            animationSpec = if (premium) spring(dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMedium) else tween(durationMillis = 160),
                            label = "navigationIndicator").value.coerceIn(0f, 1f)
                    } else 1f
                    Column(
                        Modifier.weight(1f).heightIn(min = tabHeight)
                            .selectable(selected = item.selected, onClick = item.open, role = Role.Tab)
                            .then(if (iconsOnly) Modifier.semantics { contentDescription = item.title } else Modifier)
                            .then(if (swiss) Modifier else Modifier.padding(horizontal = 2.dp, vertical = 6.dp)),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        if (swissTokens != null) {
                            Box(Modifier.fillMaxWidth().padding(horizontal = if(referenceDock)6.dp else 8.dp).height(2.dp)
                                .then(if (item.selected) Modifier.background(swissTokens.accent)
                                    .dvTestTag("dv_nav_swiss_selected_$index") else Modifier))
                            Spacer(Modifier.height(5.dp))
                        }
                        Box(Modifier.size(width = if (swiss) 36.dp else visualPillWidth, height = 28.dp)
                            .dvTestTag("dv_nav_icon_$index")
                            .background(if (item.selected && !swiss) colors.primaryContainer.copy(alpha = indicatorOpacity) else Color.Transparent, DikoraTokens.pillRadius),
                            contentAlignment = Alignment.Center) {
                            val ink = if (swissTokens != null) (if (item.selected) swissTokens.accentText else swissTokens.iconInk) else null
                            if (swiss && item.iconKey == DalveterIconKey.NAV_OUTING &&
                                appearance.iconStyle == ru.dikora.app.data.appearance.AppearanceIconStyle.OUTLINE) {
                                Canvas(Modifier.size(if(referenceDock)26.dp else 24.dp)) {
                                    val p = Path().apply {
                                        moveTo(size.width*.5f, size.height*.1f); lineTo(size.width*.92f, size.height*.9f)
                                        lineTo(size.width*.08f, size.height*.9f); close()
                                        moveTo(size.width*.37f, size.height*.9f); lineTo(size.width*.5f, size.height*.62f)
                                        lineTo(size.width*.63f, size.height*.9f)
                                    }
                                    drawPath(p, ink ?: inactive, style = Stroke(width = 1.8.dp.toPx()))
                                }
                            } else DalveterStyledIcon(
                                key = if (swiss && item.iconKey == DalveterIconKey.NAV_MAP &&
                                    appearance.iconStyle == ru.dikora.app.data.appearance.AppearanceIconStyle.OUTLINE) DalveterIconKey.LOCATION else item.iconKey,
                                contentDescription = null,
                                tint = ink ?: (if (item.selected) colors.onPrimaryContainer else inactive),
                                modifier = Modifier.size(if(referenceDock)26.dp else if (swiss) 24.dp else visualIconSize))
                        }
                        if (!iconsOnly) Box(Modifier.fillMaxWidth().heightIn(min = labelHeight), contentAlignment = Alignment.Center) {
                            // Required measured label width gives the text itself sufficient constraints, even
                            // when it is wider than its equal touch cell. Compose centers that child in the cell.
                            // Let the label grow vertically if the real font needs more than its measured minimum.
                            val requiredLabelWidth = with(density) { labelSizes[index].first.toDp() + 2.dp }
                            Text(item.title,
                                modifier = Modifier.requiredWidth(requiredLabelWidth),
                                style = labelStyle.copy(fontWeight = if (item.selected) FontWeight.Bold else FontWeight.Medium,
                                    textAlign = TextAlign.Center),
                                color = if (swissTokens != null) (if (item.selected) swissTokens.accentText else swissTokens.ink)
                                    else if (item.selected) active else inactive,
                                softWrap = false, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DalveterShellNavigationChrome(
    swiss: DalveterSwissTokens?, colors: ColorScheme, appearance: AppearanceSettings,
    backdrop: Color, modifier: Modifier, content: @Composable BoxScope.() -> Unit,
) {
    if (swiss == null) {
        DalveterNavigationChrome(colors = colors, appearance = appearance, backdropColor = backdrop,
            modifier = modifier.windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 8.dp, vertical = 4.dp)
                .dvTestTag("dv_nav_glass_surface"), content = content)
    } else {
        Column(modifier.fillMaxWidth().background(swiss.canvas).windowInsetsPadding(WindowInsets.navigationBars)
            .dvTestTag("dv_nav_swiss_surface")) {
            Spacer(Modifier.fillMaxWidth().height(1.dp).background(swiss.divider))
            Box(Modifier.fillMaxWidth(), content = content)
        }
    }
}

/** For the premium dock, preserve enough contrast for the weaker of its two
 * real text roles. Legacy rendering continues to use the established primary. */
internal fun dalveterNavigationChromeForeground(colors: ColorScheme, premium: Boolean): Color {
    if (!premium) return colors.primary
    fun contrast(color: Color): Float {
        val x = color.luminance()
        val y = colors.surface.luminance()
        return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
    }
    return if (contrast(colors.onSurfaceVariant) < contrast(colors.primary))
        colors.onSurfaceVariant else colors.primary
}

/** Shared dock chrome: use this exact renderer for both the actual navigation and its preview. */
@Composable
internal fun DalveterNavigationChrome(
    colors: ColorScheme,
    appearance: AppearanceSettings,
    modifier: Modifier = Modifier,
    backdropColor: Color = colors.background,
    content: @Composable BoxScope.() -> Unit
) {
    val premium = isDalveterPremiumAppearance(appearance)
    val shape = RoundedCornerShape(if (premium) 25.dp else 24.dp)
    val finish = when (appearance.glassMode) {
        AppearanceGlassMode.OFF -> DalveterGlassFinish.OFF
        AppearanceGlassMode.FROST -> DalveterGlassFinish.FROST
        AppearanceGlassMode.CLEAR -> DalveterGlassFinish.CLEAR
    }
    val intensity = appearance.glassIntensity.coerceIn(0, 100)
    // OFF and zero intensity retain the premium opaque dock shadow. Active glass
    // uses the shared panel's bounded shadow instead; never stack two shadows.
    val dockShadow = if (finish == DalveterGlassFinish.OFF || intensity == 0)
        Modifier.shadow(if (premium) 3.dp else 2.dp, shape, clip = false) else Modifier
    DalveterGlassChrome(
        modifier = modifier.then(dockShadow),
        shape = shape,
        containerColor = colors.surface,
        // The actual active/inactive labels keep explicit colors. Protect the weaker
        // role in the premium gradient, not merely the nominal accent.
        contentColor = dalveterNavigationChromeForeground(colors, premium),
        outlineColor = colors.outlineVariant,
        effectsEnabled = true,
        depth = DalveterGlassDepth.PANEL,
        backdropColor = backdropColor,
        glassMode = finish,
        intensity = intensity,
        softDecorativeRim = premium,
        content = content,
    )
}

private data class NavigationDestination(
    val title: String,
    val iconKey: DalveterIconKey,
    val selected: Boolean,
    val open: () -> Unit
)

@Composable
fun DikoraFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = label,
        modifier = modifier.heightIn(min = adaptiveControlHeight()),
        enabled = enabled,
        leadingIcon = leadingIcon,
        shape = DikoraTokens.controlRadius,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
            containerColor = MaterialTheme.colorScheme.surface,
            labelColor = MaterialTheme.colorScheme.onSurface,
            iconColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    )
}


