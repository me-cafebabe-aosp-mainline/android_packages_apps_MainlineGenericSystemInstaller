/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package device.mainline.generic.installer

import androidx.compose.foundation.lazy.LazyListScope

fun LazyListScope.debuggingTab(w: Wizard) {
    sectionTitle(R.string.debug_general)
    toggles(w, DEBUG_GENERAL_TOGGLES)
    sectionTitle(R.string.debug_storing)
    toggles(w, DEBUG_STORING_TOGGLES)
    sectionTitle(R.string.debug_console)
    item { BootSelections(w, firstStageConsole()) }
    toggles(w, DEBUG_CONSOLE_TOGGLES)
    item { SerialPorts(w) }
}
