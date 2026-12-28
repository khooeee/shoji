/// Undoes what a program changed in the terminal when its connection was lost before it could clean up.
enum TerminalModes {
    /// Earlier output stays. The next output starts on a new line.
    static let reset = [
        "\u{1b}[?2026l",  // Show output right away again
        "\u{1b}[=0u",  // Plain keyboard codes, on whichever screen is showing
        "\u{1b}7\u{1b}[?1049l",  // Leave the full-screen view. Saving first keeps the cursor if there is none
        "\u{1b}[=0u",
        "\u{1b}[?1000l\u{1b}[?1002l\u{1b}[?1003l\u{1b}[?1006l",  // No mouse reports
        "\u{1b}[?1004l\u{1b}[?2004l",  // No focus reports or paste markers
        "\u{1b}[!p\u{1b}[0 q",  // Colors, cursor, margins and arrow keys
        "\r\n",
    ].joined()
}
