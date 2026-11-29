import Foundation

/*
 * Captions never describe clothing, appearance or private scenes (docs/decisions.md,
 * owner 2026-11-29). The prompt asks for it (`privacyRule`); this is the net after the
 * model: an aside about clothing or appearance is removed when the rest still reads as a
 * sentence, and a caption that still has an off-limits word is dropped by the engine.
 * Port of Android's caption/CaptionPrivacy.kt, word for word; `\b` uses simple word
 * boundaries there and here, so both kiosks match alike.
 */

/// A private scene, or the camera: an aside with one of these is never removed.
private let privateSceneWords =
    "baths?|bathe[ds]?|bathing|bathtubs?|bathrooms?|showers?|showered|showering|towels?|toilets?|"
    + "beds?|bedside|bedrooms?|undress(?:es|ed|ing)?|dressing|(?:get|gets|getting|got) dressed|"
    + "naked|nude|underwear|lingerie|selfies?|cameras?"

/// Clothing that tells of a private scene; "wearing" left after the cleanup is clothing too.
private let privateClothingWords =
    "robes?|robed|bathrobes?|pajamas?|pyjamas?|nightgowns?|nightwear|nightclothes|nightdress(?:es)?|wearing"

/// What an aside about appearance is about: clothing, accessories, hair.
private let appearanceWords =
    "robes?|bathrobes?|gowns?|pajamas?|pyjamas?|nightgowns?|nightwear|nightclothes|nightdress(?:es)?|"
    + "loungewear|clothes|clothing|outfits?|uniforms?|shirts?|t-shirts?|blouses?|sweaters?|sweatshirts?|"
    + "jumpers?|hoodies?|cardigans?|jackets?|coats?|dress(?:es)?|skirts?|trousers|pants|jeans|shorts|"
    + "leggings|socks|slippers|shoes|hats?|caps?|beanies?|scarf|scarves|aprons?|vests?|glasses|eyeglasses|"
    + "spectacles|sunglasses|earrings|necklaces?|bracelets?|jewelry|jewellery|hair|hairstyle|ponytail|"
    + "beard|moustache|mustache|makeup"

private let hedge = "(?:(?:possibly|perhaps|maybe|probably|likely|apparently|seemingly|presumably)\\s+)?"
private let determiner = "(?:(?:a|an|the|his|her|their|some)\\s+)?"
private let modifier = "(?:(?!(?:and|or|with|on|at|by|near|of|to|in|from|while|as)\\b)[a-z'-]+\\s+){0,3}"
private let item = "\(determiner)\(modifier)(?:\(appearanceWords))\\b"
private let clauseEnd = "[^,.!?;]*"

/// A case-insensitive regex with simple word boundaries (like Java's `\b`).
private func wordRegex(_ pattern: String) -> Regex<AnyRegexOutput> {
    // The patterns are the constants above; the tests run every one of them.
    try! Regex(pattern).ignoresCase().wordBoundaryKind(.simple)
}

/// Ways an aside about appearance is removed, tried in this order.
nonisolated(unsafe) private let appearanceAsides = [
    // ", wearing glasses and a striped robe" / ", dressed in a blue coat"
    "\\s*,\\s*\(hedge)(?:wearing|dressed|clad)\\b\(clauseEnd)",
    // ", possibly in a bathrobe" / ", with long grey hair"
    "\\s*,\\s*\(hedge)(?:in|with)\\s+[^,.!?;]*?\\b(?:\(appearanceWords))\\b\(clauseEnd)",
    // " in pajamas" / " in a red shirt" / " wearing glasses", before the sentence goes on
    "\\s+\(hedge)(?:wearing|dressed in|clad in|in)\\s+\(item)(?:\\s+(?:and|or)\\s+\(item))*"
        + "(?=[,.!?;]|$|\\s+(?:on|at|by|near|beside|next|while|and|seems|seem|appears|appear|is|are|in|with|from|as)\\b)"
].map(wordRegex)

nonisolated(unsafe) private let privateScene = wordRegex("\\b(?:\(privateSceneWords))\\b")
nonisolated(unsafe) private let offLimits = wordRegex("\\b(?:\(privateSceneWords)|\(privateClothingWords))\\b")

/// A word a sentence cannot end on: the removal cut it short ("Someone seems to be.").
nonisolated(unsafe) private let danglingEnd = wordRegex(
    "\\b(?:be|is|are|was|were|been|being|seem|seems|seemed|appear|appears|to|a|an|the|and|or|but|of|with|"
        + "in|on|at|by|for|from|while|who|that|which|his|her|their|its|wearing)\\s*[.!?]?$"
)

/// `sentence` without its asides about clothing or appearance, each kind removed only when
/// the rest still reads as a sentence. An aside with a private scene word stays, so the
/// caption is dropped by `isOffLimitsCaption` instead of being trimmed.
func withoutAppearance(_ sentence: String) -> String {
    appearanceAsides.reduce(sentence) { current, aside in
        let removed = current.replacing(aside) { match in
            let text = current[match.range]
            return text.contains(privateScene) ? text : ""
        }.trimmingCharacters(in: .whitespaces)
        return removed != current && readsAsSentence(removed) ? removed : current
    }
}

/// True when a caption must be dropped: it still names a private scene (bath, shower, towel,
/// dressing, toilet, bed), nightwear or a robe, what someone is wearing, a selfie or the
/// camera. Whole words, any case ("probe", "wardrobe" and "toiletries" are fine).
public func isOffLimitsCaption(_ text: String) -> Bool {
    text.contains(offLimits)
}

private func readsAsSentence(_ text: String) -> Bool {
    guard let first = text.first, first.isLetter || first.isNumber else { return false }
    return !text.contains(danglingEnd)
}
