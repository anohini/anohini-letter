import Testing
@testable import KioskCore

/// The same cases as Android's `CaptionPrivacyTest`.
@Suite("Caption privacy")
struct CaptionPrivacyTests {

    private func kept(_ raw: String) -> String? {
        cleanCaption(raw).flatMap { isOffLimitsCaption($0) ? nil : $0 }
    }

    @Test("real caption: the bathrobe aside is removed and the rest is kept")
    func realBathrobe() {
        let raw = "Someone seems to be relaxing indoors, possibly in a bathrobe, with natural light coming through a window."
        #expect(kept(raw) == "Someone seems to be relaxing indoors, with natural light coming through a window.")
    }

    @Test("real caption: the clothing tail is removed and the selfie drops the caption")
    func realSelfie() {
        let raw = "Someone seems to be taking a selfie indoors, wearing glasses and a striped robe."
        #expect(cleanCaption(raw) == "Someone seems to be taking a selfie indoors.")
        #expect(isOffLimitsCaption("Someone seems to be taking a selfie indoors."))
        #expect(kept(raw) == nil)
    }

    @Test("a clothing tail is removed")
    func clothingTail() {
        #expect(kept("Someone seems to be reading on the sofa, wearing a striped sweater.") == "Someone seems to be reading on the sofa.")
        #expect(kept("Someone seems to be cooking, dressed in a blue coat, with the window open.") == "Someone seems to be cooking, with the window open.")
    }

    @Test("an in or with aside about appearance is removed")
    func inOrWithAside() {
        #expect(kept("Someone seems to be reading, with long grey hair.") == "Someone seems to be reading.")
        #expect(kept("Someone seems to be resting, perhaps in her pajamas.") == "Someone seems to be resting.")
    }

    @Test("an inline clothing phrase is removed")
    func inlinePhrase() {
        #expect(kept("Someone seems to be relaxing in pajamas on the sofa.") == "Someone seems to be relaxing on the sofa.")
        #expect(kept("Someone in a red shirt seems to be reading.") == "Someone seems to be reading.")
        #expect(kept("Someone wearing glasses seems to be reading.") == "Someone seems to be reading.")
        #expect(kept("Someone seems to be relaxing in pajamas and reading.") == "Someone seems to be relaxing and reading.")
    }

    @Test("a removal that would not leave a sentence is not made")
    func noBrokenSentence() {
        #expect(cleanCaption("Someone seems to be wearing a red sweater.") == "Someone seems to be wearing a red sweater.")
        #expect(kept("Someone seems to be wearing a red sweater.") == nil)
        #expect(kept("Someone seems to be dressed in a robe.") == nil)
    }

    @Test("asides that are not about appearance are kept")
    func otherAsides() {
        let captions = [
            "Someone seems to be reading, with a cup of tea nearby.",
            "Someone seems to be cooking in the kitchen.",
            "Someone seems to be putting keys in a coat pocket.",
            "Someone seems to be sitting in the living room, in the afternoon light."
        ]
        for caption in captions {
            #expect(kept(caption) == caption)
        }
    }

    @Test("an aside with a private scene word is never removed, so the caption drops")
    func privateAside() {
        #expect(kept("Someone seems to be standing in the hallway, wearing only a towel.") == nil)
        #expect(kept("Someone seems to be resting, possibly in a bathrobe after a shower.") == nil)
    }

    @Test("every off-limits word drops the caption", arguments: [
        "bath", "bathing", "bathtub", "bathrobe", "robe", "robes", "robed", "shower", "showering", "towel",
        "pajama", "pajamas", "pyjamas", "nightgown", "nightwear", "underwear", "naked", "nude", "undress",
        "undressing", "dressing", "getting dressed", "toilet", "bathroom", "bed", "beds", "bedside",
        "bedroom", "selfie", "selfies", "camera", "wearing"
    ])
    func offLimitsWord(_ word: String) {
        #expect(isOffLimitsCaption("Someone seems to be near the \(word) now."))
    }

    @Test("matching ignores case")
    func ignoresCase() {
        #expect(isOffLimitsCaption("The BATHROOM door seems to be open."))
        #expect(isOffLimitsCaption("Bed linen seems to be folded."))
        #expect(isOffLimitsCaption("Someone seems to be looking into the Camera."))
    }

    @Test("matching is whole word", arguments: [
        "Someone seems to be looking at a space probe model.",
        "Someone seems to be opening the wardrobe.",
        "Robert seems to be reading.",
        "Someone seems to be sorting toiletries.",
        "Someone seems to be watering the flowerbed.",
        "A hook seems to be embedded in the wall.",
        "Someone seems to be looking at the photos on the shelf.",
        "The room seems quiet, with the curtains drawn."
    ])
    func wholeWord(_ caption: String) {
        #expect(!isOffLimitsCaption(caption))
    }

    @Test("salad dressing and a sofa bed are accepted collateral")
    func collateral() {
        #expect(isOffLimitsCaption("Someone seems to be making a salad dressing."))
        #expect(isOffLimitsCaption("Someone seems to be sitting on the sofa bed."))
    }

    @Test("ordinary captions are unchanged")
    func ordinary() {
        let caption = "Someone seems to be watering the plants by the window."
        #expect(kept(caption) == caption)
        #expect(kept("The room seems quiet and bright.") == "The room seems quiet and bright.")
    }

    @Test("a dropped caption's error never carries the text")
    func droppedError() {
        #expect(DroppedCaptionError().errorDescription == "The caption was dropped: it mentioned appearance or a private scene.")
    }
}
