package ru.dikora.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dikora.app.ui.theme.DalveterSwissTokens
import ru.dikora.app.ui.theme.dvTestTag

/** Plain Swiss Safety landing lists only existing real local destinations. No GPS,
 * automatic sharing, emergency automation or new privacy controls are introduced. */
@Composable
internal fun SwissSafetyOverview(
    tokens: DalveterSwissTokens,
    modifier: Modifier = Modifier,
    onContacts: () -> Unit,
    onReminders: () -> Unit,
    onGuides: () -> Unit,
    warning: @Composable () -> Unit
) {
    Column(
        modifier.fillMaxWidth().background(tokens.canvas).verticalScroll(rememberScrollState())
            .testTag("swiss-safety-overview"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
            Text(
                "НА ПРИРОДЕ", modifier = Modifier.padding(vertical = 12.dp),
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, lineHeight = 18.sp,
                    fontWeight = FontWeight(780), letterSpacing = 0.8.sp), color = tokens.accentText
            )
            SafetyOverviewRow("Экстренные контакты", "Связь и помощь", Icons.Rounded.Security,
                tokens, "contacts", onContacts)
            SafetyOverviewRow("Напоминания", "Контрольное время и планы", Icons.Rounded.NotificationsActive,
                tokens, "reminders", onReminders)
            SafetyOverviewRow("Полевые инструкции", "Справочные материалы", Icons.AutoMirrored.Rounded.MenuBook,
                tokens, "guides", onGuides)
            Box(Modifier.fillMaxWidth().height(1.dp).background(tokens.hairline))
        }
        // Exact original return-time warning and real 112/dial and permission actions are supplied by SafetyScreen.
        warning()
    }
}

@Composable
private fun SafetyOverviewRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tokens: DalveterSwissTokens,
    id: String,
    onClick: () -> Unit
) {
    Column(Modifier.fillMaxWidth().heightIn(min = 64.dp).background(tokens.panel)
        .dvTestTag("swiss-safety-overview-$id").clickable(role = Role.Button, onClick = onClick)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(tokens.hairline))
        Row(Modifier.fillMaxWidth().heightIn(min = 63.dp).padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(26.dp), tint = tokens.iconInk)
            Column(Modifier.weight(1f)) {
                Text(title, modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp,
                    lineHeight = 22.sp, fontWeight = FontWeight(700)), color = tokens.ink)
                Text(subtitle, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp,
                    lineHeight = 16.sp), color = tokens.mutedInk)
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null,
                modifier = Modifier.size(23.dp), tint = tokens.accentText)
        }
    }
}
