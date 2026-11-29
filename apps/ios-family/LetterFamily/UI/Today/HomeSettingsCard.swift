import FamilyCore
import SwiftUI

let renameLabel = "Rename"
let removeLabel = "Remove"
let addHomeLabel = "Add a home"

/// The home's own card at the end of its fold: its name tag, "Rename" and "Remove", and,
/// while it is the only home, "Add a home" (with several homes that pill ends the overview).
struct HomeSettingsCard: View {
    let home: Home
    let isOnlyHome: Bool
    let onRename: () -> Void
    let onRemove: () -> Void
    let onAddHome: () -> Void

    var body: some View {
        LetterFeltCard(spacing: 14) {
            HStack(spacing: 10) {
                Image(systemName: "house.fill")
                    .font(.system(size: 17, weight: .semibold))
                    .foregroundStyle(Palette.warmGold)
                    .accessibilityHidden(true)
                HomeNamePatch(label: home.label)
            }
            ViewThatFits(in: .horizontal) {
                HStack(spacing: 10) { pills }
                VStack(alignment: .leading, spacing: 10) { pills }
            }
        }
    }

    @ViewBuilder
    private var pills: some View {
        LetterIconPill(systemImage: "pencil", label: renameLabel, action: onRename)
        LetterIconPill(systemImage: "minus.circle", label: removeLabel, action: onRemove)
        if isOnlyHome {
            LetterIconPill(systemImage: "plus", label: addHomeLabel, action: onAddHome)
        }
    }
}

/// Which dialog is open over a home's TODAY.
enum HomeDialog: Equatable {
    case rename
    case remove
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
                label: homeLabelFieldLabel,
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
