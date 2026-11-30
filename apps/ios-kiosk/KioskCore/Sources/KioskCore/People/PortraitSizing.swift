import Foundation

/*
 * Sizes for a person's face photo and portrait, each one base64 JPEG field in Firestore
 * (the `face.size()` and `image.size()` limits in `firebase/firestore.rules`), the same on
 * every device (Android `pictures/PictureSizing.kt`, iOS family `Pictures/PictureSizing.swift`).
 */

/// The face photo's long edge, at most.
public let facePhotoEdgePx = 768

/// Must match the rules: the stored face's base64 text is at most this long.
public let maxFaceBase64Chars = 300_000

/// The largest face JPEG whose base64 still fits: 225,000 bytes.
public let maxFaceJpegBytes = maxFaceBase64Chars / 4 * 3

/// The portrait is drawn 1:1 and kept modest: it is shown small and sent with every daily picture.
public let portraitEdgePx = 512

/// Must match the rules: the stored portrait's base64 text is at most this long.
public let maxPortraitBase64Chars = 900_000

/// The largest portrait JPEG whose base64 still fits: 675,000 bytes.
public let maxPortraitJpegBytes = maxPortraitBase64Chars / 4 * 3

private let startJpegQuality = 85
private let minJpegQuality = 45
private let jpegQualityStep = 10

/// Each smaller try shrinks the long edge to these shares of the first.
private let smallerEdgeNumerator = 3
private let smallerEdgeDenominator = 4
private let smallestEdgeDivisor = 2

extension PixelSize {
    public var longEdge: Int { max(width, height) }
}

/// JPEG qualities to try, best first: 85, 75, ... 45.
public func jpegQualities() -> [Int] {
    Array(stride(from: startJpegQuality, through: minJpegQuality, by: -jpegQualityStep))
}

/// Base64 characters for `byteCount` bytes: four per three, padded.
public func base64Length(_ byteCount: Int) -> Int {
    4 * ((byteCount + 2) / 3)
}

/// `width` x `height` scaled down so the long edge is at most `maxEdge`; never up. Nil for an
/// empty size.
public func fittedSize(width: Int, height: Int, maxEdge: Int) -> PixelSize? {
    guard width > 0, height > 0, maxEdge > 0 else { return nil }
    let longEdge = max(width, height)
    guard longEdge > maxEdge else { return PixelSize(width: width, height: height) }
    let scale = Double(maxEdge) / Double(longEdge)
    func scaled(_ edge: Int) -> Int {
        edge == longEdge ? maxEdge : min(max(Int((Double(edge) * scale).rounded()), 1), maxEdge)
    }
    return PixelSize(width: scaled(width), height: scaled(height))
}

/// Sizes to try, largest first: the long edge at `maxEdge`, three quarters, then half; never
/// larger than the image, and no size twice.
public func jpegSizes(width: Int, height: Int, maxEdge: Int) -> [PixelSize] {
    [maxEdge, maxEdge * smallerEdgeNumerator / smallerEdgeDenominator, maxEdge / smallestEdgeDivisor]
        .compactMap { fittedSize(width: width, height: height, maxEdge: $0) }
        .reduce(into: [PixelSize]()) { sizes, size in
            if !sizes.contains(size) { sizes.append(size) }
        }
}

/// The first JPEG within `limitBytes`, trying each of `jpegSizes` at each of `jpegQualities`;
/// nil when even the smallest and lowest does not fit.
public func firstJpegWithinLimit(
    width: Int,
    height: Int,
    maxEdge: Int,
    limitBytes: Int,
    encode: (PixelSize, Int) throws -> [UInt8]
) rethrows -> Data? {
    for size in jpegSizes(width: width, height: height, maxEdge: maxEdge) {
        for quality in jpegQualities() {
            let bytes = try encode(size, quality)
            if bytes.count <= limitBytes { return Data(bytes) }
        }
    }
    return nil
}

/// The stored text: standard base64, one line.
public func encodeJpegBase64(_ jpeg: Data) -> String {
    jpeg.base64EncodedString()
}

/// The JPEG in a stored field; nil when it is not text, empty, longer than `maxChars`, not
/// base64, or not a JPEG.
public func decodeJpegBase64(_ raw: Any?, maxChars: Int) -> Data? {
    guard let text = raw as? String, !text.isEmpty, text.utf8.count <= maxChars,
          let bytes = Data(base64Encoded: text), isJpeg(bytes)
    else { return nil }
    return bytes
}

/// JPEG SOI marker (0xFF 0xD8).
public func isJpeg(_ bytes: Data) -> Bool {
    bytes.count > 2 && bytes[bytes.startIndex] == 0xFF && bytes[bytes.startIndex + 1] == 0xD8
}
