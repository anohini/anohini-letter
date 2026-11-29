/// Long edge of a photo sent to the home frame (Android `MAX_PHOTO_EDGE_PX`).
public let maxPhotoEdgePx = 1280

/// 700 KB. Must match the `jpeg.size()` limit in `firebase/firestore.rules`.
public let maxPhotoBytes = 700 * 1024

public let startJpegQuality = 85
public let minJpegQuality = 45
public let jpegQualityStep = 10

public struct PixelSize: Equatable, Sendable {
    public let width: Int
    public let height: Int

    public init(width: Int, height: Int) {
        self.width = width
        self.height = height
    }

    public var longEdge: Int { max(width, height) }
}

/// Scales `width` x `height` down so the long edge is at most `maxEdge`; never up. Nil for
/// a non-positive size.
public func targetSize(width: Int, height: Int, maxEdge: Int = maxPhotoEdgePx) -> PixelSize? {
    guard width > 0, height > 0 else { return nil }
    let longEdge = max(width, height)
    guard longEdge > maxEdge else { return PixelSize(width: width, height: height) }
    let scale = Double(maxEdge) / Double(longEdge)
    func scaled(_ edge: Int) -> Int {
        edge == longEdge ? maxEdge : min(max(Int((Double(edge) * scale).rounded()), 1), maxEdge)
    }
    return PixelSize(width: scaled(width), height: scaled(height))
}

/// JPEG qualities to try, best first: 85, 75, ... down to `floor`.
public func qualityLadder(start: Int = startJpegQuality, floor: Int = minJpegQuality, step: Int = jpegQualityStep) -> [Int] {
    Array(stride(from: start, through: floor, by: -step))
}

/// A JPEG that fits the byte limit, and the quality that produced it.
public struct JpegFit: Equatable, Sendable {
    public let bytes: [UInt8]
    public let quality: Int
}

/// Encodes at each quality in order and returns the first result within `limitBytes`;
/// lower qualities are not tried once one fits. Nil if none fits.
public func firstJpegWithinLimit(
    _ qualities: [Int],
    limitBytes: Int = maxPhotoBytes,
    encode: (Int) throws -> [UInt8]
) rethrows -> JpegFit? {
    for quality in qualities {
        let bytes = try encode(quality)
        if bytes.count <= limitBytes { return JpegFit(bytes: bytes, quality: quality) }
    }
    return nil
}
