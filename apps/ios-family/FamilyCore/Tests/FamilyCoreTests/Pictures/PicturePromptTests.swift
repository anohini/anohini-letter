import Testing
@testable import FamilyCore

/// The same cases as Android's `PicturePromptTest` (family app) and `PictureTemplatesTest`
/// (shared/core), plus the exact text of the spec (people-spec, 2026-11-30) in both cases.
@Suite("Picture prompts")
struct PicturePromptTests {

    private let sofa = LetterScene(place: "living room sofa", activity: "resting with tea", objects: ["cup", "cushion"], timeOfDay: .afternoon)

    @Test("the scene prompt is the house style, the calm rule and the scene")
    func scenePromptParts() {
        let prompt = scenePrompt(sofa, portraitCount: 1)
        #expect(prompt.contains(houseStyle))
        #expect(prompt.contains(calmRule))
        #expect(prompt.contains("- Place: living room sofa\n"))
        #expect(prompt.contains("- Doing: resting with tea\n"))
        #expect(prompt.contains("- Objects: cup, cushion\n"))
        #expect(prompt.contains("- Time of day: afternoon, warm daylight"))
    }

    @Test("with portraits, the scene prompt is word for word the spec's (and Android's)")
    func sceneWithPeopleExact() {
        let expected = """
            Draw one small picture for a family's picture diary.
            Style: a warm picture-diary drawing with a thin hand-drawn ink line and soft marker colouring, a round face with dot eyes and pink cheeks, and plenty of white paper around the drawing. The style is original to Anohini; do not imitate any living artist or any existing character.
            The attached images are the illustrated characters of the people in this picture, one image per person. Draw each person as their character: the same face, hair and colours, in the same style.
            Expression: calm and content. Never show tiredness, sadness, pain, worry or any other mood, and no cues of age or health such as wrinkles drawn as detail, a stoop, a cane, a wheelchair or medicine.
            Scene (draw only this):
            - Place: living room sofa
            - Doing: resting with tea
            - Objects: cup, cushion
            - People: 2, as in the attached characters
            - Time of day: afternoon, warm daylight
            Draw only what the scene says, with only these people and no one else. No text, letters, numbers or speech bubbles. Never a bathroom, bath, toilet, bedroom, bed, or anyone dressing. Keep it simple and gentle.
            """
        #expect(scenePrompt(sofa, portraitCount: 2) == expected)
    }

    @Test("without portraits, the scene prompt is word for word the spec's: no people at all")
    func sceneWithoutPeopleExact() {
        let expected = """
            Draw one small picture for a family's picture diary.
            Style: a warm picture-diary drawing with a thin hand-drawn ink line and soft marker colouring, a round face with dot eyes and pink cheeks, and plenty of white paper around the drawing. The style is original to Anohini; do not imitate any living artist or any existing character.
            Expression: calm and content. Never show tiredness, sadness, pain, worry or any other mood, and no cues of age or health such as wrinkles drawn as detail, a stoop, a cane, a wheelchair or medicine.
            Scene (draw only this):
            - Place: living room sofa
            - Doing: resting with tea
            - Objects: none
            - People: none
            - Time of day: afternoon, warm daylight
            Draw only what the scene says, with no people at all. No text, letters, numbers or speech bubbles. Never a bathroom, bath, toilet, bedroom, bed, or anyone dressing. Keep it simple and gentle.
            """
        #expect(scenePrompt(sofa.copy(objects: []), portraitCount: 0) == expected)
    }

    @Test("one portrait is one person")
    func onePerson() {
        #expect(scenePrompt(sofa, portraitCount: 1).contains("\n- People: 1, as in the attached characters\n"))
    }

    @Test("the names in the scene never reach the prompt")
    func noNames() {
        let named = sofa.copy(people: ["Ken", "Hana"])
        #expect(scenePrompt(named, portraitCount: 2) == scenePrompt(sofa, portraitCount: 2))
        #expect(!scenePrompt(named, portraitCount: 2).contains("Ken"))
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

    @Test("only a prompt with portraits speaks of attached images")
    func attachedOnlyWithPortraits() {
        #expect(scenePrompt(sofa, portraitCount: 1).contains("The attached images are the illustrated characters"))
        #expect(!scenePrompt(sofa, portraitCount: 0).contains("attached"))
    }

    @Test("a scene without objects says so")
    func noObjects() {
        #expect(scenePrompt(sofa.copy(objects: []), portraitCount: 1).contains("- Objects: none\n"))
    }

    @Test("each time of day has its own light")
    func lights() {
        let prompts = Set(TimeOfDay.allCases.map { scenePrompt(sofa.copy(timeOfDay: $0), portraitCount: 1) })
        #expect(prompts.count == TimeOfDay.allCases.count)
        #expect(scenePrompt(sofa.copy(timeOfDay: .night), portraitCount: 0).contains("- Time of day: night, a warm lamp-lit room"))
        #expect(scenePrompt(sofa.copy(timeOfDay: .morning), portraitCount: 1).contains("- Time of day: morning, soft morning light"))
        #expect(scenePrompt(sofa.copy(timeOfDay: .evening), portraitCount: 1).contains("- Time of day: evening, golden evening light"))
    }

    @Test("the same scene always gives the same prompt")
    func deterministic() {
        #expect(scenePrompt(sofa, portraitCount: 1) == scenePrompt(sofa.copy(), portraitCount: 1))
    }

    @Test("the scene prompt keeps the promises, with people or without")
    func promises() {
        for count in [0, 1, 3] {
            let prompt = scenePrompt(sofa, portraitCount: count)
            #expect(prompt.contains("bathroom"))
            #expect(prompt.contains("No text"))
        }
        #expect(scenePrompt(sofa, portraitCount: 2).contains("only these people and no one else"))
        #expect(scenePrompt(sofa, portraitCount: 0).contains("with no people at all"))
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
        #expect(!scenePrompt(sofa, portraitCount: 2).contains("photo"))
        #expect(!scenePrompt(sofa, portraitCount: 0).contains("photo"))
    }
}
