/// At night the room clock's digits are re-dyed in this thread: the brand's moon.
public let roomClockNightThread = AnohiniColors.softSilver

/// The date under the clock at night: Soft Silver at this alpha, over the dark wall.
public let nightDateAlpha = 0.85

/// The darkest thread keeps this share of the target colour, so the stitches' shadows stay.
public let threadRecolorLow = 0.45

/// Source luminance (0..255) that comes out as the target colour itself: about the 90th
/// percentile of the thread's luminance in the embroidered digit images.
public let threadRecolorHighlightLuminance = 110.0

private let lumaRed = 0.299
private let lumaGreen = 0.587
private let lumaBlue = 0.114
private let channelMax = 255.0

/// The room date's colour: Deep Indigo by day, Soft Silver at `nightDateAlpha` at night.
public func roomDateColor(night: Bool) -> BrandColor {
    night ? roomClockNightThread.withAlpha(nightDateAlpha) : AnohiniColors.deepIndigo
}

/// A colour matrix (4x5, row-major, offsets on the 0..255 scale, as Compose's
/// `ColorMatrix`) that re-dyes embroidered thread in `target` and keeps its stitch
/// shading. Each pixel's luminance L = 0.299R + 0.587G + 0.114B (0..255) becomes, per
/// channel, `target * (LOW + (1 - LOW) * L / HIGHLIGHT)`: black keeps LOW of the target,
/// the thread's highlights reach it, anything brighter is clamped when drawn. Alpha is
/// unchanged. It applies to unpremultiplied sRGB-encoded values.
public func threadRecolorMatrix(target: BrandColor) -> [Double] {
    [target.red, target.green, target.blue].flatMap { channelRow(target: $0 * channelMax) } + [0, 0, 0, 1, 0]
}

/// One colour row for a target channel `target` (0..255).
private func channelRow(target: Double) -> [Double] {
    let gain = target * (1 - threadRecolorLow) / threadRecolorHighlightLuminance
    return [gain * lumaRed, gain * lumaGreen, gain * lumaBlue, 0, target * threadRecolorLow]
}

/// A 4x5 colour matrix as Core Image's `CIColorMatrix` takes it: one vector per output
/// channel (R, G, B, A weights) and the bias, all on the 0..1 scale.
public struct ColorMatrixVectors: Equatable, Sendable {
    public let red: [Double]
    public let green: [Double]
    public let blue: [Double]
    public let alpha: [Double]
    public let bias: [Double]
}

/// `threadRecolorMatrix(target:)` for `CIColorMatrix` (the weights are scale free; the
/// offsets move from 0..255 to 0..1). Core Image must work in sRGB-encoded values for the
/// result to match Android's.
public func threadRecolorVectors(target: BrandColor) -> ColorMatrixVectors {
    let matrix = threadRecolorMatrix(target: target)
    let row = { (index: Int) in Array(matrix[(index * 5)..<(index * 5 + 4)]) }
    return ColorMatrixVectors(
        red: row(0),
        green: row(1),
        blue: row(2),
        alpha: row(3),
        bias: (0..<4).map { matrix[$0 * 5 + 4] / channelMax }
    )
}
