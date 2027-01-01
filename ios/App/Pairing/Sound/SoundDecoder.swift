import Foundation

/// Decodes Shoji pairing invitations from a continuous stream of microphone audio.
/// `pair/PROTOCOL.md` describes the sound format.
nonisolated struct SoundDecoder: Sendable {
    private static let targetSampleRate = 48_000
    private static let fftSize = 1024
    private static let hopSize = 128
    private static let symbolSamples = 2048
    private static let hopsPerSymbol = symbolSamples / hopSize
    private static let syncHistory = 6 * hopsPerSymbol + 8
    private static let bandStart = 26
    private static let bandEnd = 110
    /// Preamble pattern: `[A, B, A, B, A, A]`.
    private static let preambleIsB = [false, true, false, true, false, false]

    /// Smoothed microphone loudness in `0...1` for the listening indicator.
    private(set) var level: Float = 0

    private let inputSampleRate: Int
    private var fft = Fft(size: fftSize)
    private var power = Array(repeating: 0.0, count: fftSize / 2)

    private var resamplePos = 0.0
    private var prevSample: Float = 0
    private var hasPrev = false

    private var samples: [Float] = []
    private var sampleBase = 0
    private var nextHopSample = 0

    private var syncA: [Double] = []
    private var syncB: [Double] = []

    private var peakStarts: [Int] = []
    private var peakScores: [Double] = []
    private var bestScore = 0.0
    private var peakHopsRemaining = 0
    private var ignorePeaksUntil = -1

    private var activePreambleEndStart = -1
    private var expectedPayloadLength = -1

    init(inputSampleRate: Int = targetSampleRate) {
        self.inputSampleRate = inputSampleRate
        samples.reserveCapacity(32_768)
        syncA.reserveCapacity(Self.syncHistory + 16)
        syncB.reserveCapacity(Self.syncHistory + 16)
    }

    /// Feeds mono PCM samples in `-1...1` and returns a decoded invitation as soon as one arrives.
    mutating func feed(_ chunk: [Float]) -> ScannedInvitation? {
        guard !chunk.isEmpty else { return nil }
        updateLevel(chunk)
        appendResampled(chunk)

        while nextHopSample + Self.fftSize <= sampleBase + samples.count {
            let localStart = nextHopSample - sampleBase
            if activePreambleEndStart < 0 {
                processSyncHop(localStart: localStart, globalStart: nextHopSample)
            }
            nextHopSample += Self.hopSize

            if activePreambleEndStart >= 0 {
                switch tryDecodeActive() {
                case .decoded(let invitation): return invitation
                case .waiting: break
                case .failed: resetAfterFailedPeak()
                }
            }
        }

        compact()
        return nil
    }

    private mutating func resetAfterFailedPeak() {
        let failedAt = activePreambleEndStart
        ignorePeaksUntil = failedAt + Self.symbolSamples / 2
        activePreambleEndStart = -1
        expectedPayloadLength = -1
        syncA.removeAll(keepingCapacity: true)
        syncB.removeAll(keepingCapacity: true)
        peakStarts.removeAll(keepingCapacity: true)
        peakScores.removeAll(keepingCapacity: true)
        bestScore = 0
        peakHopsRemaining = 0
        nextHopSample = max(sampleBase, failedAt - 5 * Self.symbolSamples)
    }

    private mutating func updateLevel(_ chunk: [Float]) {
        var sumSq = 0.0
        for sample in chunk {
            let value = Double(sample)
            sumSq += value * value
        }
        let rms = Float(sqrt(sumSq / Double(chunk.count)))
        level = level * 0.6 + min(max(rms * 6, 0), 1) * 0.4
    }

    private mutating func appendResampled(_ chunk: [Float]) {
        if inputSampleRate == Self.targetSampleRate {
            samples.append(contentsOf: chunk)
            return
        }

        let step = Double(inputSampleRate) / Double(Self.targetSampleRate)
        if !hasPrev {
            prevSample = chunk[0]
            hasPrev = true
        }
        let count = Double(chunk.count)
        while resamplePos < count {
            let idx = Int(resamplePos)
            let frac = Float(resamplePos - Double(idx))
            let s0 = idx == 0 ? prevSample : chunk[idx - 1]
            let s1 = chunk[idx]
            samples.append(s0 + (s1 - s0) * frac)
            resamplePos += step
        }
        resamplePos -= count
        prevSample = chunk[chunk.count - 1]
    }

    private mutating func processSyncHop(localStart: Int, globalStart: Int) {
        fft.powerSpectrum(samples: samples, start: localStart, into: &power)
        var band = 1e-12
        for bin in Self.bandStart...Self.bandEnd { band += power[bin] }

        syncA.append(2.0 * sqrt(power[30] * power[102]) / band)
        syncB.append(2.0 * sqrt(power[32] * power[104]) / band)

        if syncA.count > Self.syncHistory {
            let drop = syncA.count - Self.syncHistory
            syncA.removeFirst(drop)
            syncB.removeFirst(drop)
        }

        let last = syncA.count - 1
        if last >= 5 * Self.hopsPerSymbol {
            var score = 0.0
            var strong = 0
            for k in 0..<6 {
                let idx = last - (5 - k) * Self.hopsPerSymbol
                let expected = Self.preambleIsB[k] ? syncB[idx] : syncA[idx]
                let other = Self.preambleIsB[k] ? syncA[idx] : syncB[idx]
                score += expected - other
                if expected > 0.08 && expected > 2.0 * other { strong += 1 }
            }

            if strong >= 5 && score > 0.9 && globalStart > ignorePeaksUntil {
                if peakHopsRemaining == 0 {
                    peakStarts.removeAll(keepingCapacity: true)
                    peakScores.removeAll(keepingCapacity: true)
                    bestScore = score
                    peakHopsRemaining = Self.hopsPerSymbol
                } else if score > bestScore {
                    bestScore = score
                    peakHopsRemaining = Self.hopsPerSymbol
                }
                peakStarts.append(globalStart)
                peakScores.append(score)
            }
        }

        if peakHopsRemaining > 0 {
            peakHopsRemaining -= 1
            if peakHopsRemaining == 0, !peakStarts.isEmpty {
                let cutoff = bestScore * 0.92
                var firstStart = -1
                var lastStart = -1
                for i in 0..<peakStarts.count where peakScores[i] >= cutoff {
                    if firstStart < 0 { firstStart = peakStarts[i] }
                    lastStart = peakStarts[i]
                }
                activePreambleEndStart = Int((Double(firstStart + lastStart) / 2.0).rounded())
                expectedPayloadLength = -1
                peakStarts.removeAll(keepingCapacity: true)
                peakScores.removeAll(keepingCapacity: true)
                bestScore = 0
            }
        }
    }

    private enum DecodeOutcome {
        case decoded(ScannedInvitation)
        case waiting
        case failed
    }

    private mutating func tryDecodeActive() -> DecodeOutcome {
        let haveUntil = sampleBase + samples.count

        if expectedPayloadLength < 0 {
            if haveUntil < activePreambleEndStart + SoundFrame.headerBytes * Self.symbolSamples + Self.fftSize {
                return .waiting
            }
            var headerRaw = Array(repeating: UInt8(0), count: SoundFrame.headerBytes)
            for i in 0..<SoundFrame.headerBytes {
                headerRaw[i] = decodeSymbol(
                    at: activePreambleEndStart + (i + 1) * Self.symbolSamples, byteIndex: i
                )
            }
            guard let length = SoundFrame.decodeHeader(headerRaw) else { return .failed }
            expectedPayloadLength = length
        }

        let payloadLength = expectedPayloadLength
        let bodyLen = SoundFrame.bodyLength(for: payloadLength)
        if haveUntil < activePreambleEndStart + (SoundFrame.headerBytes + bodyLen) * Self.symbolSamples + Self.fftSize {
            return .waiting
        }

        var bodyRaw = Array(repeating: UInt8(0), count: bodyLen)
        for i in 0..<bodyLen {
            bodyRaw[i] = decodeSymbol(
                at: activePreambleEndStart + (SoundFrame.headerBytes + 1 + i) * Self.symbolSamples,
                byteIndex: SoundFrame.headerBytes + i
            )
        }
        guard let payload = SoundFrame.decodeBody(bodyRaw, payloadLength: payloadLength),
            let invitation = ScannedInvitation(soundBytes: payload)
        else { return .failed }
        return .decoded(invitation)
    }

    private mutating func decodeSymbol(at globalWindowStart: Int, byteIndex: Int) -> UInt8 {
        fft.powerSpectrum(samples: samples, start: globalWindowStart - sampleBase, into: &power)
        let high = strongestNibble(startBin: 34)
        let low = strongestNibble(startBin: 68)
        return UInt8(((high << 4) | low) ^ SoundFrame.whiten(byteIndex))
    }

    private func strongestNibble(startBin: Int) -> Int {
        var best = 0
        var bestPower = -1.0
        for n in 0..<16 {
            let p = power[startBin + 2 * n]
            if p > bestPower {
                bestPower = p
                best = n
            }
        }
        return best
    }

    private mutating func compact() {
        let keepFrom = activePreambleEndStart >= 0
            ? max(0, activePreambleEndStart - 6 * Self.symbolSamples)
            : max(0, nextHopSample - 8 * Self.symbolSamples)
        let drop = keepFrom - sampleBase
        if drop > 8192 {
            samples.removeFirst(min(drop, samples.count))
            sampleBase += drop
        }
    }
}
