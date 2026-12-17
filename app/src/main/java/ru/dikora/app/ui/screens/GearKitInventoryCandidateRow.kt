package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import ru.dikora.app.data.gear.GearCondition
import ru.dikora.app.data.gear.GearItem

/** One filter result in the kit's inventory picker. All selection stays keyed by item ID. */
@Composable
internal fun GearKitInventoryCandidateRow(item: GearItem, selected: Boolean, onSelected: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = selected, onCheckedChange = onSelected)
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
