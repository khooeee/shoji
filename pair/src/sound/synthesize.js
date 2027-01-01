const sampleRate = 48_000;
const fftSize = 1024;
const symbolSamples = 2048;
const activeSamples = 1792;
const rampSamples = 256;
// Short silences keep waking audio hardware from clipping the start or end of the tones.
const leadSilence = 7200;
const tailSilence = 4800;
const toneAmplitude = 0.4;

const syncA = [30, 102];
const syncB = [32, 104];
const preamble = [syncA, syncB, syncA, syncB, syncA, syncA];

/**
 * Turns a framed pairing invitation into a 16-bit mono 48 kHz WAV buffer of audible two-tone chimes.
 */
export function synthesizeSound(frame) {
  const symbols = [...preamble];
  for (let index = 0; index < frame.length; index++) {
    const whitened = frame[index] ^ whiten(index);
    symbols.push([34 + 2 * (whitened >> 4), 68 + 2 * (whitened & 0x0f)]);
  }

  const totalSamples = leadSilence + symbols.length * symbolSamples + tailSilence;
  const wav = Buffer.alloc(44 + totalSamples * 2);
  writeWavHeader(wav, totalSamples);

  let offset = 44 + leadSilence * 2;
  for (const [lowBin, highBin] of symbols) {
    const stepLow = (2 * Math.PI * lowBin) / fftSize;
    const stepHigh = (2 * Math.PI * highBin) / fftSize;
    for (let sample = 0; sample < activeSamples; sample++) {
      const level = envelope(sample) * toneAmplitude;
      const value = level * (Math.sin(stepLow * sample) + Math.sin(stepHigh * sample));
      wav.writeInt16LE(Math.round(value * 32767), offset + sample * 2);
    }
    offset += symbolSamples * 2;
  }
  return wav;
}

/** Smooth fade-in and fade-out keep transitions click-free and narrow in frequency. */
function envelope(sample) {
  if (sample < rampSamples) return 0.5 * (1 - Math.cos((Math.PI * sample) / rampSamples));
  if (sample < activeSamples - rampSamples) return 1;
  return 0.5 * (1 + Math.cos((Math.PI * (sample - (activeSamples - rampSamples))) / rampSamples));
}

/** Deterministic per-symbol mask so repeated bytes don't repeat the same tone. */
function whiten(index) {
  return ((index * 113 + 73) ^ (index * 29)) & 0xff;
}

function writeWavHeader(buffer, totalSamples) {
  const dataBytes = totalSamples * 2;
  buffer.write('RIFF', 0);
  buffer.writeUInt32LE(36 + dataBytes, 4);
  buffer.write('WAVE', 8);
  buffer.write('fmt ', 12);
  buffer.writeUInt32LE(16, 16);
  buffer.writeUInt16LE(1, 20); // PCM
  buffer.writeUInt16LE(1, 22); // mono
  buffer.writeUInt32LE(sampleRate, 24);
  buffer.writeUInt32LE(sampleRate * 2, 28);
  buffer.writeUInt16LE(2, 32);
  buffer.writeUInt16LE(16, 34);
  buffer.write('data', 36);
  buffer.writeUInt32LE(dataBytes, 40);
}
