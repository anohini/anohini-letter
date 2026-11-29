import Foundation
import Testing
@testable import FamilyCore

/// Encodes "ok" bytes; "big" is too large; anything else is unreadable.
struct FakeEncoder: PhotoEncoder {
    func encode(_ data: Data) throws -> EncodedPhoto {
        switch String(decoding: data, as: UTF8.self) {
        case "ok": EncodedPhoto(jpeg: Data([1, 2, 3]), width: 4, height: 3)
        case "big": throw PhotoError.tooLarge
        default: throw PhotoError.unreadable
        }
    }
}

/// Records writes; a home in `failing` refuses, a home in `hanging` never answers.
final class FakePhotoRepository: PhotoRepository, @unchecked Sendable {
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

func picked(_ content: String) -> PickedPhoto {
    PickedPhoto { Data(content.utf8) }
}

/// "ok" resized; "big" too large even resized; anything else unreadable.
let fakeEncoder: any PhotoEncoder = FakeEncoder()

let resized = EncodedPhoto(jpeg: Data([1, 2, 3]), width: 4, height: 3)

@Suite("Photo sender")
struct PhotoSenderTests {
    private let mom = Home(householdId: "h1", label: "Mom")
    private let dad = Home(householdId: "h2", label: "Dad")

    @Test("a picked photo is read and resized right away; nothing is written")
    func prepares() async {
        #expect(await preparePhoto(picked("ok"), encoder: fakeEncoder) == .ready(resized))
        #expect(await preparePhoto(picked("big"), encoder: fakeEncoder) == .failed(.tooLarge))
        #expect(await preparePhoto(picked("?"), encoder: fakeEncoder) == .failed(.unreadable))
        let broken = PickedPhoto { throw RemoteFailure(.network) }
        #expect(await preparePhoto(broken, encoder: fakeEncoder) == .failed(.unreadable))
    }

    @Test("sends the one photo to every chosen home, with the words")
    func sendsToEveryHome() async {
        let repository = FakePhotoRepository()
        let result = await PhotoSender(repository: repository).send(resized, to: ["h1", "h2"], note: PhotoNote(text: "We won", from: "Haruto"))
        #expect(result == PhotoSendResult(sent: ["h1", "h2"]))
        #expect(repository.writes.get() == ["h1:We won", "h2:We won"])
    }

    @Test("a refused home does not stop the others; a slow one is left to the offline queue")
    func outcomes() async {
        let repository = FakePhotoRepository()
        repository.failing = ["h1"]
        repository.hanging = ["h3"]
        let sender = PhotoSender(repository: repository, uploadTimeoutSeconds: 0.05)
        let result = await sender.send(resized, to: ["h1", "h2", "h3"], note: nil)
        #expect(result == PhotoSendResult(sent: ["h2"], pending: ["h3"], failed: ["h1"]))
        #expect(repository.writes.get() == ["h2:-"])
        #expect(await sender.send(resized, to: [], note: nil) == PhotoSendResult())
    }

    @Test("names the home, or counts the frames")
    func messages() {
        let homes = [mom, dad]
        #expect(photoSendMessage(PhotoSendResult(sent: ["h1"]), homes: homes) == "Sent to Mom.")
        #expect(photoSendMessage(PhotoSendResult(sent: ["h1", "h2"]), homes: homes) == "Sent to 2 home frames.")
        #expect(photoSendMessage(PhotoSendResult(pending: ["h2"]), homes: homes) == "Will reach Dad when the connection is back.")
        #expect(photoSendMessage(PhotoSendResult(sent: ["h1"], failed: ["h2"]), homes: homes) ==
            "Sent to Mom. Couldn't send to Dad. Please try again.")
        #expect(photoSendMessage(PhotoSendResult(failed: ["gone"]), homes: homes) == "Couldn't send to the home frame. Please try again.")
        #expect(photoPrepareMessage(.tooLarge) == "This photo is too large to send, even after resizing.")
        #expect(photoPrepareMessage(.unreadable) == "This photo couldn't be opened.")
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

    @Test("after a send the words are cleared and the name stays")
    func afterSend() {
        #expect(PhotoNoteDraft(message: "We won", name: "Haruto").clearingMessage() == PhotoNoteDraft(name: "Haruto"))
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

    @Test("after a send that missed a home, only that one stays chosen")
    func keepingChosen() {
        let both = SendTargets.choosing(from: HomeList([mom, dad])).toggling("h1").toggling("h2")
        #expect(both.keepingChosen(["h2"]).chosenIds == ["h2"])
        #expect(both.keepingChosen(["h2"]).homes == [mom, dad])
        #expect(SendTargets.single(mom).keepingChosen(["h1"]) == SendTargets.single(mom))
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
