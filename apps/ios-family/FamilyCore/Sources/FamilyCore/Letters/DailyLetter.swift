/// Ano's daily letter (`households/{id}/letters/{yyyy-MM-dd}`, written by the kiosk): one
/// letter about `day`, written after she went to sleep and sent when she started moving the
/// next morning (`upAtMillis`). Only the finished text leaves the home terminal. Times are
/// nil when the document lacks them.
public struct DailyLetter: Equatable, Hashable, Sendable, Identifiable {
    public let id: String
    /// The day the letter is about.
    public let day: LocalDay
    public let text: String
    /// Where it was written: the gold or silver route patch on the letter.
    public let source: CaptionSource
    public let writtenAtMillis: Int64?
    public let sentAtMillis: Int64?
    /// Her first movement the morning the letter went out.
    public let upAtMillis: Int64?
    /// What Ano's picture of the day may show, already checked (`sceneOrNil`); nil: no picture.
    public let scene: LetterScene?

    public init(
        id: String,
        day: LocalDay,
        text: String,
        source: CaptionSource,
        writtenAtMillis: Int64? = nil,
        sentAtMillis: Int64? = nil,
        upAtMillis: Int64? = nil,
        scene: LetterScene? = nil
    ) {
        self.id = id
        self.day = day
        self.text = text
        self.source = source
        self.writtenAtMillis = writtenAtMillis
        self.sentAtMillis = sentAtMillis
        self.upAtMillis = upAtMillis
        self.scene = scene
    }
}

/// How many recent letters are kept live: two weeks of days to swipe back through.
public let letterLimit = 14

/// One letter document as a `DailyLetter`, or nil when it cannot be shown: no text, or no
/// day (the `day` field, else the document ID, both yyyy-MM-dd). Missing or wrongly typed
/// times are left out; only an explicit "ON_DEVICE" is disclosed as on-device. A missing,
/// malformed or off-limits scene only means no picture; the letter still shows.
public func letterOrNil(id: String, data: [String: Any]) -> DailyLetter? {
    guard let text = trimmedOrNil(data[LetterFields.text] as? String),
          let day = (data[LetterFields.day] as? String).flatMap(LocalDay.init) ?? LocalDay(id)
    else { return nil }
    return DailyLetter(
        id: id,
        day: day,
        text: text,
        source: CaptionSource(wire: data[LetterFields.source]),
        writtenAtMillis: millisOrNil(data[LetterFields.writtenAt]),
        sentAtMillis: millisOrNil(data[LetterFields.sentAt]),
        upAtMillis: millisOrNil(data[LetterFields.upAt]),
        scene: sceneOrNil(data[LetterFields.scene])
    )
}
