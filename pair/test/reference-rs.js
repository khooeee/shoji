const gfExp = new Uint8Array(512);
const gfLog = new Uint8Array(256);
{
  let value = 1;
  for (let i = 0; i < 255; i++) {
    gfExp[i] = value;
    gfLog[value] = i;
    value <<= 1;
    if (value & 0x100) value ^= 0x11d;
  }
  for (let i = 255; i < 512; i++) gfExp[i] = gfExp[i - 255];
}

function gfMul(a, b) {
  return a === 0 || b === 0 ? 0 : gfExp[gfLog[a] + gfLog[b]];
}

function gfDiv(a, b) {
  return a === 0 ? 0 : gfExp[(gfLog[a] + 255 - gfLog[b]) % 255];
}

/** Reference GF(256) Reed-Solomon decoder matching the Android and iOS implementations. */
export function rsDecode(received, parityLen) {
  const n = received.length;
  if (n <= parityLen || n > 255) return null;

  const syndromes = new Uint8Array(parityLen);
  let hasError = false;
  for (let i = 0; i < parityLen; i++) {
    const root = gfExp[i];
    let s = 0;
    for (let j = 0; j < n; j++) s = gfMul(s, root) ^ received[j];
    syndromes[i] = s;
    if (s !== 0) hasError = true;
  }
  const out = Uint8Array.from(received);
  if (!hasError) return out.subarray(0, n - parityLen);

  let c = [1];
  let b = [1];
  let l = 0;
  let m = 1;
  let bb = 1;

  for (let step = 0; step < parityLen; step++) {
    let d = syndromes[step];
    for (let i = 1; i <= l; i++) {
      if (i < c.length) d ^= gfMul(c[i], syndromes[step - i]);
    }
    if (d === 0) {
      m++;
    } else {
      const t = [...c];
      const coef = gfDiv(d, bb);
      while (c.length < b.length + m) c.push(0);
      for (let i = 0; i < b.length; i++) c[i + m] ^= gfMul(coef, b[i]);
      if (2 * l <= step) {
        l = step + 1 - l;
        b = t;
        bb = d;
        m = 1;
      } else {
        m++;
      }
    }
  }
  if (l > parityLen / 2) return null;

  const positions = [];
  for (let index = 0; index < n; index++) {
    const pos = n - 1 - index;
    const xInv = gfExp[(255 - pos) % 255];
    let sum = 0;
    let power = 1;
    for (let i = 0; i < c.length; i++) {
      sum ^= gfMul(c[i], power);
      power = gfMul(power, xInv);
    }
    if (sum === 0) positions.push({ index, pos });
  }
  if (positions.length !== l) return null;

  const omega = new Uint8Array(parityLen);
  for (let i = 0; i < parityLen; i++) {
    let sum = 0;
    for (let j = 0; j < c.length && j <= i; j++) sum ^= gfMul(c[j], syndromes[i - j]);
    omega[i] = sum;
  }

  for (const { index, pos } of positions) {
    const x = gfExp[pos % 255];
    const xInv = gfExp[(255 - pos) % 255];
    const xInv2 = gfMul(xInv, xInv);

    let num = 0;
    let p = 1;
    for (let i = 0; i < parityLen; i++) {
      num ^= gfMul(omega[i], p);
      p = gfMul(p, xInv);
    }

    let den = 0;
    let p2 = 1;
    for (let i = 1; i < c.length; i += 2) {
      den ^= gfMul(c[i], p2);
      p2 = gfMul(p2, xInv2);
    }
    if (den === 0) return null;

    out[index] ^= gfMul(x, gfDiv(num, den));
  }

  for (let i = 0; i < parityLen; i++) {
    const root = gfExp[i];
    let s = 0;
    for (let j = 0; j < n; j++) s = gfMul(s, root) ^ out[j];
    if (s !== 0) return null;
  }
  return out.subarray(0, n - parityLen);
}
