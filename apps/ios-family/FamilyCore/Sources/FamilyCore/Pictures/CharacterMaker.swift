import Foundation

/*
 * The steps of making the character, in the "All notes" fold: consent (ticked by the
 * family for the person), one photo from the system picker, the cloud drawing, then
 * Use / Try again / Cancel. Pure transitions; a step that does not apply leaves the
 * state as it is (a late result after Cancel changes nothing). Android: `pictures/CharacterMaker.kt`.
 */

/// The character screen's line, with the name the family gave the home.
public func characterInviteText(_ name: String) -> String {
    "Ano can draw \(name)\ninto each letter."
}

/// What the family ticks for the person.
public func characterConsentText(_ name: String) -> String {
    "\(name) said yes to a picture character made from one photo."
}

/// The gold button that opens the system photo picker for the one photo.
public func choosePhotoOfLabel(_ name: String) -> String {
    "Choose a photo of \(name)"
}

/// The promise above that button.
public let characterPhotoText = "The photo is used once and not kept."

/// The picture character's row in a home's settings.
public let characterRowTitle = "In Ano's pictures"
public let noCharacterRowTitle = "Not in Ano's pictures yet"

public func characterRowNote(_ name: String) -> String {
    "Made once from one photo, with \(possessive(name)) OK"
}

public let characterNoImageText = "Couldn't draw from this photo. Try another one."
public let characterPhotoUnreadableText = "Couldn't open this photo. Try another one."
public let characterDrawFailedText = "Couldn't draw the picture now. Try again soon."
public let characterSaveFailedText = "Couldn't keep the picture. Try again soon."
public let characterRemoveFailedText = "Couldn't remove the picture. Try again soon."
public let pictureNetworkText = "Couldn't reach the cloud. Check your connection."

/// How drawing the character from one photo ended.
public enum CharacterDrawOutcome: Sendable, Equatable {
    /// The proposal, shown to the family; not stored until they choose "Use".
    case drawn(Data)
    /// The model drew nothing (it refused, or answered in words only).
    case noImage
    /// The picked photo could not be opened.
    case unreadable
    case failed(RemoteErrorKind)
}

/// How storing the confirmed character ended.
public enum CharacterSaveOutcome: Sendable, Equatable {
    case saved
    case failed(RemoteErrorKind)
}

public enum CharacterMaker: Sendable, Equatable {
    /// Not making a character. `message` says the last removal failed, if it did.
    case idle(message: String? = nil)
    /// The consent line; a photo can be picked once `agreed`. `message` tells why the last try failed.
    case asking(agreed: Bool = false, message: String? = nil)
    /// The photo went to the cloud; waiting for the drawing.
    case drawing
    /// The drawn character, shown for Use / Try again / Cancel.
    case proposed(jpeg: Data, message: String? = nil)
    /// "Use": storing the proposal.
    case saving(jpeg: Data)

    public var isOpen: Bool {
        if case .idle = self { return false }
        return true
    }

    /// A photo may be picked: consent ticked, or "Try again" on a proposal.
    public var canPick: Bool {
        switch self {
        case .asking(let agreed, _): agreed
        case .proposed: true
        default: false
        }
    }

    public func opened() -> CharacterMaker {
        if case .idle = self { return .asking() }
        return self
    }

    public func agreed(_ value: Bool) -> CharacterMaker {
        if case .asking = self { return .asking(agreed: value) }
        return self
    }

    public func photoPicked() -> CharacterMaker {
        canPick ? .drawing : self
    }

    public func drawn(_ outcome: CharacterDrawOutcome) -> CharacterMaker {
        guard self == .drawing else { return self }
        switch outcome {
        case .drawn(let jpeg): return .proposed(jpeg: jpeg)
        case .noImage: return .asking(agreed: true, message: characterNoImageText)
        case .unreadable: return .asking(agreed: true, message: characterPhotoUnreadableText)
        case .failed(let kind): return .asking(agreed: true, message: kind == .network ? pictureNetworkText : characterDrawFailedText)
        }
    }

    public func using() -> CharacterMaker {
        if case .proposed(let jpeg, _) = self { return .saving(jpeg: jpeg) }
        return self
    }

    public func saved(_ outcome: CharacterSaveOutcome) -> CharacterMaker {
        guard case .saving(let jpeg) = self else { return self }
        switch outcome {
        case .saved: return .idle()
        case .failed(let kind): return .proposed(jpeg: jpeg, message: kind == .network ? pictureNetworkText : characterSaveFailedText)
        }
    }

    public func cancelled() -> CharacterMaker {
        .idle()
    }
}
