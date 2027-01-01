import { powerSpectrum } from './reference-fft.js';
import { rsDecode } from './reference-rs.js';

const alphabet = '0123456789ABCDEFGHJKMNPQRSTVWXYZ';
const sampleRate = 48_000;
const fftSize = 1024;
const hopSize = 128;
const symbolSamples = 2048;
const hopsPerSymbol = symbolSamples / hopSize;
const bandStart = 26;
const bandEnd = 110;
const preambleIsB = [false, true, false, true, false, false];

/** Reference streaming sound decoder matching the Android and iOS implementations. */
export class ReferenceSoundDecoder {
  constructor(inputSampleRate = sampleRate) {
    this.inputSampleRate = inputSampleRate;
    this.resamplePos = 0;
    this.prevSample = 0;
    this.hasPrev = false;

    this.samples = [];
    this.sampleBase = 0;
    this.nextHopSample = 0;
    this.syncA = [];
    this.syncB = [];

    this.peakCandidates = [];
    this.bestScore = 0;
    this.peakHopsRemaining = 0;
    this.ignorePeaksUntil = -1;

    this.activePreambleEndStart = -1;
    this.expectedPayloadLength = -1;
  }

  feed(chunk) {
    const resampled = this.#resample(chunk);
    for (let i = 0; i < resampled.length; i++) this.samples.push(resampled[i]);

    while (this.nextHopSample + fftSize <= this.sampleBase + this.samples.length) {
      const localStart = this.nextHopSample - this.sampleBase;
      if (this.activePreambleEndStart < 0) this.#processSyncHop(localStart, this.nextHopSample);
      this.nextHopSample += hopSize;

      if (this.activePreambleEndStart >= 0) {
        const result = this.#tryDecodeActive();
        if (result === 'decoded') return this.decodedInvitation;
        if (result === 'failed') this.#resetAfterFailedPeak();
      }
    }

    this.#compact();
    return null;
  }

  #resetAfterFailedPeak() {
    const failedAt = this.activePreambleEndStart;
    this.ignorePeaksUntil = failedAt + symbolSamples / 2;
    this.activePreambleEndStart = -1;
    this.expectedPayloadLength = -1;
    this.syncA = [];
    this.syncB = [];
    this.peakCandidates = [];
    this.bestScore = 0;
    this.peakHopsRemaining = 0;
    this.nextHopSample = Math.max(this.sampleBase, failedAt - 5 * symbolSamples);
  }

  #resample(chunk) {
    if (this.inputSampleRate === sampleRate) return chunk;
    const step = this.inputSampleRate / sampleRate;
    const out = [];
    if (!this.hasPrev && chunk.length > 0) {
      this.prevSample = chunk[0];
      this.hasPrev = true;
    }
    while (this.resamplePos < chunk.length) {
      const idx = Math.floor(this.resamplePos);
      const frac = this.resamplePos - idx;
      const s0 = idx === 0 ? this.prevSample : chunk[idx - 1];
      out.push(s0 + (chunk[idx] - s0) * frac);
      this.resamplePos += step;
    }
    this.resamplePos -= chunk.length;
    if (chunk.length > 0) this.prevSample = chunk[chunk.length - 1];
    return out;
  }

  #processSyncHop(localStart, globalStart) {
    const power = powerSpectrum(this.samples, localStart);
    let band = 1e-12;
    for (let bin = bandStart; bin <= bandEnd; bin++) band += power[bin];

    this.syncA.push((2 * Math.sqrt(power[30] * power[102])) / band);
    this.syncB.push((2 * Math.sqrt(power[32] * power[104])) / band);

    const maxHistory = 6 * hopsPerSymbol + 8;
    if (this.syncA.length > maxHistory) {
      const drop = this.syncA.length - maxHistory;
      this.syncA.splice(0, drop);
      this.syncB.splice(0, drop);
    }

    const last = this.syncA.length - 1;
    if (last >= 5 * hopsPerSymbol) {
      let score = 0;
      let strong = 0;
      for (let k = 0; k < 6; k++) {
        const idx = last - (5 - k) * hopsPerSymbol;
        const expected = preambleIsB[k] ? this.syncB[idx] : this.syncA[idx];
        const other = preambleIsB[k] ? this.syncA[idx] : this.syncB[idx];
        score += expected - other;
        if (expected > 0.08 && expected > 2 * other) strong++;
      }

      if (strong >= 5 && score > 0.9 && globalStart > this.ignorePeaksUntil) {
        if (this.peakHopsRemaining === 0) {
          this.peakCandidates = [];
          this.bestScore = score;
          this.peakHopsRemaining = hopsPerSymbol;
        } else if (score > this.bestScore) {
          this.bestScore = score;
          this.peakHopsRemaining = hopsPerSymbol;
        }
        this.peakCandidates.push({ start: globalStart, score });
      }
    }

    if (this.peakHopsRemaining > 0) {
      this.peakHopsRemaining--;
      if (this.peakHopsRemaining === 0 && this.peakCandidates.length > 0) {
        const cutoff = this.bestScore * 0.92;
        const plateau = this.peakCandidates.filter((c) => c.score >= cutoff);
        this.activePreambleEndStart = Math.round((plateau[0].start + plateau[plateau.length - 1].start) / 2);
        this.expectedPayloadLength = -1;
        this.peakCandidates = [];
        this.bestScore = 0;
      }
    }
  }

  #tryDecodeActive() {
    const haveUntil = this.sampleBase + this.samples.length;

    if (this.expectedPayloadLength < 0) {
      if (haveUntil < this.activePreambleEndStart + 6 * symbolSamples + fftSize) return 'waiting';
      const headerRaw = new Uint8Array(6);
      for (let i = 0; i < 6; i++) {
        headerRaw[i] = this.#decodeSymbolAt(this.activePreambleEndStart + (i + 1) * symbolSamples, i);
      }
      const headerDecoded = rsDecode(headerRaw, 4);
      if (!headerDecoded) return 'failed';
      const length = headerDecoded[0];
      if (length < 1 || length > 178 || headerDecoded[1] !== crc8(length)) return 'failed';
      this.expectedPayloadLength = length;
    }

    const payloadLength = this.expectedPayloadLength;
    const pLen = parityLength(payloadLength);
    const bodyLen = payloadLength + 2 + pLen;
    if (haveUntil < this.activePreambleEndStart + (6 + bodyLen) * symbolSamples + fftSize) return 'waiting';

    const bodyRaw = new Uint8Array(bodyLen);
    for (let i = 0; i < bodyLen; i++) {
      bodyRaw[i] = this.#decodeSymbolAt(this.activePreambleEndStart + (7 + i) * symbolSamples, 6 + i);
    }
    const bodyDecoded = rsDecode(bodyRaw, pLen);
    if (!bodyDecoded) return 'failed';

    const payload = bodyDecoded.subarray(0, payloadLength);
    const expectedCrc = (bodyDecoded[payloadLength] << 8) | bodyDecoded[payloadLength + 1];
    if (crc16(payload) !== expectedCrc) return 'failed';

    const invitation = unpackInvitation(payload);
    if (!invitation) return 'failed';
    this.decodedInvitation = invitation;
    return 'decoded';
  }

  #decodeSymbolAt(globalWindowStart, byteIndex) {
    const power = powerSpectrum(this.samples, globalWindowStart - this.sampleBase);
    let bestHigh = 0;
    let bestHighPower = -1;
    let bestLow = 0;
    let bestLowPower = -1;
    for (let n = 0; n < 16; n++) {
      if (power[34 + 2 * n] > bestHighPower) {
        bestHighPower = power[34 + 2 * n];
        bestHigh = n;
      }
      if (power[68 + 2 * n] > bestLowPower) {
        bestLowPower = power[68 + 2 * n];
        bestLow = n;
      }
    }
    return ((bestHigh << 4) | bestLow) ^ (((byteIndex * 113 + 73) ^ (byteIndex * 29)) & 0xff);
  }

  #compact() {
    const keepFrom = this.activePreambleEndStart >= 0
      ? Math.max(0, this.activePreambleEndStart - 6 * symbolSamples)
      : Math.max(0, this.nextHopSample - 8 * symbolSamples);
    const drop = keepFrom - this.sampleBase;
    if (drop > 8192) {
      this.samples.splice(0, drop);
      this.sampleBase += drop;
    }
  }
}

