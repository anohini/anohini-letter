import Foundation
@testable import FamilyCore

/// Android's `FakePicturePainter`. Tests run one call at a time, so the lock only satisfies Sendable.
final class FakePicturePainter: PicturePainter, @unchecked Sendable {
    let modelName = "test-image-model"
    private let lock = NSLock()
    private var _reply: Data? = Data([0xFF, 0xD8, 7, 7])
    private var _failure: (any Error)?
    private var _requests: [PaintRequest] = []

    var reply: Data? {
        get { lock.withLock { _reply } }
        set { lock.withLock { _reply = newValue } }
    }

    var failure: (any Error)? {
        get { lock.withLock { _failure } }
        set { lock.withLock { _failure = newValue } }
    }

    var requests: [PaintRequest] { lock.withLock { _requests } }

    func paint(_ request: PaintRequest) async throws -> Data? {
        try lock.withLock {
            _requests.append(request)
            if let failure = _failure { throw failure }
            return _reply
        }
    }
}

/// Android's `FakePictureRepository`.
final class FakePictureRepository: PictureRepository, @unchecked Sendable {
    private let lock = NSLock()
    /// (householdId, day) to picture.
    private var _stored: [String: Illustration] = [:]
    private var _created: [(String, Illustration)] = []

    var findFailure: (any Error)?
    var createFailure: (any Error)?
    /// Simulates another phone having drawn the day just before us.
    var theirsOnCreateFailure: Illustration?

    var created: [(String, Illustration)] { lock.withLock { _created } }

    func store(_ illustration: Illustration, householdId: String) {
        lock.withLock { _stored[key(householdId, illustration.day)] = illustration }
    }

    func findIllustration(householdId: String, day: LocalDay) async throws -> Illustration? {
        try lock.withLock {
            if let findFailure { throw findFailure }
            return _stored[key(householdId, day)]
        }
    }

    func createIllustration(householdId: String, illustration: Illustration) async throws {
        try lock.withLock {
            if let createFailure {
                if let theirs = theirsOnCreateFailure { _stored[key(householdId, illustration.day)] = theirs }
                throw createFailure
            }
            _created.append((householdId, illustration))
            _stored[key(householdId, illustration.day)] = illustration
        }
    }

    private func key(_ householdId: String, _ day: LocalDay) -> String {
        "\(householdId)/\(day)"
    }
}

struct PictureTestError: Error {}

extension LetterScene {
    /// Kotlin's `copy` for the picture tests.
    func copy(place: String? = nil, activity: String? = nil, objects: [String]? = nil, timeOfDay: TimeOfDay? = nil, people: [String]? = nil) -> LetterScene {
        LetterScene(
            place: place ?? self.place,
            activity: activity ?? self.activity,
            objects: objects ?? self.objects,
            timeOfDay: timeOfDay ?? self.timeOfDay,
            people: people ?? self.people
        )
    }
}

/// The home's people in memory: records every write, and can fail or hang on demand.
final class FakePeopleRepository: PeopleRepository, @unchecked Sendable {
    private let lock = NSLock()
    private var _added: [(householdId: String, personId: String, name: String, face: Data)] = []
    private var _portraits: [(String, Portrait)] = []
    private var _removed: [(String, String)] = []
    private var _nextId = 0

    var addFailure: (any Error)?
    var portraitFailure: (any Error)?
    var removeFailure: (any Error)?
    /// Writes never answer (offline): the flow leaves them to the queue.
    var hangs = false

    var added: [(householdId: String, personId: String, name: String, face: Data)] { lock.withLock { _added } }
    var portraits: [(String, Portrait)] { lock.withLock { _portraits } }
    var removed: [(String, String)] { lock.withLock { _removed } }

    func newPersonId(householdId: String) -> String {
        lock.withLock {
            _nextId += 1
            return "person-\(_nextId)"
        }
    }

    func addPerson(householdId: String, personId: String, name: String, face: Data) async throws {
        try await hangIfAsked()
        try lock.withLock {
            if let addFailure { throw addFailure }
            _added.append((householdId, personId, name, face))
        }
    }

    func savePortrait(householdId: String, portrait: Portrait) async throws {
        try await hangIfAsked()
        try lock.withLock {
            if let portraitFailure { throw portraitFailure }
            _portraits.append((householdId, portrait))
        }
    }

    func removePerson(householdId: String, personId: String) async throws {
        try await hangIfAsked()
        try lock.withLock {
            if let removeFailure { throw removeFailure }
            _removed.append((householdId, personId))
        }
    }

    private func hangIfAsked() async throws {
        if lock.withLock({ hangs }) { try await Task.sleep(nanoseconds: 5_000_000_000) }
    }
}

/// A small stand-in JPEG (the SOI marker and a few bytes).
func fakeJpeg(_ marker: UInt8, count: Int = 8) -> Data {
    Data([0xFF, 0xD8] + [UInt8](repeating: marker, count: max(count - 2, 1)))
}

func person(_ id: String, _ name: String, addedBy: String = "uid-kiosk", at millis: Int64? = 1) -> Person {
    Person(id: id, name: name, face: fakeJpeg(1), addedBy: addedBy, addedAtMillis: millis)
}

func portrait(_ personId: String, _ marker: UInt8 = 9) -> Portrait {
    Portrait(personId: personId, jpeg: fakeJpeg(marker), model: "m")
}
