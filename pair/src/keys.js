import { createECDH, createHash, createPrivateKey, pbkdf2Sync } from 'node:crypto';
import { writePublicKey } from './ssh-public-key.js';

const sha256 = (text) => createHash('sha256').update(text).digest();

/** The key made from the code. The device makes the same one, so neither the key nor the code is sent. */
export function pairingKey(code, user) {
  const salt = sha256(`shoji-pair 1 ${user}`).subarray(0, 8);
  return keyFrom(pbkdf2Sync(code, salt, 600_000, 32, 'sha256'));
}

/** The key every copy of Shoji knows. It is no secret, and only good for asking if a machine is ready. */
export function readyKey() {
  return keyFrom(sha256('shoji-pair 1 ready'));
}

/** Makes a P-256 key from 32 bytes. Its public half is written the way SSH does. */
function keyFrom(secret) {
  const curve = createECDH('prime256v1');
  curve.setPrivateKey(secret);
  const point = curve.getPublicKey();
  const [d, x, y] = [secret, point.subarray(1, 33), point.subarray(33)].map((part) => part.toString('base64url'));
  return {
    privateKey: createPrivateKey({ format: 'jwk', key: { kty: 'EC', crv: 'P-256', d, x, y } }),
    publicKey: writePublicKey(point),
  };
}
