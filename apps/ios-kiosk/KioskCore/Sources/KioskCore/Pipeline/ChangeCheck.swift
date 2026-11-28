import Foundation

/// A text-only model call; returns the raw answer, or nil when there is none.
public protocol TextModel: Sendable {
    func generate(prompt: String) async throws -> String?
}

public enum ChangeVerdict: Sendable {
    case new
    case same
}

/// What happened to one caption. Only `send` outcomes are uploaded; all are shown on the kiosk.
public enum SendOutcome: String, Sendable {
    /// Nothing was sent since start.
    case first = "FIRST"
    /// The model judged the situation meaningfully different.
    case new = "NEW"
    /// The check failed or was unparseable: sent anyway (fail-open).
    case checkFailed = "CHECK_FAILED"
    /// Heartbeat captions are always sent.
    case heartbeat = "HEARTBEAT"
    /// The model judged it the same situation in other words.
    case same = "SAME"
    /// Same text after normalization; no model call was needed.
    case identical = "IDENTICAL"

    public var send: Bool {
        switch self {
        case .first, .new, .checkFailed, .heartbeat: true
        case .same, .identical: false
        }
    }
}

nonisolated(unsafe) private let nonAlphanumericRun = #/[^\p{L}\p{N}]+/#
nonisolated(unsafe) private let asciiWord = #/[A-Za-z]+/#

/// Lowercase, punctuation-free, single-spaced text for the cheap exact-match pre-check.
public func normalizeForComparison(_ text: String) -> String {
    text.lowercased().replacing(nonAlphanumericRun, with: " ").trimmingCharacters(in: .whitespaces)
}

/// Reads a NEW / SAME answer. Anything ambiguous (both words, a negation, neither) is nil,
/// which the caller treats as "send".
public func parseChangeAnswer(_ raw: String?) -> ChangeVerdict? {
    guard let raw else { return nil }
    let words = Set(raw.matches(of: asciiWord).map { $0.output.uppercased() })
    if words.contains("NOT") { return nil }
    switch (words.contains("NEW"), words.contains("SAME")) {
    case (true, false): return .new
    case (false, true): return .same
    default: return nil
    }
}

/// Word for word the same as Android's `changeCheckPrompt`.
public func changeCheckPrompt(previous: String, current: String) -> String {
    "Two short notes describe the same room at home, written at different times.\n"
        + "Earlier note: \"\(previous)\"\n"
        + "Current note: \"\(current)\"\n"
        + "Does the current note describe a meaningfully different situation, such as someone "
        + "arriving or leaving, a different activity, or a change in the room? "
        + "Differences in wording alone do not count. "
        + "Answer with exactly one word: NEW or SAME."
}

/// Content half of the caption send policy, behind a seam: the text check below asks a
/// model; a Vision-based check (docs/ios-port-plan.md, "Change check without on-device
/// AI") can replace it where Apple's on-device model is unavailable.
public protocol ChangeChecker: Sendable {
    /// Whether the current caption is worth sending. Throws only on cancellation.
    func decide(reason: CaptureReason, lastSentText: String?, current: String) async throws -> SendOutcome
}

/// The text change check (port of Android's `CaptionChangeCheck`): is this caption worth
/// sending to the family? Any model problem means "send"; only cancellation is thrown.
public struct CaptionChangeCheck: ChangeChecker {
    private let model: any TextModel
    private let onFailure: @Sendable (any Error) -> Void

    public init(model: any TextModel, onFailure: @escaping @Sendable (any Error) -> Void = { _ in }) {
        self.model = model
        self.onFailure = onFailure
    }

    public func decide(reason: CaptureReason, lastSentText: String?, current: String) async throws -> SendOutcome {
        if reason == .heartbeat { return .heartbeat }
        guard let previous = lastSentText else { return .first }
        if normalizeForComparison(previous) == normalizeForComparison(current) { return .identical }
        let answer: String?
        do {
            answer = try await model.generate(prompt: changeCheckPrompt(previous: previous, current: current))
        } catch {
            if Task.isCancelled { throw CancellationError() }
            onFailure(error)
            return .checkFailed
        }
        switch parseChangeAnswer(answer) {
        case .new: return .new
        case .same: return .same
        case nil: return .checkFailed
        }
    }
}
