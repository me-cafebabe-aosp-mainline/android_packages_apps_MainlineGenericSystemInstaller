/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package device.mainline.generic.installer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/** On when all the tokens are in the command line */
data class BootToggle(val title: Int, val summary: Int, val tokens: List<String>)

val BOOT_TOGGLES = listOf(
    BootToggle(R.string.opt_fbcon, R.string.opt_fbcon_summary, listOf("console=tty0")),
    BootToggle(R.string.opt_quiet, R.string.opt_quiet_summary, listOf("quiet")),
    BootToggle(R.string.opt_bootsplash, R.string.opt_bootsplash_summary, listOf("androidboot.bootsplash=1")),
    BootToggle(R.string.opt_virt_wifi, R.string.opt_virt_wifi_summary, listOf("androidboot.wifi_impl=virt_wifi")),
    BootToggle(R.string.opt_suspend, R.string.opt_suspend_summary, listOf("androidboot.suspend=1")),
)

val GRAPHICS_TOGGLES = listOf(
    BootToggle(R.string.opt_discrete_render, R.string.opt_discrete_render_summary,
        listOf("androidboot.prefer_discrete_render=true")),
)

/** Like the Debug entry of the live media */
val DEBUG_TOGGLES = listOf(
    BootToggle(R.string.opt_adb, R.string.opt_adb_summary, listOf("androidboot.insecure_adb=true")),
    BootToggle(R.string.opt_early_logs, R.string.opt_early_logs_summary, listOf("androidboot.save_early_logs=1")),
    BootToggle(R.string.opt_pstore, R.string.opt_pstore_summary, listOf("efi_pstore.pstore_disable=0")),
    BootToggle(R.string.opt_console_mode, R.string.opt_console_mode_summary, listOf("androidboot.mode=console")),
)

@Composable
fun debugSelections(): List<BootSelection> = listOf(
    BootSelection(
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
    ),
)

data class BootChoice(val label: String, val summary: String, val tokens: List<String>)

/**
 * One of the choices: choosing one removes the tokens starting with the keys. The first choice,
 * without tokens, is the default.
 */
data class BootSelection(
    val title: String,
    val keys: List<String>,
    val choices: List<BootChoice>,
    val chips: Boolean = false,
)

@Composable
fun bootSelections(): List<BootSelection> = listOf(
    BootSelection(
        stringResource(R.string.graphics),
        listOf("androidboot.use_fb_display=", "androidboot.graphics="),
        listOf(
            BootChoice(stringResource(R.string.graphics_auto), stringResource(R.string.graphics_auto_summary), emptyList()),
            BootChoice(stringResource(R.string.graphics_fb), stringResource(R.string.graphics_fb_summary),
                listOf("androidboot.use_fb_display=true")),
            BootChoice(stringResource(R.string.graphics_swiftshader), stringResource(R.string.graphics_swiftshader_summary),
                listOf("androidboot.graphics=swiftshader")),
            BootChoice(stringResource(R.string.graphics_llvmpipe), stringResource(R.string.graphics_llvmpipe_summary),
                listOf("androidboot.graphics=llvmpipe")),
        ),
    ),
    BootSelection(
        stringResource(R.string.lcd_density),
        listOf("androidboot.lcd_density="),
        listOf(BootChoice(stringResource(R.string.lcd_density_auto), stringResource(R.string.lcd_density_summary), emptyList())) +
            listOf(160, 240, 280, 320, 400, 480).map {
                BootChoice("$it", stringResource(R.string.lcd_density_summary), listOf("androidboot.lcd_density=$it"))
            },
        chips = true,
    ),
    BootSelection(
        stringResource(R.string.fbcon_rotation),
        listOf("fbcon=rotate:"),
        listOf("0°", "90°", "180°", "270°").mapIndexed { i, label ->
            BootChoice(label, stringResource(R.string.fbcon_rotation_summary),
                if (i == 0) emptyList() else listOf("fbcon=rotate:$i"))
        },
    ),
)

@Composable
fun BootSelections(w: Wizard, selections: List<BootSelection>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (selection in selections) {
            val current = selection.choices.lastOrNull { it.tokens.isNotEmpty() && w.hasTokens(it.tokens) }
                ?: selection.choices.first()
            val select = { choice: BootChoice ->
                val rest = w.tokens().filter { t -> selection.keys.none { t.startsWith(it) } }
                w.cmdline = (rest + choice.tokens).joinToString(" ")
            }
            SectionTitle(selection.title)
            if (selection.chips) {
                ChipChoice(selection.choices, current, { it.label }, select)
            } else {
                ToggleRow(selection.choices, current, { it.label }, select)
            }
            Hint(current.summary)
        }
    }
}
