package com.khooeee.shoji.pairing.sound

/**
 * Repairs corrupted bytes in a Reed-Solomon block over GF(256) (polynomial 0x11d, roots 2^0..2^(P-1)).
 * Returns the repaired data bytes without parity, or null when too many bytes were damaged.
 */
object ReedSolomon {
    private val exp = IntArray(512)
    private val log = IntArray(256)

    init {
        var value = 1
        for (i in 0 until 255) {
            exp[i] = value
            log[value] = i
            value = value shl 1
            if ((value and 0x100) != 0) value = value xor 0x11d
        }
        for (i in 255 until 512) exp[i] = exp[i - 255]
    }

    fun decode(received: ByteArray, parityLen: Int): ByteArray? {
        val n = received.size
        if (n <= parityLen || n > 255) return null

        val data = IntArray(n) { received[it].toInt() and 0xff }
        val syndromes = IntArray(parityLen)
        var hasError = false
        for (i in 0 until parityLen) {
            val root = exp[i]
            var s = 0
            for (j in 0 until n) s = mul(s, root) xor data[j]
            syndromes[i] = s
            if (s != 0) hasError = true
        }
        if (!hasError) return received.copyOf(n - parityLen)

        // Berlekamp-Massey finds the error-locator polynomial c(z).
        var c = intArrayOf(1)
        var b = intArrayOf(1)
        var l = 0
        var m = 1
        var bb = 1

        for (step in 0 until parityLen) {
            var d = syndromes[step]
            for (i in 1..l) {
                if (i < c.size) d = d xor mul(c[i], syndromes[step - i])
            }
            if (d == 0) {
                m++
            } else {
                val t = c.copyOf()
                val coef = div(d, bb)
                if (c.size < b.size + m) c = c.copyOf(b.size + m)
                for (i in b.indices) c[i + m] = c[i + m] xor mul(coef, b[i])
                if (2 * l <= step) {
                    l = step + 1 - l
                    b = t
                    bb = d
                    m = 1
                } else {
                    m++
                }
            }
        }
        if (l > parityLen / 2) return null

        // Chien search finds every damaged byte index.
        val errorIndices = IntArray(l)
        val errorPowers = IntArray(l)
        var found = 0
        for (index in 0 until n) {
            val pos = n - 1 - index
            val xInv = exp[(255 - pos) % 255]
            var sum = 0
            var power = 1
            for (coef in c) {
                sum = sum xor mul(coef, power)
                power = mul(power, xInv)
            }
            if (sum == 0) {
                if (found >= l) return null
                errorIndices[found] = index
                errorPowers[found] = pos
                found++
            }
        }
        if (found != l) return null

        // Error evaluator omega(z) = (S(z) * c(z)) mod z^parityLen.
        val omega = IntArray(parityLen)
        for (i in 0 until parityLen) {
            var sum = 0
            val limit = minOf(c.size - 1, i)
            for (j in 0..limit) sum = sum xor mul(c[j], syndromes[i - j])
            omega[i] = sum
        }

        // Forney error magnitudes for first consecutive root 2^0.
        for (e in 0 until l) {
            val index = errorIndices[e]
            val pos = errorPowers[e]
            val x = exp[pos % 255]
            val xInv = exp[(255 - pos) % 255]
            val xInv2 = mul(xInv, xInv)

            var num = 0
            var p = 1
            for (i in 0 until parityLen) {
                num = num xor mul(omega[i], p)
                p = mul(p, xInv)
            }

            var den = 0
            var p2 = 1
            var i = 1
            while (i < c.size) {
                den = den xor mul(c[i], p2)
                p2 = mul(p2, xInv2)
                i += 2
            }
            if (den == 0) return null

            data[index] = data[index] xor mul(x, div(num, den))
        }

        // Confirm every syndrome is zero after repair.
        for (i in 0 until parityLen) {
            val root = exp[i]
            var s = 0
            for (j in 0 until n) s = mul(s, root) xor data[j]
            if (s != 0) return null
        }

        return ByteArray(n - parityLen) { data[it].toByte() }
    }

    private fun mul(a: Int, b: Int): Int = if (a == 0 || b == 0) 0 else exp[log[a] + log[b]]

    private fun div(a: Int, b: Int): Int = if (a == 0) 0 else exp[(log[a] + 255 - log[b]) % 255]
}
