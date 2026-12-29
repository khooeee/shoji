import { createSocket } from 'node:dgram';
import { existsSync } from 'node:fs';
import { hostname, networkInterfaces } from 'node:os';

/** Names and numbers a device may reach this machine by, best first. */
export async function reachableAddresses() {
  const found = [];
  if (existsSync('/run/avahi-daemon/socket')) found.push(`${hostname().split('.')[0]}.local`);
  found.push(await mainAddress());
  found.push(networkInterfaces().tailscale0?.find(({ family }) => family === 'IPv4')?.address);
  // The machine can't know its public address, but whoever signed in to it does.
  if (process.env.SSH_CONNECTION) found.push('<the address you used to get here>');

  const addresses = [...new Set(found.filter(Boolean))];
  return addresses.length > 0 ? addresses : ['<the address of this machine>'];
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
