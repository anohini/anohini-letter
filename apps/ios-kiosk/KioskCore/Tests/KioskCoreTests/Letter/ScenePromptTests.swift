import Testing
@testable import KioskCore

/// Port of Android's `ScenePromptTest`, plus the whole prompt word for word.
@Suite("ScenePrompt")
struct ScenePromptTests {
    private let letter = "Teruko seemed to rest on the sofa with tea. The cat came to the veranda again."

    @Test("the prompt gives the letter and ends with the cue for the answer")
    func cue() {
        let prompt = scenePrompt("  \(letter)\n")
        #expect(prompt.contains("Letter:\n\(letter)\n"))
        #expect(prompt.hasSuffix("\nJSON:"))
    }

    @Test("the prompt asks for the four fields as one JSON object")
    func fields() {
        let prompt = scenePrompt(letter)
        for key in ["\"place\"", "\"activity\"", "\"objects\"", "\"timeOfDay\""] {
            #expect(prompt.contains(key), "\(key)")
        }
        for time in ["morning", "afternoon", "evening", "night"] {
            #expect(prompt.contains("\"\(time)\""), "\(time)")
        }
        #expect(prompt.contains("only one JSON object"))
        #expect(prompt.contains("answer {}"))
    }

    @Test("the prompt keeps the promises")
    func promises() {
        let prompt = scenePrompt(letter)
        for rule in ["bathing", "dressing", "bedroom", "sleeping", "health", "mood", "no names"] {
            #expect(prompt.contains(rule), "\(rule)")
        }
        #expect(prompt.contains("never add anything"))
    }

    @Test("the example in the prompt is itself a valid scene")
    func example() throws {
        let example = try #require(scenePrompt(letter).kotlinLines.first { $0.hasPrefix("{\"place\"") })
        #expect(
            sceneFrom(example, letterText: "She rested on the sofa with a cup of tea and a cushion.")
                == LetterScene(place: "sofa", activity: "resting with tea", objects: ["cup", "cushion"], timeOfDay: .afternoon)
        )
    }

    @Test("the whole prompt is Android's, word for word")
    func wholePrompt() {
        let expected = """
            Read the short letter below about one day at home. Choose ONE calm, everyday moment from it \
            for a small drawing, and describe that moment.

            Answer with only one JSON object and nothing else, in this form:
            {"place": "sofa", "activity": "resting with tea", "objects": ["cup", "cushion"], "timeOfDay": "afternoon"}

            How to fill it in:
            - "place": where the moment happened, one to three words from the letter, such as "sofa", \
            "kitchen table" or "veranda".
            - "activity": what the person was doing, a few words from the letter without a name or "she", \
            such as "resting with tea" or "coming back from the field".
            - "objects": zero to three things from the letter that belong to that moment, one or two words each, \
            such as "cup" or "basket". Use [] if there are none.
            - "timeOfDay": one of "morning", "afternoon", "evening" or "night", whichever fits the moment.
            - Use only what the letter says and never add anything. Short lower-case English words, no names, no numbers.
            - Never choose bathing, the toilet, dressing or clothes, the bedroom or a bed, sleeping, health or medicine, \
            or anyone's mood or face.
            - If the letter has no such moment, answer {}.

            Letter:
            Teruko seemed to rest on the sofa with tea. The cat came to the veranda again.

            JSON:
            """
        #expect(scenePrompt(letter) == expected)
    }
}
