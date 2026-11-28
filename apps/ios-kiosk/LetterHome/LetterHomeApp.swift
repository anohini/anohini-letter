import SwiftUI

@main
struct LetterHomeApp: App {
    @Environment(\.scenePhase) private var scenePhase
    @State private var model: KioskModel

    init() {
        // App Check must be installed before anything touches Firebase.
        FirebaseSetup.configure()
        _model = State(initialValue: KioskModel.live())
    }

    var body: some Scene {
        WindowGroup {
            KioskScreen(model: model)
                .onAppear { model.start() }
        }
        .onChange(of: scenePhase, initial: true) { _, phase in
            model.setInForeground(phase == .active)
        }
    }
}
