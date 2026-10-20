/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package device.mainline.generic.installer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

/** The screen, and what is shown and enabled by default */
fun LazyListScope.generalTab(w: Wizard) {
    sectionTitle(R.string.display)
    item { DensityChoice(w) }
    sectionTitle(R.string.features)
    toggles(w, FEATURE_TOGGLES)
    sectionTitle(R.string.boot_time_display)
    toggles(w, listOf(BOOTSPLASH_TOGGLE, FBCON_TOGGLE))
    // The rotation only matters to the framebuffer console
    if (w.hasTokens(FBCON_TOGGLE.tokens)) {
        item { BootSelections(w, fbconRotation()) }
    }
}

private const val DENSITY_KEY = "androidboot.lcd_density="

private val DENSITIES = listOf(160, 240, 280, 320, 400, 480)

/** Automatic, one of the usual ones, or a number: the value goes to ro.sf.lcd_density as it is */
@Composable
private fun DensityChoice(w: Wizard) {
    val current = w.tokenValue(DENSITY_KEY)
    var other by remember { mutableStateOf(false) }
    var otherText by remember { mutableStateOf("") }
    val custom = current != null && current !in DENSITIES.map(Int::toString)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.lcd_density))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = !other && !custom && current == null,
                    onClick = { other = false; w.setToken(DENSITY_KEY, null) },
                    label = { Text(stringResource(R.string.lcd_density_auto)) },
                )
            }
            items(DENSITIES.size) { i ->
                FilterChip(
                    selected = !other && current == DENSITIES[i].toString(),
                    onClick = { other = false; w.setToken(DENSITY_KEY, DENSITIES[i].toString()) },
                    label = { Text("${DENSITIES[i]}") },
                )
            }
            item {
                FilterChip(
                    selected = other || custom,
                    onClick = {
                        other = true
                        otherText = current.orEmpty()
                    },
                    label = { Text(stringResource(R.string.serial_other)) },
                )
            }
        }
        if (other || custom) {
            OutlinedTextField(
                value = if (other) otherText else current.orEmpty(),
                onValueChange = { v ->
                    other = true
                    otherText = v.filter(Char::isDigit).take(5)
                    w.setToken(DENSITY_KEY, otherText.toIntOrNull()?.takeIf { it > 0 }?.toString())
                },
                label = { Text(stringResource(R.string.lcd_density_dpi)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Hint(stringResource(R.string.lcd_density_summary))
    }
}
