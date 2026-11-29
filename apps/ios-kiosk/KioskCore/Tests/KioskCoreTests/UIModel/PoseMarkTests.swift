import Testing
@testable import KioskCore

@Suite("PoseMark")
struct PoseMarkTests {

    private enum Pose: CaseIterable { case idle, tea, nap }

    private func marks(current: Pose, target: Pose, isPending: Bool) -> [Pose: PoseMark] {
        Dictionary(uniqueKeysWithValues: Pose.allCases.map { ($0, poseMark(for: $0, current: current, target: target, isPending: isPending)) })
            .filter { $0.value != PoseMark.none }
    }

    @Test("resting in idle marks only idle as current")
    func resting() {
        #expect(marks(current: .idle, target: .idle, isPending: false) == [.idle: .current])
    }

    @Test("a requested pose she has not reached is pending, the pose she is in stays current")
    func pending() {
        #expect(marks(current: .idle, target: .tea, isPending: true) == [.idle: .current, .tea: .pending])
    }

    @Test("the latest request is the only pending one")
    func latest() {
        #expect(marks(current: .idle, target: .nap, isPending: true) == [.idle: .current, .nap: .pending])
    }

    @Test("a one-shot pose she is playing is both current and still pending: current wins")
    func oneShot() {
        #expect(marks(current: .tea, target: .tea, isPending: true) == [.tea: .current])
    }

    @Test("menu poses carry their own progress")
    func menuPoses() {
        let idle = MenuPose(id: "idle", label: "Idle", holdable: true)
        let tea = MenuPose(id: "tea", label: "Tea", holdable: true)
        let progress = MenuPoseProgress(currentId: "idle", targetId: "tea", isPending: true)
        #expect(progress.mark(for: idle) == .current)
        #expect(progress.mark(for: tea) == .pending)
    }

    @Test("pills say the pose state in words")
    func descriptions() {
        #expect(poseStateDescription(.current) == "Current pose")
        #expect(poseStateDescription(.pending) == "On her way")
        #expect(poseStateDescription(.none) == nil)
    }
}
