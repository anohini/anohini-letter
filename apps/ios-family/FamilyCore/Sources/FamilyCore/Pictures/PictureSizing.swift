import Foundation

/*
 * Fitting a drawn picture into one Firestore field: a base64 JPEG of at most
 * `maxPictureBase64Chars` characters (the `image.size()` limit in the rules for
 * `portraits/{personId}` and `illustrations/{day}`). Android: `pictures/PictureSizing.kt`.
 */

/// Must match the rules: the stored base64 text is at most this long.
public let maxPictureBase64Chars = 900_000

/// The largest JPEG whose base64 still fits: 675,000 bytes.
public let maxPictureJpegBytes = maxPictureBase64Chars / 4 * 3

/// A portrait is shown small and sent with every daily picture it is in: kept modest.
public let portraitEdgePx = 768

/// A day's picture is shown across the letter and full screen.
public let sceneEdgePx = 1024

/// Each smaller try shrinks the long edge to these shares of the first.
private let smallerEdgeNumerator = 3
private let smallerEdgeDenominator = 4
private let smallestEdgeDivisor = 2

/// Base64 characters for `byteCount` bytes: four per three, padded.
public func base64Length(_ byteCount: Int) -> Int {
    4 * ((byteCount + 2) / 3)
}

/// Sizes to try, largest first: the long edge at `maxEdge`, three quarters, then half; never larger than the image.
public func pictureSizes(width: Int, height: Int, maxEdge: Int) -> [PixelSize] {
    [maxEdge, maxEdge * smallerEdgeNumerator / smallerEdgeDenominator, maxEdge / smallestEdgeDivisor]
        .filter { $0 > 0 }
        .compactMap { targetSize(width: width, height: height, maxEdge: $0) }
        .reduce(into: [PixelSize]()) { sizes, size in
            if !sizes.contains(size) { sizes.append(size) }
        }
}

/// The first JPEG within `limitBytes`, trying each of ``pictureSizes(width:height:maxEdge:)`` at each
/// quality of the usual ladder (85 down to 45); nil when even the smallest and lowest does not fit.
public func fitPictureJpeg(
    width: Int,
    height: Int,
    maxEdge: Int,
    limitBytes: Int = maxPictureJpegBytes,
    encode: (PixelSize, Int) throws -> [UInt8]
) rethrows -> Data? {
    for size in pictureSizes(width: width, height: height, maxEdge: maxEdge) {
        if let fit = try firstJpegWithinLimit(qualityLadder(), limitBytes: limitBytes, encode: { try encode(size, $0) }) {
            return Data(fit.bytes)
        }
    }
    return nil
}

/// The stored text: standard base64, one line.
public func encodePictureBase64(_ jpeg: Data) -> String {
    jpeg.base64EncodedString()
}

/// The JPEG in a stored field; nil when it is not text, longer than `maxChars`, not base64,
/// or not a JPEG.
public func decodePictureBase64(_ raw: Any?, maxChars: Int = maxPictureBase64Chars) -> Data? {
    guard let text = raw as? String, !text.isEmpty, text.utf8.count <= maxChars,
          let bytes = Data(base64Encoded: text), isJpeg(bytes)
    else { return nil }
    return bytes
}

/// JPEG SOI marker (0xFF 0xD8): the stored text must decode to a JPEG.
public func isJpeg(_ bytes: Data) -> Bool {
    bytes.count > 2 && bytes[bytes.startIndex] == 0xFF && bytes[bytes.startIndex + 1] == 0xD8
}
