/// Ano's poses in her room (keyframes of motion-2 in the anohini-docs repo: the room
/// without a window, with a nail on the wall for the family photo's frame). Every clip
/// starts and ends exactly on a pose keyframe, so clips chain without cuts (port of
/// Android's `AnoPose`).
///
/// `keyframe` is the id used in the docs repo (D is the default pose; r19, D with the frame
/// on the wall, is `idle` with the frame hung: the app draws the frame over the clips
/// without it). A `holdable` pose is a place to rest: she stays until something else is
/// requested; the others are one-shot motions that play once and return to `idle`.
///
/// `inMenu` poses are picked from the motion menu (when the clips to reach them exist). The
/// others are reached only by the app: the night poses through a cut (`AnoDirector.cut`),
/// the wall-frame poses inside a planned chain of clips (`AnoDirector.requestPlan`), and
/// Nihi's poses only inside the plan of his visit.
public enum AnoPose: String, CaseIterable, Sendable {
    case idle
    case writeLetter
    case stretch
    case nap
    case away
    case tea
    /// Posting the sent letter: a motion, not a place (`ClipGraph.motion(of:)`). She writes
    /// (if she is not writing yet), posts the letter into the mailbox and returns to `idle`.
    case letterDone
    case waterPlant
    /// Looking at the family photo on the wall, hands behind her back (only with a photo hung).
    case lookAtPhoto
    /// Night has come: the same chin-on-hand pose as `idle` (D), in the night light with the
    /// lamp on, so the night's cut from the day rest is only a change of light. Reached only by
    /// that cut; she rests here, then leaves by the one night clip (`nightClip`).
    case dNight
    /// Night: the lamp is off and she has gone to bed; the room is empty and dark, the chair
    /// where it stands by day (r17b), so the morning's cut to the empty day room is only light.
    case nightEmpty
    /// Out of the room, the chair pushed to the left: before carrying a frame in, after carrying one out.
    case awayChairLeft
    /// On the hidden step at the wall, holding the frame up (hanging it, or taking it down).
    case hang
    /// Nihi, the postal cat, has walked in and stands at the mailbox (visit plan only).
    case nihiAtMailbox
    /// Nihi has taken the letter out, held it up and stowed it in his satchel (visit plan only).
    case nihiStowed
    /// Nihi has closed the mailbox door and left to the left; Ano is about to wave (visit plan only).
    case nihiGone

    public var keyframe: String {
        switch self {
        case .idle: "D"
        case .writeLetter, .letterDone: "r04"
        case .stretch: "r06"
        case .nap: "r08"
        case .away: "r09"
        case .tea: "r10"
        case .waterPlant: "r14"
        case .lookAtPhoto: "r20"
        case .dNight: "D-night"
        case .nightEmpty: "r17b"
        case .awayChairLeft: "r09b"
        case .hang: "r18c"
        case .nihiAtMailbox: "r21"
        case .nihiStowed: "r22"
        case .nihiGone: "r23"
        }
    }

    public var label: String {
        switch self {
        case .idle: "Idle"
        case .writeLetter: "Write a letter"
        case .stretch: "Stretch"
        case .nap: "Nap"
        case .away: "Step out"
        case .tea: "Tea"
        case .letterDone: "Post the letter"
        case .waterPlant: "Water the plant"
        case .lookAtPhoto: "Look at the photo"
        case .dNight: "Night, at the desk"
        case .nightEmpty: "Night, empty room"
        case .awayChairLeft: "Out, chair moved"
        case .hang: "Hang the frame"
        case .nihiAtMailbox: "Nihi at the mailbox"
        case .nihiStowed: "Nihi stowed the letter"
        case .nihiGone: "Nihi has gone"
        }
    }

    public var holdable: Bool {
        switch self {
        case .idle, .writeLetter, .nap, .away, .tea, .waterPlant, .lookAtPhoto, .dNight, .nightEmpty: true
        case .stretch, .letterDone, .awayChairLeft, .hang, .nihiAtMailbox, .nihiStowed, .nihiGone: false
        }
    }

    public var inMenu: Bool {
        switch self {
        case .idle, .writeLetter, .stretch, .nap, .away, .tea, .waterPlant, .lookAtPhoto: true
        case .letterDone, .dNight, .nightEmpty, .awayChairLeft, .hang, .nihiAtMailbox, .nihiStowed, .nihiGone: false
        }
    }

    /// True for the poses of the night room (dark clips).
    public var isNight: Bool { self == .dNight || self == .nightEmpty }

    /// The keyframe as used in clip names (lower case).
    var resourceId: String { keyframe.lowercased() }
}
