import Testing
@testable import KioskCore

@Suite("cleanCaption")
struct CleanCaptionTests {

    @Test("null input is rejected")
    func nilInput() {
        #expect(cleanCaption(nil) == nil)
    }

    @Test("empty and blank input is rejected")
    func blank() {
        #expect(cleanCaption("") == nil)
        #expect(cleanCaption("   \n\t ") == nil)
    }

    @Test("surrounding whitespace is trimmed")
    func trims() {
        #expect(cleanCaption("  Someone seems to be reading.  \n") == "Someone seems to be reading.")
    }

    @Test("inner whitespace and newlines collapse to single spaces")
    func collapses() {
        #expect(cleanCaption("Someone\n seems   to be\treading.") == "Someone seems to be reading.")
    }

    @Test("only the first sentence is kept")
    func firstSentence() {
        #expect(cleanCaption("Someone seems to be reading. The room is bright.") == "Someone seems to be reading.")
    }

    @Test("question and exclamation marks end a sentence")
    func otherTerminators() {
        #expect(cleanCaption("Is someone there? Maybe.") == "Is someone there?")
        #expect(cleanCaption("What a sunny room! Someone left.") == "What a sunny room!")
    }

    @Test("text without terminal punctuation is kept whole")
    func noTerminator() {
        #expect(cleanCaption("Someone seems to be reading") == "Someone seems to be reading")
    }

    @Test("a decimal point does not split the sentence")
    func decimalPoint() {
        #expect(cleanCaption("The clock seems to show 3.5 hours left. Next.") == "The clock seems to show 3.5 hours left.")
    }

    @Test("punctuation only is rejected")
    func punctuationOnly() {
        #expect(cleanCaption("...") == nil)
        #expect(cleanCaption(" !? ") == nil)
    }
}

@Suite("captionTextForUpload")
struct CaptionUploadTextTests {

    @Test("long text is cut to the rule limit")
    func cuts() {
        let text = String(repeating: "a", count: 300)
        #expect(captionTextForUpload(text) == String(repeating: "a", count: 280))
    }

    @Test("short text is unchanged")
    func short() {
        #expect(captionTextForUpload("Someone seems to be reading.") == "Someone seems to be reading.")
        let exact = String(repeating: "b", count: 280)
        #expect(captionTextForUpload(exact) == exact)
    }

    @Test("cutting never splits a surrogate pair")
    func surrogatePairs() {
        let text = String(repeating: "a", count: 279) + "\u{1F600}" + "b"
        let cut = captionTextForUpload(text)
        #expect(cut == String(repeating: "a", count: 279))
        #expect(cut.utf16.count <= maxCaptionTextChars)

        let fits = String(repeating: "a", count: 278) + "\u{1F600}" + "b"
        #expect(captionTextForUpload(fits) == String(repeating: "a", count: 278) + "\u{1F600}")
    }
}

@Suite("Caption prompt, route and entry")
struct CaptionPromptAndRouteTests {

    /// Android's CAPTION_PROMPT, word for word.
    private let androidCaptionPrompt =
        "Write exactly one short sentence in English about what is happening in this indoor scene in a family "
        + "home, for a family timeline. Do not assert: use non-assertive phrasing such as \"Someone seems to be "
        + "...\". Refer to people only as \"someone\" or \"a person\". Never mention names, ages, or age words "
        + "such as young, old, elderly, child, or kid. Describe only what people seem to be doing and the room. "
        + "Never describe clothing, what anyone is wearing, appearance, body, hair, glasses, or accessories. "
        + "Never mention bathing, showering, dressing or undressing, a towel, nightwear, bathrobes, the toilet, "
        + "the bathroom, the bed, or the bedroom. Never mention the camera, taking photos or selfies, or anyone "
        + "looking into the camera; if someone is very close, say they seem to be nearby. "
        + "Never make medical, health, or safety judgments. The place "
        + "is a home: never call it a hospital, clinic, or care facility, and never mention medical equipment. "
        + "If nobody is visible, briefly say what the room seems like."

    @Test("the caption prompt is the same as Android's")
    func promptParity() {
        #expect(captionPrompt == androidCaptionPrompt)
    }

    @Test("the caption prompt has the privacy rule and stays short")
    func privacyRuleInPrompt() {
        #expect(captionPrompt.contains(privacyRule))
        #expect(captionPrompt.hasSuffix("If nobody is visible, briefly say what the room seems like."))
        #expect(captionPrompt.count < 1400)
    }

    @Test("sources use the Firestore strings")
    func sourceStrings() {
        #expect(CaptionSource.onDevice.rawValue == "ON_DEVICE")
        #expect(CaptionSource.inCloud.rawValue == "IN_CLOUD")
    }

    @Test("a result becomes an entry with the given id and capture time")
    func toEntry() {
        let entry = CaptionResult(text: "Someone seems to be reading.", source: .inCloud).toEntry(id: "id-1", capturedAtMillis: 42)
        #expect(entry == CaptionEntry(id: "id-1", capturedAtMillis: 42, text: "Someone seems to be reading.", source: .inCloud))
    }
}

@Suite("scaledFrameSize")
struct FrameScalingTests {

    @Test("landscape frame is scaled to the long edge")
    func landscape() {
        #expect(scaledFrameSize(width: 1920, height: 1080) == FrameSize(width: 768, height: 432))
    }

    @Test("portrait frame is scaled to the long edge")
    func portrait() {
        #expect(scaledFrameSize(width: 1080, height: 1920) == FrameSize(width: 432, height: 768))
    }

    @Test("small frame is never upscaled")
    func small() {
        #expect(scaledFrameSize(width: 640, height: 480) == FrameSize(width: 640, height: 480))
        #expect(scaledFrameSize(width: 768, height: 768) == FrameSize(width: 768, height: 768))
    }

    @Test("scaled dimensions never drop below one pixel")
    func minimumOne() {
        #expect(scaledFrameSize(width: 10_000, height: 1) == FrameSize(width: 768, height: 1))
    }
}
