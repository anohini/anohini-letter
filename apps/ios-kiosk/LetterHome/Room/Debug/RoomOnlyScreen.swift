import KioskCore
import SwiftUI

/// Debug builds: Ano's room alone (launch argument `-roomOnly`), without Firebase or the
/// camera, with the sample pictures on the wall (it has no family photos), for checking the
/// room on a simulator.
///
/// - `-roomRest <seconds>`: the rest timer's interval (default: as in release, 45 to 75 s).
/// - `-roomScript "<action>@<seconds>,..."`: actions at times since launch: `pose:<name>`
///   (an `AnoPose` case, e.g. `pose:tea`), `night`, `morning`, `hang` (the next wall photo
///   now), `post` (a letter into the mailbox), `nihi` (Nihi now), `sample` (the sample family
///   words), `real` (the family's photos instead of the sample pictures), `samples` (the
///   sample pictures instead of the family's photos; the full kiosk starts on the family's
///   photos), `demo` (a chain of poses, one each time she rests: more than ten clip changes).
///   In the full kiosk also the pipeline's debug actions: `caption` ("Caption now"), `write`
///   ("Write the letter now"), `send` ("Send the letter now") and `clock` ("Clock: now" /
///   "Clock: 7:05").
/// - `-roomRestore`: remember the hung photo across launches (as the kiosk does).
struct RoomOnlyScreen: View {
    static var isRequested: Bool {
        #if DEBUG
            ProcessInfo.processInfo.arguments.contains("-roomOnly")
        #else
            false
        #endif
    }

    @Environment(\.scenePhase) private var scenePhase
    @State private var controller: RoomController
    @State private var script: RoomDebugScript

    init() {
        let arguments = ProcessInfo.processInfo.arguments
        let controller = RoomController(
            pipeline: nil,
            hungPhotoStore: arguments.contains("-roomRestore") ? UserDefaultsHungPhotoStore() : nil,
            placeholders: WallPlaceholders.all(),
            startsOnPlaceholders: true,
            restInterval: RoomDebugLaunch.restInterval ?? { restIntervalMillis() }
        )
        _controller = State(initialValue: controller)
        _script = State(initialValue: RoomDebugScript(RoomDebugLaunch.scriptText ?? "", controller: controller))
    }

    var body: some View {
        RoomView(controller: controller)
            .overlay(alignment: .top) {
                Text(label)
                    .font(.system(size: 11, design: .monospaced))
                    .foregroundStyle(controller.shownPhase == .night ? Color.white : Color.black)
                    .padding(.top, 60)
                    .allowsHitTesting(false)
            }
            .onAppear {
                controller.start()
                script.start()
            }
            .onChange(of: scenePhase, initial: true) { _, phase in
                controller.setActive(phase == .active)
            }
    }

    private var label: String {
        let state = controller.anoState
        let words = controller.wallWords.map { " | \($0.from ?? "family"): \($0.text)" } ?? ""
        return "\(state.playing.name) \(state.resting ? "rest" : "play") | \(controller.shownPhase)\(words)"
    }

}

/// Debug builds: the room's launch arguments, for `-roomOnly` and the full kiosk alike
/// (`-roomRest <seconds>`, `-roomScript "<action>@<seconds>,..."`; see `RoomOnlyScreen`).
/// Always nil in release builds.
enum RoomDebugLaunch {
    /// The rest timer's interval asked for, if any.
    static var restInterval: (() -> Int64)? {
        guard let seconds = value(after: "-roomRest").flatMap(Double.init) else { return nil }
        let millis = Int64(seconds * 1_000)
        return { millis }
    }

    /// The script asked for, if any.
    static var scriptText: String? { value(after: "-roomScript") }

    private static func value(after flag: String) -> String? {
        #if DEBUG
            let arguments = ProcessInfo.processInfo.arguments
            guard let index = arguments.firstIndex(of: flag), arguments.indices.contains(index + 1) else { return nil }
            return arguments[index + 1]
        #else
            return nil
        #endif
    }
}

/// Runs a `-roomScript` (see `RoomOnlyScreen`).
@MainActor
final class RoomDebugScript {
    private let steps: [(seconds: Double, action: String)]
    private weak var controller: RoomController?
    /// The pipeline's debug actions by name (the full kiosk only).
    private let pipelineActions: [String: @MainActor () -> Void]
    private var demo: [AnoPose] = []
    private var demoTimer: Timer?

    init(_ text: String, controller: RoomController, pipelineActions: [String: @MainActor () -> Void] = [:]) {
        self.controller = controller
        self.pipelineActions = pipelineActions
        steps = text.split(separator: ",").compactMap { item in
            let parts = item.split(separator: "@")
            guard parts.count == 2, let seconds = Double(parts[1]) else { return nil }
            return (seconds, String(parts[0]).trimmingCharacters(in: .whitespaces))
        }
    }

    func start() {
        for step in steps {
            DispatchQueue.main.asyncAfter(deadline: .now() + step.seconds) { [weak self] in
                self?.run(step.action)
            }
        }
    }

    private func run(_ action: String) {
        guard let controller else { return }
        RoomLog.room.info("Script: \(action)")
        if let pipelineAction = pipelineActions[action] { return pipelineAction() }
        switch action {
        case "night": controller.nightNow()
        case "morning": controller.morningNow()
        case "hang": hangWhenFree(tries: 120)
        case "post": controller.postLetterNow()
        case "nihi": controller.nihiComesNow()
        case "sample": controller.setShowsSampleMessage(true)
        case "real": controller.setWallUsesRealPhotos(true)
        case "samples": controller.setWallUsesRealPhotos(false)
        case "demo": startDemo()
        default:
            if action.hasPrefix("pose:"), let pose = AnoPose(rawValue: String(action.dropFirst(5))) {
                controller.request(pose)
            } else {
                RoomLog.room.warning("Script: unknown action \(action)")
            }
        }
    }

    /// The next wall photo, as soon as she is free for it (tried every 0.25 s).
    private func hangWhenFree(tries: Int) {
        guard let controller, tries > 0 else { return }
        let state = controller.anoState
        if state.resting && state.current == .idle && state.target == .idle && state.plan.isEmpty {
            controller.changeWallPhotoNow()
            return
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.25) { [weak self] in self?.hangWhenFree(tries: tries - 1) }
    }

    /// A chain of poses, the next asked for each time she rests where she was sent.
    private func startDemo() {
        demo = [.tea, .idle, .nap, .idle, .stretch, .waterPlant, .idle, .writeLetter, .letterDone, .away, .idle]
        demoTimer?.invalidate()
        demoTimer = Timer.scheduledTimer(withTimeInterval: 0.25, repeats: true) { [weak self] _ in
            MainActor.assumeIsolated { self?.demoStep() }
        }
    }

    private func demoStep() {
        guard let controller else { return }
        let state = controller.anoState
        guard state.resting, !state.isPending, state.plan.isEmpty else { return }
        guard !demo.isEmpty else {
            demoTimer?.invalidate()
            demoTimer = nil
            RoomLog.room.info("Script: demo done")
            return
        }
        let pose = demo.removeFirst()
        RoomLog.room.info("Script: demo asks for \(pose)")
        controller.request(pose)
    }
}
