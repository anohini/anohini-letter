import FamilyCore
import SwiftUI
import UIKit

/// A CGImage handed from the decoding task to the main actor (immutable once made).
private struct DecodedPixels: @unchecked Sendable {
    let cgImage: CGImage
}

/// Photos decoded for showing, by ID and size; decoded off the main thread, kept a while.
@MainActor
enum DecodedImages {
    private static let cache: NSCache<NSString, UIImage> = {
        let cache = NSCache<NSString, UIImage>()
        cache.countLimit = 60
        return cache
    }()

    /// `data` decoded at most `maxPixel` on the long edge; nil when it cannot be read.
    static func image(id: String, data: Data, maxPixel: Int) async -> UIImage? {
        let key = "\(id)@\(maxPixel)" as NSString
        if let cached = cache.object(forKey: key) { return cached }
        let decoded = await Task.detached(priority: .userInitiated) {
            downsampledImage(data, maxPixel: maxPixel).map(DecodedPixels.init)
        }.value
        guard let decoded else { return nil }
        let image = UIImage(cgImage: decoded.cgImage)
        cache.setObject(image, forKey: key)
        return image
    }
}

/// A photo decoded off the main thread at `maxPixel` (points times the screen scale),
/// filling or fitting its frame; `placeholder` shows while decoding or when it cannot be read.
/// The last image stays until the next one is ready.
struct DecodedImage<Placeholder: View>: View {
    let id: String
    let data: Data
    let maxPixel: Int
    var contentMode: ContentMode = .fill
    @ViewBuilder let placeholder: Placeholder

    @State private var image: UIImage?

    var body: some View {
        ZStack {
            if let image {
                Image(uiImage: image).resizable().aspectRatio(contentMode: contentMode)
            } else {
                placeholder
            }
        }
        .task(id: "\(id)@\(maxPixel)") {
            if let decoded = await DecodedImages.image(id: id, data: data, maxPixel: maxPixel) {
                image = decoded
            }
        }
    }
}
