import Foundation
import Testing
@testable import FamilyCore

/// Encodes "ok" bytes; "big" is too large; anything else is unreadable.
private struct FakeEncoder: PhotoEncoder {
    func encode(_ data: Data) throws -> EncodedPhoto {
        switch String(decoding: data, as: UTF8.self) {
        case "ok": EncodedPhoto(jpeg: Data([1, 2, 3]), width: 4, height: 3)
        case "big": throw PhotoError.tooLarge
        default: throw PhotoError.unreadable
        }
    }
}

/// Records writes; a home in `failing` refuses, a home in `hanging` never answers.
private final class FakePhotoRepository: PhotoRepository, @unchecked Sendable {
    var failing: Set<String> = []
    var hanging: Set<String> = []
    let writes = Locked<[String]>([])

    func add(householdId: String, photo: EncodedPhoto, note: PhotoNote?) async throws {
        if failing.contains(householdId) { throw RemoteFailure(.denied) }
        if hanging.contains(householdId) { try await Task.sleep(nanoseconds: 10_000_000_000) }
        writes.update { $0.append("\(householdId):\(note?.text ?? "-")") }
    }

    func recent(householdId: String) -> AsyncThrowingStream<[SentPhoto], any Error> {
        AsyncThrowingStream { $0.finish() }
    }

    func delete(householdId: String, photoId: String) async throws {}
}

private func picked(_ content: String) -> PickedPhoto {
    PickedPhoto { Data(content.utf8) }
}

@MainActor
private final class ProgressLog {
    var steps: [String] = []
}

@Suite("Photo sender")
struct PhotoSenderTests {
    @Test("sends each photo once to every chosen home, with the words")
    @MainActor
    func sendsToEveryHome() async {
        let repository = FakePhotoRepository()
        let log = ProgressLog()
        let report = await PhotoSender(encoder: FakeEncoder(), repository: repository).send(
            to: ["h1", "h2"], photos: [picked("ok"), picked("ok")], note: PhotoNote(text: "We won", from: "Haruto")
        ) { done, total in log.steps.append("\(done)/\(total)") }
        #expect(report == PhotoSendReport(sent: 2))
        #expect(repository.writes.get() == ["h1:We won", "h2:We won", "h1:We won", "h2:We won"])
        #expect(log.steps == ["0/2", "1/2", "2/2"])
    }

    @Test("too large, unreadable, refused and pending photos are counted apart")
    func outcomes() async {
        let repository = FakePhotoRepository()
        let sender = PhotoSender(encoder: FakeEncoder(), repository: repository, uploadTimeoutSeconds: 0.05)
        let report = await sender.send(to: ["h1"], photos: [picked("ok"), picked("big"), picked("?")], note: nil) { _, _ in }
        #expect(report == PhotoSendReport(sent: 1, tooLarge: 1, failed: 1))
        repository.hanging = ["h2"]
        #expect(await sender.send(to: ["h1", "h2"], photos: [picked("ok")], note: nil) { _, _ in } == PhotoSendReport(pending: 1))
        repository.failing = ["h1"]
        #expect(await sender.send(to: ["h1", "h2"], photos: [picked("ok")], note: nil) { _, _ in } == PhotoSendReport(failed: 1))
    }

    @Test("at most five photos; nothing without a home or a photo")
    func limits() async {
        let repository = FakePhotoRepository()
        let sender = PhotoSender(encoder: FakeEncoder(), repository: repository)
        let report = await sender.send(to: ["h1"], photos: Array(repeating: picked("ok"), count: 7), note: nil) { _, _ in }
        #expect(report.sent == maxPhotosPerSend)
        #expect(await sender.send(to: [], photos: [picked("ok")], note: nil) { _, _ in } == PhotoSendReport())
        #expect(await sender.send(to: ["h1"], photos: [], note: nil) { _, _ in } == PhotoSendReport())
    }

    @Test("one calm sentence per kind of result")
    func messages() {
        #expect(photoSendMessage(PhotoSendReport(sent: 2)) == "2 photos sent to the home frame.")
        #expect(photoSendMessage(PhotoSendReport(sent: 1), homeCount: 2) == "1 photo sent to 2 home frames.")
        #expect(photoSendMessage(PhotoSendReport(sent: 1, pending: 1, tooLarge: 2, failed: 1)) ==
            "1 photo sent to the home frame. 1 photo will be sent when the connection is back. " +
            "2 photos were too large to send, even after resizing. 1 photo couldn't be sent. Please try again.")
        #expect(photoSendMessage(PhotoSendReport(tooLarge: 1)) == "1 photo was too large to send, even after resizing.")
    }

    @Test("the send state shows progress and then the result")
    func sendState() {
        let started = PhotoSendState.started(total: 3)
        #expect(started.isSending)
        #expect(started.progressText == "Sending photo 1 of 3...")
        #expect(started.progressed(done: 3, total: 3).progressText == "Sending photo 3 of 3...")
        #expect(started.progressed(done: 1, total: 4).fraction == 0.25)
        #expect(PhotoSendState.finished("Done.") == PhotoSendState(message: "Done."))
    }
}

