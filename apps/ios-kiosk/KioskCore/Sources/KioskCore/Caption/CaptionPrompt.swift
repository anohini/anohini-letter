/*
 * The prompt for one timeline sentence. Word for word the same as Android's
 * `CAPTION_PROMPT` (apps/kiosk caption/CaptionPrompt.kt), so both kiosks write alike.
 *
 * Product rules (docs/product-spec.md section 3): never assert, never make medical or
 * safety judgments. Age words are banned explicitly because a model described a person
 * as "young" with a softer prompt; "care" was dropped after a home was called "a care
 * facility". `privacyRule` (owner, 2026-11-29) came after real captions described a
 * bathrobe, glasses and a selfie; `isOffLimitsCaption` drops a caption that breaks it anyway.
 */

private let sentenceRule =
    "Write exactly one short sentence in English about what is happening in this indoor "
    + "scene in a family home, for a family timeline. "

private let nonAssertiveRule =
    "Do not assert: use non-assertive phrasing such as \"Someone seems to be ...\". "

private let anonymousPeopleRule =
    "Refer to people only as \"someone\" or \"a person\". "

private let ageWords = "young, old, elderly, child, or kid"

/// Doing and the room only: never appearance, private scenes, or the camera.
let privacyRule =
    "Describe only what people seem to be doing and the room. "
    + "Never describe clothing, what anyone is wearing, appearance, body, hair, glasses, or accessories. "
    + "Never mention bathing, showering, dressing or undressing, a towel, nightwear, bathrobes, "
    + "the toilet, the bathroom, the bed, or the bedroom. "
    + "Never mention the camera, taking photos or selfies, or anyone looking into the camera; "
    + "if someone is very close, say they seem to be nearby. "

private let safetyHomeEmptyRoomRules =
    "Never make medical, health, or safety judgments. "
    + "The place is a home: never call it a hospital, clinic, or care facility, "
    + "and never mention medical equipment. "
    + "If nobody is visible, briefly say what the room seems like."

/// The standard prompt: nobody is named.
public let captionPrompt =
    sentenceRule
    + nonAssertiveRule
    + anonymousPeopleRule
    + "Never mention names, ages, or age words such as \(ageWords). "
    + privacyRule
    + safetyHomeEmptyRoomRules
