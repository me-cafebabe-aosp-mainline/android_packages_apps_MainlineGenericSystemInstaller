/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package device.mainline.generic.installer

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.ui.res.stringResource

/** Where the user data of an installation beside another operating system goes */
val Wizard.hasStorageOptions get() = mode == InstallRequest.MODE_BESIDE

fun LazyListScope.storageTab(w: Wizard) {
    // NTFS has no Linux permissions: the user data is always in images there
    if (!w.isNtfsTarget) {
        sectionTitle(R.string.layout_userdata)
        item {
            ToggleRow(BESIDE_USERDATA_MOUNTS, w.besideUserdataMount, { stringResource(it.label) }) {
                w.besideUserdataMount = it
            }
        }
        item {
            Hint(stringResource(
                if (w.besideUserdataMount == Mount.IMAGES) R.string.userdata_images_summary
                else R.string.userdata_dirs_summary
            ))
        }
    }
    if (w.hasUserdataFs) {
        sectionTitle(R.string.userdata_fs)
        item { ToggleRow(Fs.entries, w.userdataFs, { it.label }) { w.userdataFs = it } }
        item { UserdataSize(w) }
    }
}
