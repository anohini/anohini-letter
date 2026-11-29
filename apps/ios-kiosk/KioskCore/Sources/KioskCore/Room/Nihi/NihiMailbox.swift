/// Nihi comes this long after the first letter in the box: a random delay from 5 to 10 minutes.
public let nihiDelayMinMillis: Int64 = 5 * 60_000
public let nihiDelayMaxMillis: Int64 = 10 * 60_000

/// A random delay from `nihiDelayMinMillis` to `nihiDelayMaxMillis`, both included.
public func nihiVisitDelayMillis<R: RandomNumberGenerator>(using random: inout R) -> Int64 {
    Int64.random(in: nihiDelayMinMillis...nihiDelayMaxMillis, using: &random)
}

public func nihiVisitDelayMillis() -> Int64 {
    var random = SystemRandomNumberGenerator()
    return nihiVisitDelayMillis(using: &random)
}

/// Nihi's visit starts only when a wall-frame change could (`mayStartFramePlan`: by day,
/// while she rests at her desk with nothing else asked for, no plan, no note being
/// `writing`) and no request waits for its turn either (`AnoState.deferred`).
public func mayStartNihiVisit(_ state: AnoState, night: Bool, writing: Bool) -> Bool {
    mayStartFramePlan(state, night: night, writing: writing) && state.deferred.isEmpty
}

/// The mailbox on Ano's desk (port of Android's `NihiMailbox`): the `letters` she has
/// posted that Nihi has not collected yet, and when he is due to collect them
/// (`dueAtMillis`, on the runner's clock; nil exactly when it is empty).
///
/// The first letter in an empty box sets the due time; letters posted after it go in the
/// same visit and do not move it. Immutable.
public struct NihiMailbox: Equatable, Sendable {
    public let letters: Int
    public let dueAtMillis: Int64?

    /// Nil when the counts do not fit (letters need a due time, and only letters have one).
    public init?(letters: Int, dueAtMillis: Int64?) {
        guard letters >= 0, (letters == 0) == (dueAtMillis == nil) else { return nil }
        self.letters = letters
        self.dueAtMillis = dueAtMillis
    }

    /// The empty box.
    public init() {
        letters = 0
        dueAtMillis = nil
    }

    /// True when no letter waits for Nihi.
    public var isEmpty: Bool { letters == 0 }

    /// A letter is posted at `nowMillis`; the first one in the box makes Nihi due `delayMillis` later.
    public func posted(nowMillis: Int64, delayMillis: Int64) -> NihiMailbox {
        NihiMailbox(letters: letters + 1, dueAtMillis: dueAtMillis ?? (nowMillis + delayMillis)) ?? self
    }

    /// Nihi has taken every letter out.
    public func collected() -> NihiMailbox { NihiMailbox() }

    /// True when letters wait and their due time has come at `nowMillis`.
    public func isDue(nowMillis: Int64) -> Bool {
        guard let dueAtMillis else { return false }
        return nowMillis >= dueAtMillis
    }

    /// Debug: the letters are due by `nowMillis` at the latest (never later than before); an empty box stays empty.
    public func dueBy(_ nowMillis: Int64) -> NihiMailbox {
        guard let dueAtMillis else { return self }
        return NihiMailbox(letters: letters, dueAtMillis: min(dueAtMillis, nowMillis)) ?? self
    }
}
