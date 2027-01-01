import { randomBytes } from 'node:crypto';
import { codeAlphabet } from './code-alphabet.js';

/** 50 random bits as ten characters. */
export function makeCode() {
  return Array.from(randomBytes(10), (byte) => codeAlphabet[byte % 32]).join('');
}
