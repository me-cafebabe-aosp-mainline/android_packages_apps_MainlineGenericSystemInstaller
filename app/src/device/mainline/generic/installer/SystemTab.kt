/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package device.mainline.generic.installer

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.ui.res.stringResource

/** What the installation does besides installing: only some modes have any of it */
val Wizard.hasSystemOptions get() = hasBootEntries || mode == InstallRequest.MODE_UPGRADE || hasLinuxFirmware

fun LazyListScope.systemTab(w: Wizard) {
    val switches = buildList {
        if (w.hasBootEntries) {
            add(R.string.boot_entries to R.string.boot_entries_summary)
        }
        if (w.mode == InstallRequest.MODE_UPGRADE) {
            add(R.string.allow_downgrade to R.string.allow_downgrade_summary)
        }
    }
    if (switches.isNotEmpty()) {
        sectionTitle(R.string.installation)
        items(switches.size) { i ->
            val (title, summary) = switches[i]
            val boot = title == R.string.boot_entries
            SwitchRow(i, switches.size, stringResource(title), stringResource(summary),
                if (boot) w.bootEntries else w.allowDowngrade) {
                if (boot) w.bootEntries = it else w.allowDowngrade = it
            }
        }
    }
    if (w.hasLinuxFirmware) {
        sectionTitle(R.string.firmware)
        item {
            ToggleRow(listOf(false, true), w.linuxFirmware, {
                stringResource(if (it) R.string.firmware_linux else R.string.firmware_image)
            }) { w.linuxFirmware = it }
        }
        item {
            Hint(stringResource(
                if (w.linuxFirmware) R.string.firmware_linux_summary else R.string.firmware_image_summary
            ))
        }
    }
}
