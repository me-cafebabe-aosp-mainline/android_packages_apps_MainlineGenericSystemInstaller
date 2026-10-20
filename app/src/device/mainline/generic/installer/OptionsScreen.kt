/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package device.mainline.generic.installer

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

/** Boot options, user data, the kernel command line */
@Composable
fun OptionsScreen(w: Wizard, onNext: () -> Unit, onBack: () -> Unit) {
    val switches = buildList {
        if (w.hasBootEntries) {
            add(SwitchItem(stringResource(R.string.boot_entries), stringResource(R.string.boot_entries_summary),
                w.bootEntries) { w.bootEntries = it })
        }
        if (w.mode == InstallRequest.MODE_UPGRADE) {
            add(SwitchItem(stringResource(R.string.allow_downgrade), stringResource(R.string.allow_downgrade_summary),
                w.allowDowngrade) { w.allowDowngrade = it })
        }
    }
    @Composable
    fun items(toggles: List<BootToggle>) = toggles.map { t ->
        SwitchItem(stringResource(t.title), stringResource(t.summary), w.hasTokens(t.tokens)) { on ->
            if (on) w.editTokens(t.tokens, emptyList()) else w.editTokens(emptyList(), t.tokens)
        }
    }
    val bootToggles = items(BOOT_TOGGLES)
    val graphicsToggles = items(GRAPHICS_TOGGLES)
    val debugToggles = items(DEBUG_TOGGLES)
    ListPage(
        title = stringResource(R.string.options_title),
        primary = Action(stringResource(R.string.next), onClick = onNext),
        secondary = Action(stringResource(R.string.back), onClick = onBack),
    ) {
        item { SectionTitle(stringResource(R.string.graphics_display)) }
        item { BootSelections(w, bootSelections()) }
        switches(graphicsToggles)
        item {
            DrmDriver(w, R.string.drm_card, R.string.drm_card_summary, "androidboot.prefer_drm_card_name=",
                w.probe.drmDevices.sortedByDescending { it.connected }.map { it.driver })
        }
        item {
            DrmDriver(w, R.string.drm_render, R.string.drm_render_summary, "androidboot.prefer_drm_render_name=",
                w.probe.drmDevices.filter { it.render }.map { it.driver })
        }
        item { SectionTitle(stringResource(R.string.boot_options)) }
        switches(bootToggles)
        item { SerialPorts(w) }
        item { SectionTitle(stringResource(R.string.debugging)) }
        switches(debugToggles)
        item { BootSelections(w, debugSelections()) }
        // The user data beside another operating system (whole disk: on the partition sizes page)
        if (w.mode == InstallRequest.MODE_BESIDE && !w.isNtfsTarget) {
            item { SectionTitle(stringResource(R.string.layout_userdata)) }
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
        if (w.hasLinuxFirmware) {
            item { SectionTitle(stringResource(R.string.firmware)) }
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
        if (w.mode == InstallRequest.MODE_BESIDE && w.hasUserdataFs) {
            item { SectionTitle(stringResource(R.string.userdata_fs)) }
            item { ToggleRow(Fs.entries, w.userdataFs, { it.label }) { w.userdataFs = it } }
            item { UserdataSize(w) }
        }
        if (switches.isNotEmpty()) {
            item { Spacer(Modifier.height(8.dp)) }
            switches(switches)
        }
        item { SectionTitle(stringResource(R.string.cmdline)) }
        item { CmdlineField(w) }
    }
}

/**
 * Once focused, the text field scrolls the page to its cursor whenever an option above changes the
 * text. It got the focus without being tapped, so it is focusable only after a touch on it (or with
 * a keyboard), and it loses the focus when something else changes the text.
 */
@Composable
private fun CmdlineField(w: Wizard) {
    val focus = LocalFocusManager.current
    val keyboard = LocalInputModeManager.current.inputMode == InputMode.Keyboard
    var touched by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf(w.cmdline) }
    LaunchedEffect(w.cmdline) { if (w.cmdline != typed) focus.clearFocus() }
    OutlinedTextField(
        value = w.cmdline,
        onValueChange = { typed = it; w.cmdline = it },
        supportingText = { Text(stringResource(R.string.cmdline_summary)) },
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
        minLines = 3,
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { if (!it.isFocused) touched = false }
            .focusProperties { canFocus = touched || keyboard }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(pass = PointerEventPass.Initial)
                    touched = true
                }
            },
    )
}
