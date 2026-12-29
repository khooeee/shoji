import { randomBytes } from 'node:crypto';

// I, L, O and U are left out because they are easy to misread.
const characters = '0123456789ABCDEFGHJKMNPQRSTVWXYZ';

/** 50 random bits as ten characters. */
export function makeCode() {
  return Array.from(randomBytes(10), (byte) => characters[byte % 32]).join('');
}
