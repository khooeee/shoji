import assert from 'node:assert/strict';
import { mkdtempSync, readFileSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import test from 'node:test';
import { framePayload } from '../src/sound/frame.js';
import { packInvitation } from '../src/sound/pack-invitation.js';
import { prepareSound } from '../src/sound/play-sound.js';
import { synthesizeSound } from '../src/sound/synthesize.js';
import { welcome } from '../src/welcome.js';
import { ReferenceSoundDecoder, unpackInvitation } from './reference-decoder.js';
import { rsDecode } from './reference-rs.js';

const sampleRate = 48_000;
const symbolSamples = 2048;

function wavToFloats(wav) {
  const count = (wav.length - 44) / 2;
  const out = new Float64Array(count);
  for (let i = 0; i < count; i++) out[i] = wav.readInt16LE(44 + i * 2) / 32768;
  return out;
}

function decodeAudio(samples, rate = sampleRate, chunkSize = 1024) {
  const decoder = new ReferenceSoundDecoder(rate);
  for (let offset = 0; offset < samples.length; offset += chunkSize) {
    const result = decoder.feed(samples.subarray(offset, Math.min(offset + chunkSize, samples.length)));
    if (result) return result;
  }
  return null;
}

function makeRng(seed) {
  let state = seed >>> 0;
  return () => {
    state = (Math.imul(state, 1664525) + 1013904223) >>> 0;
    return state / 0x100000000;
  };
}

function gaussianNoise(rng) {
  const u1 = Math.max(rng(), 1e-12);
  return Math.sqrt(-2 * Math.log(u1)) * Math.cos(2 * Math.PI * rng());
}

test('packs and unpacks invitations cleanly, including IPv4, hostnames, custom port, and empty addresses', () => {
  const cases = [
    { code: 'K7QF2M9XBT', user: 'pat', port: 22, addresses: ['100.64.1.2'] },
    { code: '0000000000', user: 'alice', port: 2222, addresses: ['laptop.local', '192.168.1.42'] },
    { code: 'ZZZZZZZZZZ', user: 'cloud-user', port: 22, addresses: [] },
    { code: 'A1B2C3D4E5', user: 'v6', port: 443, addresses: ['2001:db8::1'] },
  ];
  for (const item of cases) {
    const packed = packInvitation(item);
    assert.ok(packed);
    assert.deepEqual(unpackInvitation(packed), item);
  }
  const ipv4Packed = packInvitation({ code: 'K7QF2M9XBT', user: 'pat', port: 22, addresses: ['100.64.1.2'] });
  assert.equal(ipv4Packed.length, 1 + 7 + 1 + 3 + 1 + 4);
});

test('Reed-Solomon repairs errors up to parity/2 and rejects excess errors', () => {
  const payload = packInvitation({ code: 'K7QF2M9XBT', user: 'khooeee', port: 22, addresses: ['100.64.1.2'] });
  const frame = framePayload(payload);
  const header = frame.subarray(0, 6);
  const body = frame.subarray(6);
  const parityLen = body.length - (payload.length + 2);

  const badHeader = Uint8Array.from(header);
  badHeader[0] ^= 0x55;
  badHeader[4] ^= 0xaa;
  assert.deepEqual(rsDecode(badHeader, 4), header.subarray(0, 2));

  const badBody = Uint8Array.from(body);
  for (let i = 5; i < 11; i++) badBody[i] ^= 0x37 + i;
  assert.deepEqual(rsDecode(badBody, parityLen), body.subarray(0, payload.length + 2));

  badBody[20] ^= 0xff;
  assert.equal(rsDecode(badBody, parityLen), null);
});

test('clean round-trip decodes all invitation shapes', () => {
  const cases = [
    { code: 'K7QF2M9XBT', user: 'pat', port: 22, addresses: ['100.64.1.2'] },
    { code: '9H8G7F6E5D', user: 'khooeee', port: 22, addresses: ['s76bonobos.local'] },
    { code: '1234567890', user: 'dev', port: 2222, addresses: ['100.64.1.2', 'laptop.local', '192.168.0.5'] },
    { code: 'ABCDEFGHJK', user: 'remote', port: 22, addresses: [] },
  ];
  for (const item of cases) {
    const wav = synthesizeSound(framePayload(packInvitation(item)));
    assert.deepEqual(decodeAudio(wavToFloats(wav)), item);
  }
});

test('survives offsets, quiet volume, clipping, noise, rumble, reverb, roll-off, bursts, drift, and resampling', () => {
  const invitation = { code: 'K7QF2M9XBT', user: 'khooeee', port: 22, addresses: ['100.64.1.2', 'bonobos.local'] };
  const clean = wavToFloats(synthesizeSound(framePayload(packInvitation(invitation))));
  const rng = makeRng(42);

  for (const lead of [0, 317, 1373, 24000]) {
    const shifted = new Float64Array(lead + clean.length + 4096);
    shifted.set(clean, lead);
    assert.deepEqual(decodeAudio(shifted), invitation, `offset ${lead}`);
  }

  assert.deepEqual(decodeAudio(Float64Array.from(clean, (s) => s * 0.03)), invitation, 'quiet');
  assert.deepEqual(
    decodeAudio(Float64Array.from(clean, (s) => Math.max(-0.5, Math.min(0.5, s * 2)))),
    invitation,
    'clipped',
  );
  assert.deepEqual(decodeAudio(Float64Array.from(clean, (s) => s + 0.25 * gaussianNoise(rng))), invitation, 'noise');

  const rumbly = Float64Array.from(clean, (s, i) =>
    s + 2 * Math.sin((2 * Math.PI * 60 * i) / sampleRate) + 1.5 * Math.sin((2 * Math.PI * 300 * i) / sampleRate),
  );
  assert.deepEqual(decodeAudio(rumbly), invitation, 'low-frequency rumble');

  const reverb = new Float64Array(clean.length + 4096);
  for (let i = 0; i < clean.length; i++) {
    reverb[i] += clean[i];
    reverb[i + 720] += clean[i] * 0.45;
    reverb[i + 1536] += clean[i] * 0.25;
  }
  assert.deepEqual(decodeAudio(reverb), invitation, 'reverb');

  const rolled = new Float64Array(clean.length);
  let lp = 0;
  for (let i = 0; i < clean.length; i++) {
    lp += 0.18 * (clean[i] - lp);
    rolled[i] = lp;
  }
  assert.deepEqual(decodeAudio(rolled), invitation, 'roll-off');

  const burst = Float64Array.from(clean);
  for (let i = 0; i < 7200; i++) burst[7200 + 18 * symbolSamples + i] = gaussianNoise(rng) * 0.8;
  assert.deepEqual(decodeAudio(burst), invitation, 'burst noise');

  for (const rate of [44_100, 16_000]) {
    const out = new Float64Array(Math.floor((clean.length * rate) / sampleRate));
    for (let i = 0; i < out.length; i++) {
      const pos = (i * sampleRate) / rate;
      const idx = Math.floor(pos);
      out[i] = clean[idx] + ((clean[idx + 1] ?? 0) - clean[idx]) * (pos - idx);
    }
    assert.deepEqual(decodeAudio(out, rate), invitation, `sample rate ${rate}`);
  }

  for (const drift of [1.0003, 0.9997]) {
    const out = new Float64Array(Math.floor(clean.length * drift));
    for (let i = 0; i < out.length; i++) {
      const pos = i / drift;
      const idx = Math.floor(pos);
      out[i] = (clean[idx] ?? 0) + ((clean[idx + 1] ?? 0) - (clean[idx] ?? 0)) * (pos - idx);
    }
    assert.deepEqual(decodeAudio(out), invitation, `clock drift ${drift}`);
  }
});

test('survives combined real-room distortion and recovers after noise or false preambles', () => {
  const invitation = { code: 'K7QF2M9XBT', user: 'khooeee', port: 2222, addresses: ['100.64.1.2', 'bonobos.local'] };
  const clean = wavToFloats(synthesizeSound(framePayload(packInvitation(invitation))));
  const rng = makeRng(2027);

  const noiseOnly = Float64Array.from({ length: sampleRate * 3 }, () => 0.3 * gaussianNoise(rng));
  assert.equal(decodeAudio(noiseOnly), null);

  const lead = 1973;
  const wet = new Float64Array(lead + clean.length + 4096);
  for (let i = 0; i < clean.length; i++) {
    wet[lead + i] += clean[i];
    wet[lead + i + 620] += clean[i] * 0.35;
    wet[lead + i + 1310] += clean[i] * 0.18;
  }
  let lp = 0;
  for (let i = 0; i < wet.length; i++) {
    lp += 0.24 * (wet[i] - lp);
    wet[i] = lp * 0.18
      + 0.4 * Math.sin((2 * Math.PI * 60 * i) / sampleRate)
      + 0.25 * Math.sin((2 * Math.PI * 240 * i) / sampleRate)
      + 0.02 * gaussianNoise(rng);
  }
  const rate = 44_100;
  const ratio = (sampleRate / rate) * 1.00025;
  const recorded = new Float64Array(Math.floor(wet.length / ratio));
  for (let i = 0; i < recorded.length; i++) {
    const pos = i * ratio;
    const idx = Math.floor(pos);
    recorded[i] = (wet[idx] ?? 0) + ((wet[idx + 1] ?? 0) - (wet[idx] ?? 0)) * (pos - idx);
  }
  assert.deepEqual(decodeAudio(recorded, rate, 512), invitation);

  const fakeWav = wavToFloats(synthesizeSound(new Uint8Array(6).fill(0xff)));
  const fakeBody = fakeWav.subarray(0, fakeWav.length - 4800);
  const realBody = clean.subarray(5000);
  const backToBack = new Float64Array(fakeBody.length + realBody.length + 4096);
  backToBack.set(fakeBody, 0);
  backToBack.set(realBody, fakeBody.length);
  assert.deepEqual(decodeAudio(backToBack), invitation);
});

test('welcome message and prepareSound behave cleanly with and without sound', () => {
  const details = { code: 'K7QF2M9XBT', user: 'pat', port: 22, addresses: [{ address: '100.64.1.2' }], minutes: 10 };
  const withSound = welcome({ ...details, hasSound: true }, { isTTY: true, columns: 40, rows: 10 });
  assert.match(withSound, /pair by sound, or enter:/);
  assert.match(withSound, /Press Space to play the pairing sound\./);
  assert.doesNotMatch(welcome({ ...details, hasSound: false }, { isTTY: true, columns: 40, rows: 10 }), /Press Space/);

  const folder = mkdtempSync(join(tmpdir(), 'shoji-sound-test-'));
  try {
    const sshSound = prepareSound(
      { code: 'K7QF2M9XBT', user: 'pat', port: 22, addresses: ['100.64.1.2'] },
      folder,
      { stdin: { isTTY: true }, stdout: { isTTY: true }, env: { PATH: process.env.PATH, SSH_CONNECTION: '1 2 3 4' } },
    );
    assert.equal(sshSound, undefined);

    const localSound = prepareSound(
      { code: 'K7QF2M9XBT', user: 'pat', port: 22, addresses: ['100.64.1.2'] },
      folder,
      { stdin: { isTTY: true }, stdout: { isTTY: true }, env: { PATH: process.env.PATH } },
    );
    assert.ok(localSound);
    assert.deepEqual(decodeAudio(wavToFloats(readFileSync(join(folder, 'pairing.wav')))), {
      code: 'K7QF2M9XBT',
      user: 'pat',
      port: 22,
      addresses: ['100.64.1.2'],
    });
  } finally {
    rmSync(folder, { recursive: true, force: true });
  }
});
