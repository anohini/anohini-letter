/// Everything the phone keeps live of one home: notes, letters, notices and the photos sent
/// to its frame (Android `FamilyUiState.Timeline`, one per home). Immutable: every listener
/// update is a copy.
public struct HomeFeedState: Equatable, Sendable {
    /// Newest first.
    public let captions: [CaptionEntry]
    /// False until the notes were read once (or could not be).
    public let captionsLoaded: Bool
    /// The note listener broke: one calm line; the notes already shown stay.
    public let errorMessage: String?
    /// Ano's daily letters, newest day first.
    public let letters: [DailyLetter]
    /// False until the letters were read once (or could not be): no placeholder before that.
    public let lettersLoaded: Bool
    /// Newest first, as kept live; the screens show those from the last 24 hours.
    public let notices: [AnomalyNotice]
    /// Every photo sent to the home's frame, newest first.
    public let photos: [SentPhoto]
    /// False until the photos were read once (the screen of all photos waits for them).
    public let photosLoaded: Bool

    public init(
        captions: [CaptionEntry] = [],
        captionsLoaded: Bool = false,
        errorMessage: String? = nil,
        letters: [DailyLetter] = [],
        lettersLoaded: Bool = false,
        notices: [AnomalyNotice] = [],
        photos: [SentPhoto] = [],
        photosLoaded: Bool = false
    ) {
        self.captions = captions
        self.captionsLoaded = captionsLoaded
        self.errorMessage = errorMessage
        self.letters = letters
        self.lettersLoaded = lettersLoaded
        self.notices = notices
        self.photos = photos
        self.photosLoaded = photosLoaded
    }

    public func withCaptions(_ captions: [CaptionEntry]) -> HomeFeedState {
        copy(captions: captions, captionsLoaded: true, errorMessage: .some(nil))
    }

    /// Keeps the notes already shown; the listener is retried.
    public func withCaptionError(_ kind: RemoteErrorKind) -> HomeFeedState {
        copy(captionsLoaded: true, errorMessage: .some(timelineErrorMessage(kind)))
    }

    public func withLetters(_ letters: [DailyLetter]) -> HomeFeedState {
        copy(letters: letters, lettersLoaded: true)
    }

    /// The letter listener broke: keeps the letters already shown; retried quietly.
    public func lettersUnavailable() -> HomeFeedState {
        copy(lettersLoaded: true)
    }

    public func withNotices(_ notices: [AnomalyNotice]) -> HomeFeedState {
        copy(notices: notices)
    }

    public func withPhotos(_ photos: [SentPhoto]) -> HomeFeedState {
        copy(photos: photos, photosLoaded: true)
    }

    /// The photo on the frame now: the newest the family sent (`PhotoListing.framePhoto`).
    public var latestPhoto: SentPhoto? { PhotoListing(photos).framePhoto }

    private func copy(
        captions: [CaptionEntry]? = nil,
        captionsLoaded: Bool? = nil,
        errorMessage: String?? = nil,
        letters: [DailyLetter]? = nil,
        lettersLoaded: Bool? = nil,
        notices: [AnomalyNotice]? = nil,
        photos: [SentPhoto]? = nil,
        photosLoaded: Bool? = nil
    ) -> HomeFeedState {
        HomeFeedState(
            captions: captions ?? self.captions,
            captionsLoaded: captionsLoaded ?? self.captionsLoaded,
            errorMessage: errorMessage ?? self.errorMessage,
            letters: letters ?? self.letters,
            lettersLoaded: lettersLoaded ?? self.lettersLoaded,
            notices: notices ?? self.notices,
            photos: photos ?? self.photos,
            photosLoaded: photosLoaded ?? self.photosLoaded
        )
    }
}
