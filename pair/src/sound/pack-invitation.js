// I, L, O and U are left out because they are easy to misread.
const alphabet = '0123456789ABCDEFGHJKMNPQRSTVWXYZ';
const version = 1;
const customPortFlag = 1;
const maxPayloadBytes = 178;

/**
 * Packs a pairing invitation into compact bytes for sound playback. Gives undefined if it is too
 * long to fit in a single Reed-Solomon block.
 */
export function packInvitation({ code, user, port, addresses }) {
  const bytes = [version << 4 | (port === 22 ? 0 : customPortFlag)];
  if (!appendCode(bytes, code)) return undefined;
  if (port !== 22) bytes.push((port >> 8) & 0xff, port & 0xff);
  if (!appendText(bytes, user)) return undefined;

  for (const address of addresses) {
    const ipv4 = parseIpv4(address);
    if (ipv4) bytes.push(0, ...ipv4);
    else if (!appendText(bytes, address)) return undefined;
  }

  return bytes.length <= maxPayloadBytes ? Uint8Array.from(bytes) : undefined;
}

/** Packs the ten 5-bit characters into seven bytes, MSB-first, with six zero bits at the end. */
function appendCode(bytes, code) {
  if (code.length !== 10) return false;
  let bits = 0;
  let count = 0;
  for (const character of code) {
    const value = alphabet.indexOf(character);
    if (value < 0) return false;
    bits = (bits << 5) | value;
    count += 5;
    while (count >= 8) {
      count -= 8;
      bytes.push((bits >> count) & 0xff);
    }
  }
  bytes.push((bits << (8 - count)) & 0xff);
  return true;
}

function appendText(bytes, text) {
  const encoded = Buffer.from(text, 'utf8');
  if (encoded.length === 0 || encoded.length > 255) return false;
  bytes.push(encoded.length, ...encoded);
  return true;
}

function parseIpv4(address) {
  if (!/^(0|[1-9]\d{0,2})(\.(0|[1-9]\d{0,2})){3}$/.test(address)) return undefined;
  const parts = address.split('.').map(Number);
  return parts.every((part) => part <= 255) ? parts : undefined;
}
