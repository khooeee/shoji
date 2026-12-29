const edge = 2;

/**
 * Draws a QR code for a terminal, as lines. Each character holds two squares, one above the other.
 * The colors are fixed, because a code in the colors of a dark terminal is hard to scan.
 */
export function drawQrCode(rows) {
  const size = rows.length + 2 * edge;
  const isDark = (x, y) => rows[y - edge]?.[x - edge] ?? false;
  const lines = [];
  for (let y = 0; y < size; y += 2) {
    const line = Array.from({ length: size }, (_, x) => ' ▀▄█'[isDark(x, y) + 2 * isDark(x, y + 1)]);
    lines.push(`\x1b[38;5;16;48;5;231m${line.join('')}\x1b[0m`);
  }
  return lines;
}
