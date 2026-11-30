import FamilyCore
import SwiftUI

/// The person card (owner, 2026-11-30; board F2), after "Send and draw" and when a person is
/// tapped: the name; side by side the stored photo ("Photo") with the red "Remove Ken" under
/// it (asks first) and Ano's portrait ("Ano's picture") with "Draw again" under it (off while
/// drawing); a line on what the home does with them; the gold "Done"; and a small line on
/// what the two buttons do. No route patch on this card. Closes itself when the person is gone.
struct PersonCardScreen: View {
    let home: Home
    let pictures: any PictureSource
    let personId: String
    let onDone: () -> Void

    @State private var confirmingRemove = false
    @State private var removing = false
    @State private var message: String?

    var body: some View {
        let entry = pictures.state.people.entry(personId)
        ZStack {
            if let entry {
                card(entry)
                    .accessibilityHidden(confirmingRemove)
                if confirmingRemove {
                    RemovePersonDialog(name: entry.name, home: home, onRemove: { remove(entry) }, onDismiss: { confirmingRemove = false })
                }
            }
        }
        .animation(.easeInOut(duration: 0.15), value: confirmingRemove)
        .interactiveDismissDisabled(removing)
        .onChange(of: entry == nil) { _, gone in
            // Removed here, on the terminal or on another phone.
            if gone, !removing { onDone() }
        }
    }

    private func card(_ entry: PersonEntry) -> some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                Text(entry.name)
                    .letterFont(FeltType.title)
                    .foregroundStyle(Palette.ink)
                    .accessibilityAddTraits(.isHeader)
                    .padding(.top, 24)
                HStack(alignment: .top, spacing: 16) {
                    photoColumn(entry)
                    pictureColumn(entry)
                }
                .frame(maxWidth: .infinity)
                Text(personCardLine(entry.name, home: home.label))
                    .letterFont(FeltType.consent)
                    .foregroundStyle(Palette.ink)
                    .fixedSize(horizontal: false, vertical: true)
                Text(personCardNote(entry.name, home: home.label))
                    .letterFont(FeltType.quiet)
                    .foregroundStyle(Palette.inkQuiet)
                    .fixedSize(horizontal: false, vertical: true)
                if let message {
                    Text(message)
                        .letterFont(FeltType.quiet)
                        .foregroundStyle(Palette.ink)
                }
            }
            .padding(.horizontal, 20)
            .padding(.bottom, 16)
        }
        .safeAreaInset(edge: .bottom) {
            HStack {
                Spacer()
                Button(action: onDone) { GoldPillLabel(label: personDoneLabel) }
                    .buttonStyle(PressStyle())
                    .disabled(removing)
            }
            .padding(.horizontal, 20)
            .padding(.bottom, 8)
        }
    }

    private func photoColumn(_ entry: PersonEntry) -> some View {
        TileColumn(caption: personPhotoCaption) {
            StitchedTile {
                PictureImage(jpeg: entry.person.face, maxPixel: faceEdgePx, contentMode: .fill)
            }
            .accessibilityElement()
            .accessibilityLabel("\(possessive(entry.name)) photo")
            .accessibilityAddTraits(.isImage)
        } button: {
            Button {
                message = nil
                confirmingRemove = true
            } label: {
                LightPillLabel(label: removePersonLabel(entry.name), color: Palette.notice, height: 46, style: FeltType.tag, busy: removing)
            }
            .buttonStyle(PressStyle())
            .disabled(removing)
        }
    }

    private func pictureColumn(_ entry: PersonEntry) -> some View {
        TileColumn(caption: personPictureCaption) {
            StitchedTile { PortraitTileInside(entry: entry) }
        } button: {
            Button {
                message = nil
                pictures.drawPortraitAgain(entry.id)
            } label: {
                LightPillLabel(label: drawAgainLabel, height: 46, style: FeltType.tag)
            }
            .buttonStyle(PressStyle())
            .disabled(entry.status == .drawing || removing)
        }
    }

    private func remove(_ entry: PersonEntry) {
        confirmingRemove = false
        removing = true
        Task {
            let removed = await pictures.removePerson(entry.id)
            removing = false
            if removed {
                onDone()
            } else {
                message = removePersonFailedText(entry.name)
            }
        }
    }
}

/// A small caption, the tile under it, and its button under the tile.
private struct TileColumn<Tile: View, Action: View>: View {
    let caption: String
    @ViewBuilder let tile: Tile
    @ViewBuilder let button: Action

    var body: some View {
        VStack(spacing: 8) {
            Text(caption)
                .letterFont(FeltType.caption)
                .foregroundStyle(Palette.inkQuiet)
                .accessibilityHidden(true)
            tile
            button
        }
        .frame(maxWidth: 160)
    }
}

/// Inside the portrait's tile: the portrait; while it is drawn here, the spinner and "Ano is
/// drawing Ken..."; after a failed drawing, "Couldn't draw the picture now."; or "No picture yet."
private struct PortraitTileInside: View {
    let entry: PersonEntry

    var body: some View {
        switch entry.status {
        case .drawing:
            VStack(spacing: 10) {
                ProgressView().tint(Palette.inkMuted)
                tileWords(portraitDrawingText(entry.name))
            }
            .accessibilityElement(children: .combine)
        case .failed:
            tileWords(portraitFailedText)
        case .drawn:
            if let portrait = entry.portrait {
                PictureImage(jpeg: portrait.jpeg, maxPixel: portraitEdgePx, contentMode: .fill)
                    .accessibilityElement()
                    .accessibilityLabel("\(possessive(entry.name)) picture by Ano")
                    .accessibilityAddTraits(.isImage)
            }
        case .missing:
            tileWords(portraitMissingText)
        }
    }

    private func tileWords(_ text: String) -> some View {
        Text(text)
            .letterFont(FeltType.quiet)
            .foregroundStyle(Palette.inkQuiet)
            .multilineTextAlignment(.center)
            .padding(.horizontal, 14)
    }
}

/// "Remove Ken?" in a felt dialog over the card.
private struct RemovePersonDialog: View {
    let name: String
    let home: Home
    let onRemove: () -> Void
    let onDismiss: () -> Void

    var body: some View {
        FeltDialog(
            title: removePersonTitle(name),
            actions: [FeltDialogAction(label: "Keep", action: onDismiss), FeltDialogAction(label: removeLabel, main: true, action: onRemove)],
            onDismiss: onDismiss
        ) {
            DialogBody(text: removePersonBody(name, home: home.label))
        }
    }
}
