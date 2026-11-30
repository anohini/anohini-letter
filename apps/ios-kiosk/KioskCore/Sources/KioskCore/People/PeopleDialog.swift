/// The menu entry that opens the People panel.
public let peopleLabel = "People"
public let addPersonLabel = "Add a person"

/// The People panel's one line, under the list (exact owner words).
public let peopleNote = "Only with the person's OK. Shared with the family's phones. Tap a person to see them."

/// "Add a person": the short line over the Name field.
public let addPersonIntro = "Type a name, then look at the camera and tap Take photo."

/// "Add a person": the consent line under the buttons (exact owner words).
public let addPersonConsent =
    "Taking the photo means this person agrees: it is shared with the family's phones, and sent to the cloud so Ano can draw them."

/// While "Take photo" runs.
public let addPersonBusy = "Looking at the camera..."

/// The person card's captions over its two tiles.
public let personPhotoCaption = "Photo"
public let personPictureCaption = "Ano's picture"

/// The portrait tile when a drawing failed.
public let portraitFailedText = "Couldn't draw the picture now."

public let drawAgainLabel = "Draw again"
public let doneLabel = "Done"
public let cancelLabel = "Cancel"
public let takePhotoLabel = "Take photo"
public let forgetLabel = "Forget"

public func forgetPersonLabel(_ name: String) -> String { "Forget \(name)" }

public func forgetQuestion(_ name: String) -> String { "Forget \(name)?" }

public func drawingText(_ name: String) -> String { "Ano is drawing \(name)..." }

/// The person card's line. The iOS terminal has no face naming, so it says only how Ano draws them.
public func personCardLine(_ name: String) -> String { "Ano draws \(name) like this into the family's letters." }

/// The person card's small line (exact owner words).
public func personCardNote(_ name: String) -> String {
    "Draw again sends \(name)'s photo to the cloud once more. "
        + "Forget \(name) removes \(name)'s photo and picture from this home, here and on the family's phones."
}

/// The People dialogs over the room: the panel (menu "People") and its steps. Pure
/// transitions; a step that does not apply leaves the dialog as it is.
public enum PeopleDialog: Equatable, Sendable {
    /// The people as felt patches, the note and "Add a person".
    case people
    /// A name, the front camera live, Cancel and Take photo.
    case addPerson
    /// One person's card: their photo and portrait, Forget, Draw again and Done.
    case person(String)
    /// "Forget <Name>?", from the person card.
    case confirmForget(String)

    /// Where closing (Done, Cancel, a tap outside) goes: the panel's steps return to it, a
    /// cancelled "Forget?" to the person's card, the panel closes.
    public var afterClose: PeopleDialog? {
        switch self {
        case .people: nil
        case .addPerson, .person: .people
        case .confirmForget(let personId): .person(personId)
        }
    }

    /// "Take photo" stored the person: Add a person turns to their card, where the portrait draws.
    public func added(_ personId: String) -> PeopleDialog {
        self == .addPerson ? .person(personId) : self
    }

    /// The person was forgotten: back to the panel.
    public func forgotten(_ personId: String) -> PeopleDialog {
        self == .confirmForget(personId) || self == .person(personId) ? .people : self
    }

    /// The home's people now: a dialog about someone no longer there (forgotten on a family
    /// phone, for example) goes back to the panel.
    public func following(personIds: Set<String>) -> PeopleDialog {
        switch self {
        case .person(let personId), .confirmForget(let personId):
            personIds.contains(personId) ? self : .people
        case .people, .addPerson:
            self
        }
    }
}
