package ru.dikora.app.ui.theme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * One entry of the Quick Actions system (Design Lab 4/5, §3.4).
 *
 * [id] drives the stable test tag (`quick-action-<id>`), [onClick] must always
 * point at a REAL working feature — dead buttons are forbidden by the stage
 * directive.
 */
data class DikoraQuickAction(
    val id: String,
    val label: String,
    val iconRes: Int,
    val onClick: () -> Unit,
)

/**
 * Wrapping strip of quick-action chips for the Home screen.
 *
 * - Chips wrap onto multiple rows (FlowRow), so 200% font and narrow screens
 *   never clip labels — no horizontal scrolling traps for TalkBack.
 * - Every chip is at least [DikoraTokens.touchTarget] (48dp) tall.
 * - Staggered [dikoraEntrance] appearance honours reduced-motion settings via
 *   [dikoraAnimationsEnabled] (system animator scale == 0 → instant).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DikoraQuickActionsRow(
    actions: List<DikoraQuickAction>,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "quick-action",
    animateEntrance: Boolean = true,
) {
    FlowRow(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall),
        verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall),
    ) {
        actions.forEachIndexed { index, action ->
            DikoraQuickActionChip(
                action = action,
                modifier = Modifier
                    .testTag("$testTagPrefix-${action.id}")
                    .dikoraEntrance(index, enabled = animateEntrance),
            )
        }
    }
}

@Composable
private fun DikoraQuickActionChip(action: DikoraQuickAction, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = action.onClick,
        shape = DikoraTokens.controlRadius,
        color = colors.surface,
        contentColor = colors.onSurface,
        modifier = modifier.heightIn(min = DikoraTokens.touchTarget),
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DalveterAssetIcon(action.iconRes, modifier = Modifier.size(20.dp), tint = colors.primary)
            Text(
                action.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
            )
        }
    }
}
