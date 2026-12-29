import { sign } from 'node:crypto';
import { isPublicKey } from './ssh-public-key.js';

/**
 * Lets the device behind a pairing request sign in from now on, and proves to it that this machine
 * knows the code. Gives the reply, and the device's name if it is in.
 */
export function answerPairing(request, { hostKeys, key, list, name }) {
  const words = request.trim().split(/\s+/);
  if (words.length !== 7 || words[0] !== 'pair' || words[1] !== '1') return { reply: 'refused unsupported' };

  const hostKey = `${words[2]} ${words[3]}`;
  const deviceKey = `${words[4]} ${words[5]}`;
  const device = words[6].replace(/[^A-Za-z0-9-]/g, '').slice(0, 40) || 'device';
  // Someone between the device and this machine would have to show the device another key.
  if (!hostKeys.includes(hostKey)) return { reply: 'refused wrong-server' };
  if (!isPublicKey(deviceKey)) return { reply: 'refused unsupported' };

  const date = new Date();
  const today = [date.getFullYear(), date.getMonth() + 1, date.getDate()]
    .map((part) => String(part).padStart(2, '0'))
    .join('-');
  try {
    list.update({
      remove: name,
      add: list.has(deviceKey) ? [] : [`${deviceKey} shoji-${device}-${today}`],
    });
  } catch {
    return { reply: 'refused failed' };
  }
  const signature = sign('sha256', Buffer.from(`shoji-pair 1 ${hostKey} ${deviceKey}`), key.privateKey);
  return { reply: `paired 1 ${signature.toString('base64')}`, device };
}
