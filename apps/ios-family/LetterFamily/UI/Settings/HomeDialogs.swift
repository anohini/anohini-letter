import FamilyCore
import SwiftUI

let renameLabel = "Rename"
let removeLabel = "Remove"

/// Which dialog is open over a home's settings.
enum HomeDialog: Equatable {
    case rename(Home)
    case remove(Home)
}

/// "Rename": the home's name on this phone, in a felt dialog.
struct RenameHomeDialog: View {
    let home: Home
    @Binding var text: String
    let onSave: () -> Void
    let onDismiss: () -> Void

    var body: some View {
        FeltDialog(
            title: "Rename this home?",
            actions: [FeltDialogAction(label: "Cancel", action: onDismiss), FeltDialogAction(label: "Save", main: true, action: onSave)],
            onDismiss: onDismiss
        ) {
            FeltTextField(
                label: whoLivesThereLabel,
                text: Binding(get: { text }, set: { text = homeLabelInput($0) }),
                capitalization: .words,
                onSubmit: onSave
            )
        }
    }
}

/// "Remove": the phone forgets the home after asking (pairing again needs a new code).
struct RemoveHomeDialog: View {
    let home: Home
    let onRemove: () -> Void
    let onDismiss: () -> Void

    var body: some View {
        FeltDialog(
            title: "Remove \(home.label)?",
            actions: [FeltDialogAction(label: "Keep", action: onDismiss), FeltDialogAction(label: removeLabel, main: true, action: onRemove)],
            onDismiss: onDismiss
        ) {
            DialogBody(text: "This phone will forget this home. To see it again, pair with a new code.")
        }
    }
}
