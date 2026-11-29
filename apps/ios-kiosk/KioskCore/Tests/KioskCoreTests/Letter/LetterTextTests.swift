import Testing
@testable import KioskCore

/// Port of Android's `LetterTextTest`.
@Suite("LetterText")
struct LetterTextTests {
    private let good = "Someone seemed to make tea early in the morning. "
        + "Around ten, someone seemed to come back in with a basket. "
        + "The cat came to the veranda again."

    @Test("nothing usable is nil")
    func nothing() {
        #expect(cleanLetter(nil) == nil)
        #expect(cleanLetter("") == nil)
        #expect(cleanLetter("  \n ") == nil)
        #expect(cleanLetter("\"...\"") == nil)
    }

    @Test("a good letter stays as it is")
    func goodStays() {
        #expect(cleanLetter(good) == good)
    }

    @Test("wrapping quotes are stripped")
    func quotes() {
        #expect(cleanLetter("\"\(good)\"") == good)
        #expect(cleanLetter("\u{201C}\(good)\u{201D}") == good)
        #expect(cleanLetter("'\(good)'") == good)
    }

    @Test("lines become one paragraph")
    func paragraph() {
        #expect(cleanLetter(good.replacingOccurrences(of: ". ", with: ".\n\n")) == good)
    }

    @Test("a preamble, a title and a greeting are dropped")
    func preamble() {
        #expect(cleanLetter("Here is the letter:\n\n\(good)") == good)
        #expect(cleanLetter("Letter: \(good)") == good)
        #expect(cleanLetter("**A Letter About Today**\n\(good)") == good)
        #expect(cleanLetter("Dear family,\n\(good)") == good)
        #expect(cleanLetter("```\n\(good)\n```") == good)
    }

    @Test("a signature is dropped (the app signs as Ano)")
    func signature() {
        #expect(cleanLetter("\(good)\n\nWarmly,\nAno") == good)
        #expect(cleanLetter("\(good)\n- Ano") == good)
        #expect(cleanLetter("\(good) \u{2014} Ano") == good)
        #expect(cleanLetter("\(good) Love, Ano") == good)
        #expect(cleanLetter("\(good)\nAno") == good)
    }

    @Test("markdown and list markers are removed")
    func markdown() {
        #expect(
            cleanLetter("- **Someone** seemed to make tea.\n- The cat came to the veranda *again*.")
                == "Someone seemed to make tea. The cat came to the veranda again."
        )
    }

    @Test("a trailing task for the family is dropped")
    func tasks() {
        for task in [
            "Please give her a call to ask about it.",
            "You might want to ask her about the cat.",
            "Why not call her tonight?",
            "Don't forget to call her.",
            "It might be nice to call her about it.",
            "Maybe you could ask her about the basket.",
            "Give her a call this evening."
        ] {
            #expect(cleanLetter("\(good) \(task)") == good, "\(task)")
        }
    }

    @Test("a question to the family is dropped")
    func question() {
        #expect(cleanLetter("\(good) Did she enjoy the tea?") == good)
    }

    @Test("ordinary words that look like tasks are kept")
    func ordinaryWords() {
        let letter = "Someone seemed to call out to the cat on the veranda. A parcel seemed to arrive after lunch."
        #expect(cleanLetter(letter) == letter)
    }

    @Test("sentences about private moments, health or mood are dropped")
    func privateMoments() {
        let withPrivate = "Someone seemed to make tea. Someone seemed to take a bath in the evening. "
            + "Someone seemed tired after lunch. Someone seemed happy with the photo. The cat came to the veranda again."
        #expect(cleanLetter(withPrivate) == "Someone seemed to make tea. The cat came to the veranda again.")
    }

    @Test("a nap on the sofa is not a fall")
    func napIsNotFall() {
        let letter = "Someone seemed to fall asleep on the sofa after lunch. The cat came to the veranda again."
        #expect(cleanLetter(letter) == letter)
    }

    @Test("only tasks leave nothing")
    func onlyTasks() {
        #expect(cleanLetter("Please call her. You should visit soon.") == nil)
    }

    @Test("more than five sentences keep the first four and the last")
    func fiveSentences() {
        let sentences = (1...7).map { "Sentence number \($0) happened." }
        #expect(cleanLetter(sentences.joined(separator: " ")) == (sentences.prefix(4) + [sentences[6]]).joined(separator: " "))
    }

    @Test("a long letter is cut to the length cap, keeping the last sentence")
    func lengthCap() throws {
        let body = (1...4).map { "This is a rather long sentence number \($0) about the morning in the living room." }
        let last = "The cat came to the veranda again."
        let cleaned = try #require(cleanLetter((body + [last]).joined(separator: " "), maxChars: 200))
        #expect(cleaned.count <= 200)
        #expect(cleaned.hasPrefix(body[0]))
        #expect(cleaned.hasSuffix(last))
        #expect(cleaned == "\(body[0]) \(body[1]) \(last)")
    }

    @Test("one sentence over the cap is cut at a word")
    func oneLongSentence() throws {
        let cleaned = try #require(cleanLetter("Someone " + String(repeating: "seemed to walk around the room ", count: 20) + "slowly.", maxChars: 80))
        #expect(cleaned.count <= 80)
        #expect(cleaned.hasSuffix("\u{2026}"))
        #expect(!cleaned.contains("  "))
        #expect(cleaned == "Someone seemed to walk around the room seemed to walk around the room seemed\u{2026}")
    }

    @Test("an unfinished last sentence (cut off by the token limit) is dropped")
    func unfinished() {
        #expect(
            cleanLetter("Someone seemed to make tea early in the morning. The cat came to the veran")
                == "Someone seemed to make tea early in the morning."
        )
    }

    @Test("a single unfinished sentence gets its full stop")
    func singleUnfinished() {
        #expect(cleanLetter("It seemed to be a quiet day at home") == "It seemed to be a quiet day at home.")
    }

    @Test("a task-like or off-limits sentence is told apart from an everyday one")
    func classifiers() {
        #expect(isTaskLike("\u{201C}Why not call her?\u{201D}"))
        #expect(isTaskLike("It is worth a call tonight."))
        #expect(!isTaskLike("She seemed to call out to the cat."))
        #expect(isOffLimits("Someone seemed to take a shower."))
        #expect(!isOffLimits("Someone seemed to fall asleep on the sofa."))
        #expect(isOffLimits("Someone seemed to fall near the door."))
    }
}
