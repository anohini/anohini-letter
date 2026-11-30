import Foundation

/// Debug builds: `-uiOnly [scenario]` shows the felt UI on fake data, without Firebase,
/// the camera or captions (`xcrun simctl launch booted com.anohini.letter.kiosk -uiOnly night`).
enum UIOnlyLaunch {
    /// The scenario asked for, or nil for the real kiosk (always nil in release builds).
    static var scenario: UIOnlyScenario? {
        #if DEBUG
            let arguments = ProcessInfo.processInfo.arguments
            guard let index = arguments.firstIndex(of: "-uiOnly") else { return nil }
            let value = arguments.dropFirst(index + 1).first ?? ""
            return UIOnlyScenario(rawValue: value) ?? .day
        #else
            return nil
        #endif
    }
}

/// What the UI-only launch starts on; everything stays tappable from there.
enum UIOnlyScenario: String, CaseIterable {
    /// The room by day: the clock, the date and the gold patch, no card.
    case day
    /// The family's words under the clock while their photo hangs.
    case words
    /// Night: the silver clock, the dimmed silver patch, the dark room.
    case night
    /// The first pairing: the code without Done.
    case pairing
    /// "Show pairing code": the code with the small Done pill.
    case pairingDone
    /// The menu's first page.
    case menuTop
    /// The menu's debug page.
    case menuDebug
    /// The debug page at night.
    case nightMenu
    /// "Show pairing code" at night.
    case nightPairing
    /// The photo frame layer alone, with the debug sample photo.
    case photos
    /// The family's photo shown large over the room, with its words (as after a tap on the wall frame).
    case largePhoto
    /// The same at night: the photo veiled with the room.
    case nightLargePhoto
    /// Menu "People": the home's people (Yui's portrait still drawing), the note and Add a person.
    case people
    /// "Add a person": the name, the camera's stand-in, Cancel and Take photo, the consent line.
    case addPerson
    /// Hana's card: her photo and portrait, Forget, Draw again and Done.
    case person
    /// Yui's card while her portrait is drawn (as right after Add a person).
    case personDrawing
    /// Ken's card after a failed drawing.
    case personFailed
    /// "Forget Hana?".
    case forgetPerson
    /// Hana's card at night.
    case nightPerson
    /// "Add a person", then (after a second) "Take photo" for Aki: the dialog turns to Aki's
    /// card while the portrait is drawn, then shows it.
    case addFlow
}
