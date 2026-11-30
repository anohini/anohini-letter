/*
 * The fixed templates for the image model (docs/experience.md section 7): the house style
 * and the calm-expression rule are the same every day, so the pictures keep one look and
 * the promises; only the checked scene fields and the number of people change. English,
 * like every prompt. Word for word the same as Android's: the house style, the calm rule
 * and the character (portrait) prompt in `shared/core` (`core/pictures/PictureTemplates.kt`,
 * also used by the Android home terminal), the scene prompt in the family app's
 * `pictures/PicturePrompt.kt` (owner, 2026-11-30: the people in the scene, from their portraits).
 * The character prompt goes after the style reference drawing and the face photo
 * (`PortraitStyle.swift`); the scene prompt never has the style reference.
 */

/// Anohini's picture-diary style, original to Anohini.
public let houseStyle =
    "Style: a simple, gentle hand-drawn illustration for a picture diary, in fine pen line and soft "
    + "transparent watercolour on cream watercolour paper. Line: one thin, even, slightly wobbly "
    + "hand-drawn pen line in dark grey-brown; never thick, bold or pure black outlines, never sketchy "
    + "or hatched. Colour: pale watercolour washes inside the lines, a little uneven and fading at the "
    + "edges, with the paper showing through, in muted, soft colours; skin is a very pale warm "
    + "peach-cream, a little deeper than the paper; hair is a soft wash of its own colour with a few darker strand lines, "
    + "and black hair becomes dark grey-brown, never filled solid black; clothes are plain or simply "
    + "patterned, in pale colours. Faces: every face is drawn the same very simple way: a round face "
    + "with a soft chin and simple C-shaped ears, two small solid dot eyes (no eye whites, irises, "
    + "eyelids or eyelashes), a tiny hooked line for the nose, a small curved line for a smile, and "
    + "round, soft pink watercolour cheeks, with no other lines or shading on the face; glasses, if "
    + "any, are thin simple frames around the dot eyes. People: a large round head on a small, simple "
    + "body. Simplicity: few lines and little detail; backgrounds only as much as the scene needs, "
    + "drawn just as lightly; no shadows; plenty of empty paper around the drawing, with no frame or "
    + "border. Paper: the whole picture is on one flat, even cream paper colour, #FBF8E7, edge to edge; "
    + "never pure white, grey or any other colour, and no vignette, border or shadow at the edges. "
    + "Never anime, manga or cartoon colouring: no flat fills, no hard shading, no digital "
    + "gradients or gloss. The style is original to Anohini; do not imitate any living artist or any "
    + "existing character."

/// Calm, content expressions only; never mood, age or health.
public let calmRule =
    "Expression: calm and content. Never show tiredness, sadness, pain, worry or any other mood, "
    + "and no cues of age or health such as wrinkles drawn as detail, a stoop, a cane, a wheelchair or medicine."

/// Sent after two images: the person's face photo first, then the style reference.
private let characterTask =
    "Turn the person in the first attached image, a photo, into an illustrated character for a "
    + "family's picture diary. The second attached image is only a style reference: two portraits of "
    + "two other people, side by side. Draw the person from the photo exactly in that style, framing "
    + "and size on the paper, with the same line, the same watercolour, the same cream paper, the same "
    + "very simple face (two dot eyes, a small smile, pink cheeks) and the same small amount of detail. "
    + "Keep the person from the photo: their hair (the same length, parting, fringe, volume and "
    + "outline, so short hair stays short and the ears show if they show in the photo), glasses and "
    + "clothes come only from the photo. Never draw the people of the style reference, and never copy "
    + "their hair, clothes or patterns."

private let characterRules =
    "Draw a head-and-shoulders portrait of only one person, facing the viewer, centred left to right "
    + "and always framed the same way on the square picture, as in the style reference: the top of the "
    + "hair about 18% down from the top edge; the chin about 58% down; the face, cheek to cheek without "
    + "the hair, about 38% of the picture's width, and the head with its hair about 50%; a short neck; "
    + "the shoulders start about 72% down and span about 48% of the width; the upper chest ends about "
    + "84% down in a soft edge, with no line across the bottom and empty paper below it. Show who they "
    + "are only through the hairstyle, hair colour, glasses if any and the colours and pattern of their "
    + "clothes; the face itself is the simple face of the style, with no detail taken from the face in "
    + "the photo. If the photo shows several people, draw only the one in the middle. Nothing else from "
    + "the photo: no room, no other people, no text, no logos; the background is the plain cream paper, "
    + "#FBF8E7, edge to edge."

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
