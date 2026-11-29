@testable import KioskCore

/// A scheduler on a fake clock that tests advance by hand (the stand-in for
/// kotlinx-coroutines-test's virtual time). `advance(by:)` runs, in time order, every action
/// due by the new time, including those scheduled meanwhile.
final class FakeRoomScheduler: RoomScheduler {
    private final class Task: RoomCancellable {
        let at: Int64
        let order: Int
        let action: () -> Void
        var cancelled = false

        init(at: Int64, order: Int, action: @escaping () -> Void) {
            self.at = at
            self.order = order
            self.action = action
        }

        func cancel() {
            cancelled = true
        }
    }

    private(set) var nowMillis: Int64 = 0
    private var tasks: [Task] = []
    private var nextOrder = 0

    @discardableResult
    func after(_ millis: Int64, _ action: @escaping () -> Void) -> RoomCancellable {
        let task = Task(at: nowMillis + max(millis, 0), order: nextOrder, action: action)
        nextOrder += 1
        tasks.append(task)
        return task
    }

    /// Moves the clock `millis` on, running what falls due on the way.
    func advance(by millis: Int64) {
        let end = nowMillis + millis
        while let task = nextDue(by: end) {
            nowMillis = max(nowMillis, task.at)
            tasks.removeAll { $0 === task }
            task.action()
        }
        nowMillis = end
    }

    /// Runs what is due now.
    func runCurrent() {
        advance(by: 0)
    }

    var pendingCount: Int { tasks.filter { !$0.cancelled }.count }

    private func nextDue(by end: Int64) -> Task? {
        tasks.removeAll { $0.cancelled }
        return tasks.filter { $0.at <= end }.min { ($0.at, $0.order) < ($1.at, $1.order) }
    }
}

/// An in-memory `HungPhotoStore`: `saved` is what a restart would read; `writes` every save, in order.
final class FakeHungPhotoStore: HungPhotoStore {
    var saved: String?
    private(set) var writes: [String?] = []

    init(saved: String? = nil) {
        self.saved = saved
    }

    func load() -> String? { saved }

    func save(_ photoId: String?) {
        saved = photoId
        writes.append(photoId)
    }
}

/// A shown cut that follows `director`'s cuts at once (a room video that draws each cut's
/// first frame with no delay), for tests about the order of things, not about that wait.
func everyCutShown(_ director: AnoDirector) -> (ShownCut, RoomCancellable) {
    let shown = ShownCut()
    let subscription = director.state.observe(initial: true) { shown.shown($0.cutId) }
    return (shown, subscription)
}

func graphClip(_ name: String) -> AnoClip {
    guard let clip = anoClipGraph.clip(named: name) else { preconditionFailure("No clip \(name)") }
    return clip
}

let motion2WallClips = WallFrameClips.motion2(anoClipGraph)!
let motion2Visit = NihiVisitClips.motion2(anoClipGraph)!

extension AnoDirector {
    /// The playing clip ends: the player starts the queued clip, or stops on the last frame.
    func finishClip() {
        if let next = value.next { advance(next) } else { clipEnded() }
    }

    /// Finishes clips until she rests; returns the clips started on the way (with the one
    /// playing now first when `includingCurrent`).
    @discardableResult
    func playUntilRest(includingCurrent: Bool = false) -> [String] {
        var played = includingCurrent ? [value.playing.name] : []
        var guardCount = 0
        while !value.resting && guardCount < 50 {
            finishClip()
            if !value.resting { played.append(value.playing.name) }
            guardCount += 1
        }
        return played
    }
}
