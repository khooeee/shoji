/// Repairs corrupted bytes in a Reed-Solomon block over GF(256) (polynomial 0x11d, roots 2^0..2^(P-1)).
/// Returns the repaired data bytes without parity, or `nil` when too many bytes were damaged.
nonisolated enum ReedSolomon {
    private static let tables: (exp: [Int], log: [Int]) = {
        var exp = Array(repeating: 0, count: 512)
        var log = Array(repeating: 0, count: 256)
        var value = 1
        for i in 0..<255 {
            exp[i] = value
            log[value] = i
            value <<= 1
            if (value & 0x100) != 0 { value ^= 0x11d }
        }
        for i in 255..<512 { exp[i] = exp[i - 255] }
        return (exp, log)
    }()

    static func decode(_ received: [UInt8], parityLength: Int) -> [UInt8]? {
        let n = received.count
        guard n > parityLength, n <= 255 else { return nil }

        let exp = tables.exp
        var data = received.map(Int.init)
        var syndromes = Array(repeating: 0, count: parityLength)
        var hasError = false
        for i in 0..<parityLength {
            let root = exp[i]
            var s = 0
            for byte in data { s = mul(s, root) ^ byte }
            syndromes[i] = s
            if s != 0 { hasError = true }
        }
        if !hasError { return Array(received.prefix(n - parityLength)) }

        // Berlekamp-Massey finds the error-locator polynomial c(z).
        var c = [1]
        var b = [1]
        var l = 0
        var m = 1
        var bb = 1

        for step in 0..<parityLength {
            var d = syndromes[step]
            if l > 0 {
                for i in 1...l where i < c.count {
                    d ^= mul(c[i], syndromes[step - i])
                }
            }
            if d == 0 {
                m += 1
            } else {
                let t = c
                let coef = div(d, bb)
                if c.count < b.count + m {
                    c.append(contentsOf: repeatElement(0, count: b.count + m - c.count))
                }
                for i in 0..<b.count { c[i + m] ^= mul(coef, b[i]) }
                if 2 * l <= step {
                    l = step + 1 - l
                    b = t
                    bb = d
                    m = 1
                } else {
                    m += 1
                }
            }
        }
        guard l <= parityLength / 2 else { return nil }

        // Chien search finds every damaged byte index.
        var positions: [(index: Int, pos: Int)] = []
        positions.reserveCapacity(l)
        for index in 0..<n {
            let pos = n - 1 - index
            let xInv = exp[(255 - pos) % 255]
            var sum = 0
            var power = 1
            for coef in c {
                sum ^= mul(coef, power)
                power = mul(power, xInv)
            }
            if sum == 0 { positions.append((index, pos)) }
        }
        guard positions.count == l else { return nil }

        // Error evaluator omega(z) = (S(z) * c(z)) mod z^parityLength.
        var omega = Array(repeating: 0, count: parityLength)
        for i in 0..<parityLength {
            var sum = 0
            for j in 0...min(c.count - 1, i) { sum ^= mul(c[j], syndromes[i - j]) }
            omega[i] = sum
        }

        // Forney error magnitudes for first consecutive root 2^0.
        for (index, pos) in positions {
            let x = exp[pos % 255]
            let xInv = exp[(255 - pos) % 255]
            let xInv2 = mul(xInv, xInv)

            var num = 0
            var p = 1
            for i in 0..<parityLength {
                num ^= mul(omega[i], p)
                p = mul(p, xInv)
            }

            var den = 0
            var p2 = 1
            for i in stride(from: 1, to: c.count, by: 2) {
                den ^= mul(c[i], p2)
                p2 = mul(p2, xInv2)
            }
            guard den != 0 else { return nil }

            data[index] ^= mul(x, div(num, den))
        }

        // Confirm every syndrome is zero after repair.
        for i in 0..<parityLength {
            let root = exp[i]
            var s = 0
            for byte in data { s = mul(s, root) ^ byte }
            guard s == 0 else { return nil }
        }

        return data.prefix(n - parityLength).map(UInt8.init)
    }

    private static func mul(_ a: Int, _ b: Int) -> Int {
        guard a != 0, b != 0 else { return 0 }
        return tables.exp[tables.log[a] + tables.log[b]]
    }

    private static func div(_ a: Int, _ b: Int) -> Int {
        guard a != 0 else { return 0 }
        return tables.exp[(tables.log[a] + 255 - tables.log[b]) % 255]
    }
}
