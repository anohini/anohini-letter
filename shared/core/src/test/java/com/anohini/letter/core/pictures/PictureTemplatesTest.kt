package com.anohini.letter.core.pictures

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The words both apps send with the style reference and the one photo; the iOS family app pins the same text. */
class PictureTemplatesTest {

    @Test
    fun `the house style is fixed and original`() {
        listOf(
            "fine pen line and soft transparent watercolour",
            "never thick, bold or pure black outlines",
            "never filled solid black",
            "two small solid dot eyes",
            "no other lines or shading on the face",
            "plenty of empty paper",
            "one flat, even cream paper colour, #FBF8E7, edge to edge",
            "Never anime, manga or cartoon colouring",
            "do not imitate any living artist"
        ).forEach { assertTrue(it, HOUSE_STYLE.contains(it)) }
    }

    @Test
    fun `the calm rule leaves out mood, age and health`() {
        assertTrue(CALM_RULE.contains("calm and content"))
        listOf("tiredness", "sadness", "age", "health").forEach { assertTrue(it, CALM_RULE.contains(it)) }
    }

    @Test
    fun `the character prompt is a calm portrait on a plain background`() {
        val prompt = characterPrompt()
        assertTrue(prompt.contains(HOUSE_STYLE))
        assertTrue(prompt.contains(CALM_RULE))
        assertTrue(prompt.contains("head-and-shoulders portrait"))
        assertTrue(prompt.contains("the background is the plain cream paper, #FBF8E7, edge to edge"))
        assertTrue(prompt.contains("only one person"))
        assertTrue(prompt.contains("no detail taken from the face in the photo"))
    }

    @Test
    fun `the character prompt names the photo first and the style reference second`() {
        val prompt = characterPrompt()
        assertTrue(prompt.startsWith("Turn the person in the first attached image, a photo, into an illustrated character"))
        assertTrue(prompt.contains("The second attached image is only a style reference: two portraits of two other people"))
        assertTrue(prompt.contains("as in the style reference"))
    }

    @Test
    fun `the hair comes only from the photo, never from the reference sheet`() {
        val prompt = characterPrompt()
        assertTrue(prompt.contains("Keep the person from the photo: their hair"))
        assertTrue(prompt.contains("so short hair stays short"))
        assertTrue(prompt.contains("Never draw the people of the style reference, and never copy their hair, clothes or patterns"))
    }

    @Test
    fun `one paper colour, the reference's, everywhere`() {
        assertFalse(HOUSE_STYLE.contains("#F3EEE4"))
        assertFalse(characterPrompt().contains("#F3EEE4"))
        assertEquals(2, Regex("#FBF8E7").findAll(characterPrompt()).count())
    }

    @Test
    fun `the character prompt never asks for the room or a name`() {
        val prompt = characterPrompt()
        assertTrue(prompt.contains("no room, no other people, no text, no logos"))
        assertFalse(prompt.contains("name"))
    }

    @Test
    fun `the character prompt is word for word the iOS family app's`() {
        val expected = listOf(
            "Turn the person in the first attached image, a photo, into an illustrated character for a " +
                "family's picture diary. The second attached image is only a style reference: two portraits of " +
                "two other people, side by side. Draw the person from the photo exactly in that style, framing " +
                "and size on the paper, with the same line, the same watercolour, the same cream paper, the same " +
                "very simple face (two dot eyes, a small smile, pink cheeks) and the same small amount of detail. " +
                "Keep the person from the photo: their hair (the same length, parting, fringe, volume and " +
                "outline, so short hair stays short and the ears show if they show in the photo), glasses and " +
                "clothes come only from the photo. Never draw the people of the style reference, and never copy " +
                "their hair, clothes or patterns.",
            "Style: a simple, gentle hand-drawn illustration for a picture diary, in fine pen line and soft " +
                "transparent watercolour on cream watercolour paper. Line: one thin, even, slightly wobbly " +
                "hand-drawn pen line in dark grey-brown; never thick, bold or pure black outlines, never sketchy " +
                "or hatched. Colour: pale watercolour washes inside the lines, a little uneven and fading at the " +
                "edges, with the paper showing through, in muted, soft colours; skin is a very pale warm " +
                "peach-cream, a little deeper than the paper; hair is a soft wash of its own colour with a few darker strand lines, " +
                "and black hair becomes dark grey-brown, never filled solid black; clothes are plain or simply " +
                "patterned, in pale colours. Faces: every face is drawn the same very simple way: a round face " +
                "with a soft chin and simple C-shaped ears, two small solid dot eyes (no eye whites, irises, " +
                "eyelids or eyelashes), a tiny hooked line for the nose, a small curved line for a smile, and " +
                "round, soft pink watercolour cheeks, with no other lines or shading on the face; glasses, if " +
                "any, are thin simple frames around the dot eyes. People: a large round head on a small, simple " +
                "body. Simplicity: few lines and little detail; backgrounds only as much as the scene needs, " +
                "drawn just as lightly; no shadows; plenty of empty paper around the drawing, with no frame or " +
                "border. Paper: the whole picture is on one flat, even cream paper colour, #FBF8E7, edge to edge; " +
                "never pure white, grey or any other colour, and no vignette, border or shadow at the edges. " +
                "Never anime, manga or cartoon colouring: no flat fills, no hard shading, no digital " +
                "gradients or gloss. The style is original to Anohini; do not imitate any living artist or any " +
                "existing character.",
            "Draw a head-and-shoulders portrait of only one person, facing the viewer, centred left to right " +
                "and always framed the same way on the square picture, as in the style reference: the top of the " +
                "hair about 18% down from the top edge; the chin about 58% down; the face, cheek to cheek without " +
                "the hair, about 38% of the picture's width, and the head with its hair about 50%; a short neck; " +
                "the shoulders start about 72% down and span about 48% of the width; the upper chest ends about " +
                "84% down in a soft edge, with no line across the bottom and empty paper below it. Show who they " +
                "are only through the hairstyle, hair colour, glasses if any and the colours and pattern of their " +
                "clothes; the face itself is the simple face of the style, with no detail taken from the face in " +
                "the photo. If the photo shows several people, draw only the one in the middle. Nothing else from " +
                "the photo: no room, no other people, no text, no logos; the background is the plain cream paper, " +
                "#FBF8E7, edge to edge.",
            "Expression: calm and content. Never show tiredness, sadness, pain, worry or any other mood, " +
                "and no cues of age or health such as wrinkles drawn as detail, a stoop, a cane, a wheelchair or medicine."
        ).joinToString("\n")
        assertEquals(expected, characterPrompt())
    }

    @Test
    fun `the character prompt is the same every time`() {
        assertEquals(characterPrompt(), characterPrompt())
    }
}
