package com.khooeee.shoji.ui.theme

/**
 * Light/dark hint for remote CLIs that probe the terminal (e.g. Cursor agent).
 * Prefer [LocalTerminalTheme] over hard-coding.
 */
enum class TerminalTheme(
    private val termThemeEnv: String,
    private val colorFgBg: String,
) {
    Light("light", "0;15"),
    Dark("dark", "15;0"),
    ;

    /** Shell line to inject after the remote shell connects (echoed in the transcript). */
    fun shellExportCommand(): String =
        "export TERM_THEME=$termThemeEnv COLORFGBG='$colorFgBg'\n"
}
