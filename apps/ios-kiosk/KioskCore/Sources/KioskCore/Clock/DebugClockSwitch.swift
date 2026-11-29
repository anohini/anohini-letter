import Foundation
import os

/// Debug builds: the menu's "Clock: now" / "Clock: 7:05" switch (`DebugClock`), remembered
/// across restarts (`store`; nil: not remembered); port of Android's `DebugClockSwitch`. The
/// room's clock follows `clock`; the daily letter takes its morning time from `upAtMillis`.
/// Safe to read from any thread (the letter reads it off the main thread).
public final class DebugClockSwitch: Sendable {
    private struct State: @unchecked Sendable {
        var clock: DebugClock
        let store: (any DebugClockStore)?
    }

    private let state: OSAllocatedUnfairLock<State>
    private let now: @Sendable () -> LocalDateTime
    private let timeZone: @Sendable () -> TimeZone

    public init(
        store: (any DebugClockStore)? = nil,
        now: @escaping @Sendable () -> LocalDateTime = { LocalDateTime.of(millis: currentTimeMillis(), in: .current) },
        timeZone: @escaping @Sendable () -> TimeZone = { .current }
    ) {
        state = OSAllocatedUnfairLock(uncheckedState: State(clock: store?.load() ?? .real, store: store))
        self.now = now
        self.timeZone = timeZone
    }

    public var clock: DebugClock { state.withLock { $0.clock } }

    /// Real time becomes 7:05 now; 7:05 becomes real time at once. Remembered for the next start.
    @discardableResult
    public func toggle() -> DebugClock {
        let real = now()
        return state.withLock { state in
            state.clock = state.clock.toggled(real)
            state.store?.save(state.clock)
            return state.clock
        }
    }

    /// The morning time Ano reports with the letter for a morning seen at the real time `realMillis`.
    public func upAtMillis(_ realMillis: Int64) -> Int64 {
        clock.atMillis(realMillis, in: timeZone())
    }
}
