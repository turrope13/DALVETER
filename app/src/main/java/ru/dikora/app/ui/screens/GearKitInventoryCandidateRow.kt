package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import ru.dikora.app.data.gear.GearCondition
import ru.dikora.app.data.gear.GearItem
import ru.dikora.app.ui.theme.DikoraTokens

/** One filter result in the kit's inventory picker. All selection stays keyed by item ID. */
@Composable
internal fun GearKitInventoryCandidateRow(item: GearItem, selected: Boolean, onSelected: (Boolean) -> Unit) {
    // The inventory name, condition and selection state belong to one touch/focus target.
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget)
            .toggleable(value = selected, role = Role.Checkbox, onValueChange = onSelected),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(DikoraTokens.touchTarget), contentAlignment = Alignment.Center) {
            Checkbox(checked = selected, onCheckedChange = null)
        }
        Column {
            Text(item.name, style = MaterialTheme.typography.bodyMedium)
            Text(
                listOf(item.category.label, if (item.quantity == 0) "Нет в наличии" else "Учтено: ${item.quantity} шт.").joinToString(" · "),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "Состояние: ${item.condition.label}",
                style = MaterialTheme.typography.labelSmall,
                color = when (item.condition) {
                    GearCondition.REPAIR -> MaterialTheme.colorScheme.error
                    GearCondition.WORN -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}
