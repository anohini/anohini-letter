import Testing
@testable import KioskCore

@Suite("ClockNightColors")
struct ClockNightColorsTests {

    private let silver = AnohiniColors.softSilver
    private var target: [Double] { [silver.red * 255, silver.green * 255, silver.blue * 255] }
    private var matrix: [Double] { threadRecolorMatrix(target: silver) }

    /// Applies a 4x5 colour matrix to one RGBA pixel (0..255) as the renderer does, clamping to 0..255.
    private func drawn(_ matrix: [Double], _ pixel: [Double]) -> [Double] {
        rawOutput(matrix, pixel).map { min(max($0, 0), 255) }
    }

    private func rawOutput(_ matrix: [Double], _ pixel: [Double]) -> [Double] {
        (0..<4).map { row in (0..<4).reduce(matrix[row * 5 + 4]) { sum, col in sum + matrix[row * 5 + col] * pixel[col] } }
    }

    private func grey(_ level: Double, alpha: Double = 255) -> [Double] { [level, level, level, alpha] }

    private func expectRgb(_ expected: [Double], _ actual: [Double], sourceLocation: SourceLocation = #_sourceLocation) {
        for channel in 0..<3 {
            #expect(abs(expected[channel] - actual[channel]) <= 0.5, sourceLocation: sourceLocation)
        }
    }

    @Test("the matrix is 4 by 5 and its alpha row is identity")
    func shape() {
        #expect(matrix.count == 20)
        #expect(Array(matrix[15..<20]) == [0, 0, 0, 1, 0])
    }

    @Test("alpha passes through unchanged")
    func alpha() {
        #expect(drawn(matrix, grey(58, alpha: 128))[3] == 128)
        #expect(drawn(matrix, grey(0, alpha: 0))[3] == 0)
    }

    @Test("a mid-tone thread pixel keeps about 74 percent of the target")
    func midTone() {
        expectRgb(target.map { $0 * 0.74 }, drawn(matrix, grey(58)))
    }

    @Test("the thread's highlight luminance maps to the target")
    func highlight() {
        expectRgb(target, drawn(matrix, grey(threadRecolorHighlightLuminance)))
    }

    @Test("black thread keeps the low share of the target")
    func black() {
        expectRgb(target.map { $0 * threadRecolorLow }, drawn(matrix, grey(0)))
    }

    @Test("a coloured pixel is recoloured by its luminance alone")
    func coloured() {
        let luminance = 0.299 * 62 + 0.587 * 60 + 0.114 * 82
        let factor = threadRecolorLow + (1 - threadRecolorLow) * luminance / threadRecolorHighlightLuminance
        expectRgb(target.map { $0 * factor }, drawn(matrix, [62, 60, 82, 255]))
    }

    @Test("pixels brighter than the highlight clamp at white")
    func clamp() {
        #expect(rawOutput(matrix, grey(255)).prefix(3).allSatisfy { $0 > 255 })
        expectRgb([255, 255, 255], drawn(matrix, grey(255)))
    }

    @Test("the matrix follows the target colour")
    func gold() {
        let gold = AnohiniColors.warmGold
        expectRgb([gold.red * 255, gold.green * 255, gold.blue * 255], drawn(threadRecolorMatrix(target: gold), grey(threadRecolorHighlightLuminance)))
    }

    @Test("Core Image's vectors are the same matrix on the 0..1 scale")
    func coreImageVectors() {
        let vectors = threadRecolorVectors(target: silver)
        for row in 0..<4 {
            let vector = [vectors.red, vectors.green, vectors.blue, vectors.alpha][row]
            #expect(vector == Array(matrix[(row * 5)..<(row * 5 + 4)]))
            #expect(abs(vectors.bias[row] - matrix[row * 5 + 4] / 255) < 1e-12)
        }
    }

    @Test("the date is Deep Indigo by day, Soft Silver slightly see-through at night")
    func dateColor() {
        #expect(roomDateColor(night: false) == AnohiniColors.deepIndigo)
        #expect(roomDateColor(night: true) == silver.withAlpha(nightDateAlpha))
        #expect(nightDateAlpha == 0.85)
    }

    @Test("the night thread is Soft Silver")
    func nightThread() {
        #expect(roomClockNightThread == AnohiniColors.softSilver)
    }
}
