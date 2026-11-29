import Foundation

/*
 * Home (owner, 2026-11-29: "UI/UX is what wins"): one compact felt card per home, two to a
 * screen, under today's date. A card shows today's letter: Ano's picture of it, or (no
 * picture) its first lines on paper; before today's letter arrives, an envelope and when it
 * comes. A notice lies on top of its card as a red strip, and that card comes first;
 * otherwise the cards keep the family's order. A tap opens the home's detail.
 */

/// What fills a home's card.
public enum HomeCardBody: Equatable, Sendable {
    /// The letters were not read yet: nothing shows.
    case loading
    /// Today's letter with Ano's picture of it.
    case picture(DailyLetter)
    /// Today's letter without a picture (no character, or not drawn yet): its first lines.
    case words(DailyLetter)
    /// No letter yet today: the envelope and when it comes.
    case waiting
}

/// One home's card on Home.
public struct HomeCard: Equatable, Sendable, Identifiable {
    public let home: Home
    /// The home's newest notice of the last 24 hours: a red felt strip on top of the card.
    public let notice: AnomalyNotice?
    /// "6:40": the sun tag, only once today's letter has arrived with her morning.
    public let upAtLabel: String?
    public let body: HomeCardBody

    public init(home: Home, notice: AnomalyNotice?, upAtLabel: String?, body: HomeCardBody) {
        self.home = home
        self.notice = notice
        self.upAtLabel = upAtLabel
        self.body = body
    }

    public var id: String { home.householdId }

    /// Today's letter on the card, if any (its route patch sits at the end of the bar).
    public var letter: DailyLetter? {
        switch body {
        case let .picture(letter), let .words(letter): letter
        case .loading, .waiting: nil
        }
    }

    /// The card's stitch: gold when the letter was written on the home terminal, silver in
    /// the cloud; Warm Gold without a letter.
    public var stitch: CaptionSource { letter?.source ?? .onDevice }
}

/// The newest letter when it arrived today: sent today (or her morning was today). A letter
/// without either time counts from the morning after its day, when it would be sent.
public func todaysLetter(_ letters: [DailyLetter], nowMillis: Int64, timeZone: TimeZone) -> DailyLetter? {
    guard let newest = letterPages(letters).first else { return nil }
    let today = LocalDay(millis: nowMillis, timeZone: timeZone)
    let times = [newest.sentAtMillis, newest.upAtMillis].compactMap { $0 }
    let arrived = times.isEmpty
        ? newest.day >= today.adding(days: -1)
        : times.contains { LocalDay(millis: $0, timeZone: timeZone) == today }
    return arrived ? newest : nil
}

/// The card of `home` from its live `state`; `picturedDays` are the days Ano's picture of
/// is shown for this home.
public func homeCard(home: Home, state: HomeFeedState, picturedDays: Set<LocalDay>, nowMillis: Int64, timeZone: TimeZone) -> HomeCard {
    let body: HomeCardBody
    if let letter = todaysLetter(state.letters, nowMillis: nowMillis, timeZone: timeZone) {
        body = picturedDays.contains(letter.day) ? .picture(letter) : .words(letter)
    } else {
        body = state.lettersLoaded ? .waiting : .loading
    }
    return HomeCard(
        home: home,
        notice: recentNotices(state.notices, nowMillis: nowMillis).first,
        upAtLabel: morningUpAt(state.letters, nowMillis: nowMillis, timeZone: timeZone).map { wakeUpLabel($0, timeZone: timeZone) },
        body: body
    )
}

/// One card per home: those with a notice first, then the rest, each in the family's order.
/// A home not read yet gets an empty state.
public func homeCards(
    homes: HomeList,
    states: [String: HomeFeedState],
    picturedDays: [String: Set<LocalDay>],
    nowMillis: Int64,
    timeZone: TimeZone
) -> [HomeCard] {
    let cards = homes.homes.map { home in
        homeCard(
            home: home, state: states[home.householdId] ?? HomeFeedState(),
            picturedDays: picturedDays[home.householdId] ?? [], nowMillis: nowMillis, timeZone: timeZone
        )
    }
    return cards.filter { $0.notice != nil } + cards.filter { $0.notice == nil }
}

/// The line on a card (and a detail) before today's letter, on two lines.
public func waitingText(_ label: String) -> String {
    "Ano's letter comes\nwhen \(label) is up."
}

/// What VoiceOver says for a card (read as one button; the notice strip speaks for itself).
public func homeCardSpoken(_ card: HomeCard) -> String {
    let name = card.upAtLabel.map { "\(card.home.label), up at \($0)" } ?? card.home.label
    switch card.body {
    case .loading:
        return name
    case .waiting:
        return "\(name). \(waitingText(card.home.label).replacingOccurrences(of: "\n", with: " "))"
    case let .picture(letter), let .words(letter):
        return "\(name). Ano's letter about \(letterDayLabel(letter.day)), \(writtenWhere(letter.source))"
    }
}

/// "written on the home terminal" / "written in the cloud".
func writtenWhere(_ source: CaptionSource) -> String {
    switch source {
    case .onDevice: "written on the home terminal"
    case .inCloud: "written in the cloud"
    }
}

/// The notice strip's line: the kiosk's words without their full stop, and when ("9:00"
/// today, "Yesterday, 21:05" before).
public func noticeLine(_ notice: AnomalyNotice, nowMillis: Int64, timeZone: TimeZone) -> String {
    let words = notice.message.hasSuffix(".") ? String(notice.message.dropLast()) : notice.message
    let day = LocalDay(millis: notice.detectedAtMillis, timeZone: timeZone)
    let today = LocalDay(millis: nowMillis, timeZone: timeZone)
    let clock = clockLabel(notice.detectedAtMillis, timeZone: timeZone)
    let when = day == today ? clock : "\(dayLabel(day, today: today)), \(clock)"
    return "\(words) (\(when))"
}

/// What VoiceOver says for a notice strip: whose home, then its line.
public func noticeSpoken(home label: String, notice: AnomalyNotice, nowMillis: Int64, timeZone: TimeZone) -> String {
    "Notice for \(label): \(noticeLine(notice, nowMillis: nowMillis, timeZone: timeZone))"
}
