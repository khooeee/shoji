import { drawQrCode } from './qr/draw-qr-code.js';
import { makeQrCode } from './qr/qr-code.js';
import { scannable } from './scannable.js';

/** What to do in Shoji: a server and a code to type, a sound to play, and a QR code if there is room. */
export function welcome({ code, user, port, addresses, minutes, hasSound = false }, window) {
  const suffix = port === 22 ? '' : `:${port}`;
  const known = addresses.flatMap(({ address }) => address ?? []);
  const servers = [...known];
  if (known.length < addresses.length) servers.push('<the address you used to get here>');
  if (servers.length === 0) servers.push('<the address of this machine>');

  const qrCode = qrCodeFor({ code, user, port, addresses: known }, window);
  const methods = [];
  if (qrCode.length > 0) methods.push('scan the QR code');
  if (hasSound) methods.push('pair by sound');
  methods.push('enter');

  const action = methods.length === 1
    ? methods[0]
    : `${methods.slice(0, -1).join(', ')}, or ${methods.at(-1)}`;

  const lines = [
    '',
    `In Shoji, tap + and ${action}:`,
    '',
    ...servers.map((server, index) => `  ${index === 0 ? 'Server' : 'or    '}   ${user}@${server}${suffix}`),
    `  Code     ${code.replace(/^.{5}/, '$&-')}`,
    '',
    ...(hasSound ? ['Press Space to play the pairing sound.'] : []),
    `Waiting ${minutes} minutes for your device. Press Ctrl+C to stop.`,
  ];
  // It comes last, so that it stays in view when the lines above scroll away.
  if (qrCode.length > 0) lines.push('', ...qrCode);
  else if (window.isTTY) lines.push('To scan a QR code instead, make this window bigger and run npm start again.');
  return lines.join('\n');
}

/** The QR code as lines, or no lines if the window can't show all of it at once. */
function qrCodeFor(details, window) {
  const squares = window.isTTY && makeQrCode(scannable(details));
  if (!squares) return [];
  const lines = drawQrCode(squares);
  // The cursor waits on the line below.
  return squares.length + 4 <= window.columns && lines.length < window.rows ? lines : [];
}
