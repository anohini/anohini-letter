import Foundation
import Testing
@testable import KioskCore

@MainActor
@Suite("PeopleController")
struct PeopleControllerTests {

    private let hana = fakePerson("a", "Hana", addedAt: 100, face: 1)
    private let ken = fakePerson("b", "Ken", addedAt: 200, face: 2)

    @Test("nothing is read or written before pairing")
    func notPaired() async {
        let harness = PeopleHarness()
        var shots = 0
        await harness.controller.addPerson(rawName: "Hana") {
            shots += 1
            return .photo(fakeJpeg(1))
        }
        #expect(harness.controller.adding.problem == .notPaired)
        #expect(shots == 0)
        harness.controller.drawAgain("a")
        await harness.controller.forget("a")
        await settle()
        #expect(harness.repository.writes.isEmpty)
        #expect(harness.repository.listenedHouseholds.isEmpty)
        #expect(harness.painter.calls == 0)
    }

    @Test("the people come live from Firestore, in the order they were added")
    func live() async {
        let harness = PeopleHarness()
        await harness.start()
        #expect(harness.repository.listenedHouseholds == ["home-1"])
        await harness.load(people: [ken, hana], portraits: [fakePortrait("a"), fakePortrait("b")])
        #expect(harness.controller.entries.map(\.name) == ["Hana", "Ken"])
        #expect(harness.controller.entries.map(\.status) == [.drawn, .drawn])
        harness.repository.emitPeople([ken])
        await settle()
        #expect(harness.controller.entries.map(\.name) == ["Ken"])
        await harness.stop()
    }

    @Test("at start everyone without a portrait gets one, one at a time, with the photo and the prompt only")
    func backfill() async {
        let harness = PeopleHarness()
        harness.painter.hold()
        await harness.start()
        await harness.load(people: [hana, ken, fakePerson("c", "Yui", addedAt: 300, face: 3)], portraits: [fakePortrait("b")])
        #expect(harness.painter.calls == 1)
        #expect(harness.controller.jobs == PortraitJobs(running: "a", queue: ["c"]))
        #expect(harness.controller.entries.map(\.status) == [.drawing, .drawn, .drawing])
        harness.painter.release()
        #expect(await eventually { harness.repository.portraitWrites == ["a", "c"] })
        harness.painter.release()
        #expect(await eventually { harness.controller.jobs == PortraitJobs() })
        #expect(harness.painter.prompts == [characterPrompt(), characterPrompt()])
        #expect(harness.painter.images == [[fakeJpeg(1), fakeStyleReference], [fakeJpeg(3), fakeStyleReference]])
        #expect(harness.painter.prompts.allSatisfy { !$0.contains("Hana") && !$0.contains("Yui") })
        #expect(harness.repository.writes.first == .portrait(personId: "a", image: fakeJpeg(0x77), model: "test-image-model"))
        #expect(harness.controller.entries.map(\.status) == [.drawn, .drawn, .drawn])
        await harness.stop()
    }

    @Test("the start-up drawing waits for both lists, and runs once per run")
    func backfillOnce() async {
        let harness = PeopleHarness()
        await harness.start()
        harness.repository.emitPeople([hana])
        await settle()
        #expect(harness.painter.calls == 0)
        harness.repository.emitPortraits([])
        #expect(await eventually { harness.repository.portraitWrites == ["a"] })
        // A later person without a portrait (a family phone draws its own) is left alone.
        harness.repository.emitPeople([hana, ken])
        harness.repository.emitPortraits([fakePortrait("a")])
        await settle()
        #expect(harness.painter.calls == 1)
        await harness.stop()
    }

    @Test("Take photo stores the person with the shot, then draws their portrait first")
    func add() async {
        let harness = PeopleHarness()
        await harness.start()
        await harness.load(people: [hana], portraits: [fakePortrait("a")])
        harness.painter.hold()
        await harness.controller.addPerson(rawName: " Aki ", shoot: harness.shot(.photo(fakeJpeg(5))))
        #expect(harness.repository.writes == [.add(name: "Aki", face: fakeJpeg(5))])
        #expect(harness.controller.adding == AddPersonState(added: "new-1"))
        #expect(harness.controller.entries.map(\.name) == ["Hana", "Aki"])
        #expect(harness.controller.entries.last?.status == .drawing)
        harness.painter.release()
        #expect(await eventually { harness.repository.portraitWrites == ["new-1"] })
        #expect(harness.painter.images == [[fakeJpeg(5), fakeStyleReference]])
        #expect(await eventually { harness.controller.entries.last?.status == .drawn })
        await harness.stop()
    }

