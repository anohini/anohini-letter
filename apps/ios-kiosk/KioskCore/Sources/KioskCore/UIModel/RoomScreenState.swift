/// Everything Ano's room screen shows besides the room itself, as one immutable value:
/// built by the kiosk model (or by fakes) and read by `KioskRoomScreen`.
public struct RoomScreenState: Equatable, Sendable {
    /// The room shows the night (its shown phase): the felt UI takes the night roles.
    public let night: Bool
    /// The route patch beside the date: the side that wrote the last note (`lastNoteRoute`).
    public let route: NoteRoute
    /// The pairing code as shown ("817 962"), while it is visible.
    public let pairingCode: String?
    /// "Show pairing code" is open: the card has a Done pill.
    public let isExtraPairing: Bool
    /// The family's few words while their photo hangs on the wall.
    public let wallWords: KioskMessage?
    /// The photo that hangs on the wall now (day and night), which a tap on the frame shows
    /// large with its words (`hungWallPhoto`); nil: the frame takes no tap.
    public let hungPhoto: HungWallPhoto?
    /// Debug builds: the pipeline's debug line (`debugStatusLine`); nil in release builds.
    public let debugStatus: String?

    public init(
        night: Bool = false,
        route: NoteRoute = .none,
        pairingCode: String? = nil,
        isExtraPairing: Bool = false,
        wallWords: KioskMessage? = nil,
        hungPhoto: HungWallPhoto? = nil,
        debugStatus: String? = nil
    ) {
        self.night = night
        self.route = route
        self.pairingCode = pairingCode
        self.isExtraPairing = isExtraPairing
        self.wallWords = wallWords
        self.hungPhoto = hungPhoto
        self.debugStatus = debugStatus
    }

    /// The screen's state from the household (the visible code and whether "Show pairing
    /// code" is open) and the rest. `earlierNote`: the last note's route from an earlier run,
    /// shown until this run's first caption (`lastNoteRoute`).
    public init(
        household: HouseholdState,
        night: Bool,
        latest: CaptionEntry?,
        earlierNote: WrittenNoteRoute? = nil,
        wallWords: KioskMessage?,
        hungPhoto: HungWallPhoto? = nil,
        debugStatus: String?
    ) {
        self.init(
            night: night,
            route: lastNoteRoute(latest, earlier: earlierNote),
            pairingCode: household.visiblePairingCode?.displayText,
            isExtraPairing: household.isExtraPairing,
            wallWords: wallWords,
            hungPhoto: hungPhoto,
            debugStatus: debugStatus
        )
    }

    /// The card under the clock: the pairing code when needed, or else the family's words.
    public var infoCard: RoomInfoCard? {
        if let pairingCode { return .pairing(code: pairingCode, withDone: isExtraPairing) }
        return wallWords.map(RoomInfoCard.words)
    }
}

/// The one card under the room clock. They rarely coexist; the pairing card comes first.
public enum RoomInfoCard: Equatable, Sendable {
    case pairing(code: String, withDone: Bool)
    case words(KioskMessage)
}

/// Ano's motions for the room menu: the poses she can reach now, where she is, and what a
/// tap on one does (the room's director).
public struct RoomMenuPoses: Sendable {
    public let poses: [MenuPose]
    public let progress: MenuPoseProgress
    public let onPose: TapChoice<MenuPose>

    public init(poses: [MenuPose], progress: MenuPoseProgress, onPose: @escaping TapChoice<MenuPose>) {
        self.poses = poses
        self.progress = progress
        self.onPose = onPose
    }
}
