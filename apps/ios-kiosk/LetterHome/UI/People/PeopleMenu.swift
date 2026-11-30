@preconcurrency import AVFoundation
import KioskCore
import SwiftUI

/// What the People dialogs show and may do (Android's `FaceMenu`): the home's people with
/// their photos and portraits, "Add a person"'s state, and the actions. `previewSession` is
/// the front camera's session for the live picture (drawn on the screen only); nil leaves the
/// picture's frame with a stand-in (the simulator has no camera).
struct PeopleMenu {
    let entries: [PersonEntry]
    let adding: AddPersonState
    var previewSession: AVCaptureSession?
    /// "Add a person" opened: the last try's line goes.
    let onAddOpened: TapAction
    let onTakePhoto: TapChoice<String>
    let onDrawAgain: TapChoice<String>
    let onForget: TapChoice<String>

    func entry(_ personId: String) -> PersonEntry? {
        entries.first { $0.id == personId }
    }

    var personIds: Set<String> { Set(entries.map(\.id)) }
}

extension PeopleMenu {
    /// The People dialogs on the kiosk's own people (`KioskModel.people`).
    @MainActor
    static func live(_ model: KioskModel) -> PeopleMenu? {
        guard let people = model.people, people.householdId != nil else { return nil }
        return PeopleMenu(
            entries: people.entries,
            adding: people.adding,
            previewSession: model.cameraPreviewSession,
            onAddOpened: { people.addDialogOpened() },
            onTakePhoto: { model.addPerson(rawName: $0) },
            onDrawAgain: { people.drawAgain($0) },
            onForget: { personId in Task { await people.forget(personId) } }
        )
    }
}
