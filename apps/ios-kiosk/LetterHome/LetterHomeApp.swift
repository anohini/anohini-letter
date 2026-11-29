import SwiftUI

@main
struct LetterHomeApp: App {
    @Environment(\.scenePhase) private var scenePhase
    /// Nil only in the UI-only and room-only launches (debug builds), which never touch Firebase.
    @State private var model: KioskModel?
    /// Ano's room on the pipeline; nil exactly when `model` is.
    @State private var room: RoomController?
    private let uiOnly = UIOnlyLaunch.scenario
    /// Debug builds, `-roomOnly`: Ano's room alone (RoomOnlyScreen), without Firebase.
    private let roomOnly = RoomOnlyScreen.isRequested

    init() {
        guard uiOnly == nil, !roomOnly else { return }
        // App Check must be installed before anything touches Firebase.
        FirebaseSetup.configure()
        let model = KioskModel.live()
        _model = State(initialValue: model)
        _room = State(initialValue: RoomController.live(pipeline: model))
    }

    var body: some Scene {
        WindowGroup {
            if roomOnly {
                RoomOnlyScreen()
            } else if let model, let room {
                KioskLiveScreen(model: model, room: room)
            } else {
                UIOnlyRoomScreen(scenario: uiOnly ?? .day)
            }
        }
        .onChange(of: scenePhase, initial: true) { _, phase in
            model?.setInForeground(phase == .active)
        }
    }
}
