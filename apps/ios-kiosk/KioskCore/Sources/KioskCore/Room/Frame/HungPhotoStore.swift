import Foundation

/// Remembers on the device which photo hangs on the wall (`WallFrame.hung`), so that after
/// a restart the same photo is on the wall from the start (`WallFrameRunner`). Holds the
/// photo's id only, never the photo. Main thread.
public protocol HungPhotoStore: AnyObject {
    /// The photo that hung when the app last ran, or nil.
    func load() -> String?

    /// `photoId` hangs now; nil clears it (nothing hangs).
    func save(_ photoId: String?)
}

/// Remembers the id of the photo on the wall in `UserDefaults` (port of Android's
/// `PrefsHungPhotoStore`).
public final class UserDefaultsHungPhotoStore: HungPhotoStore {
    static let key = "wallFrame.hungPhotoId"
    private let defaults: UserDefaults

    public init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
    }

    public func load() -> String? {
        guard let id = defaults.string(forKey: Self.key), !id.trimmingCharacters(in: .whitespaces).isEmpty else { return nil }
        return id
    }

    public func save(_ photoId: String?) {
        if let photoId {
            defaults.set(photoId, forKey: Self.key)
        } else {
            defaults.removeObject(forKey: Self.key)
        }
    }
}
