import { randomBytes } from 'node:crypto';
import { mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { createServer } from 'node:net';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { AuthorizedKeys } from './authorized-keys.js';
import { makeCode } from './code.js';
import { forcedCommand } from './forced-command.js';
import { pairingKey, readyKey } from './keys.js';
import { answerPairing } from './pairing.js';
import { Problem } from './problem.js';
import { checkSignIn } from './ssh.js';

/**
 * One code for one device. While it is open, SSH lets in two temporary keys. The well-known one can
 * only ask whether this machine is ready to pair. The one made from the code can only pair.
 */
export class Invitation {
  code = makeCode();
  /** The name of the device, once it has paired. */
  accepted = new Promise((resolve, reject) => Object.assign(this, { accept: resolve, giveUp: reject }));

  constructor({ user, port, hostKeys, expires }) {
    Object.assign(this, { user, port, hostKeys, expires });
    this.key = pairingKey(this.code, user);
    this.name = `shoji-pair-until-${Math.ceil(expires / 1000)}-${randomBytes(6).toString('hex')}`;
    this.list = new AuthorizedKeys();
    this.folder = mkdtempSync(join(tmpdir(), 'shoji-pair-'));
  }

  async open() {
    const socket = join(this.folder, 'socket');
    await this.listen(socket);

    const ready = readyKey();
    this.list.update({
      add: [
        `${this.limits(forcedCommand('ready', socket))} ${ready.publicKey} ${this.name}`,
        `${this.limits(forcedCommand('pair', socket))} ${this.key.publicKey} ${this.name}`,
      ],
    });

    // Sign in the way a device does, so that a problem shows up here and not there.
    const identity = join(this.folder, 'ready-key');
    writeFileSync(identity, ready.privateKey.export({ type: 'sec1', format: 'pem' }), { mode: 0o600 });
    if (!(await checkSignIn({ user: this.user, port: this.port, identity }))) {
      throw new Problem(
        `SSH is on, but it doesn't let ${this.user} sign in with a key from ${this.list.path}.\n` +
          `Check that only ${this.user} can write to that file and its folders, and that SSH allows keys.`,
      );
    }

    // Counting down would stand still while the machine sleeps.
    this.clock = setInterval(() => {
      if (Date.now() < this.expires) return;
      this.giveUp(new Problem('The code has expired. Run npm start again for a new one.'));
    }, 1000);
  }

  close() {
    clearInterval(this.clock);
    rmSync(this.folder, { recursive: true, force: true });
    try {
      this.list.update({ remove: this.name });
    } catch (error) {
      console.error(`${error.message}\nThe lines ending in ${this.name} no longer work, so you can delete them.`);
    }
  }

  /** What a temporary key may do, written the way SSH reads it. */
  limits(command) {
    const time = new Date(this.expires);
    const expiry = [
      time.getFullYear(), time.getMonth() + 1, time.getDate(),
      time.getHours(), time.getMinutes(), time.getSeconds(),
    ].map((part) => String(part).padStart(2, '0'));
    return `restrict,expiry-time="${expiry.join('')}",command="${command}"`;
  }

  /** Answers what `answer.js` passes on from a device. Only this user can reach the socket. */
  listen(path) {
    const server = createServer({ allowHalfOpen: true }, (socket) => {
      let request = '';
      socket.setEncoding('utf8');
      socket.on('error', () => socket.destroy());
      socket.on('data', (text) => {
        request += text;
        if (request.length > 4096) socket.destroy();
      });
      socket.on('end', () => {
        const { reply, device } = this.answer(request);
        socket.end(reply, () => device && this.accept(device));
      });
    });
    return new Promise((resolve, reject) => server.on('error', reject).listen(path, resolve));
  }

  answer(request) {
    if (request === 'ready') return { reply: 'ready 1' };
    if (this.isUsed) return { reply: 'refused used' };
    const answer = answerPairing(request, this);
    this.isUsed = answer.device !== undefined;
    return answer;
  }
}
