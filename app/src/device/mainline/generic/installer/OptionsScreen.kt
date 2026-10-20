/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package device.mainline.generic.installer

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Monitor
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource

private class OptionsTab(val title: Int, val icon: ImageVector, val content: LazyListScope.(Wizard) -> Unit)

/** Boot options, user data and the kernel command line, in tabs: the ones changed most often first */
@Composable
fun OptionsScreen(w: Wizard, onNext: () -> Unit, onBack: () -> Unit) {
    // A tab with nothing to choose in this mode is left out
    val tabs = buildList {
        add(OptionsTab(R.string.tab_general, Icons.Outlined.Tune) { generalTab(it) })
        if (w.hasSystemOptions) add(OptionsTab(R.string.tab_system, Icons.Outlined.Settings) { systemTab(it) })
        if (w.hasStorageOptions) add(OptionsTab(R.string.tab_storage, Icons.Outlined.Storage) { storageTab(it) })
        add(OptionsTab(R.string.tab_graphics, Icons.Outlined.Monitor) { graphicsTab(it) })
        add(OptionsTab(R.string.tab_debugging, Icons.Outlined.BugReport) { debuggingTab(it) })
        add(OptionsTab(R.string.tab_cmdline, Icons.Outlined.Terminal) { cmdlineTab(it) })
    }
    val selected = w.optionsTab.coerceIn(0, tabs.lastIndex)
    var confirmReset by remember { mutableStateOf(false) }
    val editing = w.mode == InstallRequest.MODE_EDIT
    RailPage(
        title = stringResource(R.string.options_title),
        tabs = tabs.map { RailTab(stringResource(it.title), it.icon) },
        selected = selected,
        onSelect = { w.optionsTab = it },
        primary = Action(stringResource(R.string.next), onClick = onNext),
        secondary = Action(stringResource(R.string.back), onClick = onBack),
        tertiary = Action(stringResource(if (editing) R.string.reset_options_edit else R.string.reset_options)) {
            confirmReset = true
        },
    ) {
        tabs[selected].content(this, w)
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = {
                Text(stringResource(if (editing) R.string.reset_options_title_edit else R.string.reset_options_title))
            },
            text = {
                Text(stringResource(if (editing) R.string.reset_options_summary_edit else R.string.reset_options_summary))
            },
            confirmButton = {
                TextButton(onClick = { w.resetOptions(); confirmReset = false }) {
                    Text(stringResource(R.string.reset_options_confirm))
                }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
