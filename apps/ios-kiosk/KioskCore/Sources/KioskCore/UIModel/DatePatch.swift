/// Canvas of the route patch images (source pixels, as delivered); both share one scale.
public let patchSourceWidth = 640.0
public let patchSourceHeight = 220.0

/// The badge art's visible bounds inside the canvas (source pixels, measured from the
/// images' alpha; both images agree). Retune when new art lands.
public let badgeLeft = 8.0
public let badgeTop = 14.0
public let badgeRight = 632.0
public let badgeBottom = 205.0

/// The badge's corner radius (source pixels).
public let badgeCorner = 52.0

/// Beside the date the route badge is about this wide (pt).
public let datePatchWidth = 104.0

/// It shrinks for a long date down to this width (pt), and no further.
public let datePatchMinWidth = 62.0

/// At least this much wall between the date and the badge (pt).
public let datePatchGap = 16.0

/// At least this much wall between the badge and the clock digits above it (pt).
public let datePatchClockGap = 4.0

/// The badge's canvas is never taller than this many of the date's lines.
public let datePatchMaxLines = 1.5

/// The date line as measured, from its top (one unit): the date's `width`, one
/// `lineHeight`, its first `baseline` and the `capHeight` of its letters.
public struct DateLineMetrics: Equatable, Sendable {
    public let width: Double
    public let lineHeight: Double
    public let baseline: Double
    public let capHeight: Double

    public init(width: Double, lineHeight: Double, baseline: Double, capHeight: Double) {
        self.width = width
        self.lineHeight = lineHeight
        self.baseline = baseline
        self.capHeight = capHeight
    }

    /// The date's optical middle: half way up its capitals, not the middle of the line box.
    public var opticalCentre: Double { baseline - capHeight / 2 }
}

/// The stitched clock digits over the date line (same unit): their right edge `end` from
/// the date's start, and their `bottom` from the date line's top (negative: above it).
public struct ClockDigits: Equatable, Sendable {
    public let end: Double
    public let bottom: Double

    public init(end: Double, bottom: Double) {
        self.end = end
        self.bottom = bottom
    }
}

/// Where the route badge's canvas goes on the date line: `start` from the date's start,
/// `top` from the line's top, `width`.
public struct DatePatchPlacement: Equatable, Sendable {
    public let start: Double
    public let top: Double
    public let width: Double

    /// At the badge images' source aspect.
    public var height: Double { width * patchSourceHeight / patchSourceWidth }

    /// Top and bottom of the badge art itself inside the canvas.
    public var badgeTop: Double { top + width * KioskCore.badgeTop / patchSourceWidth }
    public var badgeBottom: Double { top + width * KioskCore.badgeBottom / patchSourceWidth }
}

/// The route badge beside the date: the visible badge centred on the date's optical middle,
/// its right edge at the stitched clock digits' right edge, at least `datePatchGap` after
/// the date. About `datePatchWidth` wide, but never taller than `datePatchMaxLines` date
/// lines and always `datePatchClockGap` clear of the digits above (these caps always win).
/// A long date shrinks it to fit, down to `datePatchMinWidth`; if even that does not fit,
/// it follows the date at the gap instead (past the digits' edge, over the empty wall). It
/// never overlaps the date.
public func datePatchPlacement(date: DateLineMetrics, digits: ClockDigits) -> DatePatchPlacement {
    let centre = date.opticalCentre
    let byLines = date.lineHeight * datePatchMaxLines * patchSourceWidth / patchSourceHeight
    let byClock = 2 * (centre - digits.bottom - datePatchClockGap) * patchSourceWidth / (badgeBottom - badgeTop)
    let largest = max(min(datePatchWidth, byLines, byClock), 0)
    let smallest = min(datePatchMinWidth, largest)
    let room = digits.end - date.width - datePatchGap
    let width = min(max(room, smallest), largest)
    let start = width <= room ? digits.end - width : date.width + datePatchGap
    let top = centre - width * (badgeTop + badgeBottom) / 2 / patchSourceWidth
    return DatePatchPlacement(start: start, top: top, width: width)
}
