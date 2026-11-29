/// Where a note or a letter was written: on the home terminal (gold) or in the cloud (silver).
/// The wire values are the Firestore `source` strings.
public enum CaptionSource: String, Equatable, Hashable, Sendable, CaseIterable {
    case onDevice = "ON_DEVICE"
    case inCloud = "IN_CLOUD"

    /// Only an explicit "ON_DEVICE" is disclosed as on-device. Anything else, including a
    /// missing or unknown value, is disclosed as cloud (Android `captionSourceOf`).
    public init(wire: Any?) {
        self = (wire as? String) == CaptionSource.onDevice.rawValue ? .onDevice : .inCloud
    }

    /// The embroidered route patch in the bundle (Android's drawable-nodpi).
    public var patchImageName: String {
        switch self {
        case .onDevice: "patch_word_on_device"
        case .inCloud: "patch_word_on_cloud"
        }
    }

    /// What VoiceOver says for a route patch or dot in the family app (the family's phone is
    /// not "this device").
    public var spokenRoute: String {
        switch self {
        case .onDevice: "Written on the home terminal"
        case .inCloud: "Written in the cloud"
        }
    }

    /// The route's thread: Warm Gold on the device; Soft Silver a quarter towards Deep Indigo
    /// in the cloud, so it shows on ivory felt.
    public var threadColor: BrandColor {
        switch self {
        case .onDevice: AnohiniColors.warmGold
        case .inCloud: AnohiniColors.softSilver.mixed(towards: AnohiniColors.deepIndigo, fraction: silverThreadDepth)
        }
    }
}

/// Canvas of the route patch images (source pixels, as delivered); both share one scale.
public let patchSourceWidth = 640.0
public let patchSourceHeight = 220.0

/// The route patch on a letter or the digest (pt): about 190 px wide on a Pixel.
public let notePatchWidth = 72.0

/// The patch's drop shadow is 3 pt at 104 pt wide and scales with its width.
public func routePatchElevation(width: Double) -> Double {
    3 * width / 104
}
