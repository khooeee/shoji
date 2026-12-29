/**
 * Everything Shoji needs, in one text for a QR code. It looks like a link so that other scanners
 * leave it alone: given plain text, they offer to search the web for it, with the code in it.
 */
export function scannable({ code, user, port, addresses }) {
  return `shoji-pair:1/${[code, user, port, ...addresses].map(encodeURIComponent).join('/')}`;
}
