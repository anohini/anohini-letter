import CoreGraphics
import Foundation
import ImageIO
import UniformTypeIdentifiers

struct JPEGEncodingError: Error, LocalizedError {
    var errorDescription: String? {
        "The frame could not be encoded as JPEG."
    }
}

/// Encodes a frame as JPEG in memory. Nothing is written to disk.
func jpegData(from image: CGImage, quality: Double = 0.8) throws -> Data {
    let data = NSMutableData()
    guard let destination = CGImageDestinationCreateWithData(data, UTType.jpeg.identifier as CFString, 1, nil) else {
        throw JPEGEncodingError()
    }
    let properties = [kCGImageDestinationLossyCompressionQuality: quality] as CFDictionary
    CGImageDestinationAddImage(destination, image, properties)
    guard CGImageDestinationFinalize(destination) else { throw JPEGEncodingError() }
    return data as Data
}
