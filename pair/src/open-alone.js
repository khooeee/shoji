import { openSync, rmSync, statSync } from 'node:fs';

/**
 * Makes and opens a file that must not exist yet. If another `npm start` is using it, this waits
 * until that one is done, which takes milliseconds. A file left by a crash doesn't count.
 */
export function openAlone(path) {
  const giveUp = Date.now() + 5000;
  while (true) {
    try {
      return openSync(path, 'wx', 0o600);
    } catch (error) {
      if (error.code !== 'EEXIST' || Date.now() > giveUp) throw error;
      const age = Date.now() - (statSync(path, { throwIfNoEntry: false })?.mtimeMs ?? Date.now());
      if (age > 3000) rmSync(path, { force: true });
      else Atomics.wait(new Int32Array(new SharedArrayBuffer(4)), 0, 0, 20);
    }
  }
}
