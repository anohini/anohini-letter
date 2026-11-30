import Testing
@testable import FamilyCore

/// The same cases as Android's `PicturePromptTest` (family app) and `PictureTemplatesTest`
/// (shared/core), plus the exact text.
@Suite("Picture prompts")
struct PicturePromptTests {

    private let sofa = LetterScene(place: "living room sofa", activity: "resting with tea", objects: ["cup", "cushion"], timeOfDay: .afternoon)

    @Test("the scene prompt is the house style, the calm rule and the scene")
    func scenePromptParts() {
        let prompt = scenePrompt(sofa)
        #expect(prompt.contains(houseStyle))
        #expect(prompt.contains(calmRule))
        #expect(prompt.contains("- Place: living room sofa\n"))
        #expect(prompt.contains("- Doing: resting with tea\n"))
        #expect(prompt.contains("- Objects: cup, cushion\n"))
        #expect(prompt.contains("- Time of day: afternoon, warm daylight"))
    }

    @Test("the scene prompt is word for word Android's")
    func sceneExact() {
        let expected = """
            Draw one small picture for a family's picture diary.
            Style: a warm picture-diary drawing with a thin hand-drawn ink line and soft marker colouring, a round face with dot eyes and pink cheeks, and plenty of white paper around the drawing. The style is original to Anohini; do not imitate any living artist or any existing character.
            The attached image is the illustrated character of the person in this picture. Draw the person as this same character: the same face, hair and colours, in the same style.
            Expression: calm and content. Never show tiredness, sadness, pain, worry or any other mood, and no cues of age or health such as wrinkles drawn as detail, a stoop, a cane, a wheelchair or medicine.
            Scene (draw only this):
            - Place: living room sofa
            - Doing: resting with tea
            - Objects: cup, cushion
            - Time of day: afternoon, warm daylight
            Draw only what the scene says, with only this one person and no other people. No text, letters, numbers or speech bubbles. Never a bathroom, bath, toilet, bedroom, bed, or anyone dressing. Keep it simple and gentle.
            """
        #expect(scenePrompt(sofa) == expected)
    }

    @Test("the character prompt is word for word Android's")
    func characterExact() {
        let expected = """
            Make an illustrated character of the person in the attached photo, for a family's picture diary.
            Style: a warm picture-diary drawing with a thin hand-drawn ink line and soft marker colouring, a round face with dot eyes and pink cheeks, and plenty of white paper around the drawing. The style is original to Anohini; do not imitate any living artist or any existing character.
            Draw a head-and-shoulders portrait of only one person, facing the viewer, on a plain white background. Keep a gentle likeness (hairstyle, hair colour, glasses if any, the colours they usually wear) but simplify everything into the style. If the photo shows several people, draw only the one in the middle. Nothing else from the photo: no room, no other people, no text, no logos.
            Expression: calm and content. Never show tiredness, sadness, pain, worry or any other mood, and no cues of age or health such as wrinkles drawn as detail, a stoop, a cane, a wheelchair or medicine.
            """
        #expect(characterPrompt() == expected)
    }

    @Test("the scene prompt names the attached character as the person")
    func namesCharacter() {
        #expect(scenePrompt(sofa).contains("The attached image is the illustrated character"))
    }

    @Test("a scene without objects says so")
    func noObjects() {
        #expect(scenePrompt(sofa.copy(objects: [])).contains("- Objects: none\n"))
    }

    @Test("each time of day has its own light")
    func lights() {
        let prompts = Set(TimeOfDay.allCases.map { scenePrompt(sofa.copy(timeOfDay: $0)) })
        #expect(prompts.count == TimeOfDay.allCases.count)
        #expect(scenePrompt(sofa.copy(timeOfDay: .night)).contains("- Time of day: night, a warm lamp-lit room"))
        #expect(scenePrompt(sofa.copy(timeOfDay: .morning)).contains("- Time of day: morning, soft morning light"))
        #expect(scenePrompt(sofa.copy(timeOfDay: .evening)).contains("- Time of day: evening, golden evening light"))
    }

    @Test("the same scene always gives the same prompt")
    func deterministic() {
        #expect(scenePrompt(sofa) == scenePrompt(sofa.copy()))
    }

    @Test("the scene prompt keeps the promises")
    func promises() {
        let prompt = scenePrompt(sofa)
        #expect(prompt.contains("bathroom"))
        #expect(prompt.contains("No text"))
        #expect(prompt.contains("no other people"))
    }

    @Test("the house style is fixed and original")
    func houseStyleFixed() {
        #expect(houseStyle.contains("thin hand-drawn ink line"))
        #expect(houseStyle.contains("soft marker colouring"))
        #expect(houseStyle.contains("round face with dot eyes and pink cheeks"))
        #expect(houseStyle.contains("plenty of white paper"))
        #expect(houseStyle.contains("do not imitate any living artist"))
    }

    @Test("the calm rule leaves out mood, age and health")
    func calm() {
        #expect(calmRule.contains("calm and content"))
        for word in ["tiredness", "sadness", "age", "health"] {
            #expect(calmRule.contains(word), "\(word)")
        }
    }

    @Test("the character prompt is a calm portrait on a plain background")
    func characterPortrait() {
        let prompt = characterPrompt()
        #expect(prompt.contains(houseStyle))
        #expect(prompt.contains(calmRule))
        #expect(prompt.contains("head-and-shoulders portrait"))
        #expect(prompt.contains("plain white background"))
        #expect(prompt.contains("only one person"))
    }

    @Test("the daily template never mentions a photo of the person")
    func noPhoto() {
        #expect(!scenePrompt(sofa).contains("photo"))
    }
}
