import FamilyCore
import SwiftUI

let removeHomeLabel = "Remove this home"
let closeLabel = "Close"

/// A home's own sheet (owner, 2026-11-29: the picture character "is not a note"), cut from the
/// ivory felt, few words and no heading: the home's name as a small felt name patch (with a
/// round cross to close), "Rename", the picture character (F2's card: make, change or remove
/// it, with its consent step as before), and "Remove this home". Rename and Remove close the
/// sheet and open their felt dialog over the homes. Dragging down closes it too.
struct HomeSheetView: View {
    let home: Home
    let character: AnyView?
    let onRename: () -> Void
    let onRemove: () -> Void
    let onClose: () -> Void

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: pieceSpacing) {
                ForEach(homeSheetParts(hasCharacter: character != nil), id: \.self) { part in
                    switch part {
                    case .name:
                        HStack(spacing: 8) {
                            HomeNamePatch(label: home.label)
                            Spacer(minLength: 0)
                            LetterIconButton(systemImage: "xmark", label: closeLabel, action: onClose)
                        }
                    case .rename:
                        LetterIconPill(systemImage: "pencil", label: renameLabel, action: onRename)
                    case .character:
                        character
                    case .remove:
                        LetterIconPill(systemImage: "minus.circle", label: removeHomeLabel, action: onRemove)
                            .padding(.top, blockGap)
                    }
                }
            }
            .padding(.horizontal, screenPaddingHorizontal)
            .padding(.top, screenPaddingVertical)
            .padding(.bottom, screenPaddingVertical)
        }
        .accessibilityElement(children: .contain)
        .accessibilityLabel(homeSettingsLabel(home.label))
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
        .presentationCornerRadius(28)
        .presentationBackground {
            FeltPatch(felt: .ivory, shape: FeltShape(cornerRadius: 0), elevation: 0) {
                Color.clear.frame(maxWidth: .infinity, maxHeight: .infinity)
            }
        }
    }
}
