/** How hard a code is to scan, by the four rules of the standard. Lower is better. */
export function penalty(rows) {
  const columns = rows.map((_, x) => rows.map((row) => row[x]));
  const lines = [...rows, ...columns].map((line) => line.map(Number).join(''));

  let total = 0;
  for (const line of lines) {
    for (const [run] of line.matchAll(/0{5,}|1{5,}/g)) total += run.length - 2;
    // This looks like a corner. The lookahead also finds the ones that overlap.
    total += 40 * [...`0000${line}0000`.matchAll(/(?=10111010000|00001011101)/g)].length;
  }

  let dark = 0;
  rows.forEach((row, y) => {
    row.forEach((isDark, x) => {
      if (isDark) dark++;
      const isBlock = isDark === row[x + 1] && isDark === rows[y + 1]?.[x] && isDark === rows[y + 1][x + 1];
      if (isBlock) total += 3;
    });
  });
  return total + 10 * Math.floor(Math.abs(dark / rows.length ** 2 - 0.5) * 20);
}
