import os
import Testing
@testable import KioskCore

/// Records prompts and answers with a fixed result.
final class StubTextModel: TextModel {
    enum Answer: Sendable {
        case text(String?)
        case failure(TestFailure)
        case hang
    }

    private let answer: Answer
    private let prompts = OSAllocatedUnfairLock(initialState: [String]())

    init(_ answer: Answer) {
        self.answer = answer
    }

    var receivedPrompts: [String] { prompts.withLock { $0 } }

    func generate(prompt: String) async throws -> String? {
        prompts.withLock { $0.append(prompt) }
        switch answer {
        case .text(let text): return text
        case .failure(let failure): throw failure
        case .hang:
            try await Task.sleep(for: .seconds(60))
            return nil
        }
    }
}

@Suite("parseChangeAnswer and normalizeForComparison")
struct ChangeAnswerTests {

    @Test("plain answers are parsed")
    func plain() {
        #expect(parseChangeAnswer("NEW") == .new)
        #expect(parseChangeAnswer("SAME") == .same)
    }

    @Test("case, punctuation, whitespace and markup are tolerated")
    func tolerant() {
        #expect(parseChangeAnswer(" new.\n") == .new)
        #expect(parseChangeAnswer("**Same**") == .same)
        #expect(parseChangeAnswer("`NEW`") == .new)
    }

    @Test("ambiguous or empty answers are not parsed")
    func ambiguous() {
        #expect(parseChangeAnswer(nil) == nil)
        #expect(parseChangeAnswer("") == nil)
        #expect(parseChangeAnswer("NEW or SAME") == nil)
        #expect(parseChangeAnswer("NOT NEW") == nil)
        #expect(parseChangeAnswer("maybe") == nil)
    }

    @Test("words that merely contain the keywords do not count")
    func containedWords() {
        #expect(parseChangeAnswer("RENEWED") == nil)
        #expect(parseChangeAnswer("sameness") == nil)
    }

    @Test("normalization ignores case, punctuation and spacing")
    func normalizationEqual() {
        #expect(normalizeForComparison("Someone seems to be reading.") == normalizeForComparison("  someone, seems to be READING!"))
    }

    @Test("normalization keeps different words different")
    func normalizationDifferent() {
        #expect(normalizeForComparison("Someone seems to be reading.") != normalizeForComparison("Someone seems to be cooking."))
    }
}

@Suite("CaptionChangeCheck")
struct CaptionChangeCheckTests {
    private let previous = "Someone seems to be reading."
    private let current = "Someone seems to be cooking."

    @Test("the first caption is always sent without a model call")
    func first() async throws {
        let model = StubTextModel(.text("SAME"))
        let outcome = try await CaptionChangeCheck(model: model).decide(reason: .motion, lastSentText: nil, current: current)
        #expect(outcome == .first)
        #expect(model.receivedPrompts.isEmpty)
    }

    @Test("a heartbeat is always sent without a model call")
    func heartbeat() async throws {
        let model = StubTextModel(.text("SAME"))
        let outcome = try await CaptionChangeCheck(model: model).decide(reason: .heartbeat, lastSentText: previous, current: previous)
        #expect(outcome == .heartbeat)
        #expect(model.receivedPrompts.isEmpty)
    }

    @Test("identical text is IDENTICAL without a model call")
    func identical() async throws {
        let model = StubTextModel(.text("NEW"))
        let outcome = try await CaptionChangeCheck(model: model).decide(reason: .motion, lastSentText: previous, current: "someone seems to be reading")
        #expect(outcome == .identical)
        #expect(!outcome.send)
        #expect(model.receivedPrompts.isEmpty)
    }

    @Test("the model saying NEW sends; SAME does not")
    func verdicts() async throws {
        let new = try await CaptionChangeCheck(model: StubTextModel(.text("NEW"))).decide(reason: .motion, lastSentText: previous, current: current)
        let same = try await CaptionChangeCheck(model: StubTextModel(.text("SAME"))).decide(reason: .motion, lastSentText: previous, current: current)
        #expect(new == .new && new.send)
        #expect(same == .same && !same.send)
    }

    @Test("an unparseable or missing answer sends")
    func failOpen() async throws {
        let garbled = try await CaptionChangeCheck(model: StubTextModel(.text("perhaps"))).decide(reason: .motion, lastSentText: previous, current: current)
        let missing = try await CaptionChangeCheck(model: StubTextModel(.text(nil))).decide(reason: .motion, lastSentText: previous, current: current)
        #expect(garbled == .checkFailed && garbled.send)
        #expect(missing == .checkFailed)
    }

    @Test("a model failure sends and is reported")
    func failureReported() async throws {
        let reported = OSAllocatedUnfairLock(initialState: [String]())
        let check = CaptionChangeCheck(model: StubTextModel(.failure(TestFailure(message: "quota")))) { error in
            reported.withLock { $0.append(error.localizedDescription) }
        }
        let outcome = try await check.decide(reason: .motion, lastSentText: previous, current: current)
        #expect(outcome == .checkFailed)
        #expect(reported.withLock { $0 } == ["quota"])
    }

    @Test("cancellation is not swallowed")
    func cancellation() async {
        let check = CaptionChangeCheck(model: StubTextModel(.hang))
        let previous = self.previous
        let current = self.current
        let task = Task { try await check.decide(reason: .motion, lastSentText: previous, current: current) }
        task.cancel()
        await #expect(throws: CancellationError.self) { try await task.value }
    }

    @Test("a manual capture still runs the change check")
    func manualRunsCheck() async throws {
        let model = StubTextModel(.text("SAME"))
        let outcome = try await CaptionChangeCheck(model: model).decide(reason: .manual, lastSentText: previous, current: current)
        #expect(outcome == .same)
        #expect(model.receivedPrompts.count == 1)
    }

    @Test("the prompt carries both captions and asks for one word")
    func prompt() async throws {
        let model = StubTextModel(.text("NEW"))
        _ = try await CaptionChangeCheck(model: model).decide(reason: .motion, lastSentText: previous, current: current)
        let prompt = try #require(model.receivedPrompts.first)
        #expect(prompt.contains("Earlier note: \"\(previous)\""))
        #expect(prompt.contains("Current note: \"\(current)\""))
        #expect(prompt.hasSuffix("Answer with exactly one word: NEW or SAME."))
    }
}
