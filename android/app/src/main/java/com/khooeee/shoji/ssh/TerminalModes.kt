package com.khooeee.shoji.ssh

/** Undoes what a program changed in the terminal when its connection was lost before it could clean up. */
object TerminalModes {
    /** Earlier output stays. The next output starts on a new line. */
    const val RESET =
        "\u001b[?1049l" + // Leave the full-screen view
            "\u001b[!p" + // Colors, cursor, margins, arrow keys, mouse reports and paste markers
            "\r\n"
}
