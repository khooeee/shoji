// Shows a code, waits for one device to use it, and stops. PROTOCOL.md describes the conversation.
import { userInfo } from 'node:os';
import { parseArgs } from 'node:util';
import { reachableAddresses } from './addresses.js';
import { chooseAddress } from './choose-address.js';
import { Invitation } from './invitation.js';
import { Problem } from './problem.js';
import { prepareSound } from './sound/play-sound.js';
import { findHostKeys } from './ssh.js';
import { welcome } from './welcome.js';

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

async function pair() {
  if (process.env.SUDO_USER) throw new Problem('Run this without sudo, as the user who will sign in.');
  // SSH reads the time limit in the system's time zone, not in the one this user may have chosen.
  delete process.env.TZ;

  const port = readPort();
  const user = userInfo().username;
  const hostKeys = await findHostKeys(port);
  const addresses = await chooseAddress(await reachableAddresses());
  const invitation = new Invitation({ user, port, hostKeys, expires: Date.now() + minutes * 60_000 });
  const knownAddresses = addresses.flatMap(({ address }) => address ?? []);
  let sound;
  // This covers every way to stop, including Ctrl+C.
  process.on('exit', () => {
    sound?.stop();
    invitation.close();
  });

  await invitation.open();
  sound = prepareSound({ code: invitation.code, user, port, addresses: knownAddresses }, invitation.folder);
  console.log(welcome({ code: invitation.code, user, port, addresses, minutes, hasSound: Boolean(sound) }, process.stdout));
  sound?.listen();
  const device = await invitation.accepted;
  sound?.stop();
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