export function unpackInvitation(bytes) {
  if (bytes.length < 9) return null;
  const flags = bytes[0];
  if ((flags >> 4) !== 1 || (flags & 0x0e) !== 0) return null;
  const hasCustomPort = (flags & 0x01) !== 0;

  let bits = 0;
  let count = 0;
  let code = '';
  for (let i = 1; i <= 7; i++) {
    bits = (bits << 8) | bytes[i];
    count += 8;
    while (count >= 5 && code.length < 10) {
      count -= 5;
      code += alphabet[(bits >> count) & 0x1f];
    }
  }
  if ((bits & 0x3f) !== 0) return null;

  let offset = 8;
  let port = 22;
  if (hasCustomPort) {
    if (offset + 2 > bytes.length) return null;
    port = (bytes[offset] << 8) | bytes[offset + 1];
    offset += 2;
    if (port < 1 || port > 65535) return null;
  }

  if (offset >= bytes.length) return null;
  const userLen = bytes[offset++];
  if (userLen === 0 || offset + userLen > bytes.length) return null;
  const user = Buffer.from(bytes.subarray(offset, offset + userLen)).toString('utf8');
  offset += userLen;
  if (!user || /\s/.test(user)) return null;

  const addresses = [];
  while (offset < bytes.length) {
    const tag = bytes[offset++];
    if (tag === 0) {
      if (offset + 4 > bytes.length) return null;
      addresses.push(`${bytes[offset]}.${bytes[offset + 1]}.${bytes[offset + 2]}.${bytes[offset + 3]}`);
      offset += 4;
    } else {
      if (offset + tag > bytes.length) return null;
      const host = Buffer.from(bytes.subarray(offset, offset + tag)).toString('utf8');
      offset += tag;
      if (!host || /\s/.test(host)) return null;
      addresses.push(host);
    }
  }
  return { code, user, port, addresses };
}

function parityLength(payloadLength) {
  return Math.max(12, Math.floor(((payloadLength + 2) * 2 + 9) / 10) * 2);
}

function crc8(length) {
  let crc = 0x53 ^ length;
  for (let bit = 0; bit < 8; bit++) {
    crc = (crc & 0x80) !== 0 ? ((crc << 1) ^ 0x07) & 0xff : (crc << 1) & 0xff;
  }
  return crc;
}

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
