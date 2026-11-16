package com.anohini.letter.kiosk.caption

/**
 * Prompt for one timeline sentence.
 *
 * Product rules (docs/product-spec.md section 3): never assert, never make medical
 * or safety judgments. Age words are banned explicitly because the PREVIEW model
 * described a person as "young" on the real device with a softer prompt.
 */
internal const val CAPTION_PROMPT =
    "Write exactly one short sentence in English about what is happening in this indoor " +
        "scene, for a family care timeline. " +
        "Do not assert: use non-assertive phrasing such as \"Someone seems to be ...\". " +
        "Refer to people only as \"someone\" or \"a person\". " +
        "Never mention names, ages, or age words such as young, old, elderly, child, or kid. " +
        "Never make medical, health, or safety judgments. " +
        "If nobody is visible, briefly say what the room seems like."
