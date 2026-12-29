import { makeCodewords } from './codewords.js';
import { fixedPattern } from './fixed-pattern.js';
import { penalty } from './penalty.js';

/** Which squares each of the eight masks turns around. */
const masks = [
  (x, y) => (x + y) % 2 === 0,
  (x, y) => y % 2 === 0,
  (x) => x % 3 === 0,
  (x, y) => (x + y) % 3 === 0,
  (x, y) => (Math.floor(x / 3) + Math.floor(y / 2)) % 2 === 0,
  (x, y) => ((x * y) % 2) + ((x * y) % 3) === 0,
  (x, y) => (((x * y) % 2) + ((x * y) % 3)) % 2 === 0,
  (x, y) => (((x + y) % 2) + ((x * y) % 3)) % 2 === 0,
];

/** A text as a QR code: rows of squares, true for dark. Gives nothing for more than 230 bytes. */
export function makeQrCode(text) {
  const { version, codewords } = makeCodewords(text) ?? {};
  if (!version) return undefined;

  const rows = fixedPattern(version);
  const free = freeSquares(rows);
  const codes = masks.map((mask, number) => {
    const code = rows.map((row) => [...row]);
    free.forEach(([x, y], index) => {
      const bit = (codewords[index >> 3] >> (7 - (index % 8))) & 1;
      code[y][x] = (bit === 1) !== mask(x, y);
    });
    writeFormat(code, number);
    return { code, penalty: penalty(code) };
  });
  return codes.reduce((best, next) => (next.penalty < best.penalty ? next : best)).code;
}

/** The squares for the data, in order: up and down in columns two wide, starting at the bottom right. */
function freeSquares(rows) {
  const squares = [];
  let isUp = true;
  for (let right = rows.length - 1; right > 0; right -= 2) {
    if (right === 6) right--; // The dotted line takes this whole column.
    for (let step = 0; step < rows.length; step++) {
      const y = isUp ? rows.length - 1 - step : step;
      for (const x of [right, right - 1]) if (rows[y][x] === undefined) squares.push([x, y]);
    }
    isUp = !isUp;
  }
  return squares;
}

/** Writes twice how to read the code: low error correction, and the mask. */
function writeFormat(rows, mask) {
  const format = (1 << 3) | mask;
  let rest = format;
  for (let step = 0; step < 10; step++) rest = (rest << 1) ^ ((rest >> 9) * 0x537);
  const bits = ((format << 10) | rest) ^ 0x5412;

  const near = [0, 1, 2, 3, 4, 5, 7, 8];
  for (let index = 0; index < 15; index++) {
    const isDark = ((bits >> index) & 1) === 1;
    if (index < 8) rows[near[index]][8] = rows[8][rows.length - 1 - index] = isDark;
    else rows[8][near[14 - index]] = rows[rows.length - 15 + index][8] = isDark;
  }
}
