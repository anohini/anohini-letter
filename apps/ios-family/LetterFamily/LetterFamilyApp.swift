import SwiftUI

/// Letter, the family app (Android `apps/family`): pairs with one or more home terminals
/// with their 6-digit codes (anonymous sign-in), then shows felt tabs ("All" with several
/// homes, one per home, "+") on the tab chosen last: Ano's daily letter, this morning's
/// wake-up time, a few of today's notes, the frame with "Send" (a photo and a few words back
/// to the home frame), and the "All notes" fold; each home's sheet holds its settings. Every letter and note carries its route (gold on the home terminal,
/// silver in the cloud). Everything is cut from the kiosk room's felt, with as few words as
/// possible and no headings.
@main
struct LetterFamilyApp: App {
    @State private var model: FamilyModel

    init() {
        #if DEBUG
            if let demo = DemoHomes.requested {
                _model = State(initialValue: demo.model())
                return
            }
        #endif
        // App Check must be installed before anything touches Firebase.
        FirebaseSetup.configure()
        let model = FamilyModel.live()
        _model = State(initialValue: model)
        model.start()
    }

    var body: some Scene {
        WindowGroup {
            RootView(model: model)
        }
    }
}
