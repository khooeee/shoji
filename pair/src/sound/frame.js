import { errorCorrection } from '../qr/error-correction.js';

const headerParityBytes = 4;

/**
 * Wraps a payload with an error-corrected length header, a CRC-16 check, and Reed-Solomon parity so
 * a listener can repair tones lost to room noise.
 */
export function framePayload(payload) {
  if (payload.length === 0 || payload.length > 178) {
    throw new RangeError(`Payload length ${payload.length} is outside 1..178.`);
  }

  const headerData = Uint8Array.of(payload.length, crc8(payload.length));
  const headerParity = errorCorrection(headerData, headerParityBytes);

  const check = crc16(payload);
  const bodyData = new Uint8Array(payload.length + 2);
  bodyData.set(payload, 0);
  bodyData[payload.length] = (check >> 8) & 0xff;
  bodyData[payload.length + 1] = check & 0xff;
  const bodyParity = errorCorrection(bodyData, parityLength(payload.length));

  const frame = new Uint8Array(headerData.length + headerParity.length + bodyData.length + bodyParity.length);
  let offset = 0;
  for (const part of [headerData, headerParity, bodyData, bodyParity]) {
    frame.set(part, offset);
    offset += part.length;
  }
  return frame;
}

function parityLength(payloadLength) {
  return Math.max(12, Math.floor(((payloadLength + 2) * 2 + 9) / 10) * 2);
}

/** CRC-8 (polynomial 0x07, seed 0x53 for Shoji) over the payload length byte. */
function crc8(length) {
  let crc = 0x53 ^ length;
  for (let bit = 0; bit < 8; bit++) {
    crc = (crc & 0x80) !== 0 ? ((crc << 1) ^ 0x07) & 0xff : (crc << 1) & 0xff;
  }
  return crc;
}

/** CRC-16-CCITT (polynomial 0x1021, init 0xFFFF) over the length byte followed by the payload. */
function crc16(payload) {
  let crc = 0xffff;
  for (let index = -1; index < payload.length; index++) {
    const byte = index < 0 ? payload.length : payload[index];
    crc ^= byte << 8;
    for (let bit = 0; bit < 8; bit++) {
      crc = (crc & 0x8000) !== 0 ? ((crc << 1) ^ 0x1021) & 0xffff : (crc << 1) & 0xffff;
    }
  }
  return crc;
}
