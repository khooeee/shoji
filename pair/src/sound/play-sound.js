import { spawn } from 'node:child_process';
import { accessSync, constants, writeFileSync } from 'node:fs';
import { delimiter, join } from 'node:path';
import { framePayload } from './frame.js';
import { packInvitation } from './pack-invitation.js';
import { synthesizeSound } from './synthesize.js';

const candidates = [
  ['pw-play', []],
  ['paplay', []],
  ['aplay', ['-q']],
  ['afplay', []],
];

/**
 * Prepares the pairing sound for playback on Space, or returns undefined when sound isn't usable
 * (over SSH, without a keyboard, without a system audio player, or if the details don't fit).
 */
export function prepareSound(details, folder, io = { stdin: process.stdin, stdout: process.stdout, env: process.env }) {
  if (!io.stdin.isTTY || !io.stdout.isTTY || io.env.SSH_CONNECTION) return undefined;
  const players = findPlayers(io.env.PATH);
  if (players.length === 0) return undefined;

  const payload = packInvitation(details);
  if (!payload) return undefined;

  const wavPath = join(folder, 'pairing.wav');
  writeFileSync(wavPath, synthesizeSound(framePayload(payload)));
  return new SoundPlayer(wavPath, players, io.stdin, io.stdout);
}

class SoundPlayer {
  #wavPath;
  #players;
  #stdin;
  #stdout;
  #child;
  #isListening = false;
  #hasStatus = false;
  #onData = (data) => {
    const key = data.toString();
    if (key === '\x03' || key === '\x04') {
      this.stop();
      process.exit();
    }
    if (key === ' ') this.#play(0);
  };

  constructor(wavPath, players, stdin, stdout) {
    this.#wavPath = wavPath;
    this.#players = players;
    this.#stdin = stdin;
    this.#stdout = stdout;
  }

  listen() {
    if (this.#isListening) return;
    this.#isListening = true;
    this.#stdin.setRawMode(true);
    this.#stdin.on('data', this.#onData);
    this.#stdin.resume();
  }

  stop() {
    if (this.#child) {
      this.#child.kill();
      this.#child = undefined;
    }
    if (this.#hasStatus) {
      this.#stdout.write('\r\x1b[K');
      this.#hasStatus = false;
    }
    if (!this.#isListening) return;
    this.#isListening = false;
    this.#stdin.off('data', this.#onData);
    if (this.#stdin.isTTY) this.#stdin.setRawMode(false);
    this.#stdin.pause();
  }

  #play(index) {
    if (this.#child) return;
    const [command, args] = this.#players[index];
    this.#showStatus('Playing pairing sound...');

    const child = spawn(command, [...args, this.#wavPath], { stdio: 'ignore' });
    this.#child = child;
    const next = () => {
      if (this.#child !== child) return;
      this.#child = undefined;
      if (index + 1 < this.#players.length) this.#play(index + 1);
      else this.#showStatus("Couldn't play the pairing sound. Check your audio output.");
    };

    child.once('error', next);
    child.once('exit', (code) => {
      if (this.#child !== child) return;
      if (code === 0) {
        this.#child = undefined;
        // Prefer the player that worked next time Space is pressed.
        if (index > 0) this.#players.unshift(...this.#players.splice(index, 1));
        this.#clearStatus();
      } else {
        next();
      }
    });
  }

  #showStatus(message) {
    this.#stdout.write(`\r\x1b[K${message}`);
    this.#hasStatus = true;
  }

  #clearStatus() {
    if (!this.#hasStatus) return;
    this.#stdout.write('\r\x1b[K');
    this.#hasStatus = false;
  }
}

function findPlayers(pathValue = '') {
  const dirs = pathValue.split(delimiter).filter(Boolean);
  return candidates.filter(([command]) =>
    dirs.some((dir) => {
      try {
        accessSync(join(dir, command), constants.X_OK);
        return true;
      } catch {
        return false;
      }
    }),
  );
}
