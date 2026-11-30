import Foundation

/// The "Add a person" shot as the app made it: the face photo (an upright JPEG with one
/// face, head and shoulders, no metadata), or why there is none. The camera frame itself is
/// never kept.
public enum FaceShot: Equatable, Sendable {
    case photo(Data)
    /// No camera frame came in time.
    case noFrame
    case noFace
    case manyFaces
    /// The frame could not be made into a JPEG.
    case unusable
}

/// Why "Take photo" added nobody, with the calm sentence shown under the buttons (Android's
/// `RegistrationOutcome` words).
public enum AddPersonProblem: Equatable, Sendable {
    case invalidName
    case full
    case noFrame
    case noFace
    case manyFaces
    /// Not paired yet: there is no home to keep the person in, so nothing was taken or sent.
    case notPaired
    /// The photo could not be made or stored.
    case failed

    public var message: String {
        switch self {
        case .invalidName: "Please use 1 to \(maxPersonNameLength) letters. Spaces, hyphens and apostrophes are fine."
        case .full: "Up to \(maxPeople) people can be remembered. Please forget one first."
        case .noFrame: "The camera is not ready yet. Please try again in a moment."
        case .noFace: "No face was found. Please face the camera in good light and try again."
        case .manyFaces: "More than one face was found. Please make sure only one person is in view."
        case .notPaired: "This terminal is not paired yet. Please pair a family phone first."
        case .failed: "The photo could not be saved. Please try again."
        }
    }

    /// The problem a shot without a photo is; nil for a photo.
    public init?(_ shot: FaceShot) {
        switch shot {
        case .photo: return nil
        case .noFrame: self = .noFrame
        case .noFace: self = .noFace
        case .manyFaces: self = .manyFaces
        case .unusable: self = .failed
        }
    }
}

/// "Add a person" while it is open: `busy` from "Take photo" until the person is stored,
/// the last `problem` until the next try, and the person just `added` (their ID), which
/// turns the dialog to their person card. Immutable.
public struct AddPersonState: Equatable, Sendable {
    public let busy: Bool
    public let problem: AddPersonProblem?
    public let added: String?

    public init(busy: Bool = false, problem: AddPersonProblem? = nil, added: String? = nil) {
        self.busy = busy
        self.problem = problem
        self.added = added
    }

    public static let idle = AddPersonState()

    /// "Take photo" works once a name is typed and nothing is running.
    public func canTakePhoto(name: String) -> Bool {
        !busy && !name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
    }

    public func started() -> AddPersonState { AddPersonState(busy: true) }

    public func failed(_ problem: AddPersonProblem) -> AddPersonState { AddPersonState(problem: problem) }

    public func succeeded(personId: String) -> AddPersonState { AddPersonState(added: personId) }
}
