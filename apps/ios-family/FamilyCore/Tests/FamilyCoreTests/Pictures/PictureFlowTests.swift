import Foundation
import Testing
@testable import FamilyCore

/// The same cases as Android's `DailyPictureFlowTest`.
@Suite("Daily picture flow")
struct DailyPictureFlowTests {

    private let day = LocalDay(year: 2026, month: 11, day: 28)!
    private let scene = LetterScene(place: "sofa", activity: "resting with tea", objects: ["cup"], timeOfDay: .afternoon)
    private var request: DrawRequest { DrawRequest(day: day, scene: scene) }
    private let repository = FakePictureRepository()
    private let painter = FakePicturePainter()
    private var flow: DailyPictureFlow { DailyPictureFlow(repository: repository, painter: painter) }

    @Test("a picture already there is shown without calling the model")
    func alreadyThere() async {
        let theirs = Illustration(day: day, jpeg: Data([0xFF, 0xD8, 9]), model: "m")
        repository.store(theirs, householdId: "h1")
        #expect(await flow.draw(householdId: "h1", request: request) == .drawn(theirs))
        #expect(painter.requests.isEmpty)
    }

    @Test("another household's picture of the same day is not this one's")
    func perHousehold() async {
        repository.store(Illustration(day: day, jpeg: Data([0xFF, 0xD8, 9]), model: "m"), householdId: "h2")
        _ = await flow.draw(householdId: "h1", request: request)
        #expect(painter.requests.count == 1)
    }

    @Test("a scene without people goes to the model with no image at all")
    func noPeople() async {
        _ = await flow.draw(householdId: "h1", request: request)
        let sent = painter.requests
        #expect(sent.count == 1)
        #expect(sent.first?.kind == .scene)
        #expect(sent.first?.prompt == scenePrompt(scene, portraitCount: 0))
        #expect(sent.first?.references == [])
    }

    @Test("the portraits of the people go to the model in order, with the template for that many")
    func withPortraits() async {
        let ken = portrait("p-ken", 3)
        let hana = portrait("p-hana", 4)
        let named = DrawRequest(day: day, scene: scene.copy(people: ["Ken", "Hana"]), portraits: [ken, hana])
        _ = await flow.draw(householdId: "h1", request: named)
        let sent = painter.requests
        #expect(sent.first?.references == [ken.jpeg, hana.jpeg])
        #expect(sent.first?.prompt == scenePrompt(named.scene, portraitCount: 2))
        // Never a name: only the number of people.
        #expect(sent.first?.prompt.contains("Ken") == false)
        #expect(sent.first?.prompt.contains("Hana") == false)
    }

    @Test("a day's picture never carries the portraits' style reference, with people or without")
    func noStyleReference() async throws {
        let styleReference = try #require(bundledPortraitStyleReference)
        _ = await flow.draw(householdId: "h1", request: request)
        let named = DrawRequest(day: LocalDay(year: 2026, month: 11, day: 29)!, scene: scene.copy(people: ["Ken"]), portraits: [portrait("p-ken", 3)])
        _ = await flow.draw(householdId: "h1", request: named)
        let sent = painter.requests
        #expect(sent.count == 2)
        #expect(sent.allSatisfy { $0.kind == .scene && !$0.references.contains(styleReference) })
        #expect(sent.map(\.references) == [[], [portrait("p-ken", 3).jpeg]])
    }

    @Test("the drawn picture is stored for the day with the model name")
    func stored() async {
        let outcome = await flow.draw(householdId: "h1", request: request)
        let expected = Illustration(day: day, jpeg: painter.reply!, model: "test-image-model")
        #expect(outcome == .drawn(expected))
        #expect(repository.created.count == 1)
        #expect(repository.created.first?.0 == "h1")
        #expect(repository.created.first?.1 == expected)
    }

    @Test("when the model draws nothing, nothing is stored")
    func drawsNothing() async {
        painter.reply = nil
        #expect(await flow.draw(householdId: "h1", request: request) == .noImage)
        #expect(repository.created.isEmpty)
    }

    @Test("when another phone stored the day first, theirs is shown")
    func firstWriterWins() async {
        let theirs = Illustration(day: day, jpeg: Data([0xFF, 0xD8, 5]), model: "m")
        repository.createFailure = RemoteFailure(.denied)
        repository.theirsOnCreateFailure = theirs
        #expect(await flow.draw(householdId: "h1", request: request) == .drawn(theirs))
    }

    @Test("a refused write with nothing there is a failure")
    func refusedNothingThere() async {
        repository.createFailure = RemoteFailure(.denied)
        #expect(await flow.draw(householdId: "h1", request: request) == .failed(.denied))
    }

    @Test("other write failures are reported, not retried")
    func otherWriteFailure() async {
        repository.createFailure = RemoteFailure(.network)
        #expect(await flow.draw(householdId: "h1", request: request) == .failed(.network))
        #expect(painter.requests.count == 1)
    }

    @Test("model and read failures are reported with their kind")
    func modelAndReadFailures() async {
        painter.failure = RemoteFailure(.network)
        #expect(await flow.draw(householdId: "h1", request: request) == .failed(.network))
        repository.findFailure = PictureTestError()
        #expect(await flow.draw(householdId: "h1", request: request) == .failed(.other))
    }
}
