import { ECDH } from 'node:crypto';

const type = 'ecdsa-sha2-nistp256';

/** Writes a point on the P-256 curve as in `authorized_keys`. */
export function writePublicKey(point) {
  const parts = [type, 'nistp256', point].flatMap((part) => {
    const length = Buffer.alloc(4);
    length.writeUInt32BE(part.length);
    return [length, Buffer.from(part)];
  });
  return `${type} ${Buffer.concat(parts).toString('base64')}`;
}

/** Whether this is a usable P-256 key and nothing more. */
export function isPublicKey(text) {
  const point = Buffer.from(text.split(' ')[1] ?? '', 'base64').subarray(-65);
  try {
    ECDH.convertKey(point, 'prime256v1');
  } catch {
    return false;
  }
  return writePublicKey(point) === text;
}
