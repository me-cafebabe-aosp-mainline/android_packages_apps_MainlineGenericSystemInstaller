/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)

package device.mainline.generic.installer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

/** What the kernel gets: the media's parameters, the options' ones, the user's own, and all of them */
fun LazyListScope.cmdlineTab(w: Wizard) {
    sectionTitle(R.string.cmdline_basic)
    item { ReadOnlyText(w.basicTokens().joinToString(" ")) }
    item { Hint(stringResource(R.string.cmdline_basic_summary)) }
    sectionTitle(R.string.cmdline_managed)
    item { Tags(w.managedTokens()) }
    item { Hint(stringResource(R.string.cmdline_managed_summary)) }
    sectionTitle(R.string.cmdline_custom)
    val custom = w.customTokens()
    itemsOfCustom(w, custom)
    item { AddCustom(w) }
    sectionTitle(R.string.cmdline_preview)
    item { ReadOnlyText(w.tokens().joinToString(" ")) }
    item { Hint(stringResource(R.string.cmdline_preview_summary)) }
}

private fun LazyListScope.itemsOfCustom(w: Wizard, custom: List<String>) {
    if (custom.isEmpty()) {
        item { Hint(stringResource(R.string.cmdline_custom_none)) }
        return
    }
    items(custom.size) { i ->
        var editing by remember { mutableStateOf(false) }
        SegmentedListItem(
            onClick = { editing = true },
            shapes = ListItemDefaults.segmentedShapes(i, custom.size),
            trailingContent = {
                IconButton(onClick = { w.replaceCustom(custom[i], "") }) {
                    Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.cmdline_remove))
                }
            },
        ) { Text(custom[i], style = MONOSPACE) }
        if (editing) {
            ParameterDialog(
                title = R.string.cmdline_edit,
                initial = custom[i],
                onConfirm = { w.replaceCustom(custom[i], it) },
                onDismiss = { editing = false },
            )
        }
    }
}

private val MONOSPACE @Composable get() = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)

@Composable
private fun AddCustom(w: Wizard) {
    var adding by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { adding = true }, modifier = Modifier.padding(top = 4.dp)) {
        Icon(Icons.Outlined.Add, contentDescription = null)
        Text(stringResource(R.string.cmdline_add), modifier = Modifier.padding(start = 8.dp))
    }
    if (adding) {
        ParameterDialog(
            title = R.string.cmdline_add,
            initial = "",
            onConfirm = { w.addCustom(it) },
            onDismiss = { adding = false },
        )
    }
}

/** A parameter, or a few written together: spaces separate them */
@Composable
private fun ParameterDialog(title: Int, initial: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                textStyle = MONOSPACE,
                supportingText = { Text(stringResource(R.string.cmdline_parameter_hint)) },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(text); onDismiss() },
                // Editing may leave nothing: that removes it
                enabled = initial.isNotEmpty() || text.isNotBlank(),
            ) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Text to read or copy, that never takes the focus */
@Composable
private fun ReadOnlyText(text: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        SelectionContainer {
            Text(text, style = MONOSPACE, modifier = Modifier.padding(16.dp))
        }
    }
}

@Composable
private fun Tags(tokens: List<String>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (token in tokens) {
            Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                Text(
                    token,
                    style = MONOSPACE,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }
}
