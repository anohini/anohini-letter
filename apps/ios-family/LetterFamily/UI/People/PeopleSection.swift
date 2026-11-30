import FamilyCore
import SwiftUI

/// "People at Mom's home" in a home's settings (board 5): the line saying what Ano does with
/// them; one row per person (the round portrait, or the face photo until there is one; the
/// name; who added them; a chevron) that opens the person card; the gold "+ Add a person"
/// (hidden at four people); and "Up to 4 people." under them.
struct PeopleSection: View {
    let home: Home
    let people: PeopleState
    let onOpen: (String) -> Void
    let onAdd: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(peopleSectionTitle(home.label))
                    .letterFont(FeltType.fieldLabel)
                    .foregroundStyle(Palette.ink)
                    .accessibilityAddTraits(.isHeader)
                Text(peopleSectionNote)
                    .letterFont(FeltType.quiet)
                    .foregroundStyle(Palette.inkQuiet)
                    .fixedSize(horizontal: false, vertical: true)
            }
            if people.listLoaded {
                ForEach(people.entries) { entry in
                    PersonRow(entry: entry) { onOpen(entry.id) }
                }
                if people.canAdd {
                    Button(action: onAdd) {
                        GoldPillLabel(label: addPersonLabel, systemImage: "plus")
                    }
                    .buttonStyle(PressStyle())
                    .padding(.top, 2)
                }
                Text(peopleLimitText)
                    .letterFont(FeltType.tiny)
                    .foregroundStyle(Palette.inkQuiet)
            } else {
                ProgressView()
                    .tint(Palette.inkMuted)
                    .frame(maxWidth: .infinity, minHeight: 56)
            }
        }
    }
}

/// One person: the round portrait, the name, who added them, and a chevron to their card.
private struct PersonRow: View {
    let entry: PersonEntry
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 14) {
                PersonAvatar(entry: entry)
                VStack(alignment: .leading, spacing: 2) {
                    Text(entry.name)
                        .letterFont(FeltType.pill)
                        .foregroundStyle(Palette.ink)
                        .lineLimit(1)
                    if let origin = entry.origin {
                        Text(personOriginText(origin))
                            .letterFont(FeltType.quiet)
                            .foregroundStyle(Palette.inkQuiet)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                Image(systemName: "chevron.right")
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundStyle(Palette.inkMuted)
                    .accessibilityHidden(true)
            }
            .padding(.vertical, 6)
            .contentShape(Rectangle())
        }
        .buttonStyle(PressStyle())
        .accessibilityElement(children: .combine)
        .accessibilityHint(entry.status == .drawing ? portraitDrawingText(entry.name) : "")
    }
}
