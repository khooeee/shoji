package com.khooeee.shoji.ui.sessions

import com.khooeee.shoji.ui.theme.TerminalTheme
import com.termux.terminal.TerminalColors
import com.termux.terminal.TerminalSession
import java.util.Properties

/** Gives a terminal the greys that go with [theme]. */
fun applyTerminalScheme(session: TerminalSession, theme: TerminalTheme) {
    val emulator = session.emulator ?: return
    val props = Properties().apply {
        when (theme) {
            TerminalTheme.Light -> {
                setProperty("foreground", "#000000")
                setProperty("background", "#FFFFFF")
                setProperty("cursor", "#000000")
                setProperty("color0", "#000000")
                setProperty("color1", "#444444")
                setProperty("color2", "#555555")
                setProperty("color3", "#666666")
                setProperty("color4", "#777777")
                setProperty("color5", "#888888")
                setProperty("color6", "#999999")
                setProperty("color7", "#BBBBBB")
                setProperty("color8", "#333333")
                setProperty("color9", "#555555")
                setProperty("color10", "#666666")
                setProperty("color11", "#777777")
                setProperty("color12", "#888888")
                setProperty("color13", "#999999")
                setProperty("color14", "#AAAAAA")
                setProperty("color15", "#000000")
            }
            TerminalTheme.Dark -> {
                setProperty("foreground", "#FFFFFF")
                setProperty("background", "#000000")
                setProperty("cursor", "#FFFFFF")
                setProperty("color0", "#000000")
                setProperty("color1", "#888888")
                setProperty("color2", "#999999")
                setProperty("color3", "#AAAAAA")
                setProperty("color4", "#BBBBBB")
                setProperty("color5", "#CCCCCC")
                setProperty("color6", "#DDDDDD")
                setProperty("color7", "#EEEEEE")
                setProperty("color8", "#666666")
                setProperty("color9", "#999999")
                setProperty("color10", "#AAAAAA")
                setProperty("color11", "#BBBBBB")
                setProperty("color12", "#CCCCCC")
                setProperty("color13", "#DDDDDD")
                setProperty("color14", "#EEEEEE")
                setProperty("color15", "#FFFFFF")
            }
        }
    }
    TerminalColors.COLOR_SCHEME.updateWith(props)
    emulator.mColors.reset()
    session.onColorsChanged()
}
