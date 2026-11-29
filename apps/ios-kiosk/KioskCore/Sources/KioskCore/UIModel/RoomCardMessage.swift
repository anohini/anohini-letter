import Foundation

public let cameraOffNote =
    "Camera access is off, so no notes are being written. "
    + "It can be turned on in Settings whenever you are ready."

/// After a note goes to the family, the card says so for this long.
public let toldFamilyForMillis: Int64 = 10 * 60 * 1_000

public let toldFamilyText = "Ano told your family."

/// Shown after the card's label while a caption is written.
public let writingLabel = "Writing\u{2026}"

/// What VoiceOver says for the writing indicator.
public let writingDescription = "Writing a note"

/// Who family words are from when the sender gave no name.
public let unnamedFamily = "your family"

/// The camera permission as the kiosk sees it.
public enum CameraAccess: Sendable {
    case pending
    case granted
    case denied
}

/// Which side of the hybrid split wrote a note: the route patch under the clock.
public enum NoteRoute: Sendable, CaseIterable {
    case none
    /// Warm Gold: written on this device.
    case onDevice
    /// Soft Silver: written in the cloud.
    case cloud

    public init(source: CaptionSource?) {
        switch source {
        case .onDevice: self = .onDevice
        case .inCloud: self = .cloud
        case nil: self = .none
        }
    }

    /// The embroidered badge's image in the bundle (Android's drawable-nodpi), none for `.none`.
    public var patchImageName: String? {
        switch self {
        case .onDevice: "patch_word_on_device"
        case .cloud: "patch_word_on_cloud"
        case .none: nil
        }
    }
}

/// What the room card says (the photo frame's card; the words card in the room). Only
/// words meant for the person at home: the notes about her never appear on the kiosk.
public enum RoomCardMessage: Equatable, Sendable {
    /// For the person setting up the terminal: no notes until the camera is allowed.
    case cameraOff
    /// Words from the family: "From Haruto", or "From your family" without a name.
    case family(KioskMessage)
    /// A note just went to the family: no content, no names, no read status.
    case toldFamily(route: NoteRoute, timeLabel: String)
    /// Small and calm, by the time of day.
    case greeting(String)

    /// Small line above the `body` (who it is from, or when), or none.
    public var label: String? {
        switch self {
        case .cameraOff, .greeting: nil
        case .family(let message): "From \(message.from ?? unnamedFamily)"
        case .toldFamily(_, let timeLabel): timeLabel
        }
    }

    /// The card's words.
    public var body: String {
        switch self {
        case .cameraOff: cameraOffNote
        case .family(let message): message.text
        case .toldFamily: toldFamilyText
        case .greeting(let text): text
        }
    }

    /// Route of a note just told to the family; `.none` for anything else.
    public var route: NoteRoute {
        if case .toldFamily(let route, _) = self { return route }
        return .none
    }
}

/// Priority: camera access off, then family words, then "Ano told your family" for
/// `toldFamilyForMillis` after a note is sent, otherwise a greeting for `now`.
public func roomCardMessage(
    cameraAccess: CameraAccess,
    family: KioskMessage?,
    lastSent: SentNote?,
    now: Date,
    timeZone: TimeZone = .current
) -> RoomCardMessage {
    var calendar = Calendar(identifier: .gregorian)
    calendar.timeZone = timeZone
    let nowMillis = Int64((now.timeIntervalSince1970 * 1_000).rounded(.down))
    if cameraAccess == .denied { return .cameraOff }
    if let family { return .family(family) }
    if let lastSent, (0..<toldFamilyForMillis).contains(nowMillis - lastSent.atMillis) {
        let sentAt = Date(timeIntervalSince1970: Double(lastSent.atMillis) / 1_000)
        return .toldFamily(route: NoteRoute(source: lastSent.source), timeLabel: clockText(for: sentAt, calendar: calendar))
    }
    let parts = calendar.dateComponents([.hour, .minute], from: now)
    return .greeting(greetingFor(hour: parts.hour ?? 0, minute: parts.minute ?? 0))
}

/// "Good morning." from 04:00, "Good afternoon." from 12:00, "Good evening." from 18:00.
public func greetingFor(hour: Int, minute: Int) -> String {
    let minutes = hour * 60 + minute
    switch minutes {
    case (18 * 60)..., ..<(4 * 60): return "Good evening."
    case (12 * 60)...: return "Good afternoon."
    default: return "Good morning."
    }
}

/// The route patch under the room clock: which side wrote the last note on this terminal,
/// so it reads as the current mode. This run's newest caption (`latest`) wins; before it, the
/// last note of an earlier run (`earlier`, remembered on the device: `LastNoteRouteStore`),
/// so a restart does not empty the patch. None if no note was ever written.
public func lastNoteRoute(_ latest: CaptionEntry?, earlier: WrittenNoteRoute?) -> NoteRoute {
    NoteRoute(source: latest?.source ?? earlier?.source)
}

/// What VoiceOver says for the route patch.
public func routeWordDescription(_ route: NoteRoute) -> String? {
    switch route {
    case .onDevice: "Written on this device"
    case .cloud: "Written in the cloud"
    case .none: nil
    }
}
