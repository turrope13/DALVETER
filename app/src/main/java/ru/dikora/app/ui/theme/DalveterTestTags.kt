package ru.dikora.app.ui.theme

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId

/** Stable accessibility-tree IDs for device tests; no user data in tags. */
@OptIn(ExperimentalComposeUiApi::class)
fun Modifier.dvTestTag(tag: String): Modifier = semantics { testTagsAsResourceId = true }.testTag(tag)
