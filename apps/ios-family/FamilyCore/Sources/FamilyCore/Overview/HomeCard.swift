import Foundation

/*
 * The overview (owner, 2026-11-29: several homes together, not a switcher): with two or
 * more homes the app opens on one scroll with one felt letter card per home, in the
 * family's order, no headings. A tap on a card opens that home's TODAY.
 */

/// The placeholder on a card whose home has sent no letter yet.
public let noLetterYetText = "No letter yet"

/// What stands in a card's body.
public enum LetterPreview: Equatable, Sendable {
    /// The letters were not read yet: nothing (no placeholder before that).
    case loading
    /// The letters were read and there is none: "No letter yet".
    case none
    /// The home's latest letter (its first lines show, fading out).
    case letter(DailyLetter)
}

/// One home's card on the overview.
public struct HomeCard: Equatable, Sendable, Identifiable {
    public let home: Home
    /// The home's newest notice of the last 24 hours: a red felt strip on top of the card.
    public let notice: AnomalyNotice?
    /// "6:40": the sun tag, only once today's letter has arrived.
    public let upAtLabel: String?
    public let preview: LetterPreview
    /// The latest note of today (time and one line), if any.
    public let latestMoment: CaptionEntry?

    public init(home: Home, notice: AnomalyNotice?, upAtLabel: String?, preview: LetterPreview, latestMoment: CaptionEntry?) {
        self.home = home
        self.notice = notice
        self.upAtLabel = upAtLabel
        self.preview = preview
        self.latestMoment = latestMoment
    }

    public var id: String { home.householdId }

    /// The small red dot in the card's top row.
    public var hasNotice: Bool { notice != nil }

    /// The letter on the card, for its picture thumbnail (the picture hook).
    public var latestLetter: DailyLetter? {
        if case let .letter(letter) = preview { return letter }
        return nil
    }
}

/// The card of `home` from its live `state`.
public func homeCard(home: Home, state: HomeFeedState, nowMillis: Int64, timeZone: TimeZone) -> HomeCard {
    let latest = letterPages(state.letters).first
    let preview: LetterPreview = latest.map { .letter($0) } ?? (state.lettersLoaded ? .none : .loading)
    return HomeCard(
        home: home,
        notice: recentNotices(state.notices, nowMillis: nowMillis).first,
        upAtLabel: morningUpAt(state.letters, nowMillis: nowMillis, timeZone: timeZone).map { wakeUpLabel($0, timeZone: timeZone) },
        preview: preview,
        latestMoment: todayNotes(state.captions, nowMillis: nowMillis, timeZone: timeZone, maxMoments: 1).moments.first
    )
}

/// One card per home, in the family's order; a home not read yet gets an empty state.
public func homeCards(homes: HomeList, states: [String: HomeFeedState], nowMillis: Int64, timeZone: TimeZone) -> [HomeCard] {
    homes.homes.map { home in
        homeCard(home: home, state: states[home.householdId] ?? HomeFeedState(), nowMillis: nowMillis, timeZone: timeZone)
    }
}

/// What VoiceOver says for a card (read as one button): whose home, the notice, the
/// morning, the letter's start or the placeholder, and the latest moment.
public func homeCardSpoken(_ card: HomeCard, timeZone: TimeZone) -> String {
    var parts = [card.home.label]
    if let notice = card.notice { parts.append("Notice: \(notice.message)") }
    if let upAt = card.upAtLabel { parts.append(morningDescription(upAt)) }
    switch card.preview {
    case .loading: break
    case .none: parts.append(noLetterYetText)
    case let .letter(letter): parts.append("Letter of \(letterDayLabel(letter.day)): \(letter.text)")
    }
    if let moment = card.latestMoment {
        parts.append("\(timeLabel(moment.capturedAtMillis, timeZone: timeZone)), \(moment.text)")
    }
    return parts.joined(separator: ". ")
}
