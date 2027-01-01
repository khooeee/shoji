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
        val syndromes = computeSyndromes(data, parityLen)
        if (syndromes.all { it == 0 }) return received.copyOf(n - parityLen)

        val locator = errorLocator(syndromes, parityLen) ?: return null
        val positions = errorPositions(locator, n) ?: return null
        val omega = errorEvaluator(syndromes, locator, parityLen)
        if (!repairErrors(data, locator, omega, positions)) return null
        if (!computeSyndromes(data, parityLen).all { it == 0 }) return null

        return ByteArray(n - parityLen) { data[it].toByte() }
    }

    private fun computeSyndromes(data: IntArray, parityLen: Int): IntArray = IntArray(parityLen) { i ->
        val root = exp[i]
        var s = 0
        for (byte in data) s = mul(s, root) xor byte
        s
    }

    /** Berlekamp-Massey finds the error-locator polynomial c(z), or null if errors exceed capacity. */
    private fun errorLocator(syndromes: IntArray, parityLen: Int): IntArray? {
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
        return if (l <= parityLen / 2) c.copyOf(l + 1) else null
    }

    /** Chien search finds every damaged byte index and power position, or null on root mismatch. */
    private fun errorPositions(locator: IntArray, n: Int): IntArray? {
        val errorCount = locator.size - 1
        val indices = IntArray(errorCount)
        var found = 0
        for (index in 0 until n) {
            val pos = n - 1 - index
            val xInv = exp[(255 - pos) % 255]
            var sum = 0
            var power = 1
            for (coef in locator) {
                sum = sum xor mul(coef, power)
                power = mul(power, xInv)
            }
            if (sum == 0) {
                if (found >= errorCount) return null
                indices[found++] = index
            }
        }
        return if (found == errorCount) indices else null
    }

    /** Error evaluator omega(z) = (S(z) * c(z)) mod z^parityLen. */
    private fun errorEvaluator(syndromes: IntArray, locator: IntArray, parityLen: Int): IntArray =
        IntArray(parityLen) { i ->
            var sum = 0
            for (j in 0..minOf(locator.size - 1, i)) sum = sum xor mul(locator[j], syndromes[i - j])
            sum
        }

    /** Forney error magnitudes for first consecutive root 2^0. */
    private fun repairErrors(data: IntArray, locator: IntArray, omega: IntArray, indices: IntArray): Boolean {
        val n = data.size
        for (index in indices) {
            val pos = n - 1 - index
            val x = exp[pos % 255]
            val xInv = exp[(255 - pos) % 255]
            val xInv2 = mul(xInv, xInv)

            var num = 0
            var p = 1
            for (coef in omega) {
                num = num xor mul(coef, p)
                p = mul(p, xInv)
            }

            var den = 0
            var p2 = 1
            var i = 1
            while (i < locator.size) {
                den = den xor mul(locator[i], p2)
                p2 = mul(p2, xInv2)
                i += 2
            }
            if (den == 0) return false

            data[index] = data[index] xor mul(x, div(num, den))
        }
        return true
    }

    private fun mul(a: Int, b: Int): Int = if (a == 0 || b == 0) 0 else exp[log[a] + log[b]]

    private fun div(a: Int, b: Int): Int = if (a == 0) 0 else exp[(log[a] + 255 - log[b]) % 255]
}
