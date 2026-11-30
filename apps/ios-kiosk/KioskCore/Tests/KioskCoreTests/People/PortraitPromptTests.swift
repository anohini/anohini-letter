import Testing
@testable import KioskCore

/// The words sent with a person's photo: pinned to Android's `characterPrompt()`
/// (`shared/core`, `PictureTemplatesTest`) and the iOS family app's copy, word for word.
@Suite("Portrait prompt")
struct PortraitPromptTests {

    @Test("the character prompt is word for word Android's and the iOS family app's")
    func exact() {
        let expected = """
            Turn the person in the first attached image, a photo, into an illustrated character for a family's picture diary. The second attached image is only a style reference: two portraits of two other people, side by side. Draw the person from the photo exactly in that style, framing and size on the paper, with the same line, the same watercolour, the same cream paper, the same very simple face (two dot eyes, a small smile, pink cheeks) and the same small amount of detail. Keep the person from the photo: their hair (the same length, parting, fringe, volume and outline, so short hair stays short and the ears show if they show in the photo), glasses and clothes come only from the photo. Never draw the people of the style reference, and never copy their hair, clothes or patterns.
            Style: a simple, gentle hand-drawn illustration for a picture diary, in fine pen line and soft transparent watercolour on cream watercolour paper. Line: one thin, even, slightly wobbly hand-drawn pen line in dark grey-brown; never thick, bold or pure black outlines, never sketchy or hatched. Colour: pale watercolour washes inside the lines, a little uneven and fading at the edges, with the paper showing through, in muted, soft colours; skin is a very pale warm peach-cream, a little deeper than the paper; hair is a soft wash of its own colour with a few darker strand lines, and black hair becomes dark grey-brown, never filled solid black; clothes are plain or simply patterned, in pale colours. Faces: every face is drawn the same very simple way: a round face with a soft chin and simple C-shaped ears, two small solid dot eyes (no eye whites, irises, eyelids or eyelashes), a tiny hooked line for the nose, a small curved line for a smile, and round, soft pink watercolour cheeks, with no other lines or shading on the face; glasses, if any, are thin simple frames around the dot eyes. People: a large round head on a small, simple body. Simplicity: few lines and little detail; backgrounds only as much as the scene needs, drawn just as lightly; no shadows; plenty of empty paper around the drawing, with no frame or border. Paper: the whole picture is on one flat, even cream paper colour, #FBF8E7, edge to edge; never pure white, grey or any other colour, and no vignette, border or shadow at the edges. Never anime, manga or cartoon colouring: no flat fills, no hard shading, no digital gradients or gloss. The style is original to Anohini; do not imitate any living artist or any existing character.
            Draw a head-and-shoulders portrait of only one person, facing the viewer, centred left to right and always framed the same way on the square picture, as in the style reference: the top of the hair about 18% down from the top edge; the chin about 58% down; the face, cheek to cheek without the hair, about 38% of the picture's width, and the head with its hair about 50%; a short neck; the shoulders start about 72% down and span about 48% of the width; the upper chest ends about 84% down in a soft edge, with no line across the bottom and empty paper below it. Show who they are only through the hairstyle, hair colour, glasses if any and the colours and pattern of their clothes; the face itself is the simple face of the style, with no detail taken from the face in the photo. If the photo shows several people, draw only the one in the middle. Nothing else from the photo: no room, no other people, no text, no logos; the background is the plain cream paper, #FBF8E7, edge to edge.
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
        #expect(prompt.contains("no detail taken from the face in the photo"))
        #expect(!prompt.contains("name"))
    }

    @Test("the prompt is the same every time")
    func stable() {
        #expect(characterPrompt() == characterPrompt())
    }

    @Test("the prompt names the photo first and the style reference second")
    func imageOrder() {
        let prompt = characterPrompt()
        #expect(prompt.hasPrefix("Turn the person in the first attached image, a photo, into an illustrated character"))
        #expect(prompt.contains("The second attached image is only a style reference"))
        #expect(prompt.contains("two portraits of two other people, side by side"))
        #expect(prompt.contains("Keep the person from the photo: their hair"))
        #expect(prompt.contains("Never draw the people of the style reference, and never copy their hair, clothes or patterns"))
    }

    @Test("the paper is #FBF8E7, and the old colour is gone")
    func paperColour() {
        #expect(houseStyle.contains("one flat, even cream paper colour, #FBF8E7, edge to edge"))
        #expect(characterPrompt().contains("the background is the plain cream paper, #FBF8E7, edge to edge"))
        #expect(!characterPrompt().contains("#F3EEE4"))
    }
}
