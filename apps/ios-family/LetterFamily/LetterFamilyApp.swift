import SwiftUI

/// Letter, the family app (Android `apps/family`): pairs with one or more home terminals
/// with their 6-digit codes (anonymous sign-in), then opens on Home: today's date and one
/// felt card per home with today's letter (Ano's picture, its first lines, or when it
/// comes), a notice on top. A card opens the home's day: the letter on paper with earlier
/// days, "Call", today's moments, the photo on her frame and the weekly digest; "Send" sends
/// a photo and a few words to the home frames. Every letter and note carries its route (gold
/// on the home terminal, silver in the cloud). Cut from the kiosk room's felt, few words.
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
