import UIKit

/// Pictures bundled from shared/designsystem (`LetterFamily/Resources/Android/`, filled by
/// `scripts/sync-android-assets.sh` from `res/drawable-nodpi`): the felt textures and the
/// embroidered route patches. Decoded once, kept.
@MainActor
enum AndroidAsset {
    private static var images: [String: UIImage] = [:]
    private static var reportedMissing: Set<String> = []

    /// The picture `name` (`.webp`, else `.png`), or nil when it is not in the bundle.
    static func image(_ name: String) -> UIImage? {
        if let cached = images[name] { return cached }
        let url = Bundle.main.url(forResource: name, withExtension: "webp")
            ?? Bundle.main.url(forResource: name, withExtension: "png")
        guard let url, let image = UIImage(contentsOfFile: url.path) else {
            reportMissing(name)
            return nil
        }
        images[name] = image
        return image
    }

    private static func reportMissing(_ name: String) {
        guard !reportedMissing.contains(name) else { return }
        reportedMissing.insert(name)
        FamilyLog.app.warning("Missing bundled picture \(name); run scripts/sync-android-assets.sh")
    }
}
