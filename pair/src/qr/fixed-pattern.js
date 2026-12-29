/**
 * The squares that are the same in every code of a version: the three corners, the smaller marks and
 * the dotted lines. True is dark, and undefined is still free. Room for the format is kept light.
 */
export function fixedPattern(version) {
  const size = 17 + 4 * version;
  const rows = Array.from({ length: size }, () => new Array(size).fill(undefined));

  for (let index = 0; index < size; index++) rows[6][index] = rows[index][6] = index % 2 === 0;

  const last = size - 7;
  const middles = version === 1 ? [] : version < 7 ? [6, last] : [6, (6 + last) / 2, last];
  for (const y of middles) {
    for (const x of middles) {
      const isOnCorner = (x === 6 && y === 6) || (x === 6 && y === last) || (x === last && y === 6);
      if (!isOnCorner) mark(rows, x, y, 2, (distance) => distance !== 1);
    }
  }

  // The corners, with their light edge and the format next to it.
  for (const [x, y] of [[3, 3], [size - 4, 3], [3, size - 4]]) {
    mark(rows, x, y, 4, (distance) => distance !== 2 && distance !== 4);
  }
  for (let index = 0; index < 9; index++) {
    rows[8][index] ??= false;
    rows[index][8] ??= false;
    if (index < 8) rows[8][size - 1 - index] = rows[size - 1 - index][8] = false;
  }
  rows[size - 8][8] = true;

  if (version >= 7) writeVersion(rows, version);
  return rows;
}

function mark(rows, centerX, centerY, reach, isDark) {
  const isInside = (position) => position >= 0 && position < rows.length;
  for (let y = centerY - reach; y <= centerY + reach; y++) {
    for (let x = centerX - reach; x <= centerX + reach; x++) {
      if (!isInside(x) || !isInside(y)) continue;
      rows[y][x] = isDark(Math.max(Math.abs(x - centerX), Math.abs(y - centerY)));
    }
  }
}

function writeVersion(rows, version) {
  let rest = version;
  for (let step = 0; step < 12; step++) rest = (rest << 1) ^ ((rest >> 11) * 0x1f25);
  const bits = (version << 12) | rest;
  for (let index = 0; index < 18; index++) {
    const [near, far] = [Math.floor(index / 3), rows.length - 11 + (index % 3)];
    rows[near][far] = rows[far][near] = ((bits >> index) & 1) === 1;
  }
}
