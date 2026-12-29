import {
  closeSync, existsSync, fchmodSync, fsyncSync, mkdirSync, readFileSync, realpathSync, renameSync, rmSync,
  statSync, writeFileSync,
} from 'node:fs';
import { userInfo } from 'node:os';
import { join } from 'node:path';
import { openAlone } from './open-alone.js';
import { Problem } from './problem.js';

const temporary = /(?:^|\s)(shoji-pair-until-(\d+)-[0-9A-Fa-f]+)\s*$/;

/** The list of keys that may sign in as this user. */
export class AuthorizedKeys {
  constructor() {
    const folder = join(userInfo().homedir, '.ssh');
    const path = join(folder, 'authorized_keys');
    try {
      mkdirSync(folder, { recursive: true, mode: 0o700 });
      if (!existsSync(path)) writeFileSync(path, '', { mode: 0o600, flag: 'a' });
      this.path = realpathSync(path);
      this.lines();
    } catch (error) {
      throw new Problem(`Couldn't open ${path}: ${error.message}`);
    }
  }

  has(key) {
    const wanted = key.split(' ')[1];
    return this.lines().some((line) => !/^\s*#/.test(line) && line.split(/\s+/).includes(wanted));
  }

  /**
   * Adds lines, and takes out the temporary ones called `remove` and any that have expired. The new
   * list replaces the old one in one step, so it is never half written.
   */
  update({ remove, add = [] }) {
    const next = `${this.path}.shoji-new`;
    let file;
    try {
      file = openAlone(next);
      const before = this.lines();
      const kept = before.filter((line) => {
        const [, name, until] = line.match(temporary) ?? [];
        return !name || (name !== remove && until >= Date.now() / 1000);
      });
      if (add.length > 0 || kept.length < before.length) {
        // Read and written byte by byte, because comments can be in any encoding.
        const added = add.map((line) => Buffer.from(line).toString('latin1'));
        writeFileSync(file, [...kept, ...added].map((line) => `${line}\n`).join(''), 'latin1');
        fchmodSync(file, statSync(this.path).mode & 0o777);
        fsyncSync(file);
        renameSync(next, this.path);
      } else {
        rmSync(next);
      }
    } catch (error) {
      if (file !== undefined) rmSync(next, { force: true });
      throw new Problem(`Couldn't change ${this.path}: ${error.message}`);
    } finally {
      if (file !== undefined) closeSync(file);
    }
  }

  lines() {
    const lines = readFileSync(this.path, 'latin1').split('\n');
    if (lines.at(-1) === '') lines.pop();
    return lines;
  }
}
