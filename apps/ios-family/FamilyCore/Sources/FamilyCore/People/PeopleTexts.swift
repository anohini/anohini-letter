/*
 * The words of the people screens (owner's boards 5, F1 and the person card, 2026-11-30):
 * the "People at Mom's home" section of a home's settings, Add a person, and the person card.
 * `home` is the name the family gave the home ("Mom"); `name` the person's.
 */

// MARK: The home's settings

public func peopleSectionTitle(_ home: String) -> String {
    "People at \(possessive(home)) home"
}

public let peopleSectionNote = "Ano names them in the notes and draws them in the letters."
public let addPersonLabel = "Add a person"
public let peopleLimitText = "Up to \(maxPeoplePerHome) people."

/// The sub-line of a person's row.
public func personOriginText(_ origin: PersonOrigin) -> String {
    switch origin {
    case .thisPhone: "Added by you"
    case .homeTerminal: "Added on the home terminal"
    case .family: "Added by family"
    }
}

// MARK: Add a person

public func addPersonTitle(_ home: String) -> String {
    "Add a person to \(possessive(home)) home"
}

public let personNameLabel = "Name"
public let takePhotoLabel = "Take a photo"
public let choosePersonPhotoLabel = "Choose a photo"

/// The consent line under the photo buttons (exact words).
public func addPersonConsentText(_ home: String) -> String {
    "Use a photo only with this person's OK. Sending it shares it with \(possessive(home)) terminal, and the cloud draws them from it."
}

/// The gold button: "Send and draw Ken" (only "Send and draw" until there is a name).
public func sendAndDrawLabel(_ nameInput: String) -> String {
    trimmedOrNil(nameInput).map { "Send and draw \($0)" } ?? "Send and draw"
}

public let personNameInvalidText = "Please use 1 to \(maxPersonNameLength) letters. Spaces, hyphens and apostrophes are fine."

public func personNameTakenText(_ name: String, home: String) -> String {
    "Someone at \(possessive(home)) home is already called \(name)."
}

public let personPhotoUnusableText = "Couldn't use this photo. Try another one."
public let pictureNetworkText = "Couldn't reach the cloud. Check your connection."

public func personAddFailedText(_ name: String) -> String {
    "Couldn't add \(name) now. Try again soon."
}

// MARK: The person card

public let personPhotoCaption = "Photo"
public let personPictureCaption = "Ano's picture"
public let drawAgainLabel = "Draw again"
public let personDoneLabel = "Done"
public let portraitFailedText = "Couldn't draw the picture now."
public let portraitMissingText = "No picture yet."

public func portraitDrawingText(_ name: String) -> String {
    "Ano is drawing \(name)..."
}

public func removePersonLabel(_ name: String) -> String {
    "Remove \(name)"
}

public func personCardLine(_ name: String, home: String) -> String {
    "\(possessive(home)) terminal names \(name) in the notes. Ano draws \(name) like this in \(possessive(home)) letters."
}

public func personCardNote(_ name: String, home: String) -> String {
    "Draw again sends \(possessive(name)) photo to the cloud once more. "
        + "Remove \(name) takes \(possessive(name)) photo and picture off \(possessive(home)) home, on the terminal too."
}

/// The question before a person is removed.
public func removePersonTitle(_ name: String) -> String {
    "Remove \(name)?"
}

public func removePersonBody(_ name: String, home: String) -> String {
    "\(possessive(name)) photo and picture are taken off \(possessive(home)) home, on the terminal too."
}

public func removePersonFailedText(_ name: String) -> String {
    "Couldn't remove \(name) now. Try again soon."
}
