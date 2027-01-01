/// The code a machine shows while it waits to pair, however it was typed.
public struct PairingCode: Sendable {
    private static let alphabet = Array("0123456789ABCDEFGHJKMNPQRSTVWXYZ")

    let characters: String

    /// Returns `nil` until all ten characters are there.
    public init?(typed: String) {
        characters = String(
            typed.uppercased().compactMap { character in
                switch character {
                case "O": "0"
                case "I", "L": "1"
                case _ where Self.alphabet.contains(character): character
                default: nil
                }
            }
        )
        guard characters.count == 10 else { return nil }
    }

    /// Unpacks ten 5-bit code characters from 7 sound-payload bytes, or returns `nil` if malformed.
    public init?(soundBytes bytes: ArraySlice<UInt8>) {
        guard bytes.count == 7 else { return nil }
        var bits = 0
        var count = 0
        var text = ""
        text.reserveCapacity(10)
        for byte in bytes {
            bits = (bits << 8) | Int(byte)
            count += 8
            while count >= 5, text.count < 10 {
                count -= 5
                text.append(Self.alphabet[(bits >> count) & 0x1f])
            }
        }
        guard (bits & 0x3f) == 0 else { return nil }
        characters = text
    }
}
