import AVFoundation
import Foundation

/// Captures microphone audio and decodes pairing invitations on a background task.
final class SoundListener {
    private var engine: AVAudioEngine?
    private var continuation: AsyncStream<[Float]>.Continuation?
    private var decodeTask: Task<Void, Never>?

    /// Starts listening until `stop()` is called or a valid invitation is heard.
    func start(
        onLevel: @escaping @MainActor @Sendable (Float) -> Void,
        onHeard: @escaping @MainActor @Sendable (ScannedInvitation) -> Void
    ) throws {
        stop()

        let session = AVAudioSession.sharedInstance()
        // Measurement mode keeps automatic gain and voice filters from distorting the pairing tones.
        try session.setCategory(.record, mode: .measurement, options: [])
        try session.setActive(true)

        let engine = AVAudioEngine()
        let input = engine.inputNode
        let format = input.outputFormat(forBus: 0)
        let sampleRate = Int(format.sampleRate.rounded())
        guard sampleRate >= 16_000, format.channelCount > 0 else {
            try? session.setActive(false, options: .notifyOthersOnDeactivation)
            throw PairingError(errorDescription: "Shoji couldn’t read audio from the microphone.")
        }

        let (stream, continuation) = AsyncStream.makeStream(of: [Float].self)
        // Passing nil uses the node's hardware format, avoiding channel-count mismatches on stereo mics.
        input.installTap(onBus: 0, bufferSize: 1024, format: nil, block: makeAudioTap(continuation: continuation))
        engine.prepare()
        do {
            try engine.start()
        } catch {
            input.removeTap(onBus: 0)
            continuation.finish()
            try? session.setActive(false, options: .notifyOthersOnDeactivation)
            throw error
        }

        self.engine = engine
        self.continuation = continuation
        decodeTask = Task.detached(priority: .userInitiated) {
            var decoder = SoundDecoder(inputSampleRate: sampleRate)
            var lastLevelAt = ContinuousClock.Instant.now
            for await chunk in stream {
                if Task.isCancelled { break }
                let invitation = decoder.feed(chunk)
                let now = ContinuousClock.Instant.now
                if now - lastLevelAt >= .milliseconds(60) {
                    lastLevelAt = now
                    let level = decoder.level
                    await MainActor.run { onLevel(level) }
                }
                if let invitation {
                    await MainActor.run { onHeard(invitation) }
                    return
                }
            }
        }
    }

    func stop() {
        decodeTask?.cancel()
        decodeTask = nil
        continuation?.finish()
        continuation = nil
        if let engine {
            engine.inputNode.removeTap(onBus: 0)
            engine.stop()
            self.engine = nil
        }
        try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
    }
}

/// Kept nonisolated so the tap block runs cleanly on CoreAudio's real-time thread under MainActor isolation.
private nonisolated func makeAudioTap(
    continuation: AsyncStream<[Float]>.Continuation
) -> AVAudioNodeTapBlock {
    { buffer, _ in
        let count = Int(buffer.frameLength)
        guard count > 0, let channel = buffer.floatChannelData?[0] else { return }
        continuation.yield(Array(UnsafeBufferPointer(start: channel, count: count)))
    }
}
