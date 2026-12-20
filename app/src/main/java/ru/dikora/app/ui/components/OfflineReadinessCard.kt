package ru.dikora.app.ui.components

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ru.dikora.app.ui.theme.DikoraTheme
import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.dikoraControlHeightDp

internal enum class OfflineReadinessStatus { READY, ATTENTION, UNKNOWN }

internal class OfflineReadinessAction(val label: String, val onClick: () -> Unit)

/**
 * The caller supplies localized text and the verified state. This component does not check the
 * device or imply that an entire trip is safe. Only its explicit optional action is interactive.
 */
@Composable
internal fun OfflineReadinessCard(
    title: String,
    status: OfflineReadinessStatus,
    statusLabel: String,
    detail: String,
    modifier: Modifier = Modifier,
    action: OfflineReadinessAction? = null,
) {
    val colors = MaterialTheme.colorScheme
    val (container, content, statusIcon) = when (status) {
        OfflineReadinessStatus.READY -> Triple(colors.primaryContainer, colors.onPrimaryContainer, Icons.Filled.CheckCircle)
        OfflineReadinessStatus.ATTENTION -> Triple(colors.tertiaryContainer, colors.onTertiaryContainer, Icons.Filled.Warning)
        OfflineReadinessStatus.UNKNOWN -> Triple(colors.surfaceVariant, colors.onSurfaceVariant, Icons.Filled.Info)
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = DikoraTokens.cardRadius,
        color = container,
        contentColor = content,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(DikoraTokens.spaceMedium),
            verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall),
        ) {
            Text(title, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            Icon(statusIcon, contentDescription = null, modifier = Modifier.size(DikoraTokens.iconMedium))
            Text(statusLabel, style = MaterialTheme.typography.labelLarge)
            Text(detail, style = MaterialTheme.typography.bodyMedium)
            if (action != null) {
                val controlHeight = dikoraControlHeightDp(LocalDensity.current.fontScale).dp
                Button(
                    onClick = action.onClick,
                    shape = DikoraTokens.controlRadius,
                    modifier = Modifier.fillMaxWidth().heightIn(min = maxOf(controlHeight, DikoraTokens.touchTarget)),
                ) {
                    Text(action.label, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Preview(name = "Офлайн-проверка / светлая", widthDp = 360, showBackground = true)
@Preview(name = "Офлайн-проверка / тёмная", widthDp = 360, uiMode = UI_MODE_NIGHT_YES, showBackground = true)
@Preview(name = "Офлайн-проверка / 200%", widthDp = 320, fontScale = 2f, showBackground = true)
@Composable
private fun OfflineReadinessPreview() {
    DikoraTheme(darkTheme = isSystemInDarkTheme()) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.padding(DikoraTokens.pageGutter),
                verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall),
            ) {
                OfflineReadinessCard(
                    title = "Перед выездом",
                    status = OfflineReadinessStatus.ATTENTION,
                    statusLabel = "Нужно проверить",
                    detail = "Проверь, что нужные материалы открываются без интернета.",
                    action = OfflineReadinessAction("Открыть список проверок") {},
                )
                OfflineReadinessCard(
                    title = "Список снаряжения",
                    status = OfflineReadinessStatus.READY,
                    statusLabel = "Готово офлайн",
                    detail = "Список сохранён на устройстве.",
                )
            }
        }
    }
}
