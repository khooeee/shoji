import { execFile } from 'node:child_process';
import { Problem } from './problem.js';

/** Runs a program and gives what it prints, even if it fails. */
function output(program, args) {
  return new Promise((resolve, reject) => {
    const child = execFile(program, args, { timeout: 30_000 }, (error, stdout) => {
      if (error?.code === 'ENOENT') reject(new Problem(`This needs ${program}, which isn't installed.`));
      else resolve(stdout);
    });
    child.stdin?.end();
  });
}

/** The keys this machine's SSH server proves itself with, written as in `authorized_keys`. */
export async function findHostKeys(port) {
  const args = ['-T', '5', '-t', 'ed25519,ecdsa,rsa', '-p', String(port), '127.0.0.1'];
  const lines = (await output('ssh-keyscan', args)).split('\n');
  const keys = lines.filter((line) => line && !line.startsWith('#')).map((line) => line.split(' ').slice(1).join(' '));
  if (keys.length > 0) return keys;
  throw new Problem(
    `SSH isn't on for port ${port}.\nInstall and start it, for example: sudo apt install openssh-server`,
  );
}

/** Whether SSH lets `user` in with the well-known key and passes the question on to this program. */
export async function checkSignIn({ user, port, identity }) {
  const options = [
    'BatchMode=yes', 'IdentitiesOnly=yes', 'IdentityAgent=none', 'StrictHostKeyChecking=no',
    'UserKnownHostsFile=/dev/null', 'LogLevel=ERROR', 'ConnectTimeout=5',
  ].flatMap((option) => ['-o', option]);
  const args = ['-F', '/dev/null', '-p', String(port), '-i', identity, ...options, '-l', user, '127.0.0.1', 'ready 1'];
  return (await output('ssh', args)).endsWith('ready 1');
}
