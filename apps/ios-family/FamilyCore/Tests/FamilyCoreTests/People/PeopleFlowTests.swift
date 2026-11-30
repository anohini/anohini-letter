import Foundation
import Testing
@testable import FamilyCore

/// Adding a person, drawing their portrait (again), removing them.
@Suite("People flow")
struct PeopleFlowTests {

    private let repository = FakePeopleRepository()
    private let painter = FakePicturePainter()
    /// A stand-in for the bundled style reference drawing.
    private let styleReference = fakeJpeg(0x5A, count: 32)
    private var flow: PeopleFlow {
        PeopleFlow(repository: repository, painter: painter, styleReference: styleReference, writeTimeoutSeconds: 0.2)
    }
    private let face = EncodedPhoto(jpeg: fakeJpeg(7, count: 64), width: 576, height: 768)
    private let ken = person("p-ken", "Ken")

    @Test("a person is written with the trimmed name and the face, under a new ID")
    func adds() async {
        let outcome = await flow.add(householdId: "h1", rawName: "  Yui ", face: face, people: [ken])
        #expect(outcome == .added(Person(id: "person-1", name: "Yui", face: face.jpeg, addedBy: "")))
        let added = repository.added
        #expect(added.count == 1)
        #expect(added.first?.householdId == "h1")
        #expect(added.first?.personId == "person-1")
        #expect(added.first?.name == "Yui")
        #expect(added.first?.face == face.jpeg)
    }

    @Test("adding draws nothing by itself: the name never reaches the model")
    func noModel() async {
        _ = await flow.add(householdId: "h1", rawName: "Yui", face: face, people: [])
        #expect(painter.requests.isEmpty)
    }

    @Test("a bad name, a name taken, a full home or an unusable face writes nothing")
    func refused() async {
        #expect(await flow.add(householdId: "h1", rawName: "Yui2", face: face, people: []) == .invalidName)
        #expect(await flow.add(householdId: "h1", rawName: "ken", face: face, people: [ken]) == .nameTaken)
        let four = [ken, person("p2", "Hana"), person("p3", "Yui"), person("p4", "Sora")]
        #expect(await flow.add(householdId: "h1", rawName: "Mio", face: face, people: four) == .full)
        let notJpeg = EncodedPhoto(jpeg: Data("png".utf8), width: 1, height: 1)
        #expect(await flow.add(householdId: "h1", rawName: "Mio", face: notJpeg, people: []) == .faceUnusable)
        let tooLarge = EncodedPhoto(jpeg: Data([0xFF, 0xD8]) + Data(repeating: 1, count: maxFaceJpegBytes), width: 1, height: 1)
        #expect(await flow.add(householdId: "h1", rawName: "Mio", face: tooLarge, people: []) == .faceUnusable)
        #expect(repository.added.isEmpty)
    }

    @Test("a refused write is reported with its kind")
    func writeFails() async {
        repository.addFailure = RemoteFailure(.denied)
        #expect(await flow.add(householdId: "h1", rawName: "Yui", face: face, people: []) == .failed(.denied))
        repository.addFailure = PictureTestError()
        #expect(await flow.add(householdId: "h1", rawName: "Yui", face: face, people: []) == .failed(.other))
    }

    @Test("a write with no answer (offline) is left to the queue and taken as added")
    func offline() async {
        repository.hangs = true
        let outcome = await flow.add(householdId: "h1", rawName: "Yui", face: face, people: [])
        #expect(outcome == .added(Person(id: "person-1", name: "Yui", face: face.jpeg, addedBy: "")))
    }

    @Test("the portrait is drawn from the style reference, then the stored face, with the character template, 1:1")
    func portraitFromFace() async {
        let outcome = await flow.drawPortrait(householdId: "h1", person: ken)
        let sent = painter.requests
        #expect(sent.count == 1)
        #expect(sent.first?.kind == .portrait)
        #expect(sent.first?.prompt == characterPrompt())
        #expect(sent.first?.references == [ken.face, styleReference])
        #expect(sent.first?.prompt.contains("Ken") == false)
        let expected = Portrait(personId: "p-ken", jpeg: painter.reply!, model: "test-image-model")
        #expect(outcome == .drawn(expected))
        #expect(repository.portraits.count == 1)
        #expect(repository.portraits.first?.0 == "h1")
        #expect(repository.portraits.first?.1 == expected)
    }

    @Test("drawing again sends the style reference and the stored face once more and replaces the portrait")
    func drawAgain() async {
        _ = await flow.drawPortrait(householdId: "h1", person: ken)
        painter.reply = fakeJpeg(8)
        _ = await flow.drawPortrait(householdId: "h1", person: ken)
        #expect(painter.requests.map(\.references) == [[ken.face, styleReference], [ken.face, styleReference]])
        #expect(repository.portraits.map(\.1.jpeg) == [Data([0xFF, 0xD8, 7, 7]), fakeJpeg(8)])
    }

    @Test("without the style reference no portrait is drawn: nothing goes to the model")
    func noStyleReference() async {
        let flow = PeopleFlow(repository: repository, painter: painter, styleReference: nil, writeTimeoutSeconds: 0.2)
        #expect(await flow.drawPortrait(householdId: "h1", person: ken) == .failed(.other))
        #expect(painter.requests.isEmpty)
        #expect(repository.portraits.isEmpty)
    }

    @Test("no image from the model stores nothing")
    func noImage() async {
        painter.reply = nil
        #expect(await flow.drawPortrait(householdId: "h1", person: ken) == .noImage)
        #expect(repository.portraits.isEmpty)
    }

    @Test("model and write failures are reported with their kind")
    func portraitFailures() async {
        painter.failure = RemoteFailure(.network)
        #expect(await flow.drawPortrait(householdId: "h1", person: ken) == .failed(.network))
        painter.failure = nil
        repository.portraitFailure = RemoteFailure(.denied)
        #expect(await flow.drawPortrait(householdId: "h1", person: ken) == .failed(.denied))
    }

    @Test("a drawing cancelled meanwhile (the person was removed) stores no portrait")
    func cancelled() async {
        let flow = self.flow
        let ken = self.ken
        let task = Task {
            withUnsafeCurrentTask { $0?.cancel() }
            return await flow.drawPortrait(householdId: "h1", person: ken)
        }
        #expect(await task.value == .failed(.other))
        #expect(repository.portraits.isEmpty)
    }

    @Test("removing deletes the person with the portrait, and says whether it worked")
    func remove() async {
        #expect(await flow.remove(householdId: "h1", personId: "p-ken"))
        #expect(repository.removed.map(\.1) == ["p-ken"])
        repository.removeFailure = RemoteFailure(.network)
        #expect(await flow.remove(householdId: "h1", personId: "p-ken") == false)
        repository.removeFailure = nil
        repository.hangs = true
        #expect(await flow.remove(householdId: "h1", personId: "p-ken"))
    }
}
