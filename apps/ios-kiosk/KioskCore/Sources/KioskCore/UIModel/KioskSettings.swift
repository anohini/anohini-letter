/// A tap on the kiosk UI: runs on the main actor, as SwiftUI's button actions do.
public typealias TapAction = @MainActor @Sendable () -> Void

/// A tap that picks something (a page, a background, a pose).
public typealias TapChoice<Value> = @MainActor @Sendable (Value) -> Void

/// What fills the kiosk screen behind the clock and the card. Not persisted.
public enum HomeBackground: Sendable {
    case room
    case photos
}

/// One settings action, shown in the room menu or the photo frame's menu.
public struct MenuEntry: Sendable {
    public let label: String
    public let onClick: TapAction

    public init(label: String, onClick: @escaping TapAction) {
        self.label = label
        self.onClick = onClick
    }
}

/// The menu entry that shows a fresh pairing code (`KioskActions.onPairAnotherPhone`).
public let showPairingCodeLabel = "Show pairing code"

/// Debug menu entries for the daily letter (`KioskActions.onDebugWriteLetter`, `onDebugSendLetter`).
public let writeLetterNowLabel = "Write the letter now"
public let sendLetterNowLabel = "Send the letter now"

/// The debug clock entry (`KioskActions.onDebugToggleClock`), named after the current
/// choice; a tap switches: the room's clock at real time, or set to 7:05 and running on.
public let clockNowLabel = "Clock: now"
public let clockMorningLabel = "Clock: \(debugClockMorningLabel)"

/// What the person setting up the terminal can do from the kiosk UI. Every debug action is
/// set only in debug builds (`onDebugCapture` non-nil marks a debug build). Face naming is
/// off on iOS; "People" (the home's people and their portraits) is opened by the room
/// screen itself (`roomMenuContent`'s `openPeople`).
public struct KioskActions: Sendable {
    public let onPairAnotherPhone: TapAction
    public let onPairingDone: TapAction
    public let onDebugCapture: TapAction?
    public let onShowBackground: TapChoice<HomeBackground>
    /// Debug builds only: shows a sample family message (in the room, as the words of the photo on the wall).
    public let onDebugFamilyMessage: TapAction?
    /// Debug builds only: full-screen tests, in menu order.
    public let debugTests: [MenuEntry]
    /// Debug builds only: night in Ano's room now.
    public let onDebugNight: TapAction?
    /// Debug builds only: morning in Ano's room now.
    public let onDebugMorning: TapAction?
    /// Debug builds only: Ano writes the daily letter now, from today's notes so far (they are then deleted).
    public let onDebugWriteLetter: TapAction?
    /// Debug builds only: the waiting letter goes out now, as if the morning were now.
    public let onDebugSendLetter: TapAction?
    /// Debug builds only: hang the first wall photo or swap it now.
    public let onDebugWallPhoto: TapAction?
    /// Debug builds only: Ano posts a letter into the mailbox now, without a note.
    public let onDebugPostLetter: TapAction?
    /// Debug builds only: Nihi comes for a letter waiting in the mailbox now.
    public let onDebugNihi: TapAction?
    /// Debug builds only: switch the wall between the family's photos and the sample pictures.
    public let onDebugToggleRealWallPhotos: TapAction?
    /// Debug builds only: the wall shows the family's photos (as it does from the start), not
    /// the sample pictures (shown only on request).
    public let debugRealWallPhotos: Bool
    /// Debug builds only: the room's clock to 7:05 (then running on), or back to real time.
    public let onDebugToggleClock: TapAction?
    /// Debug builds only: the room's clock is set to 7:05 ("Clock: 7:05"), not real time ("Clock: now").
    public let debugClockSet: Bool

