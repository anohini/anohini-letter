import Testing
@testable import KioskCore

/// The words sent with a person's photo: pinned to Android's `characterPrompt()`
/// (`shared/core`, `PictureTemplatesTest`) and the iOS family app's copy, word for word.
@Suite("Portrait prompt")
struct PortraitPromptTests {

    @Test("the character prompt is word for word Android's and the iOS family app's")
    func exact() {
        let expected = """
            Make an illustrated character of the person in the attached photo, for a family's picture diary.
            Style: a warm picture-diary drawing with a thin hand-drawn ink line and soft marker colouring, a round face with dot eyes and pink cheeks, and plenty of white paper around the drawing. The style is original to Anohini; do not imitate any living artist or any existing character.
            Draw a head-and-shoulders portrait of only one person, facing the viewer, on a plain white background. Keep a gentle likeness (hairstyle, hair colour, glasses if any, the colours they usually wear) but simplify everything into the style. If the photo shows several people, draw only the one in the middle. Nothing else from the photo: no room, no other people, no text, no logos.
            Expression: calm and content. Never show tiredness, sadness, pain, worry or any other mood, and no cues of age or health such as wrinkles drawn as detail, a stoop, a cane, a wheelchair or medicine.
            """
        #expect(characterPrompt() == expected)
    }

    @Test("the prompt has the house style and the calm rule, and asks for no room and no name")
    func parts() {
        let prompt = characterPrompt()
        #expect(prompt.contains(houseStyle))
        #expect(prompt.contains(calmRule))
        #expect(prompt.contains("no room, no other people, no text, no logos"))
        #expect(!prompt.contains("name"))
    }

    @Test("the prompt is the same every time")
    func stable() {
        #expect(characterPrompt() == characterPrompt())
    }
}
