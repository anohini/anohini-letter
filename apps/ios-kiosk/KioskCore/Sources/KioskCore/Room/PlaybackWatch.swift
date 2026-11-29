/// How long the room's video may stand still while it should move before it counts as stuck.
public let playbackStallMillis: Int64 = 5_000

/// How often the room looks at its video while it is on screen.
public let playbackCheckMillis: Int64 = 1_000

/// Where the frame pump is: the clip on screen and how many frames of it it has shown.
public struct PlaybackPlace: Equatable, Sendable {
    public let clip: String?
    public let framesShown: Int

    public init(clip: String?, framesShown: Int) {
        self.clip = clip
        self.framesShown = framesShown
    }
}

/// One look at the room's video: whether it should move now (on screen and a clip plays,
/// not a rest), whether it has failed (a clip that would not open or decode), and where it is.
public struct PlaybackLook: Equatable, Sendable {
    public let shouldMove: Bool
    public let failed: Bool
    public let place: PlaybackPlace

    public init(shouldMove: Bool, failed: Bool, place: PlaybackPlace) {
        self.shouldMove = shouldMove
        self.failed = failed
        self.place = place
    }
}

/// Notices a stuck room video (port of Android's `PlaybackWatch`): one that should move, or
/// has failed, and has not left its place for `stallMillis`. A rest or a room off screen is
/// never stuck, and the wait starts over after one. Immutable: `next` is the watch after
/// one more look.
public struct PlaybackWatch: Equatable, Sendable {
    public let stallMillis: Int64
    public let stuck: Bool
    private let place: PlaybackPlace?
    private let stillSinceMillis: Int64

    public init(stallMillis: Int64 = playbackStallMillis) {
        self.init(stallMillis: stallMillis, stuck: false, place: nil, stillSinceMillis: 0)
    }

    private init(stallMillis: Int64, stuck: Bool, place: PlaybackPlace?, stillSinceMillis: Int64) {
        self.stallMillis = stallMillis
        self.stuck = stuck
        self.place = place
        self.stillSinceMillis = stillSinceMillis
    }

    public func next(_ look: PlaybackLook, nowMillis: Int64) -> PlaybackWatch {
        if !look.shouldMove && !look.failed { return PlaybackWatch(stallMillis: stallMillis) }
        if look.place != place {
            return PlaybackWatch(stallMillis: stallMillis, stuck: false, place: look.place, stillSinceMillis: nowMillis)
        }
        return PlaybackWatch(stallMillis: stallMillis, stuck: nowMillis - stillSinceMillis >= stallMillis, place: place, stillSinceMillis: stillSinceMillis)
    }
}
