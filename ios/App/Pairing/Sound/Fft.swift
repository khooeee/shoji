import Foundation

/// Reusable radix-2 FFT with a Hann window for tone detection.
nonisolated struct Fft: Sendable {
    private let size: Int
    private let hann: [Double]
    private var re: [Double]
    private var im: [Double]

    init(size: Int) {
        precondition(size > 0 && (size & (size - 1)) == 0, "FFT size must be a power of two.")
        self.size = size
        hann = (0..<size).map { 0.5 * (1.0 - cos(2.0 * Double.pi * Double($0) / Double(size))) }
        re = Array(repeating: 0, count: size)
        im = Array(repeating: 0, count: size)
    }

    /// Writes squared magnitudes for bins `0..<(size / 2)` into `out`.
    mutating func powerSpectrum(samples: [Float], start: Int, into out: inout [Double]) {
        for i in 0..<size {
            re[i] = Double(samples[start + i]) * hann[i]
            im[i] = 0
        }

        var j = 0
        for i in 1..<size {
            var bit = size >> 1
            while (j & bit) != 0 {
                j ^= bit
                bit >>= 1
            }
            j ^= bit
            if i < j {
                re.swapAt(i, j)
            }
        }

        var len = 2
        while len <= size {
            let angle = -2.0 * Double.pi / Double(len)
            let wRe = cos(angle)
            let wIm = sin(angle)
            let half = len >> 1
            var i = 0
            while i < size {
                var curRe = 1.0
                var curIm = 0.0
                for k in 0..<half {
                    let uRe = re[i + k]
                    let uIm = im[i + k]
                    let vRe = re[i + k + half] * curRe - im[i + k + half] * curIm
                    let vIm = re[i + k + half] * curIm + im[i + k + half] * curRe
                    re[i + k] = uRe + vRe
                    im[i + k] = uIm + vIm
                    re[i + k + half] = uRe - vRe
                    im[i + k + half] = uIm - vIm
                    let nextRe = curRe * wRe - curIm * wIm
                    curIm = curRe * wIm + curIm * wRe
                    curRe = nextRe
                }
                i += len
            }
            len <<= 1
        }

        let halfSize = size >> 1
        for i in 0..<halfSize {
            out[i] = re[i] * re[i] + im[i] * im[i]
        }
    }
}
