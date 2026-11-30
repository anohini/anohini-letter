import KioskCore
import SwiftUI

private let patchHeight: CGFloat = 64
private let patchElevation: CGFloat = 2
private let patchGap: CGFloat = 10
private let portraitSize: CGFloat = 48

/// Menu "People" (Android's `PeoplePanel`): a felt card with few words and no heading. The
/// home's people as stitched felt patches, each with their round portrait (their photo until
/// one exists, a small spinner while it is drawn) and name; a tap opens their card
/// (`onOpen`). Then the one line `peopleNote` and the "Add a person" pill (`onAdd`). With
/// nobody yet, just the line and the pill.
struct PeoplePanel: View {
    let entries: [PersonEntry]
    let onOpen: TapChoice<String>
    let onAdd: TapAction

    var body: some View {
        VStack(alignment: .leading, spacing: feltDialogGap) {
            if !entries.isEmpty {
                FlowRows(spacing: patchGap) {
                    ForEach(entries) { entry in
                        PersonPatch(entry: entry) { onOpen(entry.id) }
                    }
                }
            }
            FeltFineText(peopleNote)
            FeltPillButton(label: addPersonLabel, emphasized: true, action: onAdd)
        }
        .accessibilityElement(children: .contain)
        .accessibilityLabel(peopleLabel)
    }
}

/// One person: a stitched felt patch with their round portrait and name, a button.
private struct PersonPatch: View {
    let entry: PersonEntry
    let action: TapAction

    var body: some View {
        Button(action: action) {
            HStack(spacing: 10) {
                RoundPortrait(entry: entry, size: portraitSize)
                Text(entry.name)
                    .roomFont(RoomType.menuSetting)
                    .foregroundStyle(Palette.feltInk)
                    .multilineTextAlignment(.leading)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .padding(.leading, 8)
            .padding(.trailing, 16)
            .padding(.vertical, 8)
            .frame(minHeight: patchHeight)
        }
        .buttonStyle(FeltButtonStyle(felt: .ivoryLight, shape: FeltShape(cornerRadius: patchHeight / 2), elevation: patchElevation, stitched: true))
        .accessibilityLabel(entry.name)
        .accessibilityHint(entry.status == .drawing ? drawingText(entry.name) : "")
    }
}
