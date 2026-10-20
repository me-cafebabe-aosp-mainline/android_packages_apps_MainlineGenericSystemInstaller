/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package device.mainline.generic.installer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.DeveloperBoard
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

//
// Switches: on when all the tokens are in the command line
//

data class BootToggle(val title: Int, val summary: Int, val tokens: List<String>)

val FEATURE_TOGGLES = listOf(
    BootToggle(R.string.opt_virt_wifi, R.string.opt_virt_wifi_summary, listOf("androidboot.wifi_impl=virt_wifi")),
    BootToggle(R.string.opt_suspend, R.string.opt_suspend_summary, listOf("androidboot.suspend=1")),
)

val BOOTSPLASH_TOGGLE =
    BootToggle(R.string.opt_bootsplash, R.string.opt_bootsplash_summary, listOf("androidboot.bootsplash=1"))

val FBCON_TOGGLE = BootToggle(R.string.opt_fbcon, R.string.opt_fbcon_summary, listOf("console=tty0"))

val CARD_TOGGLES = listOf(
    BootToggle(R.string.opt_discrete_render, R.string.opt_discrete_render_summary,
        listOf("androidboot.prefer_discrete_render=true")),
)

val DEBUG_GENERAL_TOGGLES = listOf(
    BootToggle(R.string.opt_quiet, R.string.opt_quiet_summary, listOf("quiet")),
    BootToggle(R.string.opt_adb, R.string.opt_adb_summary, listOf("androidboot.insecure_adb=true")),
)

val DEBUG_STORING_TOGGLES = listOf(
    BootToggle(R.string.opt_pstore, R.string.opt_pstore_summary, listOf("efi_pstore.pstore_disable=0")),
    BootToggle(R.string.opt_early_logs, R.string.opt_early_logs_summary, listOf("androidboot.save_early_logs=1")),
)

val DEBUG_CONSOLE_TOGGLES = listOf(
    BootToggle(R.string.opt_console_mode, R.string.opt_console_mode_summary, listOf("androidboot.mode=console")),
)

/** Every switch: the tokens they set belong to the installer */
val ALL_TOGGLES = FEATURE_TOGGLES + BOOTSPLASH_TOGGLE + FBCON_TOGGLE + CARD_TOGGLES +
    DEBUG_GENERAL_TOGGLES + DEBUG_STORING_TOGGLES + DEBUG_CONSOLE_TOGGLES

fun LazyListScope.sectionTitle(title: Int) {
    item { SectionTitle(stringResource(title)) }
}

fun LazyListScope.toggles(w: Wizard, list: List<BootToggle>) {
    itemsIndexed(list) { index, t ->
        SwitchRow(index, list.size, stringResource(t.title), stringResource(t.summary), w.hasTokens(t.tokens)) { on ->
            if (on) w.editTokens(t.tokens, emptyList()) else w.editTokens(emptyList(), t.tokens)
        }
    }
}

//
// Selections: one of a few, each with the tokens it sets
//

data class BootChoice(val label: String, val summary: String, val tokens: List<String>)

/**
 * One of the choices: choosing one removes the tokens starting with the keys. The first choice,
 * without tokens, is the default.
 */
data class BootSelection(
    val title: String,
    val keys: List<String>,
    val choices: List<BootChoice>,
)

@Composable
fun firstStageConsole() = BootSelection(
    stringResource(R.string.first_stage_console),
    listOf("androidboot.first_stage_console="),
    listOf(
        BootChoice(stringResource(R.string.first_stage_console_off), stringResource(R.string.first_stage_console_summary),
            emptyList()),
        BootChoice(stringResource(R.string.first_stage_console_early), stringResource(R.string.first_stage_console_early_summary),
            listOf("androidboot.first_stage_console=2")),
        BootChoice(stringResource(R.string.first_stage_console_late), stringResource(R.string.first_stage_console_late_summary),
            listOf("androidboot.first_stage_console=3")),
    ),
)

@Composable
fun fbconRotation() = BootSelection(
    stringResource(R.string.fbcon_rotation),
    listOf("fbcon=rotate:"),
    listOf("0°", "90°", "180°", "270°").mapIndexed { i, label ->
        BootChoice(label, stringResource(R.string.fbcon_rotation_summary),
            if (i == 0) emptyList() else listOf("fbcon=rotate:$i"))
    },
)

@Composable
fun BootSelections(w: Wizard, selection: BootSelection) {
    val current = selection.choices.lastOrNull { it.tokens.isNotEmpty() && w.hasTokens(it.tokens) }
        ?: selection.choices.first()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(selection.title)
        ToggleRow(selection.choices, current, { it.label }) { choice ->
            val rest = w.tokens().filter { t -> selection.keys.none { t.startsWith(it) } }
            w.cmdline = (rest + choice.tokens).joinToString(" ")
        }
        Hint(current.summary)
    }
}

//
// Graphics modes
//

class GraphicsMode(val icon: ImageVector, val title: Int, val summary: Int, val tokens: List<String>)

val GRAPHICS_MODE_KEYS = listOf("androidboot.use_fb_display=", "androidboot.graphics=")

/** The first, without tokens, is the default */
val GRAPHICS_MODES = listOf(
    GraphicsMode(Icons.Outlined.AutoAwesome, R.string.graphics_auto, R.string.graphics_auto_summary, emptyList()),
    GraphicsMode(Icons.Outlined.DesktopWindows, R.string.graphics_fb, R.string.graphics_fb_summary,
        listOf("androidboot.use_fb_display=true")),
    GraphicsMode(Icons.Outlined.Memory, R.string.graphics_swiftshader, R.string.graphics_swiftshader_summary,
        listOf("androidboot.graphics=swiftshader")),
    GraphicsMode(Icons.Outlined.DeveloperBoard, R.string.graphics_llvmpipe, R.string.graphics_llvmpipe_summary,
        listOf("androidboot.graphics=llvmpipe")),
)

fun Wizard.graphicsMode() = GRAPHICS_MODES.lastOrNull { it.tokens.isNotEmpty() && hasTokens(it.tokens) }
    ?: GRAPHICS_MODES.first()

fun Wizard.setGraphicsMode(mode: GraphicsMode) {
    val rest = tokens().filter { t -> GRAPHICS_MODE_KEYS.none { t.startsWith(it) } }
    cmdline = (rest + mode.tokens).joinToString(" ")
}
