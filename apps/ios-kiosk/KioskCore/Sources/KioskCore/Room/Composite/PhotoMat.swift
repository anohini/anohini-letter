import Foundation

/// Photos at least this wide for their height (width / height) fill the landscape print, cropped.
public let mattedBelowAspect: Float = 1.2

/// The photo on a mat fits in this share of the mat's height and width (the rest is mat).
public let matOpeningFraction: Float = 0.84

/// Width of the cut edge of the mat around the photo, in pixels of the matted picture.
public let matBevelPx = 3

/// The cut edge is the mat's colour this much darker.
public let matBevelDarken: Float = 0.08

/// The mat is the brand's raised paper (AnohiniColors.PaperRaised, 0xAARRGGBB).
public let matARGB: UInt32 = 0xFFFA_F7F5

/// A mat thinner than this on any side is no mat: the photo keeps the crop.
private let minMatMarginPx = 2

/// A rectangle in whole pixels (right and bottom exclusive).
public struct MatRect: Equatable, Sendable {
    public let left: Int
    public let top: Int
    public let right: Int
    public let bottom: Int

    public init(left: Int, top: Int, right: Int, bottom: Int) {
        self.left = left
        self.top = top
        self.right = right
        self.bottom = bottom
    }

    public var width: Int { right - left }
    public var height: Int { bottom - top }
}

/// A photo shown whole on a mat: the matted picture is `width` x `height` (the print's
/// shape), the photo is scaled into `photo`, and a `bevel` px darker line lies on the mat
/// just around it (the mat's cut edge).
public struct MatLayout: Equatable, Sendable {
    public let width: Int
    public let height: Int
    public let photo: MatRect
    public let bevel: Int

    public init(width: Int, height: Int, photo: MatRect, bevel: Int) {
        self.width = width
        self.height = height
        self.photo = photo
        self.bevel = bevel
    }
}

/// Kotlin's `roundToInt` (half up, towards positive infinity), for the same pixels as Android.
private func roundHalfUp(_ value: Double) -> Int { Int((value + 0.5).rounded(.down)) }
private func roundHalfUp(_ value: Float) -> Int { Int((value + 0.5).rounded(.down)) }

/// How a `photoWidth` x `photoHeight` photo goes into a print of the shape `printAspect`
/// (port of Android's `matLayout`). Nil when the photo keeps the centre crop: landscape
/// photos (`mattedBelowAspect` and wider), unknown sizes or shapes, and photos too small
/// for a mat. Otherwise (portrait and square) the photo is shown whole, centred on a mat
/// whose long side is the photo's, at `matOpeningFraction` of the mat's height (or width).
public func matLayout(photoWidth: Int, photoHeight: Int, printAspect: Float) -> MatLayout? {
    guard photoWidth > 0, photoHeight > 0, printAspect.isFinite, printAspect > 0 else { return nil }
    if Float(photoWidth) / Float(photoHeight) >= mattedBelowAspect { return nil }
    let longSide = max(photoWidth, photoHeight)
    let width = printAspect >= 1 ? longSide : roundHalfUp(Float(longSide) * printAspect)
    let height = printAspect >= 1 ? roundHalfUp(Float(longSide) / printAspect) : longSide
    let scale = min(
        Double(matOpeningFraction) * Double(height) / Double(photoHeight),
        Double(matOpeningFraction) * Double(width) / Double(photoWidth)
    )
    let photoW = roundHalfUp(Double(photoWidth) * scale)
    let photoH = roundHalfUp(Double(photoHeight) * scale)
    let left = (width - photoW) / 2
    let top = (height - photoH) / 2
    let photo = MatRect(left: left, top: top, right: left + photoW, bottom: top + photoH)
    let margin = min(photo.left, photo.top, width - photo.right, height - photo.bottom)
    guard photoW > 0, photoH > 0, margin >= minMatMarginPx else { return nil }
    return MatLayout(width: width, height: height, photo: photo, bevel: min(matBevelPx, margin / 2))
}

/// `argb` with its red, green and blue scaled down by `fraction` (0: unchanged, 1: black); alpha kept.
public func darken(_ argb: UInt32, _ fraction: Float) -> UInt32 {
    let keep = 1 - min(max(fraction, 0), 1)
    func channel(_ shift: UInt32) -> UInt32 {
        let value = roundHalfUp(Float((argb >> shift) & 0xFF) * keep)
        return UInt32(min(max(value, 0), 255)) << shift
    }
    return (argb & 0xFF00_0000) | channel(16) | channel(8) | channel(0)
}
