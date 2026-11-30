import Foundation
@testable import KioskCore

/// A tiny "JPEG" (the SOI marker and a byte) for stored photos and drawings.
func fakeJpeg(_ byte: UInt8) -> Data { Data([0xFF, 0xD8, byte]) }

func fakePerson(_ id: String, _ name: String, addedAt: Int64 = 1_000, face: UInt8 = 1) -> Person {
    Person(id: id, name: name, face: fakeJpeg(face), addedAtMillis: addedAt, addedBy: "family-uid")
}

func fakePortrait(_ personId: String, createdAt: Int64 = 2_000, image: UInt8 = 9) -> Portrait {
    Portrait(personId: personId, image: fakeJpeg(image), createdAtMillis: createdAt)
}

/// Firestore's people and portraits as two hand-fed listeners, and every write.
@MainActor
final class FakePeopleRepository: PeopleRepository {
    enum Write: Equatable {
        case add(name: String, face: Data)
        case replace(personId: String, name: String, face: Data)
        case portrait(personId: String, image: Data, model: String)
        case forget(personId: String)
    }

    private(set) var writes: [Write] = []
    private(set) var listenedHouseholds: [String] = []
    var failWrites = false
    private var peopleListeners: [AsyncThrowingStream<[Person], any Error>.Continuation] = []
    private var portraitListeners: [AsyncThrowingStream<[String: Portrait], any Error>.Continuation] = []
    private var nextId = 0

    func people(householdId: String) -> AsyncThrowingStream<[Person], any Error> {
        listenedHouseholds.append(householdId)
        let (stream, continuation) = AsyncThrowingStream.makeStream(of: [Person].self, throwing: (any Error).self)
        peopleListeners.append(continuation)
        return stream
    }

    func portraits(householdId: String) -> AsyncThrowingStream<[String: Portrait], any Error> {
        let (stream, continuation) = AsyncThrowingStream.makeStream(of: [String: Portrait].self, throwing: (any Error).self)
        portraitListeners.append(continuation)
        return stream
    }

    func emitPeople(_ people: [Person]) {
        peopleListeners.forEach { $0.yield(people) }
    }

    func emitPortraits(_ portraits: [Portrait]) {
        let map = Dictionary(uniqueKeysWithValues: portraits.map { ($0.personId, $0) })
        portraitListeners.forEach { $0.yield(map) }
    }

    func failPeopleListeners() {
        peopleListeners.forEach { $0.finish(throwing: TestFailure(message: "listener failed")) }
        peopleListeners = []
    }

    var peopleListenerCount: Int { peopleListeners.count }

    func addPerson(householdId: String, name: String, face: Data) async throws -> String {
        try check()
        writes.append(.add(name: name, face: face))
        nextId += 1
        return "new-\(nextId)"
    }

    func replaceFace(householdId: String, personId: String, name: String, face: Data) async throws {
        try check()
        writes.append(.replace(personId: personId, name: name, face: face))
    }

    func savePortrait(householdId: String, personId: String, image: Data, model: String) async throws {
        try check()
        writes.append(.portrait(personId: personId, image: image, model: model))
    }

    func forget(householdId: String, personId: String) async throws {
        try check()
        writes.append(.forget(personId: personId))
    }

    var portraitWrites: [String] {
        writes.compactMap { if case .portrait(let id, _, _) = $0 { id } else { nil } }
    }

    private func check() throws {
        if failWrites { throw TestFailure(message: "write failed") }
    }
}

/// The image model: records every call; answers in order from `answers` (then a drawing);
/// `hold()` keeps calls waiting until `release()`.
@MainActor
final class FakePainter: PortraitPainter {
    nonisolated let modelName = "test-image-model"
    private(set) var prompts: [String] = []
    /// Each call's images, in the order they were sent.
    private(set) var images: [[Data]] = []
    var answers: [Result<Data?, TestFailure>] = []
    private var held = false
    private var waiting: [CheckedContinuation<Void, Never>] = []

    func hold() { held = true }

    func release() {
        held = false
        let released = waiting
        waiting = []
        released.forEach { $0.resume() }
    }

    var calls: Int { prompts.count }

    /// Each call's first image: the face photo.
    var faces: [Data] { images.compactMap(\.first) }

    func paint(prompt: String, images: [Data]) async throws -> Data? {
        prompts.append(prompt)
        self.images.append(images)
        if held {
            await withCheckedContinuation { waiting.append($0) }
        }
        let answer = answers.isEmpty ? .success(fakeJpeg(0x77)) : answers.removeFirst()
        return try answer.get()
    }
}

/// What the controller logged.
@MainActor
final class LogLines {
    private(set) var lines: [String] = []

    func append(_ line: String) { lines.append(line) }
}

/// A stand-in for the bundled style reference drawing.
let fakeStyleReference = fakeJpeg(0x5A)

/// A PeopleController on fakes, running on household "home-1" once `start()`ed.
@MainActor
final class PeopleHarness {
    let repository = FakePeopleRepository()
    let painter = FakePainter()
    let time = FakeTime()
    let logs = LogLines()
    let controller: PeopleController
    private var runTask: Task<Void, Never>?

    init(styleReference: Data? = fakeStyleReference) {
        let time = self.time
        let logs = self.logs
        controller = PeopleController(
            repository: repository,
            painter: painter,
            styleReference: styleReference,
            clock: { time.now },
            sleep: { try await time.sleep($0) },
            log: { message, _ in logs.append(message) }
        )
    }

    func start(_ householdId: String = "home-1") async {
        let controller = controller
        runTask = Task { await controller.run(householdId: householdId) }
        await settle()
    }

    /// Both listeners answer, so the start-up drawing runs.
    func load(people: [Person], portraits: [Portrait] = []) async {
        repository.emitPeople(people)
        repository.emitPortraits(portraits)
        await settle()
    }

    func stop() async {
        runTask?.cancel()
        await runTask?.value
    }

    func shot(_ shot: FaceShot) -> @MainActor () async -> FaceShot {
        { shot }
    }
}
