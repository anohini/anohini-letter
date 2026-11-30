import Foundation

/*
 * The face photo of a person (`people/{id}.face`): the photo the family took or chose, with
 * the person's OK, turned upright, without EXIF, location or camera data, at most 768 px on
 * the long edge, and a base64 JPEG of at most 300,000 characters (the rules' limit). Held in
 * memory until "Send and draw"; never written to disk.
 */

/// Must match the rules: the stored base64 text is at most this long.
public let maxFaceBase64Chars = 300_000

/// The largest JPEG whose base64 still fits: 225,000 bytes.
public let maxFaceJpegBytes = maxFaceBase64Chars / 4 * 3

/// The long edge of a face photo, as the kiosk's shot (and the portrait).
public let faceEdgePx = 768

/// Resizes a face photo: upright, ``faceEdgePx`` on the long edge, JPEG within ``maxFaceJpegBytes``.
public func faceEncoder() -> ImageIOPhotoEncoder {
    ImageIOPhotoEncoder(maxEdge: faceEdgePx, limitBytes: maxFaceJpegBytes)
}

/// Reads the taken or chosen photo and resizes it for a face (in memory only); nothing is
/// written or uploaded. Never throws.
public func prepareFacePhoto(_ photo: PickedPhoto, encoder: any PhotoEncoder = faceEncoder()) async -> PhotoPreparation {
    await preparePhoto(photo, encoder: encoder)
}

/// A face that fits the rules: a JPEG whose base64 is 1 to ``maxFaceBase64Chars`` characters.
public func isStorableFace(_ jpeg: Data) -> Bool {
    isJpeg(jpeg) && base64Length(jpeg.count) <= maxFaceBase64Chars
}
