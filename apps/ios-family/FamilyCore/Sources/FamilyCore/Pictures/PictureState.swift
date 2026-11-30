import Foundation

/// Ano's pictures for one household: its people and their portraits, the daily pictures by
/// day, and the day being drawn. `tried` holds the days this phone already tried since the app
/// started, so a failure is never retried in a loop (the next start tries again).
/// Android: `pictures/PictureState.kt`.
public struct PictureUiState: Sendable, Equatable {
    public var people: PeopleState
    public var illustrations: [LocalDay: Illustration]
    public var illustrationsLoaded: Bool
    public var drawing: LocalDay?
    public var tried: Set<LocalDay>

    public init(
        people: PeopleState = PeopleState(),
        illustrations: [LocalDay: Illustration] = [:],
        illustrationsLoaded: Bool = false,
        drawing: LocalDay? = nil,
        tried: Set<LocalDay> = []
    ) {
        self.people = people
        self.illustrations = illustrations
        self.illustrationsLoaded = illustrationsLoaded
        self.drawing = drawing
        self.tried = tried
    }
}

/// The day to draw, its checked scene, and the portraits of the people in it (in the scene's
/// order; none: a picture without people).
public struct DrawRequest: Sendable, Equatable {
    public let day: LocalDay
    public let scene: LetterScene
    public let portraits: [Portrait]

    public init(day: LocalDay, scene: LetterScene, portraits: [Portrait] = []) {
        self.day = day
        self.scene = scene
        self.portraits = portraits
    }
}

/// What stands above a letter's text.
public enum LetterPicture: Sendable, Equatable {
    case shown(Illustration)
    /// Being drawn on this phone: an empty sheet of paper with the cloud's progress ring.
    case drawing
}

/// The newest letter's picture, when this phone should draw it now: the letter has a checked
/// scene, its day has no picture yet, the people and portraits are read, no portrait of
/// someone in the scene is being drawn on this phone, and nothing is being drawn or was tried
/// already. The people the scene names are drawn from their portraits; anyone without one is
/// left out, and a scene naming nobody is drawn without people.
public func pictureToDraw(_ letters: [DailyLetter], state: PictureUiState) -> DrawRequest? {
    let ready = state.illustrationsLoaded && state.people.isLoaded && state.drawing == nil
    guard ready, let newest = letterPages(letters).first, let scene = newest.scene else { return nil }
    let pending = state.illustrations[newest.day] == nil && !state.tried.contains(newest.day)
    guard pending, !portraitPending(scene, people: state.people) else { return nil }
    let portraits = scenePortraits(scene, people: state.people.list, portraits: state.people.portraits)
    return DrawRequest(day: newest.day, scene: scene, portraits: portraits)
}

/// Someone the scene names has their portrait drawn on this phone right now: wait for it.
private func portraitPending(_ scene: LetterScene, people: PeopleState) -> Bool {
    scene.people.contains { name in
        people.list.contains { isSamePersonName($0.name, name) && people.drawing.contains($0.id) }
    }
}

public extension PictureUiState {
    func pictureFor(day: LocalDay) -> LetterPicture? {
        if let shown = illustrations[day] { return .shown(shown) }
        return drawing == day ? .drawing : nil
    }

    func withPeople(_ transform: (PeopleState) -> PeopleState) -> PictureUiState {
        var next = self
        next.people = transform(people)
        return next
    }

    func withIllustrations(_ list: [Illustration]) -> PictureUiState {
        var next = self
        next.illustrations = Dictionary(list.map { ($0.day, $0) }, uniquingKeysWith: { _, last in last })
        next.illustrationsLoaded = true
        return next
    }

    func drawingStarted(day: LocalDay) -> PictureUiState {
        var next = self
        next.drawing = day
        next.tried = tried.union([day])
        return next
    }

    /// The drawing of `day` ended: a drawn picture is shown at once (the listener brings it too).
    func drawingFinished(day: LocalDay, outcome: DrawOutcome) -> PictureUiState {
        var next = self
        if case .drawn(let illustration) = outcome {
            next.illustrations = illustrations.merging([day: illustration]) { _, new in new }
        }
        next.drawing = drawing == day ? nil : drawing
        return next
    }
}
