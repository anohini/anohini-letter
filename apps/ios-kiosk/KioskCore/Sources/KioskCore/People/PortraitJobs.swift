import Foundation

/// The terminal's portrait drawings, one at a time: the person being drawn (`running`), the
/// ones waiting (`queue`, the next first) and when each person's last drawing failed
/// (`failures`, wall-clock ms). Pure and immutable: every step returns a copy; a step that
/// does not apply returns the jobs as they are.
public struct PortraitJobs: Equatable, Sendable {
    public let running: String?
    public let queue: [String]
    public let failures: [String: Int64]

    public init(running: String? = nil, queue: [String] = [], failures: [String: Int64] = [:]) {
        self.running = running
        self.queue = queue
        self.failures = failures
    }

    /// Being drawn now, or waiting to be.
    public func isDrawing(_ personId: String) -> Bool {
        running == personId || queue.contains(personId)
    }

    /// Asks for a drawing of `personId`: `first` (a tap on "Take photo" or "Draw again")
    /// goes ahead of the quiet start-up drawings. Ignored while that person is already
    /// drawn or waiting. A new drawing clears the person's last failure.
    public func enqueued(_ personId: String, first: Bool) -> PortraitJobs {
        guard !isDrawing(personId) else { return self }
        let queue = first ? [personId] + queue : queue + [personId]
        return PortraitJobs(running: running, queue: queue, failures: failures.filter { $0.key != personId })
    }

    /// The next drawing, when nothing is running: the jobs with it running, and its person.
    public func next() -> (jobs: PortraitJobs, personId: String)? {
        guard running == nil, let personId = queue.first else { return nil }
        return (PortraitJobs(running: personId, queue: Array(queue.dropFirst()), failures: failures), personId)
    }

    /// The running drawing of `personId` ended; `failedAtMillis` when it failed.
    public func finished(_ personId: String, failedAtMillis: Int64?) -> PortraitJobs {
        guard running == personId else { return self }
        let failures = failedAtMillis.map { at in self.failures.merging([personId: at]) { _, new in new } } ?? self.failures
        return PortraitJobs(running: nil, queue: queue, failures: failures)
    }

    /// Only the people in `personIds` remain (the others were forgotten, here or on a family
    /// phone): their waiting drawings and failures go. A running drawing finishes, unsaved.
    public func keeping(_ personIds: Set<String>) -> PortraitJobs {
        PortraitJobs(
            running: running,
            queue: queue.filter(personIds.contains),
            failures: failures.filter { personIds.contains($0.key) }
        )
    }
}

/// What a person's portrait tile shows.
public enum PortraitStatus: Equatable, Sendable {
    /// Being drawn now or waiting: a spinner, "Ano is drawing <Name>...".
    case drawing
    /// The last drawing failed after the stored portrait (if any): "Couldn't draw the picture now."
    case failed
    /// The stored portrait.
    case drawn
    /// No portrait and nothing drawing.
    case missing
}

/// Drawing first; then a failure newer than the stored portrait (a portrait drawn later, on
/// a family phone for example, wins); then the portrait.
public func portraitStatus(personId: String, portrait: Portrait?, jobs: PortraitJobs) -> PortraitStatus {
    if jobs.isDrawing(personId) { return .drawing }
    if let failedAt = jobs.failures[personId], failedAt >= (portrait?.createdAtMillis ?? Int64.min) { return .failed }
    return portrait == nil ? .missing : .drawn
}

/// One person as the People screens show them: their name, photo, portrait and its status.
public struct PersonEntry: Equatable, Sendable, Identifiable {
    public let id: String
    public let name: String
    public let face: Data
    public let portrait: Data?
    public let status: PortraitStatus

    public init(id: String, name: String, face: Data, portrait: Data?, status: PortraitStatus) {
        self.id = id
        self.name = name
        self.face = face
        self.portrait = portrait
        self.status = status
    }

    /// "Draw again" works unless a drawing of this person is running or waiting.
    public var canDrawAgain: Bool { status != .drawing }
}

/// The People screens' list, in `people` order.
public func personEntries(people: [Person], portraits: [String: Portrait], jobs: PortraitJobs) -> [PersonEntry] {
    people.map { person in
        let portrait = portraits[person.id]
        return PersonEntry(
            id: person.id,
            name: person.name,
            face: person.face,
            portrait: portrait?.image,
            status: portraitStatus(personId: person.id, portrait: portrait, jobs: jobs)
        )
    }
}
