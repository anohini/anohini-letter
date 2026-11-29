import FamilyCore
import SwiftUI

/*
 * Hook points for F2 (Ano's picture of the day, the picture character, the weekly digest),
 * built in parallel. The core app (F1) calls these and shows whatever they return; with
 * `FamilyHooks.none` nothing extra appears. F2 plugs in through `FamilyHooks.live(...)`
 * (FamilyHooks+Live.swift) and keeps its own files apart (LetterFamily/Pictures/,
 * LetterFamily/Digest/, FamilyCore's Pictures/ and Digest/).
 */

/// What F2 sees of one home: the home (ID and label on this phone) and its live feed
/// (`feed.state.letters`, `feed.state.captions`, ... are observable).
@MainActor
struct HomeContext {
    let home: Home
    let feed: HomeFeed

    var householdId: String { home.householdId }
}

/// Ano's picture of the day (Android `LetterPictureFrame`, `LetterPicture`).
@MainActor
protocol LetterPictureSlot {
    /// Above `letter`'s text on the letter paper in TODAY, between the date and the text.
    /// Nil: no picture (no character, no scene, or not drawn yet and not being drawn).
    func letterPicture(for letter: DailyLetter, in home: HomeContext) -> AnyView?

    /// The small picture on the right of `home`'s card on the overview (its latest letter).
    /// Nil: none. The core app puts it in a small felt frame, 72 pt square.
    func letterThumbnail(for letter: DailyLetter, in home: HomeContext) -> AnyView?
}

/// F2's cards for one home (Android `DigestCard`, `CharacterCard`). Nil: nothing.
@MainActor
protocol FoldCardsSlot {
    /// The weekly digest card, in the home's "All notes" fold after today's other notes.
    func digestCard(for home: HomeContext) -> AnyView?

    /// The picture character card, in the home's sheet (owner, 2026-11-29: it is not a note).
    func characterCard(for home: HomeContext) -> AnyView?
}

/// Told whenever the homes on the phone change: after startup, after pairing, a rename or a
/// removal. F2 starts its listeners (character, illustrations, digest) for new homes and
/// stops those of removed ones. The list is in the family's order; it is empty after the
/// last home was removed.
@MainActor
protocol HomesLifecycle {
    func homesChanged(_ homes: [HomeContext])
}

/// The three hooks together; `none` adds nothing.
@MainActor
struct FamilyHooks {
    var pictures: any LetterPictureSlot
    var foldCards: any FoldCardsSlot
    var lifecycle: any HomesLifecycle

    static var none: FamilyHooks {
        FamilyHooks(pictures: NoFamilyExtras(), foldCards: NoFamilyExtras(), lifecycle: NoFamilyExtras())
    }
}

/// Adds nothing anywhere.
@MainActor
struct NoFamilyExtras: LetterPictureSlot, FoldCardsSlot, HomesLifecycle {
    func letterPicture(for letter: DailyLetter, in home: HomeContext) -> AnyView? { nil }
    func letterThumbnail(for letter: DailyLetter, in home: HomeContext) -> AnyView? { nil }
    func digestCard(for home: HomeContext) -> AnyView? { nil }
    func characterCard(for home: HomeContext) -> AnyView? { nil }
    func homesChanged(_ homes: [HomeContext]) {}
}
