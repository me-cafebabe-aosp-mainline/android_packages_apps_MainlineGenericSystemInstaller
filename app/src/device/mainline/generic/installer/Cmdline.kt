/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package device.mainline.generic.installer

//
// The kernel command line: the options edit it, and show what is in it
//

fun Wizard.tokens() = cmdline.trim().split(Regex("\\s+")).filter(String::isNotEmpty)

fun Wizard.hasTokens(tokens: List<String>) = tokens().containsAll(tokens)

fun Wizard.editTokens(add: List<String>, remove: List<String>) {
    val rest = tokens().filter { it !in remove }
    cmdline = (rest + add.filter { it !in rest }).joinToString(" ")
}

/** The value of the last token with this key, like androidboot.console= */
fun Wizard.tokenValue(key: String) = tokens().lastOrNull { it.startsWith(key) }?.removePrefix(key)

/** Replaces the tokens with this key, or removes them */
fun Wizard.setToken(key: String, value: String?) {
    val rest = tokens().filter { !it.startsWith(key) }
    cmdline = (rest + listOfNotNull(value?.let { key + it })).joinToString(" ")
}

//
// Who owns a parameter: the options page (managed), the media (basic), or the user (custom)
//

/** Parameters with a value that an option sets, or a number of them */
private val MANAGED_KEYS = listOf(
    "androidboot.lcd_density=",
    "fbcon=rotate:",
    "androidboot.prefer_drm_card_name=",
    "androidboot.prefer_drm_render_name=",
    "androidboot.first_stage_console=",
    "androidboot.console=",
    "androidboot.seriallogging",
) + GRAPHICS_MODE_KEYS

fun isManaged(token: String) =
    ALL_TOGGLES.any { token in it.tokens } ||
        MANAGED_KEYS.any { token.startsWith(it) } ||
        token == "8250.nr_uarts=1" ||
        serialConsolePort(token) != null

private fun String.splitTokens() = trim().split(Regex("\\s+")).filter(String::isNotEmpty)

/** What the options of this page set */
fun Wizard.managedTokens() = tokens().filter(::isManaged)

/**
 * Of the default command line of the media, apart from the managed ones: not editable. An
 * installation being edited may not have all of them.
 */
fun Wizard.basicTokens(): List<String> {
    val present = tokens().toSet()
    return probe.system.defaultCmdline.splitTokens().filter { !isManaged(it) && it in present }
}

/** The rest: what the user added */
fun Wizard.customTokens(): List<String> {
    val basic = basicTokens().toSet()
    return tokens().filter { !isManaged(it) && it !in basic }
}

/** Adds the parameters of text (split at spaces) that are not there yet */
fun Wizard.addCustom(text: String) = editTokens(text.splitTokens(), emptyList())

/** Replaces a custom parameter by the parameters of text, in the same place; none removes it */
fun Wizard.replaceCustom(old: String, text: String) {
    val tokens = tokens()
    val at = tokens.indexOf(old)
    if (at < 0) return
    val new = text.splitTokens().filter { it == old || it !in tokens }
    cmdline = (tokens.take(at) + new + tokens.drop(at + 1)).joinToString(" ")
}

/** The options as the media has them, or the installation being edited: the command line, and what the page switches */
fun Wizard.resetOptions() {
    cmdline = baseCmdline
    bootEntries = true
    allowDowngrade = false
}
