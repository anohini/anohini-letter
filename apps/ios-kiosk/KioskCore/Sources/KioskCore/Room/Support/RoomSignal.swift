/// Something that can be cancelled: a subscription, a scheduled action, a wait.
public protocol RoomCancellable: AnyObject {
    func cancel()
}

/// A value that tells its observers when it changes (the room's stand-in for Kotlin's
/// `StateFlow`). Main thread only, like everything in the room.
public protocol RoomObservable: AnyObject {
    /// Calls `onChange` after every change (never at once); cancel the subscription to stop.
    func subscribe(_ onChange: @escaping () -> Void) -> RoomCancellable
}

/// A subscription that ends when cancelled or released.
public final class RoomSubscription: RoomCancellable {
    private var onCancel: (() -> Void)?

    init(onCancel: @escaping () -> Void) {
        self.onCancel = onCancel
    }

    public func cancel() {
        let action = onCancel
        onCancel = nil
        action?()
    }

    deinit {
        onCancel?()
    }
}

/// A current value with observers, like a `StateFlow`: setting an equal value notifies
/// nobody; each observer hears of every value that differs from the last one it heard.
///
/// Reentrant: an observer may set this signal (or others) while being notified. The new
/// value is stored at once, and the observers still to be called (and then every observer,
/// in another round) hear of the latest value, never of a stale one.
///
/// Not thread-safe: use it from one thread (the main thread).
public final class RoomSignal<Value: Equatable>: RoomObservable {

    private final class Observer {
        let handler: (Value) -> Void
        var lastHeard: Value

        init(handler: @escaping (Value) -> Void, lastHeard: Value) {
            self.handler = handler
            self.lastHeard = lastHeard
        }
    }

    public private(set) var value: Value
    private var observers: [Int: Observer] = [:]
    private var nextId = 0
    private var notifying = false
    private var changedWhileNotifying = false

    public init(_ value: Value) {
        self.value = value
    }

    /// Sets the value; observers hear of it if it differs.
    public func set(_ newValue: Value) {
        guard newValue != value else { return }
        value = newValue
        notify()
    }

    /// Changes the value with `change` (see `set`).
    public func update(_ change: (Value) -> Value) {
        set(change(value))
    }

    /// `handler` hears of every later value that differs from the last it heard (not of the
    /// current one, unless `initial`).
    public func observe(initial: Bool = false, _ handler: @escaping (Value) -> Void) -> RoomCancellable {
        let id = nextId
        nextId += 1
        observers[id] = Observer(handler: handler, lastHeard: value)
        let subscription = RoomSubscription { [weak self] in self?.observers[id] = nil }
        if initial { handler(value) }
        return subscription
    }

    public func subscribe(_ onChange: @escaping () -> Void) -> RoomCancellable {
        observe { _ in onChange() }
    }

    private func notify() {
        if notifying {
            changedWhileNotifying = true
            return
        }
        notifying = true
        defer { notifying = false }
        repeat {
            changedWhileNotifying = false
            for id in observers.keys.sorted() {
                guard let observer = observers[id], observer.lastHeard != value else { continue }
                observer.lastHeard = value
                observer.handler(value)
            }
        } while changedWhileNotifying
    }
}
