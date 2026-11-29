import Foundation

/// A coarse posture from a body pose, for the change check without on-device AI.
public enum Posture: String, Sendable, Comparable {
    case sitting
    case standing
    case lying

    public static func < (lhs: Posture, rhs: Posture) -> Bool {
        lhs.rawValue < rhs.rawValue
    }
}

/// A body joint position in pixels (or any scale that is the same on both axes), y up.
public struct JointPoint: Equatable, Sendable {
    public let x: Double
    public let y: Double

    public init(x: Double, y: Double) {
        self.x = x
        self.y = y
    }
}

/// Sitting, standing or lying from the centres of the shoulders, hips and knees; nil when
/// it cannot be told (a joint is missing, e.g. legs hidden behind a table).
/// - Lying: the torso (hips to shoulders) is closer to horizontal than vertical.
/// - Sitting: upright torso, thighs (hips to knees) closer to horizontal.
/// - Standing: upright torso, thighs closer to vertical.
public func classifyPosture(shoulders: JointPoint?, hips: JointPoint?, knees: JointPoint?) -> Posture? {
    guard let shoulders, let hips else { return nil }
    if abs(shoulders.x - hips.x) > abs(shoulders.y - hips.y) { return .lying }
    guard let knees else { return nil }
    return abs(knees.y - hips.y) < abs(knees.x - hips.x) ? .sitting : .standing
}

/// What the change check keeps of a frame besides its feature print: the number of people
/// and the posture of each body found (nil where it could not be told). Never the picture.
public struct SceneSignature: Equatable, Sendable {
    public let peopleCount: Int
    public let postures: [Posture?]

    public init(peopleCount: Int, postures: [Posture?]) {
        self.peopleCount = peopleCount
        self.postures = postures
    }

    /// The postures as a sorted list, or nil unless every body's posture is known.
    var knownPostures: [Posture]? {
        let known = postures.compactMap { $0 }
        return known.count == postures.count ? known.sorted() : nil
    }
}

/// Feature print distance at or above which the room counts as changed. A starting value
/// for Vision's revision 2 feature prints, from the sample room on a Mac (2026-11-29): same
/// frame 0.000, shifted 5% 0.222, mirrored 0.183, half as bright 0.446, the person covered
/// 0.875. To be calibrated on the phone from the logged distances.
public let defaultSceneDistanceThreshold: Float = 0.5

/// The result of comparing a frame with the frame of the last sent caption.
public enum SceneComparison: Equatable, Sendable {
    /// Nothing was sent yet in this mode.
    case firstFrame
    /// The scene changed: send. The text says why (for the log and debug line).
    case changed(String)
    /// The same scene: do not send.
    case unchanged(String)
    /// The frame could not be analyzed: send anyway (fail-open, as the text check).
    case unavailable(String)

    public var outcome: SendOutcome {
        switch self {
        case .firstFrame: .first
        case .changed: .new
        case .unchanged: .same
        case .unavailable: .checkFailed
        }
    }

    public var detail: String {
        switch self {
        case .firstFrame: "first frame"
        case .changed(let detail), .unchanged(let detail), .unavailable(let detail): detail
        }
    }
}

/// NEW when the number of people changed, when every posture is known on both sides and
/// they differ, or when the feature print distance reaches the threshold; otherwise SAME.
/// Without a distance (no print), the check is unavailable unless people or postures
/// already tell a change.
public func compareScenes(
    previous: SceneSignature,
    current: SceneSignature,
    distance: Float?,
    threshold: Float = defaultSceneDistanceThreshold
) -> SceneComparison {
    if previous.peopleCount != current.peopleCount {
        return .changed("people \(previous.peopleCount) -> \(current.peopleCount)")
    }
    if let before = previous.knownPostures, let after = current.knownPostures, before != after {
        return .changed("posture \(postureText(before)) -> \(postureText(after))")
    }
    guard let distance else { return .unavailable("no feature print") }
    let text = "distance \(threeDecimals(distance)) (threshold \(threeDecimals(threshold)))"
    return distance >= threshold ? .changed(text) : .unchanged(text)
}

private func threeDecimals(_ value: Float) -> String {
    String(format: "%.3f", locale: Locale(identifier: "en_US_POSIX"), Double(value))
}

private func postureText(_ postures: [Posture]) -> String {
    postures.isEmpty ? "none" : postures.map(\.rawValue).joined(separator: "+")
}
