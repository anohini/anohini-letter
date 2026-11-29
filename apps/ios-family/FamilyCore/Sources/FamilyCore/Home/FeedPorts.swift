/*
 * Live listeners on one home (Android `CaptionFeed`, `LetterFeed`, `NoticeFeed`). Each
 * stream yields the whole current list on every change and finishes with a
 * `RemoteFailure` when the listener breaks; the app re-attaches it after a while.
 */

/// How many recent notes the phone keeps live.
public let timelineCaptionLimit = 100

/// Live notes of one household, newest first.
public protocol CaptionFeed: Sendable {
    func captions(householdId: String) -> AsyncThrowingStream<[CaptionEntry], any Error>
}

/// Live letters of one household, newest day first.
public protocol LetterFeed: Sendable {
    func letters(householdId: String) -> AsyncThrowingStream<[DailyLetter], any Error>
}

/// Live notices of one household, newest first.
public protocol NoticeFeed: Sendable {
    func notices(householdId: String) -> AsyncThrowingStream<[AnomalyNotice], any Error>
}

/// A broken listener is re-attached after this long.
public let feedRetryDelaySeconds = 30.0
