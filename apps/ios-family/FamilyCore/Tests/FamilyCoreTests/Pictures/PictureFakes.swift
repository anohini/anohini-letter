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
    private var _savedCharacters: [(String, Data)] = []
    private var _removed: [String] = []

    var findFailure: (any Error)?
    var createFailure: (any Error)?
    /// Simulates another phone having drawn the day just before us.
    var theirsOnCreateFailure: Illustration?
    var saveFailure: (any Error)?
    var removeFailure: (any Error)?

    var created: [(String, Illustration)] { lock.withLock { _created } }
    var savedCharacters: [(String, Data)] { lock.withLock { _savedCharacters } }
    var removed: [String] { lock.withLock { _removed } }

    func store(_ illustration: Illustration, householdId: String) {
        lock.withLock { _stored[key(householdId, illustration.day)] = illustration }
    }

    func saveCharacter(householdId: String, jpeg: Data) async throws {
        try lock.withLock {
            if let saveFailure { throw saveFailure }
            _savedCharacters.append((householdId, jpeg))
        }
    }

    func removeCharacter(householdId: String) async throws {
        try lock.withLock {
            if let removeFailure { throw removeFailure }
            _removed.append(householdId)
        }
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
    func copy(place: String? = nil, activity: String? = nil, objects: [String]? = nil, timeOfDay: TimeOfDay? = nil) -> LetterScene {
        LetterScene(
            place: place ?? self.place,
            activity: activity ?? self.activity,
            objects: objects ?? self.objects,
            timeOfDay: timeOfDay ?? self.timeOfDay
        )
    }
}

/// Android's `FakePhotoEncoder`: records each photo and gives a small JPEG back.
final class FakeCharacterPhotoEncoder: PhotoEncoder, @unchecked Sendable {
    private let lock = NSLock()
    private var _encoded: [Data] = []
    var failure: (any Error)?

    var encoded: [Data] { lock.withLock { _encoded } }

    func encode(_ data: Data) throws -> EncodedPhoto {
        try lock.withLock {
            _encoded.append(data)
            if let failure { throw failure }
            return EncodedPhoto(jpeg: Data(repeating: 0xEE, count: 16), width: 4, height: 4)
        }
    }
}
