/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package device.mainline.generic.installer

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.res.stringResource

fun LazyListScope.graphicsTab(w: Wizard) {
    sectionTitle(R.string.card_selection)
    toggles(w, CARD_TOGGLES)
    item {
        DrmDriver(w, R.string.drm_card, R.string.drm_card_summary, "androidboot.prefer_drm_card_name=",
            w.probe.drmDevices.sortedByDescending { it.connected }.map { it.driver })
    }
    item {
        DrmDriver(w, R.string.drm_render, R.string.drm_render_summary, "androidboot.prefer_drm_render_name=",
            w.probe.drmDevices.filter { it.render }.map { it.driver })
    }
    sectionTitle(R.string.graphics_modes)
    itemsIndexed(GRAPHICS_MODES) { index, mode ->
        ChoiceRow(index, GRAPHICS_MODES.size, mode === w.graphicsMode(), mode.icon,
            stringResource(mode.title), stringResource(mode.summary)) { w.setGraphicsMode(mode) }
    }
}