@Suite("Photo words")
struct PhotoNoteTests {
    @Test("one line each, 80 and 20 characters")
    func limits() {
        let draft = PhotoNoteDraft().withMessage(String(repeating: "a", count: 90) + "\n").withName("Haruto\nTanaka the third of his name")
        #expect(draft.message.count == 80)
        #expect(draft.name == "Haruto Tanaka the th")
        #expect(photoNoteCounter("We won") == "6/80")
    }

    @Test("a note only with words; a name only with a note")
    func note() {
        #expect(PhotoNoteDraft(message: "  ", name: "Haruto").photoNote == nil)
        #expect(PhotoNoteDraft(message: " We won ", name: " ").photoNote == PhotoNote(text: "We won", from: nil))
        #expect(PhotoNoteDraft(message: "We won", name: "Haruto").photoNote == PhotoNote(text: "We won", from: "Haruto"))
        #expect(photoNoteFields(nil).isEmpty)
        #expect(photoNoteFields(PhotoNote(text: "We won", from: nil)) == ["note": "We won"])
        #expect(photoNoteFields(PhotoNote(text: "We won", from: "Haruto")) == ["note": "We won", "from": "Haruto"])
    }
}

@Suite("Send targets")
struct SendTargetTests {
    private let mom = Home(householdId: "h1", label: "Mom")
    private let dad = Home(householdId: "h2", label: "Dad")

    @Test("from a home's TODAY: that home, fixed")
    func single() {
        let targets = SendTargets.single(mom)
        #expect(targets.chosenIds == ["h1"])
        #expect(targets.canSend)
        #expect(!targets.showsChips)
        #expect(targets.toggling("h1") == targets)
        #expect(targets.photosHomeId == "h1")
    }

    @Test("from the overview: none chosen at first; chips toggle, in the family's order")
    func choosing() {
        let targets = SendTargets.choosing(from: HomeList([mom, dad]))
        #expect(!targets.canSend)
        #expect(targets.photosHomeId == nil)
        let both = targets.toggling("h2").toggling("h1")
        #expect(both.chosenIds == ["h1", "h2"])
        #expect(both.photosHomeId == nil)
        #expect(both.toggling("h1").chosenIds == ["h2"])
        #expect(both.toggling("h1").photosHomeId == "h2")
        #expect(targets.toggling("unknown") == targets)
    }

    @Test("a home removed meanwhile is dropped")
    func removed() {
        let both = SendTargets.choosing(from: HomeList([mom, dad])).toggling("h1").toggling("h2")
        let after = both.within(HomeList([dad]))
        #expect(after.homes == [dad])
        #expect(after.chosenIds == ["h2"])
    }
}

@Suite("Photo viewer")
struct PhotoViewingTests {
    @Test("fits the whole photo into the viewer")
    func fits() {
        #expect(fittedSize(photoWidth: 1280, photoHeight: 960, viewWidth: 400, viewHeight: 800) == FittedSize(width: 400, height: 300))
        #expect(fittedSize(photoWidth: 0, photoHeight: 960, viewWidth: 400, viewHeight: 800) == FittedSize(width: 400, height: 800))
    }

    @Test("zooms between 1x and 4x and pans only as far as the photo reaches")
    func zooms() {
        let fitted = FittedSize(width: 400, height: 300)
        let zoomed = PhotoZoom().transformed(zoom: 2, panX: 500, panY: -500, fitted: fitted, viewWidth: 400, viewHeight: 800)
        #expect(zoomed.scale == 2)
        #expect(zoomed.offsetX == 200)
        #expect(zoomed.offsetY == 0)
        #expect(zoomed.transformed(zoom: 10, panX: 0, panY: 0, fitted: fitted, viewWidth: 400, viewHeight: 800).scale == photoMaxZoom)
        #expect(zoomed.transformed(zoom: 0.1, panX: 0, panY: 0, fitted: fitted, viewWidth: 400, viewHeight: 800) == PhotoZoom())
    }

    @Test("shows the tapped photo while the family still has it")
    func chosen() {
        let photos = [SentPhoto(id: "p1", addedAtMillis: 1, jpeg: Data())]
        #expect(photoToView(photos, photoId: "p1")?.id == "p1")
        #expect(photoToView(photos, photoId: "p2") == nil)
        #expect(photoToView(photos, photoId: nil) == nil)
    }
}
