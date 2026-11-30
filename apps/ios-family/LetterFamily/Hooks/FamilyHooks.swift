import FamilyCore
import SwiftUI

/*
 * Hook points for Ano's pictures, the home's people with their portraits, and the weekly
 * digest (built apart in LetterFamily/Pictures/, LetterFamily/People/, LetterFamily/Digest/,
 * FamilyCore's Pictures/, People/ and Digest/). The
 * screens read these sources and draw them in their own felt; with `FamilyHooks.none`
 * nothing extra appears. The real app plugs in through `FamilyHooks.live(...)`
 * (FamilyHooks+Live.swift); the debug demo through `DemoExtras`.
 */

/// What the hooks see of one home: the home (ID and label on this phone) and its live feed
/// (`feed.state.letters`, `feed.state.captions`, ... are observable).
@MainActor
struct HomeContext {
    let home: Home
    let feed: HomeFeed

    var householdId: String { home.householdId }
}

/// One home's pictures: its people (`state.people`: the live list with their portraits, the
/// portraits being drawn on this phone) and Ano's picture of each letter's day. Observable:
/// views that read `state` follow it.
@MainActor
protocol PictureSource: AnyObject {
    var state: PictureUiState { get }
    /// "Send and draw Ken": adds the person (the name and the face photo given with their OK,
    /// already resized by `prepareFacePhoto`), then draws their portrait in the cloud from that
    /// photo. Returns how adding ended; the drawing goes on (`state.people.entry(id)?.status`).
    func addPerson(name: String, face: EncodedPhoto) async -> PersonAddOutcome
    /// "Draw again": the person's stored photo goes to the cloud once more; nothing while it is
    /// being drawn on this phone already.
    func drawPortraitAgain(_ personId: String)
    /// Takes the person and their portrait off the home (after the family confirmed); true
    /// when gone (or left to the offline queue). Pictures already drawn stay.
    func removePerson(_ personId: String) async -> Bool
}

/// One home's weekly digest. Observable: views that read `card` follow it.
@MainActor
protocol DigestSource: AnyObject {
    var card: DigestCardState { get }
    func write()
    func retry()
}

/// Each home's pictures and digest; nil: none.
@MainActor
protocol HomeExtrasSlot {
    func pictures(for home: HomeContext) -> (any PictureSource)?
    func digest(for home: HomeContext) -> (any DigestSource)?
}

/// Told whenever the homes on the phone change: after startup, after pairing, a rename or a
/// removal. The extras start their listeners (people, portraits, illustrations, digest) for new
/// homes and stop those of removed ones. The list is in the family's order; it is empty
/// after the last home was removed.
@MainActor
protocol HomesLifecycle {
    func homesChanged(_ homes: [HomeContext])
}

/// The hooks together; `none` adds nothing.
@MainActor
struct FamilyHooks {
    var extras: any HomeExtrasSlot
    var lifecycle: any HomesLifecycle

    static var none: FamilyHooks {
        FamilyHooks(extras: NoFamilyExtras(), lifecycle: NoFamilyExtras())
    }
}

/// Adds nothing anywhere.
@MainActor
struct NoFamilyExtras: HomeExtrasSlot, HomesLifecycle {
    func pictures(for home: HomeContext) -> (any PictureSource)? { nil }
    func digest(for home: HomeContext) -> (any DigestSource)? { nil }
    func homesChanged(_ homes: [HomeContext]) {}
}

extension PictureUiState {
    /// The days Ano's picture of is shown (a picture being drawn is not shown yet).
    var picturedDays: Set<LocalDay> {
        Set(illustrations.keys)
    }
}
