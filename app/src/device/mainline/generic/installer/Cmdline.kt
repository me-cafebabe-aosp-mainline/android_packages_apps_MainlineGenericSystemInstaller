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
