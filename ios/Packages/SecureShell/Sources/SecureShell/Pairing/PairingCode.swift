/// The code a machine shows while it waits to pair, however it was typed.
public struct PairingCode: Sendable {
    let characters: String

    /// Returns `nil` until all ten characters are there.
    public init?(typed: String) {
        characters = String(
            typed.uppercased().compactMap { character in
                switch character {
                case "O": "0"
                case "I", "L": "1"
                case _ where "0123456789ABCDEFGHJKMNPQRSTVWXYZ".contains(character): character
                default: nil
                }
            }
        )
        guard characters.count == 10 else { return nil }
    }
}
