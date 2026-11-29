package com.anohini.letter.kiosk.caption

/*
 * Captions never describe clothing, appearance or private scenes (docs/decisions.md,
 * owner 2026-11-29). The prompt asks for it ([PRIVACY_RULE]); this is the net after the
 * model: an aside about clothing or appearance is removed when the rest still reads as a
 * sentence, and a caption that still has an off-limits word is dropped by the engine.
 * Ported word for word to iOS (apps/ios-kiosk KioskCore Caption/CaptionPrivacy.swift).
 */

private val IGNORE_CASE = setOf(RegexOption.IGNORE_CASE)

/** A private scene, or the camera: an aside with one of these is never removed. */
private const val PRIVATE_SCENE_WORDS =
    "baths?|bathe[ds]?|bathing|bathtubs?|bathrooms?|showers?|showered|showering|towels?|toilets?|" +
        "beds?|bedside|bedrooms?|undress(?:es|ed|ing)?|dressing|(?:get|gets|getting|got) dressed|" +
        "naked|nude|underwear|lingerie|selfies?|cameras?"

/** Clothing that tells of a private scene; "wearing" left after the cleanup is clothing too. */
private const val PRIVATE_CLOTHING_WORDS =
    "robes?|robed|bathrobes?|pajamas?|pyjamas?|nightgowns?|nightwear|nightclothes|nightdress(?:es)?|wearing"

/** What an aside about appearance is about: clothing, accessories, hair. */
private const val APPEARANCE_WORDS =
    "robes?|bathrobes?|gowns?|pajamas?|pyjamas?|nightgowns?|nightwear|nightclothes|nightdress(?:es)?|" +
        "loungewear|clothes|clothing|outfits?|uniforms?|shirts?|t-shirts?|blouses?|sweaters?|sweatshirts?|" +
        "jumpers?|hoodies?|cardigans?|jackets?|coats?|dress(?:es)?|skirts?|trousers|pants|jeans|shorts|" +
        "leggings|socks|slippers|shoes|hats?|caps?|beanies?|scarf|scarves|aprons?|vests?|glasses|eyeglasses|" +
        "spectacles|sunglasses|earrings|necklaces?|bracelets?|jewelry|jewellery|hair|hairstyle|ponytail|" +
        "beard|moustache|mustache|makeup"

private const val HEDGE =
    "(?:(?:possibly|perhaps|maybe|probably|likely|apparently|seemingly|presumably)\\s+)?"
private const val DETERMINER = "(?:(?:a|an|the|his|her|their|some)\\s+)?"
private const val MODIFIER = "(?:(?!(?:and|or|with|on|at|by|near|of|to|in|from|while|as)\\b)[a-z'-]+\\s+){0,3}"
private const val ITEM = "$DETERMINER$MODIFIER(?:$APPEARANCE_WORDS)\\b"
private const val CLAUSE_END = "[^,.!?;]*"

/** Ways an aside about appearance is removed, tried in this order. */
private val APPEARANCE_ASIDES = listOf(
    // ", wearing glasses and a striped robe" / ", dressed in a blue coat"
    "\\s*,\\s*$HEDGE(?:wearing|dressed|clad)\\b$CLAUSE_END",
    // ", possibly in a bathrobe" / ", with long grey hair"
    "\\s*,\\s*$HEDGE(?:in|with)\\s+[^,.!?;]*?\\b(?:$APPEARANCE_WORDS)\\b$CLAUSE_END",
    // " in pajamas" / " in a red shirt" / " wearing glasses", before the sentence goes on
    "\\s+$HEDGE(?:wearing|dressed in|clad in|in)\\s+$ITEM(?:\\s+(?:and|or)\\s+$ITEM)*" +
        "(?=[,.!?;]|$|\\s+(?:on|at|by|near|beside|next|while|and|seems|seem|appears|appear|is|are|in|with|from|as)\\b)"
).map { Regex(it, IGNORE_CASE) }

private val PRIVATE_SCENE = Regex("\\b(?:$PRIVATE_SCENE_WORDS)\\b", IGNORE_CASE)
private val OFF_LIMITS = Regex("\\b(?:$PRIVATE_SCENE_WORDS|$PRIVATE_CLOTHING_WORDS)\\b", IGNORE_CASE)

/** A word a sentence cannot end on: the removal cut it short ("Someone seems to be."). */
private val DANGLING_END = Regex(
    "\\b(?:be|is|are|was|were|been|being|seem|seems|seemed|appear|appears|to|a|an|the|and|or|but|of|with|" +
        "in|on|at|by|for|from|while|who|that|which|his|her|their|its|wearing)\\s*[.!?]?$",
    IGNORE_CASE
)

/**
 * [sentence] without its asides about clothing or appearance, each kind removed only when
 * the rest still reads as a sentence. An aside with a private scene word stays, so the
 * caption is dropped by [isOffLimitsCaption] instead of being trimmed.
 */
internal fun withoutAppearance(sentence: String): String =
    APPEARANCE_ASIDES.fold(sentence) { current, aside ->
        val removed = aside.replace(current) { match ->
            if (PRIVATE_SCENE.containsMatchIn(match.value)) match.value else ""
        }.trim()
        if (removed != current && readsAsSentence(removed)) removed else current
    }

/**
 * True when a caption must be dropped: it still names a private scene (bath, shower, towel,
 * dressing, toilet, bed), nightwear or a robe, what someone is wearing, a selfie or the
 * camera. Whole words, any case ("probe", "wardrobe" and "toiletries" are fine).
 */
fun isOffLimitsCaption(text: String): Boolean = OFF_LIMITS.containsMatchIn(text)

private fun readsAsSentence(text: String): Boolean =
    text.firstOrNull()?.isLetterOrDigit() == true && !DANGLING_END.containsMatchIn(text)
