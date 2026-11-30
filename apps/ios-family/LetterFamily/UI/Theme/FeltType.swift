import FamilyCore

/// The type of the 2026-11-29 design (the mockups' sizes and line heights, in pt), all in
/// the felt face: Bold for names, tags and buttons, Medium for reading. Scaled with the
/// user's text size like the rest (`letterFont`).
enum FeltType {
    /// "Sun, Nov 29" at the top of Home.
    static let date = LetterTextStyle(size: 20, lineHeight: 28, weight: .bold)
    /// A name patch on a card, on a detail, in the settings sheet.
    static let nameCard = LetterTextStyle(size: 16, lineHeight: 22, weight: .bold)
    static let nameDetail = LetterTextStyle(size: 18, lineHeight: 24, weight: .bold)
    static let nameSheet = LetterTextStyle(size: 20, lineHeight: 28, weight: .bold)
    /// The sun tag's time, the notice strip's line and its pill.
    static let tag = LetterTextStyle(size: 15, lineHeight: 20, weight: .bold)
    static let notice = LetterTextStyle(size: 15, lineHeight: 21.75, weight: .bold)
    /// Gold buttons and the Send button.
    static let button = LetterTextStyle(size: 17, lineHeight: 24, weight: .bold)
    static let pill = LetterTextStyle(size: 16, lineHeight: 22, weight: .bold)
    static let smallButton = LetterTextStyle(size: 14, lineHeight: 20, weight: .bold)
    /// Ano's letter on paper, and its first lines on a card.
    static let letter = LetterTextStyle(size: 17, lineHeight: 31.45)
    static let cardWords = LetterTextStyle(size: 16, lineHeight: 29.6)
    static let signature = LetterTextStyle(size: 15, lineHeight: 20, weight: .bold)
    /// "Ano's letter comes when Mom is up."
    static let waiting = LetterTextStyle(size: 15, lineHeight: 24)
    /// A section's small label ("Today", the digest's week) and quiet lines.
    static let label = LetterTextStyle(size: 13, lineHeight: 18, weight: .bold)
    static let quiet = LetterTextStyle(size: 13, lineHeight: 19)
    static let tiny = LetterTextStyle(size: 12, lineHeight: 16)
    /// Today's moments.
    static let moment = LetterTextStyle(size: 15, lineHeight: 21)
    /// The small gold "On the frame" tag on a photo square.
    static let frameTag = LetterTextStyle(size: 10, lineHeight: 14, weight: .bold)
    /// The frame now: the words and who sent them.
    static let frameWords = LetterTextStyle(size: 15, lineHeight: 22.5, weight: .bold)
    /// The weekly digest's text.
    static let digest = LetterTextStyle(size: 15, lineHeight: 27)
    /// The postmark: month over day.
    static let postMonth = LetterTextStyle(size: 11, lineHeight: 12, weight: .bold)
    static let postDay = LetterTextStyle(size: 18, lineHeight: 20, weight: .bold)
    /// Pairing: the prompt, the code digits, the name field, the quick names.
    static let prompt = LetterTextStyle(size: 18, lineHeight: 28.8, weight: .bold)
    static let code = LetterTextStyle(size: 26, lineHeight: 32, weight: .bold)
    static let nameField = LetterTextStyle(size: 18, lineHeight: 24, weight: .bold)
    static let fieldLabel = LetterTextStyle(size: 15, lineHeight: 21, weight: .bold)
    /// Words typed for the frame; a phone number.
    static let words = LetterTextStyle(size: 17, lineHeight: 27.2)
    static let field = LetterTextStyle(size: 16, lineHeight: 22)
    /// Home tiles on Send.
    static let tile = LetterTextStyle(size: 17, lineHeight: 22, weight: .bold)
    /// The consent line.
    static let consent = LetterTextStyle(size: 15, lineHeight: 24)
    /// A people screen's heading ("Add a person to Mom's home", a person's name).
    static let title = LetterTextStyle(size: 22, lineHeight: 28, weight: .bold)
    /// The small caption above a tile on the person card ("Photo", "Ano's picture").
    static let caption = LetterTextStyle(size: 12, lineHeight: 16, weight: .bold)
}