    public init(
        onPairAnotherPhone: @escaping TapAction,
        onPairingDone: @escaping TapAction,
        onDebugCapture: TapAction?,
        onShowBackground: @escaping TapChoice<HomeBackground>,
        onDebugFamilyMessage: TapAction? = nil,
        debugTests: [MenuEntry] = [],
        onDebugNight: TapAction? = nil,
        onDebugMorning: TapAction? = nil,
        onDebugWriteLetter: TapAction? = nil,
        onDebugSendLetter: TapAction? = nil,
        onDebugWallPhoto: TapAction? = nil,
        onDebugPostLetter: TapAction? = nil,
        onDebugNihi: TapAction? = nil,
        onDebugToggleRealWallPhotos: TapAction? = nil,
        debugRealWallPhotos: Bool = true,
        onDebugToggleClock: TapAction? = nil,
        debugClockSet: Bool = false
    ) {
        self.onPairAnotherPhone = onPairAnotherPhone
        self.onPairingDone = onPairingDone
        self.onDebugCapture = onDebugCapture
        self.onShowBackground = onShowBackground
        self.onDebugFamilyMessage = onDebugFamilyMessage
        self.debugTests = debugTests
        self.onDebugNight = onDebugNight
        self.onDebugMorning = onDebugMorning
        self.onDebugWriteLetter = onDebugWriteLetter
        self.onDebugSendLetter = onDebugSendLetter
        self.onDebugWallPhoto = onDebugWallPhoto
        self.onDebugPostLetter = onDebugPostLetter
        self.onDebugNihi = onDebugNihi
        self.onDebugToggleRealWallPhotos = onDebugToggleRealWallPhotos
        self.debugRealWallPhotos = debugRealWallPhotos
        self.onDebugToggleClock = onDebugToggleClock
        self.debugClockSet = debugClockSet
    }

    /// Debug builds are the ones with the debug actions.
    public var isDebugBuild: Bool { onDebugCapture != nil }
}

/// The settings in menu order (the photo frame's menu; Ano's room pages them,
/// `roomMenuContent`): the background toggle, "Show pairing code" and the debug entries.
public func settingsEntries(background: HomeBackground, actions: KioskActions) -> [MenuEntry] {
    [backgroundToggle(background, show: actions.onShowBackground), pairingEntry(actions)] + debugEntries(actions)
}

func pairingEntry(_ actions: KioskActions) -> MenuEntry {
    MenuEntry(label: showPairingCodeLabel, onClick: actions.onPairAnotherPhone)
}

/// Debug builds only (empty in release builds): "Caption now", "Show a family message",
/// the debug tests, "Clock: now" / "Clock: 7:05", "Night now", "Morning now", "Write the
/// letter now", "Send the letter now", the wall-photo entries, "Post a letter (no note
/// sent)" and "Nihi comes now".
func debugEntries(_ actions: KioskActions) -> [MenuEntry] {
    let head: [MenuEntry?] = [
        actions.onDebugCapture.map { MenuEntry(label: "Caption now", onClick: $0) },
        actions.onDebugFamilyMessage.map { MenuEntry(label: "Show a family message", onClick: $0) }
    ]
    let realPhotosLabel = actions.debugRealWallPhotos ? "Use sample wall pictures" : "Use real wall photos"
    let tail: [MenuEntry?] = [
        actions.onDebugToggleClock.map { MenuEntry(label: actions.debugClockSet ? clockMorningLabel : clockNowLabel, onClick: $0) },
        actions.onDebugNight.map { MenuEntry(label: "Night now", onClick: $0) },
        actions.onDebugMorning.map { MenuEntry(label: "Morning now", onClick: $0) },
        // The daily letter without waiting a night: written from today's notes, then sent.
        actions.onDebugWriteLetter.map { MenuEntry(label: writeLetterNowLabel, onClick: $0) },
        actions.onDebugSendLetter.map { MenuEntry(label: sendLetterNowLabel, onClick: $0) },
        actions.onDebugWallPhoto.map { MenuEntry(label: "Hang or swap the photo now", onClick: $0) },
        actions.onDebugToggleRealWallPhotos.map { MenuEntry(label: realPhotosLabel, onClick: $0) },
        actions.onDebugPostLetter.map { MenuEntry(label: "Post a letter (no note sent)", onClick: $0) },
        actions.onDebugNihi.map { MenuEntry(label: "Nihi comes now", onClick: $0) }
    ]
    return head.compactMap { $0 } + actions.debugTests + tail.compactMap { $0 }
}

func backgroundToggle(_ background: HomeBackground, show: @escaping TapChoice<HomeBackground>) -> MenuEntry {
    switch background {
    case .room: MenuEntry(label: "Show family photos") { show(.photos) }
    case .photos: MenuEntry(label: "Show Ano's room") { show(.room) }
    }
}
