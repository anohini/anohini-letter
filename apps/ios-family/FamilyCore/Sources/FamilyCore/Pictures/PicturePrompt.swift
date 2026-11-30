/*
 * The fixed templates for the image model (docs/experience.md section 7): the house style
 * and the calm-expression rule are the same every day, so the pictures keep one look and
 * the promises; only the checked scene fields and the number of people change. English,
 * like every prompt. Word for word the same as Android's: the house style, the calm rule
 * and the character (portrait) prompt in `shared/core` (`core/pictures/PictureTemplates.kt`,
 * also used by the Android home terminal), the scene prompt in the family app's
 * `pictures/PicturePrompt.kt` (owner, 2026-11-30: the people in the scene, from their portraits).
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

private let sceneTask = "Draw one small picture for a family's picture diary."

private let scenePortraits =
    "The attached images are the illustrated characters of the people in this picture, one image per person. "
    + "Draw each person as their character: the same face, hair and colours, in the same style."

private let sceneWithPeople = "Draw only what the scene says, with only these people and no one else."

private let sceneWithoutPeople = "Draw only what the scene says, with no people at all."

private let sceneRules =
    "No text, letters, numbers or speech bubbles. "
    + "Never a bathroom, bath, toilet, bedroom, bed, or anyone dressing. Keep it simple and gentle."

/// The light each time of day is drawn in.
private func light(_ timeOfDay: TimeOfDay) -> String {
    switch timeOfDay {
    case .morning: "morning, soft morning light"
    case .afternoon: "afternoon, warm daylight"
    case .evening: "evening, golden evening light"
    case .night: "night, a warm lamp-lit room"
    }
}

/// The prompt sent with a person's face photo to draw their portrait (their character).
public func characterPrompt() -> String {
    [characterTask, houseStyle, characterRules, calmRule].joined(separator: "\n")
}

/// The prompt for a day's picture: the templates and the checked `scene` only, for
/// `portraitCount` attached portraits (the people in it, one image each). With none, the
/// picture has no people at all. Never a name: only the count.
public func scenePrompt(_ scene: LetterScene, portraitCount: Int) -> String {
    let objects = scene.objects.isEmpty ? "none" : scene.objects.joined(separator: ", ")
    let withPeople = portraitCount > 0
    let lines = [
        "Scene (draw only this):",
        "- Place: \(scene.place)",
        "- Doing: \(scene.activity)",
        "- Objects: \(objects)",
        withPeople ? "- People: \(portraitCount), as in the attached characters" : "- People: none",
        "- Time of day: \(light(scene.timeOfDay))"
    ]
    let intro = withPeople ? [sceneTask, houseStyle, scenePortraits, calmRule] : [sceneTask, houseStyle, calmRule]
    let rules = (withPeople ? sceneWithPeople : sceneWithoutPeople) + " " + sceneRules
    return (intro + lines + [rules]).joined(separator: "\n")
}
