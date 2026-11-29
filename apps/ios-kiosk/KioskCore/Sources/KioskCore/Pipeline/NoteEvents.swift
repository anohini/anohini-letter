/// What Ano is told about a note (Android's `AutoWriting` inputs): the kiosk started
/// writing (she picks up the pen), then the note finished, sent to the family (she posts
/// the letter) or not (she puts the pen down). `finished` follows every `writingStarted`.
public enum NoteEvent: Equatable, Sendable {
    case writingStarted
    case finished(sent: Bool)
}

/// Fans note events out to any number of listeners (the room, the screen, tests).
/// Main-actor only; a listener that stops iterating is dropped.
@MainActor
public final class NoteEventHub {
    private var listeners: [Int: AsyncStream<NoteEvent>.Continuation] = [:]
    private var nextId = 0

    public init() {}

    /// A new stream of the events from now on (no replay).
    public func events() -> AsyncStream<NoteEvent> {
        let (stream, continuation) = AsyncStream.makeStream(of: NoteEvent.self, bufferingPolicy: .bufferingNewest(16))
        nextId += 1
        let id = nextId
        listeners[id] = continuation
        continuation.onTermination = { [weak self] _ in
            Task { @MainActor in self?.listeners.removeValue(forKey: id) }
        }
        return stream
    }

    public func send(_ event: NoteEvent) {
        listeners.values.forEach { $0.yield(event) }
    }

    public var listenerCount: Int { listeners.count }
}
