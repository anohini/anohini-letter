/*
 * The fixed words sent to the image model with a person's face photo to draw their portrait
 * (Ano's illustrated character of them; docs/experience.md section 7). Word for word the
 * same as Android's `characterPrompt()` in `shared/core` (`core/pictures/PictureTemplates.kt`,
 * used by the Android home terminal and family app) and the iOS family app's copy
 * (`FamilyCore/Pictures/PicturePrompt.swift`): every portrait of a home has one look,
 * whichever device drew it. English, like every prompt. The prompt never carries a name.
 */

/// Anohini's picture-diary style, original to Anohini.
public let houseStyle =
    "Style: a warm picture-diary drawing with a thin hand-drawn ink line and soft marker colouring, "
    + "a round face with dot eyes and pink cheeks, and plenty of white paper around the drawing. "
    + "The style is original to Anohini; do not imitate any living artist or any existing character."

/// Calm, content expressions only; never mood, age or health.
public let calmRule =
    "Expression: calm and content. Never show tiredness, sadness, pain, worry or any other mood, "
    + "and no cues of age or health such as wrinkles drawn as detail, a stoop, a cane, a wheelchair or medicine."

private let characterTask =
    "Make an illustrated character of the person in the attached photo, for a family's picture diary."

private let characterRules =
    "Draw a head-and-shoulders portrait of only one person, facing the viewer, on a plain white background. "
    + "Keep a gentle likeness (hairstyle, hair colour, glasses if any, the colours they usually wear) "
    + "but simplify everything into the style. If the photo shows several people, draw only the one in the middle. "
    + "Nothing else from the photo: no room, no other people, no text, no logos."

/// The prompt sent after the person's face photo to draw their portrait.
public func characterPrompt() -> String {
    [characterTask, houseStyle, characterRules, calmRule].joined(separator: "\n")
}
