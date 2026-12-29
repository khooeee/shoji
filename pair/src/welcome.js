import { drawQrCode } from './qr/draw-qr-code.js';
import { makeQrCode } from './qr/qr-code.js';
import { scannable } from './scannable.js';

/** What to do in Shoji: a server and a code to type, and a QR code to scan if the window has room. */
export function welcome({ code, user, port, addresses, minutes }, window) {
  const suffix = port === 22 ? '' : `:${port}`;
  const servers = [...addresses];
  // The machine can't know its public address, but whoever signed in to it does.
  if (process.env.SSH_CONNECTION) servers.push('<the address you used to get here>');
  if (servers.length === 0) servers.push('<the address of this machine>');

  const qrCode = qrCodeFor({ code, user, port, addresses }, window);
  const lines = [
    '',
    `In Shoji, tap + and ${qrCode.length > 0 ? 'scan the QR code below, or enter' : 'enter'}:`,
    '',
    ...servers.map((server, index) => `  ${index === 0 ? 'Server' : 'or    '}   ${user}@${server}${suffix}`),
    `  Code     ${code.replace(/^.{5}/, '$&-')}`,
    '',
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
