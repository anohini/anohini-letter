import FamilyCore
import SwiftUI
import UIKit

/// The photos screen's squares, decoded small off the main thread and kept in a bounded cache
/// of their own (by home, photo and size), so scrolling back shows them at once and the
/// large photos' cache (`DecodedImages`) is left alone.
@MainActor
enum PhotoThumbnails {
    private static let cache: NSCache<NSString, UIImage> = {
        let cache = NSCache<NSString, UIImage>()
        cache.countLimit = 150
        cache.totalCostLimit = 48 * 1024 * 1024
        return cache
    }()

    private static func key(householdId: String, photoId: String, maxPixel: Int) -> NSString {
        "\(householdId)/\(photoId)@\(maxPixel)" as NSString
    }

    /// The square already decoded, if it is still kept.
    static func cached(householdId: String, photoId: String, maxPixel: Int) -> UIImage? {
        cache.object(forKey: key(householdId: householdId, photoId: photoId, maxPixel: maxPixel))
    }

    /// `data` decoded at most `maxPixel` on the long edge (off the main thread), then kept.
    static func image(householdId: String, photoId: String, data: Data, maxPixel: Int) async -> UIImage? {
        if let kept = cached(householdId: householdId, photoId: photoId, maxPixel: maxPixel) { return kept }
        guard let image = await DecodedImages.uncached(data: data, maxPixel: maxPixel) else { return nil }
        let pixels = Int(image.size.width * image.scale) * Int(image.size.height * image.scale)
        cache.setObject(image, forKey: key(householdId: householdId, photoId: photoId, maxPixel: maxPixel), cost: pixels * 4)
        return image
    }
}

/// One photo as a square (filled and cropped), from `PhotoThumbnails`; soft silver while
/// it is being decoded or when it cannot be read.
struct PhotoThumbnail: View {
    let householdId: String
    let photo: SentPhoto
    let maxPixel: Int

    @State private var image: UIImage?

    init(householdId: String, photo: SentPhoto, maxPixel: Int) {
        self.householdId = householdId
        self.photo = photo
        self.maxPixel = maxPixel
        _image = State(initialValue: PhotoThumbnails.cached(householdId: householdId, photoId: photo.id, maxPixel: maxPixel))
    }

    var body: some View {
        Color.clear
            .aspectRatio(1, contentMode: .fit)
            .overlay {
                if let image {
                    Image(uiImage: image).resizable().scaledToFill()
                } else {
                    Palette.softSilver.opacity(0.6)
                }
            }
            .clipped()
            .task(id: "\(householdId)/\(photo.id)@\(maxPixel)") {
                guard image == nil else { return }
                image = await PhotoThumbnails.image(householdId: householdId, photoId: photo.id, data: photo.jpeg, maxPixel: maxPixel)
            }
    }
}
