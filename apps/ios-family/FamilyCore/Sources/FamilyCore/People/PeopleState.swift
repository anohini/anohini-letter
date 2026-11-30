import Foundation

/// Where a person's portrait stands on this phone.
public enum PortraitStatus: Sendable, Equatable {
    /// Being drawn on this phone ("Ano is drawing Ken...").
    case drawing
    /// The last drawing on this phone failed ("Couldn't draw the picture now.").
    case failed
    case drawn
    /// No portrait yet, and none being drawn here.
    case missing
}

/// One person as the screens show them: the person, their portrait (if any), where the
/// portrait stands and who added them.
public struct PersonEntry: Sendable, Equatable, Identifiable {
    public let person: Person
    public let portrait: Portrait?
    public let status: PortraitStatus
    public let origin: PersonOrigin?

    public init(person: Person, portrait: Portrait?, status: PortraitStatus, origin: PersonOrigin?) {
        self.person = person
        self.portrait = portrait
        self.status = status
        self.origin = origin
    }

    public var id: String { person.id }
    public var name: String { person.name }
}

/// A home's people on this phone: the live list (in the order they were added) and portraits,
/// the portraits being drawn here and those whose drawing failed here, and the uids that tell
/// who added whom. Every transition returns a new value.
public struct PeopleState: Sendable, Equatable {
    public private(set) var list: [Person] = []
    public private(set) var listLoaded = false
    public private(set) var portraits: [String: Portrait] = [:]
    public private(set) var portraitsLoaded = false
    public private(set) var drawing: Set<String> = []
    public private(set) var failed: Set<String> = []
    public private(set) var myUid: String?
    public private(set) var kioskUid: String?

    public init() {}

    /// Both listeners have answered: the list and the portraits are known.
    public var isLoaded: Bool { listLoaded && portraitsLoaded }

    /// Known, and room for one more.
    public var canAdd: Bool { listLoaded && canAddPerson(list) }

    public var entries: [PersonEntry] {
        list.map(entry(for:))
    }

    public func entry(_ personId: String) -> PersonEntry? {
        list.first { $0.id == personId }.map(entry(for:))
    }

    private func entry(for person: Person) -> PersonEntry {
        let portrait = portraits[person.id]
        let status: PortraitStatus =
            if drawing.contains(person.id) { .drawing }
            else if failed.contains(person.id) { .failed }
            else if portrait != nil { .drawn }
            else { .missing }
        return PersonEntry(person: person, portrait: portrait, status: status, origin: personOrigin(person, myUid: myUid, kioskUid: kioskUid))
    }

    /// The listener's list. A failure note of someone gone goes with them.
    public func withList(_ people: [Person]) -> PeopleState {
        var next = self
        next.list = peopleInOrder(people)
        next.listLoaded = true
        next.failed = failed.filter { id in people.contains { $0.id == id } }
        return next
    }

    /// A person this phone just added, shown before the listener brings them (it usually has).
    public func including(_ person: Person) -> PeopleState {
        guard !list.contains(where: { $0.id == person.id }) else { return self }
        var next = self
        next.list = peopleInOrder(list + [person])
        return next
    }

    /// The listener's portraits. A new portrait (drawn anywhere) clears a failure here.
    public func withPortraits(_ list: [Portrait]) -> PeopleState {
        var next = self
        next.portraits = Dictionary(list.map { ($0.personId, $0) }, uniquingKeysWith: { _, last in last })
        next.portraitsLoaded = true
        next.failed = failed.filter { id in next.portraits[id] == portraits[id] }
        return next
    }

    public func withUids(my myUid: String?, kiosk kioskUid: String?) -> PeopleState {
        var next = self
        next.myUid = myUid ?? self.myUid
        next.kioskUid = kioskUid ?? self.kioskUid
        return next
    }

    public func drawingStarted(_ personId: String) -> PeopleState {
        var next = self
        next.drawing = drawing.union([personId])
        next.failed = failed.subtracting([personId])
        return next
    }

    /// The drawing of `personId` ended: a drawn portrait shows at once (the listener brings it too).
    public func drawingFinished(_ personId: String, outcome: PortraitDrawOutcome) -> PeopleState {
        var next = self
        next.drawing = drawing.subtracting([personId])
        switch outcome {
        case let .drawn(portrait):
            next.portraits = portraits.merging([personId: portrait]) { _, new in new }
        case .noImage, .failed:
            next.failed = failed.union([personId])
        }
        return next
    }

    /// Drawing stopped without an outcome (the person was removed, or the home closed).
    public func drawingCancelled(_ personId: String) -> PeopleState {
        var next = self
        next.drawing = drawing.subtracting([personId])
        return next
    }

    /// Removed on this phone: gone at once (the listener agrees).
    public func removing(_ personId: String) -> PeopleState {
        var next = self
        next.list = list.filter { $0.id != personId }
        next.portraits = portraits.filter { $0.key != personId }
        next.drawing = drawing.subtracting([personId])
        next.failed = failed.subtracting([personId])
        return next
    }
}
