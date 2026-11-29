/// The room's clock and timers (the stand-in for coroutine delays): the app schedules on
/// the main queue, tests on a fake clock they advance by hand. Main thread only.
public protocol RoomScheduler: AnyObject {
    /// Milliseconds on this scheduler's clock (monotonic).
    var nowMillis: Int64 { get }

    /// Runs `action` once, `millis` from now (at once, on the next turn, for zero or less).
    @discardableResult
    func after(_ millis: Int64, _ action: @escaping () -> Void) -> RoomCancellable
}

/// Several cancellables cancelled together (a running job's timers and subscriptions).
public final class RoomCancelBag: RoomCancellable {
    private var items: [RoomCancellable] = []

    public init() {}

    public func add(_ item: RoomCancellable) {
        items.append(item)
    }

    public func cancel() {
        let all = items
        items = []
        all.forEach { $0.cancel() }
    }

    deinit {
        items.forEach { $0.cancel() }
    }
}

/// A wait for a condition over some signals, with an optional timeout (the stand-in for
/// `flow.first { }` inside `withTimeoutOrNull`). Checks the condition at once, then after
/// every change of `watching`; calls `then(true)` once it holds, or `then(false)` when the
/// timeout passes first. Nothing is called after `cancel()`.
public final class RoomWait: RoomCancellable {
    private let condition: () -> Bool
    private var then: ((Bool) -> Void)?
    private var subscriptions: [RoomCancellable] = []
    private var timer: RoomCancellable?

    private init(condition: @escaping () -> Bool, then: @escaping (Bool) -> Void) {
        self.condition = condition
        self.then = then
    }

    /// Waits until `condition` holds (see the type's doc). The returned wait must be kept
    /// (or cancelled) by the caller; releasing it does not cancel it.
    @discardableResult
    public static func until(
        _ condition: @escaping () -> Bool,
        watching: [RoomObservable],
        timeoutMillis: Int64? = nil,
        scheduler: RoomScheduler? = nil,
        then: @escaping (Bool) -> Void
    ) -> RoomWait {
        let wait = RoomWait(condition: condition, then: then)
        if condition() {
            wait.finish(true)
            return wait
        }
        wait.subscriptions = watching.map { signal in
            signal.subscribe { [weak wait] in wait?.check() }
        }
        if let timeoutMillis, let scheduler {
            wait.timer = scheduler.after(timeoutMillis) { [weak wait] in wait?.finish(false) }
        }
        // Retained by its own subscriptions' closures only weakly: keep it alive until done.
        wait.keepAlive = wait
        return wait
    }

    private var keepAlive: RoomWait?

    public var isDone: Bool { then == nil }

    public func cancel() {
        then = nil
        tearDown()
    }

    private func check() {
        guard then != nil, condition() else { return }
        finish(true)
    }

    private func finish(_ met: Bool) {
        guard let action = then else { return }
        then = nil
        tearDown()
        action(met)
    }

    private func tearDown() {
        let subscriptions = self.subscriptions
        self.subscriptions = []
        subscriptions.forEach { $0.cancel() }
        timer?.cancel()
        timer = nil
        keepAlive = nil
    }
}
