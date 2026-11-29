import CoreGraphics
import KioskCore

/// What the kiosk screens read from the room: the menu's poses and the room's part of the
/// debug line; and the room as the live kiosk builds it.
extension RoomController {
    /// The room of the running kiosk: the family's photos on the wall (debug builds start on
    /// the placeholders, as on Android, until "Use real wall photos"), and the hung photo
    /// remembered across restarts.
    /// Debug builds also take `-roomRest <seconds>` (`RoomDebugLaunch`).
    static func live(pipeline: any KioskPipeline) -> RoomController {
        #if DEBUG
            let placeholders: [(id: String, image: CGImage)]? = WallPlaceholders.all()
        #else
            let placeholders: [(id: String, image: CGImage)]? = nil
        #endif
        return RoomController(
            pipeline: pipeline,
            hungPhotoStore: UserDefaultsHungPhotoStore(),
            placeholders: placeholders,
            restInterval: RoomDebugLaunch.restInterval ?? { restIntervalMillis() }
        )
    }

    /// Ano's motions for the room menu (Android's `director.reachablePoses()`): the poses she
    /// can reach now, where she is and where she is heading; a tap asks the director.
    var menuPoses: RoomMenuPoses {
        let state = anoState
        let poses = reachablePoses.map { MenuPose(id: $0.rawValue, label: $0.label, holdable: $0.holdable) }
        let progress = MenuPoseProgress(
            currentId: state.current.rawValue,
            targetId: state.target.rawValue,
            isPending: state.isPending
        )
        return RoomMenuPoses(poses: poses, progress: progress) { [weak self] pose in
            guard let pose = AnoPose(rawValue: pose.id) else { return }
            self?.request(pose)
        }
    }

    /// The room's part of the debug line: the clip on screen, rest or play, and what the room shows.
    var debugSummary: String {
        let state = anoState
        let how = state.resting ? "rest" : "play"
        let clip = state.playing.name.replacingOccurrences(of: "ano_", with: "")
        let wall = wallUsesRealPhotos ? "photos" : "placeholders"
        return "room \(clip) \(how), \(shownPhase == .night ? "night" : "day"), wall \(wall)"
    }
}
