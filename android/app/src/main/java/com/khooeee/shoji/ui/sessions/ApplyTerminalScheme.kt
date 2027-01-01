package com.khooeee.shoji.ui.sessions

import com.khooeee.shoji.ui.theme.TerminalTheme
import com.termux.terminal.TerminalColors
import com.termux.terminal.TerminalSession
import java.util.Properties

private class Palette(
    val foreground: String,
    val background: String,
    val colors: List<String>,
)

private val lightPalette = Palette(
    foreground = "#000000",
    background = "#FFFFFF",
    colors = listOf(
        "#000000", "#444444", "#555555", "#666666", "#777777", "#888888", "#999999", "#BBBBBB",
        "#333333", "#555555", "#666666", "#777777", "#888888", "#999999", "#AAAAAA", "#000000",
    ),
)

private val darkPalette = Palette(
    foreground = "#FFFFFF",
    background = "#000000",
    colors = listOf(
        "#000000", "#888888", "#999999", "#AAAAAA", "#BBBBBB", "#CCCCCC", "#DDDDDD", "#EEEEEE",
        "#666666", "#999999", "#AAAAAA", "#BBBBBB", "#CCCCCC", "#DDDDDD", "#EEEEEE", "#FFFFFF",
    ),
)

/** Gives a terminal the greys that go with [theme]. */
fun applyTerminalScheme(session: TerminalSession, theme: TerminalTheme) {
    val emulator = session.emulator ?: return
    val palette = when (theme) {
        TerminalTheme.Light -> lightPalette
        TerminalTheme.Dark -> darkPalette
    }
    val props = Properties().apply {
        setProperty("foreground", palette.foreground)
        setProperty("background", palette.background)
        setProperty("cursor", palette.foreground)
        palette.colors.forEachIndexed { index, hex -> setProperty("color$index", hex) }
    }
    TerminalColors.COLOR_SCHEME.updateWith(props)
    emulator.mColors.reset()
    session.onColorsChanged()
}