    @Test("a known name in any case gets the new photo, keeps its stored name, and is drawn again")
    func replace() async {
        let harness = PeopleHarness()
        await harness.start()
        await harness.load(people: [hana], portraits: [fakePortrait("a")])
        await harness.controller.addPerson(rawName: "HANA", shoot: harness.shot(.photo(fakeJpeg(6))))
        #expect(harness.repository.writes.first == .replace(personId: "a", name: "Hana", face: fakeJpeg(6)))
        #expect(harness.controller.adding.added == "a")
        #expect(await eventually { harness.repository.portraitWrites == ["a"] })
        #expect(harness.painter.faces == [fakeJpeg(6)])
        #expect(harness.controller.people.count == 1)
        await harness.stop()
    }

    @Test("a bad name, a full home or a shot without one face adds nobody and sends nothing")
    func problems() async {
        let harness = PeopleHarness()
        await harness.start()
        let four = (1...4).map { fakePerson("p\($0)", ["Aki", "Ben", "Cho", "Dan"][$0 - 1], addedAt: Int64($0)) }
        await harness.load(people: four, portraits: four.map { fakePortrait($0.id) })
        var shots = 0
        let counting: @MainActor () async -> FaceShot = {
            shots += 1
            return .noFace
        }
        await harness.controller.addPerson(rawName: "Eve9", shoot: counting)
        #expect(harness.controller.adding.problem == .invalidName)
        await harness.controller.addPerson(rawName: "Eve", shoot: counting)
        #expect(harness.controller.adding.problem == .full)
        #expect(shots == 0)
        await harness.controller.addPerson(rawName: "Aki", shoot: counting)
        #expect(harness.controller.adding.problem == .noFace)
        await harness.controller.addPerson(rawName: "Aki", shoot: harness.shot(.manyFaces))
        #expect(harness.controller.adding.problem == .manyFaces)
        await harness.controller.addPerson(rawName: "Aki", shoot: harness.shot(.noFrame))
        #expect(harness.controller.adding.problem == .noFrame)
        await settle()
        #expect(harness.repository.writes.isEmpty)
        #expect(harness.painter.calls == 0)
        await harness.stop()
    }

    @Test("a failed store is a problem and nothing is drawn")
    func storeFails() async {
        let harness = PeopleHarness()
        await harness.start()
        await harness.load(people: [])
        harness.repository.failWrites = true
        await harness.controller.addPerson(rawName: "Aki", shoot: harness.shot(.photo(fakeJpeg(5))))
        #expect(harness.controller.adding.problem == .failed)
        await settle()
        #expect(harness.painter.calls == 0)
        #expect(harness.controller.people.isEmpty)
        await harness.stop()
    }

    @Test("a try is busy while the camera looks, and a second tap is ignored")
    func busy() async {
        let harness = PeopleHarness()
        await harness.start()
        await harness.load(people: [])
        var release: CheckedContinuation<Void, Never>?
        let slow: @MainActor () async -> FaceShot = {
            await withCheckedContinuation { release = $0 }
            return .photo(fakeJpeg(5))
        }
        let first = Task { await harness.controller.addPerson(rawName: "Aki", shoot: slow) }
        #expect(await eventually { harness.controller.adding.busy })
        await harness.controller.addPerson(rawName: "Ben", shoot: harness.shot(.photo(fakeJpeg(6))))
        harness.controller.addDialogOpened()
        #expect(harness.controller.adding.busy)
        release?.resume()
        await first.value
        #expect(harness.repository.writes.first == .add(name: "Aki", face: fakeJpeg(5)))
        #expect(!harness.repository.writes.contains { if case .add(let name, _) = $0 { name == "Ben" } else { false } })
        harness.controller.addDialogOpened()
        #expect(harness.controller.adding == .idle)
        await harness.stop()
    }

    @Test("a failed drawing shows on the tile; Draw again sends the stored photo once more")
    func drawAgain() async {
        let harness = PeopleHarness()
        harness.painter.answers = [.failure(TestFailure(message: "offline")), .success(nil)]
        await harness.start()
        await harness.load(people: [hana])
        #expect(await eventually { harness.controller.entries.first?.status == .failed })
        harness.controller.drawAgain("a")
        // The model drew nothing: still failed.
        #expect(await eventually { harness.painter.calls == 2 && harness.controller.jobs.running == nil })
        #expect(harness.controller.entries.first?.status == .failed)
        harness.controller.drawAgain("a")
        #expect(await eventually { harness.repository.portraitWrites == ["a"] })
        #expect(await eventually { harness.controller.entries.first?.status == .drawn })
        #expect(harness.painter.images == Array(repeating: [fakeJpeg(1), fakeStyleReference], count: 3))
        await harness.stop()
    }

