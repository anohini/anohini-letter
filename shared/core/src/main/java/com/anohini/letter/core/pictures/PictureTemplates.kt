package com.anohini.letter.core.pictures

/*
 * The fixed templates for the image model (docs/experience.md section 7), shared by the
 * home terminal and the family app so both send the same words: the house style and the
 * calm-expression rule are the same every day, so the pictures keep one look and the
 * promises. The character prompt goes with the fixed style-reference sheet (first: two
 * portraits of two other people side by side, so no single hairstyle is copied; bundled as
 * `res/raw/portrait_style_reference.jpg` in this module) and the one photo (second), once,
 * to make the person's picture character. English, like every prompt. The iOS family app
 * keeps a word-for-word copy (its PicturePromptTests pin the same text).
 */

/** Anohini's picture-diary style, original to Anohini. */
const val HOUSE_STYLE =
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
        "existing character."

/** Calm, content expressions only; never mood, age or health. */
const val CALM_RULE =
    "Expression: calm and content. Never show tiredness, sadness, pain, worry or any other mood, " +
        "and no cues of age or health such as wrinkles drawn as detail, a stoop, a cane, a wheelchair or medicine."

private const val CHARACTER_TASK =
    "Turn the person in the first attached image, a photo, into an illustrated character for a " +
        "family's picture diary. The second attached image is only a style reference: two portraits of " +
        "two other people, side by side. Draw the person from the photo exactly in that style, framing " +
        "and size on the paper, with the same line, the same watercolour, the same cream paper, the same " +
        "very simple face (two dot eyes, a small smile, pink cheeks) and the same small amount of detail. " +
        "Keep the person from the photo: their hair (the same length, parting, fringe, volume and " +
        "outline, so short hair stays short and the ears show if they show in the photo), glasses and " +
        "clothes come only from the photo. Never draw the people of the style reference, and never copy " +
        "their hair, clothes or patterns."

private const val CHARACTER_RULES =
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
        "#FBF8E7, edge to edge."

/** The prompt sent after the style reference and the one photo, once, to make the character. */
fun characterPrompt(): String =
    listOf(CHARACTER_TASK, HOUSE_STYLE, CHARACTER_RULES, CALM_RULE).joinToString("\n")
