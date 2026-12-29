import { createSocket } from 'node:dgram';
import { existsSync } from 'node:fs';
import { BlockList } from 'node:net';
import { hostname, networkInterfaces } from 'node:os';

const local = new BlockList();
for (const [network, prefix] of [['10.0.0.0', 8], ['172.16.0.0', 12], ['192.168.0.0', 16], ['169.254.0.0', 16]]) {
  local.addSubnet(network, prefix);
}

/**
 * Where a device may reach this machine, best first, with a note on where each one works. The last
 * may have no address: the machine can't know its public one, but whoever signed in to it does.
 */
export async function reachableAddresses() {
  const found = [];
  const add = (address, note) => {
    if (address && !found.some((other) => other.address === address)) found.push({ address, note });
  };

  const tailscale = networkInterfaces().tailscale0?.find(({ family }) => family === 'IPv4');
  add(tailscale?.address, 'Tailscale, works at home and away');
  if (existsSync('/run/avahi-daemon/socket')) add(`${hostname().split('.')[0]}.local`, 'this network only');
  const main = await mainAddress();
  add(main, main && local.check(main) ? 'this network only' : 'a public address');

  if (process.env.SSH_CONNECTION) found.push({ note: 'such as the one you used to get here' });
  return found;
}

/** The address this machine uses on its network. This only looks up the route, and sends nothing. */
function mainAddress() {
  return new Promise((resolve) => {
    const socket = createSocket('udp4');
    socket.on('error', () => resolve(undefined));
    socket.connect(9, '192.0.2.1', () => {
      const { address } = socket.address();
      socket.close();
      resolve(address);
    });
  });
}
