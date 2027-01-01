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

        var data = received.map(Int.init)
        let syndromes = computeSyndromes(data, parityLength: parityLength)
        if syndromes.allSatisfy({ $0 == 0 }) { return Array(received.prefix(n - parityLength)) }

        guard let locator = errorLocator(syndromes, parityLength: parityLength),
            let indices = errorPositions(locator, count: n)
        else { return nil }

        let omega = errorEvaluator(syndromes, locator: locator, parityLength: parityLength)
        guard repairErrors(&data, locator: locator, omega: omega, indices: indices),
            computeSyndromes(data, parityLength: parityLength).allSatisfy({ $0 == 0 })
        else { return nil }

        return data.prefix(n - parityLength).map(UInt8.init)
    }

    private static func computeSyndromes(_ data: [Int], parityLength: Int) -> [Int] {
        let exp = tables.exp
        return (0..<parityLength).map { i in
            let root = exp[i]
            var s = 0
            for byte in data { s = mul(s, root) ^ byte }
            return s
        }
    }

    /// Berlekamp-Massey finds the error-locator polynomial `c(z)`, or `nil` if errors exceed capacity.
    private static func errorLocator(_ syndromes: [Int], parityLength: Int) -> [Int]? {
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
        if c.count < l + 1 { c.append(contentsOf: repeatElement(0, count: l + 1 - c.count)) }
        return Array(c.prefix(l + 1))
    }

    /// Chien search finds every damaged byte index, or `nil` on root mismatch.
    private static func errorPositions(_ locator: [Int], count n: Int) -> [Int]? {
        let exp = tables.exp
        let errorCount = locator.count - 1
        var indices: [Int] = []
        indices.reserveCapacity(errorCount)
        for index in 0..<n {
            let pos = n - 1 - index
            let xInv = exp[(255 - pos) % 255]
            var sum = 0
            var power = 1
            for coef in locator {
                sum ^= mul(coef, power)
                power = mul(power, xInv)
            }
            if sum == 0 { indices.append(index) }
        }
        return indices.count == errorCount ? indices : nil
    }

    /// Error evaluator `omega(z) = (S(z) * c(z)) mod z^parityLength`.
    private static func errorEvaluator(_ syndromes: [Int], locator: [Int], parityLength: Int) -> [Int] {
        (0..<parityLength).map { i in
            var sum = 0
            for j in 0...min(locator.count - 1, i) { sum ^= mul(locator[j], syndromes[i - j]) }
            return sum
        }
    }

    /// Forney error magnitudes for first consecutive root `2^0`.
    private static func repairErrors(
        _ data: inout [Int], locator: [Int], omega: [Int], indices: [Int]
    ) -> Bool {
        let exp = tables.exp
        let n = data.count
        for index in indices {
            let pos = n - 1 - index
            let x = exp[pos % 255]
            let xInv = exp[(255 - pos) % 255]
            let xInv2 = mul(xInv, xInv)

            var num = 0
            var p = 1
            for coef in omega {
                num ^= mul(coef, p)
                p = mul(p, xInv)
            }

            var den = 0
            var p2 = 1
            for i in stride(from: 1, to: locator.count, by: 2) {
                den ^= mul(locator[i], p2)
                p2 = mul(p2, xInv2)
            }
            guard den != 0 else { return false }

            data[index] ^= mul(x, div(num, den))
        }
        return true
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
