import { fileURLToPath } from 'node:url';
import { Problem } from './problem.js';

const script = fileURLToPath(new URL('answer.js', import.meta.url));

/** The command that runs `answer.js`, quoted for a shell and then for `authorized_keys`. */
export function forcedCommand(role, socket) {
  const words = [process.execPath, script, role, socket];
  if (words.some((word) => /[\r\n]/.test(word))) throw new Problem("A folder's name has a line break in it.");
  return words
    .map((word) => `'${word.replaceAll("'", `'\\''`)}'`)
    .join(' ')
    .replaceAll('"', '\\"');
}
