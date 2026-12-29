import { errorCorrection } from './error-correction.js';

/** For versions 1 to 9 with low error correction: blocks, data bytes and correction bytes in each. */
const layouts = [
  [1, 19, 7], [1, 34, 10], [1, 55, 15], [1, 80, 20], [1, 108, 26], [2, 68, 18], [2, 78, 20], [2, 97, 24], [2, 116, 30],
];

/** The bytes to draw for a text, in the smallest version that holds it. Gives nothing if none does. */
export function makeCodewords(text) {
  const bytes = Buffer.from(text);
  // The kind of data, the length and the end mark take two bytes together.
  const version = layouts.findIndex(([blocks, size]) => bytes.length + 2 <= blocks * size) + 1;
  if (version === 0) return undefined;

  const [blockCount, size, correctionSize] = layouts[version - 1];
  const data = Buffer.alloc(blockCount * size);
  const used = Buffer.from(`4${bytes.length.toString(16).padStart(2, '0')}${bytes.toString('hex')}0`, 'hex');
  data.set(used);
  for (let index = used.length; index < data.length; index++) data[index] = (index - used.length) % 2 ? 0x11 : 0xec;

  const blocks = Array.from({ length: blockCount }, (_, index) => data.subarray(index * size, (index + 1) * size));
  const corrections = blocks.map((block) => errorCorrection(block, correctionSize));
  return { version, codewords: [...interleave(blocks), ...interleave(corrections)] };
}

/** The first byte of every block, then the second of every block, and so on. */
function interleave(blocks) {
  return Array.from(blocks[0]).flatMap((_, index) => blocks.map((block) => block[index]));
}
