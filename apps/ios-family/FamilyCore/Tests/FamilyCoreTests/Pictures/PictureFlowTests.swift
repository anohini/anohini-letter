import Foundation
import Testing
@testable import FamilyCore

/// The same cases as Android's `CharacterFlowTest`.
@Suite("Character flow")
struct CharacterFlowTests {

    private let encoder = FakeCharacterPhotoEncoder()
    private let painter = FakePicturePainter()
    private let repository = FakePictureRepository()
    private var flow: CharacterFlow { CharacterFlow(encoder: encoder, painter: painter, repository: repository) }
    private let picked = Data(repeating: 0xAB, count: 32)
    private var photo: PickedPhoto {
        let picked = self.picked
        return PickedPhoto(load: { picked })
    }

    @Test("the picked photo is sent once with the character template")
    func sentOnce() async {
        let outcome = await flow.draw(photo: photo)
        #expect(encoder.encoded == [picked])
        let sent = painter.requests
        #expect(sent.count == 1)
        #expect(sent.first?.kind == .character)
        #expect(sent.first?.prompt == characterPrompt())
        // The resized photo without metadata, never the picked bytes.
        #expect(sent.first?.referenceJpeg == Data(repeating: 0xEE, count: 16))
        #expect(outcome == .drawn(painter.reply!))
    }

    @Test("drawing stores nothing, not even the photo")
    func storesNothing() async {
        _ = await flow.draw(photo: photo)
        #expect(repository.savedCharacters.isEmpty)
        #expect(repository.created.isEmpty)
    }

    @Test("a photo that cannot be read never reaches the model")
    func unreadable() async {
        #expect(await flow.draw(photo: PickedPhoto(load: { throw PictureTestError() })) == .unreadable)
        encoder.failure = PhotoError.unreadable
        #expect(await flow.draw(photo: photo) == .unreadable)
        encoder.failure = PhotoError.tooLarge
        #expect(await flow.draw(photo: photo) == .unreadable)
        #expect(painter.requests.isEmpty)
    }

    @Test("no image from the model is reported")
    func noImage() async {
        painter.reply = nil
        #expect(await flow.draw(photo: photo) == .noImage)
    }

    @Test("model failures are reported with their kind")
    func modelFailure() async {
        painter.failure = RemoteFailure(.network)
        #expect(await flow.draw(photo: photo) == .failed(.network))
        painter.failure = PictureTestError()
        #expect(await flow.draw(photo: photo) == .failed(.other))
    }

    @Test("use stores only the drawn character")
    func useStores() async {
        let drawn = Data([0xFF, 0xD8, 3])
        #expect(await flow.save(householdId: "h1", jpeg: drawn) == .saved)
        #expect(repository.savedCharacters.count == 1)
        #expect(repository.savedCharacters.first?.0 == "h1")
        #expect(repository.savedCharacters.first?.1 == drawn)
    }

    @Test("a failed save is reported with its kind")
    func failedSave() async {
        repository.saveFailure = RemoteFailure(.denied)
        #expect(await flow.save(householdId: "h1", jpeg: Data([1])) == .failed(.denied))
    }

    @Test("remove deletes the character and says whether it worked")
    func remove() async {
        #expect(await flow.remove(householdId: "h1"))
        #expect(repository.removed == ["h1"])
        repository.removeFailure = RemoteFailure(.network)
        #expect(await flow.remove(householdId: "h1") == false)
    }
}

/// The same cases as Android's `DailyPictureFlowTest`.
@Suite("Daily picture flow")
struct DailyPictureFlowTests {

    private let day = LocalDay(year: 2026, month: 11, day: 28)!
    private let scene = LetterScene(place: "sofa", activity: "resting with tea", objects: ["cup"], timeOfDay: .afternoon)
    private var request: DrawRequest { DrawRequest(day: day, scene: scene) }
    private let character = CharacterImage(jpeg: Data([0xFF, 0xD8, 42]))
    private let repository = FakePictureRepository()
    private let painter = FakePicturePainter()
    private var flow: DailyPictureFlow { DailyPictureFlow(repository: repository, painter: painter) }

    @Test("a picture already there is shown without calling the model")
    func alreadyThere() async {
        let theirs = Illustration(day: day, jpeg: Data([0xFF, 0xD8, 9]), model: "m")
        repository.store(theirs, householdId: "h1")
        #expect(await flow.draw(householdId: "h1", request: request, character: character) == .drawn(theirs))
        #expect(painter.requests.isEmpty)
    }

    @Test("another household's picture of the same day is not this one's")
    func perHousehold() async {
        repository.store(Illustration(day: day, jpeg: Data([0xFF, 0xD8, 9]), model: "m"), householdId: "h2")
        _ = await flow.draw(householdId: "h1", request: request, character: character)
        #expect(painter.requests.count == 1)
    }

    @Test("only the template with the scene and the character go to the model")
    func onlyTemplate() async {
        _ = await flow.draw(householdId: "h1", request: request, character: character)
        let sent = painter.requests
        #expect(sent.count == 1)
        #expect(sent.first?.kind == .scene)
        #expect(sent.first?.prompt == scenePrompt(scene))
        #expect(sent.first?.referenceJpeg == character.jpeg)
    }

    @Test("the drawn picture is stored for the day with the model name")
    func stored() async {
        let outcome = await flow.draw(householdId: "h1", request: request, character: character)
        let expected = Illustration(day: day, jpeg: painter.reply!, model: "test-image-model")
        #expect(outcome == .drawn(expected))
        #expect(repository.created.count == 1)
        #expect(repository.created.first?.0 == "h1")
        #expect(repository.created.first?.1 == expected)
    }

    @Test("when the model draws nothing, nothing is stored")
    func drawsNothing() async {
        painter.reply = nil
        #expect(await flow.draw(householdId: "h1", request: request, character: character) == .noImage)
        #expect(repository.created.isEmpty)
    }

    @Test("when another phone stored the day first, theirs is shown")
    func firstWriterWins() async {
        let theirs = Illustration(day: day, jpeg: Data([0xFF, 0xD8, 5]), model: "m")
        repository.createFailure = RemoteFailure(.denied)
        repository.theirsOnCreateFailure = theirs
        #expect(await flow.draw(householdId: "h1", request: request, character: character) == .drawn(theirs))
    }

    @Test("a refused write with nothing there is a failure")
    func refusedNothingThere() async {
        repository.createFailure = RemoteFailure(.denied)
        #expect(await flow.draw(householdId: "h1", request: request, character: character) == .failed(.denied))
    }

    @Test("other write failures are reported, not retried")
    func otherWriteFailure() async {
        repository.createFailure = RemoteFailure(.network)
        #expect(await flow.draw(householdId: "h1", request: request, character: character) == .failed(.network))
        #expect(painter.requests.count == 1)
    }

    @Test("model and read failures are reported with their kind")
    func modelAndReadFailures() async {
        painter.failure = RemoteFailure(.network)
        #expect(await flow.draw(householdId: "h1", request: request, character: character) == .failed(.network))
        repository.findFailure = PictureTestError()
        #expect(await flow.draw(householdId: "h1", request: request, character: character) == .failed(.other))
    }
}
