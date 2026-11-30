import Foundation
import Testing
@testable import FamilyCore

/// The same cases as Android's `PictureStateTest`.
@Suite("Picture state")
struct PictureStateTests {

    private let today = LocalDay(year: 2026, month: 11, day: 28)!
    private let yesterday = LocalDay(year: 2026, month: 11, day: 27)!
    private let scene = LetterScene(place: "sofa", activity: "resting with tea", objects: ["cup"], timeOfDay: .afternoon)
    private let jpeg = Data([0xFF, 0xD8, 1])

    private func letter(_ day: LocalDay, scene: LetterScene?? = .none) -> DailyLetter {
        DailyLetter(id: day.description, day: day, text: "A calm day.", source: .onDevice, scene: scene ?? self.scene)
    }

    private let ken = person("p-ken", "Ken", at: 1)
    private let hana = person("p-hana", "Hana", at: 2)

    private var ready: PictureUiState {
        PictureUiState(
            people: PeopleState().withList([ken, hana]).withPortraits([portrait("p-ken", 3), portrait("p-hana", 4)]),
            illustrationsLoaded: true
        )
    }

    @Test("the newest letter with a scene is drawn once everything is read")
    func drawsNewest() {
        #expect(pictureToDraw([letter(yesterday), letter(today)], state: ready) == DrawRequest(day: today, scene: scene))
    }

    @Test("nothing is drawn before the pictures, the people and the portraits are read")
    func waitsForReads() {
        var notIllustrations = ready
        notIllustrations.illustrationsLoaded = false
        let notPeople = PictureUiState(people: PeopleState().withPortraits([]), illustrationsLoaded: true)
        let notPortraits = PictureUiState(people: PeopleState().withList([]), illustrationsLoaded: true)
        #expect(pictureToDraw([letter(today)], state: notIllustrations) == nil)
        #expect(pictureToDraw([letter(today)], state: notPeople) == nil)
        #expect(pictureToDraw([letter(today)], state: notPortraits) == nil)
    }

    @Test("a home without people still gets its picture, without people")
    func nobodyAtHome() {
        let empty = PictureUiState(people: PeopleState().withList([]).withPortraits([]), illustrationsLoaded: true)
        #expect(pictureToDraw([letter(today)], state: empty) == DrawRequest(day: today, scene: scene, portraits: []))
    }

    @Test("the people the scene names are drawn from their portraits, in the scene's order")
    func namedPeople() {
        let named = scene.copy(people: ["hana", "Ken"])
        let request = pictureToDraw([letter(today, scene: named)], state: ready)
        #expect(request?.portraits == [portrait("p-hana", 4), portrait("p-ken", 3)])
    }

    @Test("someone named without a portrait is left out; with nobody left, no people")
    func withoutPortrait() {
        let state = ready.withPeople { $0.withPortraits([portrait("p-ken", 3)]) }
        #expect(pictureToDraw([letter(today, scene: scene.copy(people: ["Hana", "Ken"]))], state: state)?.portraits == [portrait("p-ken", 3)])
        #expect(pictureToDraw([letter(today, scene: scene.copy(people: ["Hana"]))], state: state)?.portraits == [])
    }

    @Test("while a named person's portrait is drawn on this phone, the day waits for it")
    func waitsForPortrait() {
        let named = [letter(today, scene: scene.copy(people: ["Ken"]))]
        let drawingKen = ready.withPeople { $0.drawingStarted("p-ken") }
        #expect(pictureToDraw(named, state: drawingKen) == nil)
        let drawn = drawingKen.withPeople { $0.drawingFinished("p-ken", outcome: .drawn(portrait("p-ken", 5))) }
        #expect(pictureToDraw(named, state: drawn)?.portraits == [portrait("p-ken", 5)])
        // Someone else's portrait does not hold the day up.
        let drawingHana = ready.withPeople { $0.drawingStarted("p-hana") }
        #expect(pictureToDraw(named, state: drawingHana)?.portraits == [portrait("p-ken", 3)])
    }

    @Test("a letter without a scene gets no picture, and older letters are not drawn instead")
    func noScene() {
        #expect(pictureToDraw([letter(yesterday), letter(today, scene: .some(nil))], state: ready) == nil)
    }

    @Test("of two letters for one day, the one written last decides")
    func writtenLast() {
        let early = DailyLetter(id: "a", day: today, text: "Early.", source: .onDevice, writtenAtMillis: 1, scene: nil)
        let late = DailyLetter(id: "b", day: today, text: "Late.", source: .onDevice, writtenAtMillis: 2, scene: scene)
        #expect(pictureToDraw([late, early], state: ready) == DrawRequest(day: today, scene: scene))
    }

    @Test("a day already drawn, being drawn, or tried is not drawn again")
    func notAgain() {
        let drawn = Illustration(day: today, jpeg: jpeg, model: "m")
        var tried = ready
        tried.tried = [today]
        #expect(pictureToDraw([letter(today)], state: ready.withIllustrations([drawn])) == nil)
        #expect(pictureToDraw([letter(today)], state: ready.drawingStarted(day: today)) == nil)
        #expect(pictureToDraw([letter(today)], state: tried) == nil)
    }

    @Test("while another day is drawn, nothing else starts")
    func oneAtATime() {
        #expect(pictureToDraw([letter(today)], state: ready.drawingStarted(day: yesterday)) == nil)
    }

    @Test("no letters, nothing to draw")
    func noLetters() {
        #expect(pictureToDraw([], state: ready) == nil)
    }

    @Test("starting marks the day as drawing and tried")
    func started() {
        let started = ready.drawingStarted(day: today)
        #expect(started.drawing == today)
        #expect(started.tried == [today])
        #expect(started.pictureFor(day: today) == .drawing)
    }

    @Test("a drawn picture is shown at once")
    func shownAtOnce() {
        let drawn = Illustration(day: today, jpeg: jpeg, model: "m")
        let finished = ready.drawingStarted(day: today).drawingFinished(day: today, outcome: .drawn(drawn))
        #expect(finished.drawing == nil)
        #expect(finished.pictureFor(day: today) == .shown(drawn))
    }

    @Test("a failed drawing shows nothing and is not retried")
    func failedNotRetried() {
        let finished = ready.drawingStarted(day: today).drawingFinished(day: today, outcome: .failed(.other))
        #expect(finished.drawing == nil)
        #expect(finished.pictureFor(day: today) == nil)
        #expect(pictureToDraw([letter(today)], state: finished) == nil)
    }

    @Test("pictures from the listener are kept by day")
    func byDay() {
        let older = Illustration(day: yesterday, jpeg: jpeg, model: "m")
        let state = ready.withIllustrations([older])
        #expect(state.pictureFor(day: yesterday) == .shown(older))
        #expect(state.pictureFor(day: today) == nil)
    }

    @Test("transitions leave the state they start from as it was")
    func immutable() {
        let start = ready
        _ = start.drawingStarted(day: today)
        _ = start.withPeople { $0.drawingStarted("p-ken") }
        #expect(start == ready)
    }
}
