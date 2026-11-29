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

    private var ready: PictureUiState {
        PictureUiState(character: CharacterImage(jpeg: jpeg), characterLoaded: true, illustrationsLoaded: true)
    }

    @Test("the newest letter with a scene is drawn once everything is read")
    func drawsNewest() {
        #expect(pictureToDraw([letter(yesterday), letter(today)], state: ready) == DrawRequest(day: today, scene: scene))
    }

    @Test("nothing is drawn before the pictures and the character are read")
    func waitsForReads() {
        var notIllustrations = ready
        notIllustrations.illustrationsLoaded = false
        var notCharacter = ready
        notCharacter.characterLoaded = false
        #expect(pictureToDraw([letter(today)], state: notIllustrations) == nil)
        #expect(pictureToDraw([letter(today)], state: notCharacter) == nil)
    }

    @Test("without a character there is no picture")
    func noCharacter() {
        #expect(pictureToDraw([letter(today)], state: ready.withCharacter(nil)) == nil)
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

    @Test("the character from the listener marks it read")
    func characterRead() {
        let state = PictureUiState().withCharacter(nil)
        #expect(state.characterLoaded)
        #expect(state.character == nil)
    }

    @Test("transitions leave the state they start from as it was")
    func immutable() {
        let start = ready
        _ = start.drawingStarted(day: today)
        _ = start.withMaker(.drawing)
        #expect(start == ready)
    }
}
