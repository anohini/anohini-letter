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
            Style: a simple, gentle hand-drawn illustration for a picture diary, in fine pen line and soft transparent watercolour on cream watercolour paper. Line: one thin, even, slightly wobbly hand-drawn pen line in dark grey-brown; never thick, bold or pure black outlines, never sketchy or hatched. Colour: pale watercolour washes inside the lines, a little uneven and fading at the edges, with the paper showing through, in muted, soft colours; skin is a very pale warm peach-cream, a little deeper than the paper; hair is a soft wash of its own colour with a few darker strand lines, and black hair becomes dark grey-brown, never filled solid black; clothes are plain or simply patterned, in pale colours. Faces: every face is drawn the same very simple way: a round face with a soft chin and simple C-shaped ears, two small solid dot eyes (no eye whites, irises, eyelids or eyelashes), a tiny hooked line for the nose, a small curved line for a smile, and round, soft pink watercolour cheeks, with no other lines or shading on the face; glasses, if any, are thin simple frames around the dot eyes. People: a large round head on a small, simple body. Simplicity: few lines and little detail; backgrounds only as much as the scene needs, drawn just as lightly; no shadows; plenty of empty paper around the drawing, with no frame or border. Paper: the whole picture is on one flat, even cream paper colour, #FBF8E7, edge to edge; never pure white, grey or any other colour, and no vignette, border or shadow at the edges. Never anime, manga or cartoon colouring: no flat fills, no hard shading, no digital gradients or gloss. The style is original to Anohini; do not imitate any living artist or any existing character.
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
            Style: a simple, gentle hand-drawn illustration for a picture diary, in fine pen line and soft transparent watercolour on cream watercolour paper. Line: one thin, even, slightly wobbly hand-drawn pen line in dark grey-brown; never thick, bold or pure black outlines, never sketchy or hatched. Colour: pale watercolour washes inside the lines, a little uneven and fading at the edges, with the paper showing through, in muted, soft colours; skin is a very pale warm peach-cream, a little deeper than the paper; hair is a soft wash of its own colour with a few darker strand lines, and black hair becomes dark grey-brown, never filled solid black; clothes are plain or simply patterned, in pale colours. Faces: every face is drawn the same very simple way: a round face with a soft chin and simple C-shaped ears, two small solid dot eyes (no eye whites, irises, eyelids or eyelashes), a tiny hooked line for the nose, a small curved line for a smile, and round, soft pink watercolour cheeks, with no other lines or shading on the face; glasses, if any, are thin simple frames around the dot eyes. People: a large round head on a small, simple body. Simplicity: few lines and little detail; backgrounds only as much as the scene needs, drawn just as lightly; no shadows; plenty of empty paper around the drawing, with no frame or border. Paper: the whole picture is on one flat, even cream paper colour, #FBF8E7, edge to edge; never pure white, grey or any other colour, and no vignette, border or shadow at the edges. Never anime, manga or cartoon colouring: no flat fills, no hard shading, no digital gradients or gloss. The style is original to Anohini; do not imitate any living artist or any existing character.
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
            Turn the person in the first attached image, a photo, into an illustrated character for a family's picture diary. The second attached image is only a style reference: two portraits of two other people, side by side. Draw the person from the photo exactly in that style, framing and size on the paper, with the same line, the same watercolour, the same cream paper, the same very simple face (two dot eyes, a small smile, pink cheeks) and the same small amount of detail. Keep the person from the photo: their hair (the same length, parting, fringe, volume and outline, so short hair stays short and the ears show if they show in the photo), glasses and clothes come only from the photo. Never draw the people of the style reference, and never copy their hair, clothes or patterns.
            Style: a simple, gentle hand-drawn illustration for a picture diary, in fine pen line and soft transparent watercolour on cream watercolour paper. Line: one thin, even, slightly wobbly hand-drawn pen line in dark grey-brown; never thick, bold or pure black outlines, never sketchy or hatched. Colour: pale watercolour washes inside the lines, a little uneven and fading at the edges, with the paper showing through, in muted, soft colours; skin is a very pale warm peach-cream, a little deeper than the paper; hair is a soft wash of its own colour with a few darker strand lines, and black hair becomes dark grey-brown, never filled solid black; clothes are plain or simply patterned, in pale colours. Faces: every face is drawn the same very simple way: a round face with a soft chin and simple C-shaped ears, two small solid dot eyes (no eye whites, irises, eyelids or eyelashes), a tiny hooked line for the nose, a small curved line for a smile, and round, soft pink watercolour cheeks, with no other lines or shading on the face; glasses, if any, are thin simple frames around the dot eyes. People: a large round head on a small, simple body. Simplicity: few lines and little detail; backgrounds only as much as the scene needs, drawn just as lightly; no shadows; plenty of empty paper around the drawing, with no frame or border. Paper: the whole picture is on one flat, even cream paper colour, #FBF8E7, edge to edge; never pure white, grey or any other colour, and no vignette, border or shadow at the edges. Never anime, manga or cartoon colouring: no flat fills, no hard shading, no digital gradients or gloss. The style is original to Anohini; do not imitate any living artist or any existing character.
            Draw a head-and-shoulders portrait of only one person, facing the viewer, centred left to right and always framed the same way on the square picture, as in the style reference: the top of the hair about 18% down from the top edge; the chin about 58% down; the face, cheek to cheek without the hair, about 38% of the picture's width, and the head with its hair about 50%; a short neck; the shoulders start about 72% down and span about 48% of the width; the upper chest ends about 84% down in a soft edge, with no line across the bottom and empty paper below it. Show who they are only through the hairstyle, hair colour, glasses if any and the colours and pattern of their clothes; the face itself is the simple face of the style, with no detail taken from the face in the photo. If the photo shows several people, draw only the one in the middle. Nothing else from the photo: no room, no other people, no text, no logos; the background is the plain cream paper, #FBF8E7, edge to edge.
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
        let phrases = [
            "fine pen line and soft transparent watercolour",
            "never thick, bold or pure black outlines",
            "never filled solid black",
            "two small solid dot eyes",
            "no other lines or shading on the face",
            "plenty of empty paper",
            "Never anime, manga or cartoon colouring",
            "do not imitate any living artist"
        ]
        for phrase in phrases {
            #expect(houseStyle.contains(phrase), "\(phrase)")
        }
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
        #expect(prompt.contains("the background is the plain cream paper, #FBF8E7, edge to edge"))
        #expect(prompt.contains("only one person"))
        #expect(prompt.contains("no detail taken from the face in the photo"))
    }

    @Test("the daily template never mentions a photo of the person")
    func noPhoto() {
        #expect(!scenePrompt(sofa, portraitCount: 2).contains("photo"))
        #expect(!scenePrompt(sofa, portraitCount: 0).contains("photo"))
    }

    @Test("the character prompt names the photo first and the style reference second")
    func characterImageOrder() {
        let prompt = characterPrompt()
        #expect(prompt.hasPrefix("Turn the person in the first attached image, a photo, into an illustrated character"))
        #expect(prompt.contains("The second attached image is only a style reference"))
        #expect(prompt.contains("two portraits of two other people, side by side"))
        #expect(prompt.contains("Keep the person from the photo: their hair"))
        #expect(prompt.contains("Never draw the people of the style reference, and never copy their hair, clothes or patterns"))
    }

    @Test("the paper is #FBF8E7 everywhere, and the old colour is gone")
    func paperColour() {
        #expect(houseStyle.contains("one flat, even cream paper colour, #FBF8E7, edge to edge"))
        #expect(!characterPrompt().contains("#F3EEE4"))
        #expect(!scenePrompt(sofa, portraitCount: 1).contains("#F3EEE4"))
    }

    @Test("the scene prompt never speaks of a style reference")
    func sceneWithoutStyleReference() {
        for count in [0, 2] {
            #expect(!scenePrompt(sofa, portraitCount: count).contains("style reference"))
        }
    }
}
