import Foundation

/// Ano's pictures on TODAY, for one household: the character (read once it is known whether
/// there is one), the maker in the fold, the daily pictures by day, and the day being drawn.
/// `tried` holds the days this phone already tried since the app started, so a failure is
/// never retried in a loop (the next start tries again). Android: `pictures/PictureState.kt`.
public struct PictureUiState: Sendable, Equatable {
    public var character: CharacterImage?
    public var characterLoaded: Bool
    public var maker: CharacterMaker
    public var illustrations: [LocalDay: Illustration]
    public var illustrationsLoaded: Bool
    public var drawing: LocalDay?
    public var tried: Set<LocalDay>

    public init(
        character: CharacterImage? = nil,
        characterLoaded: Bool = false,
        maker: CharacterMaker = .idle(),
        illustrations: [LocalDay: Illustration] = [:],
        illustrationsLoaded: Bool = false,
        drawing: LocalDay? = nil,
        tried: Set<LocalDay> = []
    ) {
        self.character = character
        self.characterLoaded = characterLoaded
        self.maker = maker
        self.illustrations = illustrations
        self.illustrationsLoaded = illustrationsLoaded
        self.drawing = drawing
        self.tried = tried
    }
}

/// The day to draw and its checked scene.
public struct DrawRequest: Sendable, Equatable {
    public let day: LocalDay
    public let scene: LetterScene

    public init(day: LocalDay, scene: LetterScene) {
        self.day = day
        self.scene = scene
    }
}

/// What stands above a letter's text.
public enum LetterPicture: Sendable, Equatable {
    case shown(Illustration)
    /// Being drawn on this phone: an empty sheet of paper with the cloud's progress ring.
    case drawing
}

/// The newest letter's picture, when this phone should draw it now: the letter has a checked
/// scene, its day has no picture yet, the character exists, and nothing is being drawn or was
/// tried already. Without a character there is no picture (no stand-in figure: a day drawn
/// without her could never be redrawn, as the rules keep the first picture).
public func pictureToDraw(_ letters: [DailyLetter], state: PictureUiState) -> DrawRequest? {
    let ready = state.illustrationsLoaded && state.characterLoaded && state.character != nil && state.drawing == nil
    guard ready, let newest = letterPages(letters).first, let scene = newest.scene else { return nil }
    let pending = state.illustrations[newest.day] == nil && !state.tried.contains(newest.day)
    return pending ? DrawRequest(day: newest.day, scene: scene) : nil
}

public extension PictureUiState {
    func pictureFor(day: LocalDay) -> LetterPicture? {
        if let shown = illustrations[day] { return .shown(shown) }
        return drawing == day ? .drawing : nil
    }

    func withCharacter(_ character: CharacterImage?) -> PictureUiState {
        var next = self
        next.character = character
        next.characterLoaded = true
        return next
    }

    func withIllustrations(_ list: [Illustration]) -> PictureUiState {
        var next = self
        next.illustrations = Dictionary(list.map { ($0.day, $0) }, uniquingKeysWith: { _, last in last })
        next.illustrationsLoaded = true
        return next
    }

    func withMaker(_ maker: CharacterMaker) -> PictureUiState {
        var next = self
        next.maker = maker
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
