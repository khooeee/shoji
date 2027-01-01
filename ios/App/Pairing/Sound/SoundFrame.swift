/// Framing, whitening, checksums, and Reed-Solomon verification for pairing sound packets.
nonisolated enum SoundFrame {
    static let headerBytes = 6
    private static let headerParityBytes = 4
    private static let maxPayloadBytes = 178

    /// Deterministic per-symbol mask so repeated bytes don't repeat the same tone.
    static func whiten(_ index: Int) -> Int {
        ((index * 113 + 73) ^ (index * 29)) & 0xff
    }

    /// Repairs and validates the 6-byte header, returning the payload length in `1...178` or `nil`.
    static func decodeHeader(_ raw: [UInt8]) -> Int? {
        guard raw.count == headerBytes,
            let decoded = ReedSolomon.decode(raw, parityLength: headerParityBytes)
        else { return nil }
        let length = Int(decoded[0])
        guard (1...maxPayloadBytes).contains(length), Int(decoded[1]) == crc8(length) else { return nil }
        return length
    }

    /// Total encoded body bytes (payload + CRC-16 + Reed-Solomon parity) for `payloadLength`.
    static func bodyLength(for payloadLength: Int) -> Int {
        payloadLength + 2 + parityLength(payloadLength)
    }

    /// Repairs and verifies the encoded body, returning the raw payload bytes or `nil`.
    static func decodeBody(_ raw: [UInt8], payloadLength: Int) -> [UInt8]? {
        let parityLen = parityLength(payloadLength)
        guard raw.count == payloadLength + 2 + parityLen,
            let decoded = ReedSolomon.decode(raw, parityLength: parityLen)
        else { return nil }
        let payload = Array(decoded.prefix(payloadLength))
        let expectedCrc = (Int(decoded[payloadLength]) << 8) | Int(decoded[payloadLength + 1])
        return crc16(payload) == expectedCrc ? payload : nil
    }

    private static func parityLength(_ payloadLength: Int) -> Int {
        max(12, (((payloadLength + 2) * 2 + 9) / 10) * 2)
    }

    private static func crc8(_ length: Int) -> Int {
        var crc = 0x53 ^ length
        for _ in 0..<8 {
            crc = (crc & 0x80) != 0 ? ((crc << 1) ^ 0x07) & 0xff : (crc << 1) & 0xff
        }
        return crc
    }

    private static func crc16(_ payload: [UInt8]) -> Int {
        var crc = 0xffff
        for index in -1..<payload.count {
            let byte = index < 0 ? payload.count : Int(payload[index])
            crc ^= byte << 8
            for _ in 0..<8 {
                crc = (crc & 0x8000) != 0 ? ((crc << 1) ^ 0x1021) & 0xffff : (crc << 1) & 0xffff
            }
        }
        return crc
    }
}
