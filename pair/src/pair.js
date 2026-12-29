// Shows a code, waits for one device to use it, and stops. PROTOCOL.md describes the conversation.
import { userInfo } from 'node:os';
import { parseArgs } from 'node:util';
import { reachableAddresses } from './addresses.js';
import { Invitation } from './invitation.js';
import { Problem } from './problem.js';
import { findHostKeys } from './ssh.js';

const minutes = 10;

function readPort() {
  let port;
  try {
    port = parseArgs({ options: { port: { type: 'string', short: 'p', default: '22' } } }).values.port;
  } catch {
    throw new Problem('To use another port, run: npm start -- -p 2222');
  }
  if (!/^\d+$/.test(port) || port < 1 || port > 65535) throw new Problem(`${port} isn't a port number.`);
  return Number(port);
}

function show(invitation, user, addresses, port) {
  const suffix = port === 22 ? '' : `:${port}`;
  const servers = addresses.map((address, index) => {
    return `  ${index === 0 ? 'Server' : 'or    '}   ${user}@${address}${suffix}`;
  });
  console.log(`
In Shoji, tap + and enter:

${servers.join('\n')}
  Code     ${invitation.code.replace(/^.{5}/, '$&-')}

Waiting ${minutes} minutes for your device. Press Ctrl+C to stop.`);
}

async function pair() {
  if (process.env.SUDO_USER) throw new Problem('Run this without sudo, as the user who will sign in.');
  // SSH reads the time limit in the system's time zone, not in the one this user may have chosen.
  delete process.env.TZ;

  const port = readPort();
  const user = userInfo().username;
  const hostKeys = await findHostKeys(port);
  const invitation = new Invitation({ user, port, hostKeys, expires: Date.now() + minutes * 60_000 });
  // This covers every way to stop, including Ctrl+C.
  process.on('exit', () => invitation.close());

  await invitation.open();
  show(invitation, user, await reachableAddresses(), port);
  const device = await invitation.accepted;
  console.log(`\nPaired with ${device}. It can sign in with its own key from now on.`);
}

for (const signal of ['SIGINT', 'SIGTERM', 'SIGHUP']) process.on(signal, () => process.exit());

try {
  await pair();
  process.exit();
} catch (error) {
  console.error(error instanceof Problem ? error.message : error);
  process.exit(1);
}
