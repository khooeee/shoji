/** The bytes that let a scanner repair a block it can't read completely (Reed-Solomon). */
export function errorCorrection(data, length) {
  const divisor = generator(length);
  const remainder = new Uint8Array(length);
  for (const byte of data) {
    const factor = byte ^ remainder[0];
    remainder.copyWithin(0, 1);
    remainder[length - 1] = 0;
    divisor.forEach((value, index) => (remainder[index] ^= multiply(value, factor)));
  }
  return remainder;
}

/** The product of (x - 2^0) up to (x - 2^(length - 1)), without its first factor, which is 1. */
function generator(length) {
  const result = new Uint8Array(length);
  result[length - 1] = 1;
  let root = 1;
  for (let step = 0; step < length; step++) {
    for (let index = 0; index < length; index++) {
      result[index] = multiply(result[index], root) ^ (result[index + 1] ?? 0);
    }
    root = multiply(root, 2);
  }
  return result;
}

/** Multiplies in the field of 256 numbers that QR codes use. */
function multiply(a, b) {
  let result = 0;
  for (let bit = 7; bit >= 0; bit--) {
    result = (result << 1) ^ ((result >> 7) * 0x11d);
    if ((b >> bit) & 1) result ^= a;
  }
  return result;
}
