package ru.dikora.app.ui.theme

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Adaptive bottom sheet for DALVETER (Design Lab component 3/5, §3.3).
 *
 * Three states — hidden (visible=false), half-expanded, expanded — driven by
 * drag gestures AND an explicit header toggle button so the sheet never relies
 * on a single interaction path (TalkBack / large font / one-handed use).
 *
 * - System back closes the sheet (ModalBottomSheet default → onDismissRequest).
 * - Content scrolls vertically and applies [Modifier.imePadding] so the
 *   keyboard never covers focused inputs.
 * - Drag handle + 48dp toggle target follow [DikoraTokens] spacing.
 * - Reduced motion is respected by the platform sheet animation pipeline.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DikoraBottomSheet(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    initiallyExpanded: Boolean = false,
    toggleContentDescription: String = "Развернуть или свернуть панель",
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!visible) return
    val scope = rememberCoroutineScope()
    // material3 1.3.1: rememberModalBottomSheetState has no initialValue —
    // the sheet starts Hidden and settles at PartiallyExpanded on show().
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    // Persisted across config changes/restores performed by the caller;
    // keeps the toggle button in sync after process recreation.
    var expanded by rememberSaveable { mutableStateOf(initiallyExpanded) }
    LaunchedEffect(sheetState) { sheetState.show() }
    LaunchedEffect(sheetState, initiallyExpanded) {
        if (initiallyExpanded) sheetState.expand()
    }
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutter),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Explicit button: accessible alternative to the drag gesture.
                    IconButton(
                        onClick = {
                            expanded = !expanded
                            scope.launch {
                                if (expanded) sheetState.expand() else sheetState.partialExpand()
                            }
                        },
                        modifier = Modifier
                            .semantics { contentDescription = toggleContentDescription },
                    ) {
                        Icon(
                            if (expanded) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (title != null) {
                        Text(
                            title,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = DikoraTokens.spaceSmall)
                                .semantics { this.contentDescription = title },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(6.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = DikoraTokens.pageGutter, vertical = DikoraTokens.spaceSmall),
        ) {
            content()
        }
    }
}
