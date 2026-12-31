package ru.dikora.app.ui.theme

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

internal data class DalveterAction(val label: String, val tag: String, val perform: () -> Unit)

/** Keep the full label at large font sizes and align the two touch targets otherwise. */
@Composable
internal fun DalveterActionGrid(actions: List<DalveterAction>, enabled: Boolean) {
    @Composable fun Action(action: DalveterAction, modifier: Modifier) {
        OutlinedButton(
            onClick = { if (enabled) action.perform() },
            enabled = enabled,
            modifier = modifier.heightIn(min = 52.dp).testTag(action.tag),
            shape = RoundedCornerShape(DalveterRadius.control),
            contentPadding = PaddingValues(DalveterSpacing.xs),
        ) { Text(action.label) }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (actions.size == 2 && maxWidth >= 344.dp && LocalDensity.current.fontScale <= 1.15f) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(DalveterSpacing.xs)) {
                actions.forEach { Action(it, Modifier.weight(1f).fillMaxHeight()) }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(DalveterSpacing.xs)) {
                actions.forEach { Action(it, Modifier.fillMaxWidth()) }
            }
        }
    }
}
