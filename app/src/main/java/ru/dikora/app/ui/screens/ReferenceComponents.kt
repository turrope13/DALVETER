package ru.dikora.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.appearance.AppearanceCardShape
import ru.dikora.app.ui.theme.*

@Composable
internal fun referenceShape() = RoundedCornerShape(
    if (LocalDalveterAppearanceSettings.current.cardShape == AppearanceCardShape.ROUNDED) DalveterRadius.card else 12.dp
)

@Composable
internal fun ReferenceHeading(title: String, modifier: Modifier = Modifier) {
    val ink = rememberDalveterSurfaces().swiss
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Spacer(Modifier.size(32.dp, 3.dp).background(ink.accent, CircleShape))
        Text(title, Modifier.semantics { heading() }, color = ink.ink,
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
internal fun ReferenceCard(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(14.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val surfaces = rememberDalveterSurfaces()
    val shape = referenceShape()
    val base = modifier.fillMaxWidth().clip(shape)
    Surface(
        modifier = if (onClick == null) base else base.heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick),
        color = if (elevated) surfaces.cardElevated else surfaces.swiss.panel,
        contentColor = surfaces.swiss.ink,
        shape = shape,
        border = BorderStroke(DalveterStroke.hairline, surfaces.swiss.hairline),
    ) {
        Column(Modifier.fillMaxWidth().padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
internal fun ReferenceArrow() {
    val surfaces = rememberDalveterSurfaces()
    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null,
        Modifier.size(26.dp).background(surfaces.cardSubtle, CircleShape).padding(4.dp),
        tint = surfaces.swiss.iconInk)
}

@Composable
internal fun ReferencePhotoRow(
    id: String, path: String?, modifier: Modifier, onClick: () -> Unit,
    photoModifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit,
) {
    ReferenceCard(modifier, elevated = true, contentPadding = PaddingValues(10.dp), onClick = onClick) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!path.isNullOrBlank()) {
                KnowledgeAssetImage(id, path, photoModifier.size(68.dp, 60.dp),
                    shape = RoundedCornerShape(12.dp), contentScale = ContentScale.Crop)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp), content = content)
            if (LocalDensity.current.fontScale <= 1.3f) ReferenceArrow()
        }
    }
}

@Composable
internal fun ReferenceFilter(
    selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, label: @Composable () -> Unit,
) {
    val surfaces = rememberDalveterSurfaces()
    val mint = if (surfaces.isLight) Color(0xFFBFE7D8) else Color(0xFF184B39)
    val green = if (surfaces.isLight) Color(0xFF072D20) else Color(0xFFE0FFF2)
    FilterChip(
        selected = selected, onClick = onClick, modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(20.dp), label = label,
        leadingIcon = if (selected) ({ Icon(Icons.Outlined.Check, null, Modifier.size(18.dp), tint = green) }) else null,
        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = mint, selectedLabelColor = green),
    )
}

@Composable
internal fun ReferenceNotice(text: String, modifier: Modifier = Modifier) {
    val ink = rememberDalveterSurfaces().swiss
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Spacer(Modifier.padding(top = 3.dp).size(3.dp, 16.dp).background(ink.accent, CircleShape))
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = ink.ink)
    }
}

@Composable
internal fun ReferenceEmpty(text: String) {
    ReferenceCard { ReferenceNotice(text) }
}

@Composable
internal fun ReferenceDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
) {
    AlertDialog(onDismissRequest, confirmButton, modifier = modifier, dismissButton = dismissButton,
        title = title, text = text, shape = referenceShape(),
        containerColor = rememberDalveterSurfaces().swiss.panel, tonalElevation = 0.dp)
}

@Composable
internal fun ReferenceGridRow(content: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(DalveterSpacing.sm), content = content)
}
