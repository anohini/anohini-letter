/// While Ano rests, her pose's hold clip plays once about every minute: a random interval
/// from `restMinMillis` (45 s) to `restMaxMillis` (75 s), so it never feels mechanical.
public let restMinMillis: Int64 = 45_000
public let restMaxMillis: Int64 = 75_000

public func restIntervalMillis<R: RandomNumberGenerator>(using random: inout R) -> Int64 {
    Int64.random(in: restMinMillis...restMaxMillis, using: &random)
}

public func restIntervalMillis() -> Int64 {
    var random = SystemRandomNumberGenerator()
    return restIntervalMillis(using: &random)
}

/// Plays the hold now and then while Ano rests (port of Android's `runRestTimer`): each time
/// she starts resting, waits `nextInterval` and then plays the hold
/// (`AnoDirector.restTimerFired`). A request that ends the rest cancels the wait. Run it
/// (`start`) only while the room is on screen, so the timer pauses while the kiosk is away.
public final class RestTimer {
    private let director: AnoDirector
    private let scheduler: RoomScheduler
    private let nextInterval: () -> Int64
    private var subscription: RoomCancellable?
    private var pending: RoomCancellable?
    private var wasResting: Bool?

    public init(director: AnoDirector, scheduler: RoomScheduler, nextInterval: @escaping () -> Int64 = { restIntervalMillis() }) {
        self.director = director
        self.scheduler = scheduler
        self.nextInterval = nextInterval
    }

    public var isRunning: Bool { subscription != nil }

    /// Starts following the director (a rest now starts the wait at once).
    public func start() {
        guard subscription == nil else { return }
        subscription = director.state.observe(initial: true) { [weak self] state in
            self?.restingChanged(state.resting)
        }
    }

    /// Stops; a wait under way is dropped (it starts over on the next `start`).
    public func stop() {
        subscription?.cancel()
        subscription = nil
        pending?.cancel()
        pending = nil
        wasResting = nil
    }

    private func restingChanged(_ resting: Bool) {
        guard resting != wasResting else { return }
        wasResting = resting
        pending?.cancel()
        pending = nil
        guard resting else { return }
        pending = scheduler.after(nextInterval()) { [weak self] in
            self?.pending = nil
            self?.director.restTimerFired()
        }
    }
}
