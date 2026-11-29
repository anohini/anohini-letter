/// How a pose looks in the room menu.
public enum PoseMark: Sendable {
    /// The pose she is in: the Deep Indigo pill.
    case current
    /// Requested and not reached yet (the latest request only): a gold bead on the ivory pill.
    case pending
    case none
}

/// The mark of `pose` while she is in `current`, heading for `target` (`isPending` until
/// she rests in or holds it). The room passes its own pose type.
public func poseMark<Pose: Equatable>(for pose: Pose, current: Pose, target: Pose, isPending: Bool) -> PoseMark {
    if pose == current { return .current }
    if isPending && pose == target { return .pending }
    return .none
}

/// What VoiceOver says about a pose pill's state, after its label.
public func poseStateDescription(_ mark: PoseMark) -> String? {
    switch mark {
    case .current: "Current pose"
    case .pending: "On her way"
    case .none: nil
    }
}

/// One pose as the room menu lists it: the room maps its own poses to these (`id` is any
/// stable key, e.g. the pose's case name).
public struct MenuPose: Equatable, Hashable, Sendable, Identifiable {
    public let id: String
    public let label: String
    /// A place to rest; the others play once ("Plays once").
    public let holdable: Bool

    public init(id: String, label: String, holdable: Bool) {
        self.id = id
        self.label = label
        self.holdable = holdable
    }
}

/// Where Ano is, for the menu's marks, by `MenuPose.id`.
public struct MenuPoseProgress: Equatable, Sendable {
    public let currentId: String
    public let targetId: String
    public let isPending: Bool

    public init(currentId: String, targetId: String, isPending: Bool) {
        self.currentId = currentId
        self.targetId = targetId
        self.isPending = isPending
    }

    public func mark(for pose: MenuPose) -> PoseMark {
        poseMark(for: pose.id, current: currentId, target: targetId, isPending: isPending)
    }
}
