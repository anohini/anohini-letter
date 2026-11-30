/*
 * ImageIO writes a small Exif block (the pixel size) and an APP13 block into every JPEG it
 * makes. A person's face photo and portrait carry no metadata at all, so those segments are
 * cut out before anything is stored: only the JFIF header (APP0), a colour profile (APP2)
 * and the image itself stay.
 */

private let markerStart: UInt8 = 0xFF
private let startOfImage: UInt8 = 0xD8
private let startOfScan: UInt8 = 0xDA
private let app0: UInt8 = 0xE0
private let app2: UInt8 = 0xE2
private let app15: UInt8 = 0xEF
private let comment: UInt8 = 0xFE

/// Markers with no length field (TEM and the restart markers).
private func isStandalone(_ marker: UInt8) -> Bool {
    marker == 0x01 || (0xD0...0xD7).contains(marker)
}

/// Application segments other than JFIF and the colour profile, and comments.
private func isMetadata(_ marker: UInt8) -> Bool {
    marker == comment || ((app0...app15).contains(marker) && marker != app0 && marker != app2)
}

/// `jpeg` without its metadata segments (Exif, XMP, IPTC, comments); nil when it is not a
/// well-formed JPEG up to its first scan.
public func strippingJpegMetadata(_ jpeg: [UInt8]) -> [UInt8]? {
    guard jpeg.count > 4, jpeg[0] == markerStart, jpeg[1] == startOfImage else { return nil }
    var kept: [UInt8] = [markerStart, startOfImage]
    var index = 2
    while index + 1 < jpeg.count {
        guard jpeg[index] == markerStart else { return nil }
        let marker = jpeg[index + 1]
        if marker == markerStart {
            // Fill byte before a marker.
            index += 1
            continue
        }
        if marker == startOfScan {
            return kept + jpeg[index...]
        }
        if isStandalone(marker) {
            kept += [markerStart, marker]
            index += 2
            continue
        }
        guard index + 3 < jpeg.count else { return nil }
        let length = Int(jpeg[index + 2]) << 8 | Int(jpeg[index + 3])
        let end = index + 2 + length
        guard length >= 2, end <= jpeg.count else { return nil }
        if !isMetadata(marker) {
            kept += jpeg[index..<end]
        }
        index = end
    }
    return nil
}