    @Test("without the style reference no portrait is drawn: nothing goes to the model")
    func noStyleReference() async {
        let harness = PeopleHarness(styleReference: nil)
        await harness.start()
        await harness.load(people: [hana])
        #expect(await eventually { harness.controller.entries.first?.status == .failed })
        harness.controller.drawAgain("a")
        #expect(await eventually { harness.controller.jobs.running == nil })
        #expect(harness.painter.calls == 0)
        #expect(harness.repository.portraitWrites.isEmpty)
        #expect(harness.logs.lines.contains { $0.hasPrefix("No style reference") })
        await harness.stop()
    }

    @Test("Draw again is ignored while that person is drawing, and for someone unknown")
    func drawAgainIgnored() async {
        let harness = PeopleHarness()
        harness.painter.hold()
        await harness.start()
        await harness.load(people: [hana])
        harness.controller.drawAgain("a")
        harness.controller.drawAgain("zzz")
        #expect(harness.controller.jobs == PortraitJobs(running: "a"))
        harness.painter.release()
        #expect(await eventually { harness.controller.jobs == PortraitJobs() })
        #expect(harness.painter.calls == 1)
        await harness.stop()
    }

    @Test("Forget deletes the person and their portrait, and is gone from the screens at once")
    func forget() async {
        let harness = PeopleHarness()
        await harness.start()
        await harness.load(people: [hana, ken], portraits: [fakePortrait("a"), fakePortrait("b")])
        await harness.controller.forget("a")
        #expect(harness.repository.writes == [.forget(personId: "a")])
        #expect(harness.controller.entries.map(\.name) == ["Ken"])
        #expect(harness.controller.portraits["a"] == nil)
        await harness.stop()
    }

    @Test("a person forgotten while drawn: their portrait is not saved")
    func forgottenWhileDrawing() async {
        let harness = PeopleHarness()
        harness.painter.hold()
        await harness.start()
        await harness.load(people: [hana, ken], portraits: [fakePortrait("b")])
        #expect(harness.controller.jobs.running == "a")
        await harness.controller.forget("a")
        harness.painter.release()
        #expect(await eventually { harness.controller.jobs == PortraitJobs() })
        #expect(harness.repository.portraitWrites.isEmpty)
        await harness.stop()
    }

    @Test("a person removed on a family phone while waiting is not drawn")
    func removedRemotely() async {
        let harness = PeopleHarness()
        harness.painter.hold()
        await harness.start()
        await harness.load(people: [hana, ken])
        #expect(harness.controller.jobs == PortraitJobs(running: "a", queue: ["b"]))
        harness.repository.emitPeople([hana])
        await settle()
        #expect(harness.controller.jobs == PortraitJobs(running: "a"))
        harness.painter.release()
        #expect(await eventually { harness.controller.jobs == PortraitJobs() })
        #expect(harness.painter.calls == 1)
        await harness.stop()
    }

    @Test("a failed listener is attached again after the retry delay")
    func listenerRetry() async {
        let harness = PeopleHarness()
        await harness.start()
        await harness.load(people: [hana], portraits: [fakePortrait("a")])
        harness.repository.failPeopleListeners()
        await settle()
        #expect(harness.repository.peopleListenerCount == 0)
        #expect(harness.time.pendingDelays == [peopleRetryDelayMillis])
        harness.time.advance(by: peopleRetryDelayMillis)
        #expect(await eventually { harness.repository.peopleListenerCount == 1 })
        #expect(harness.repository.listenedHouseholds == ["home-1", "home-1"])
        await harness.stop()
    }

    @Test("no name ever reaches the logs")
    func logs() async {
        let harness = PeopleHarness()
        await harness.start()
        await harness.load(people: [hana])
        await harness.controller.addPerson(rawName: "Aki", shoot: harness.shot(.photo(fakeJpeg(5))))
        #expect(await eventually { harness.controller.jobs == PortraitJobs() })
        await harness.controller.forget("a")
        #expect(!harness.logs.lines.isEmpty)
        #expect(harness.logs.lines.allSatisfy { !$0.contains("Hana") && !$0.contains("Aki") })
        await harness.stop()
    }
}
