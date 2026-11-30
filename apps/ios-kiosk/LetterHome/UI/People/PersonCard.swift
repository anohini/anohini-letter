import KioskCore
import SwiftUI

/// The tiles' size where the card has room (owner board TerminalPerson); smaller on a narrow phone.
private let tileMaxSize: CGFloat = 156
private let tileGap: CGFloat = 16
private let tileCorner: CGFloat = 16
private let tileStitchInset: CGFloat = 5
private let tileStitch = StrokeStyle(lineWidth: 1.5, lineCap: .round, dash: [5, 5])
/// The portrait sits on the tile's paper with this margin.
private let portraitMargin: CGFloat = 10
private let captionGap: CGFloat = 8

/// The tiles' edge for a card whose content is `contentWidth` wide.
func personTileSize(contentWidth: CGFloat) -> CGFloat {
    max(min(tileMaxSize, (contentWidth - tileGap) / 2), 0)
}

/// One person's card (owner, 2026-11-30: after "Add a person" and when a person is tapped):
/// the name; side by side the stored photo ("Photo", with "Forget <Name>" under it) and
/// Ano's picture ("Ano's picture", with "Draw again" under it: a spinner and "Ano is drawing
/// <Name>..." while it runs, "Couldn't draw the picture now." after a failure); the line on
/// how Ano draws them; "Done" at the bottom right; the small print. No route patch anywhere
/// on this card. Forget asks first (`ForgetCard`).
struct PersonCard: View {
    let entry: PersonEntry
    let contentWidth: CGFloat
    let onForget: TapAction
    let onDrawAgain: TapAction
    let onDone: TapAction

    var body: some View {
        let tile = personTileSize(contentWidth: contentWidth)
        VStack(alignment: .leading, spacing: feltDialogGap) {
            HStack(alignment: .top, spacing: tileGap) {
                TileColumn(caption: personPhotoCaption, size: tile) {
                    JpegImage(jpeg: entry.face, maxPixel: Int(tile * 3))
                        .frame(width: tile, height: tile, alignment: .top)
                        .clipped()
                } button: {
                    FeltPillButton(label: forgetPersonLabel(entry.name), fillsWidth: true, action: onForget)
                }
                TileColumn(caption: personPictureCaption, size: tile) {
                    PortraitTileContent(entry: entry, size: tile)
                } button: {
                    FeltPillButton(label: drawAgainLabel, fillsWidth: true, action: onDrawAgain)
                        .disabled(!entry.canDrawAgain)
                }
            }
            .frame(maxWidth: .infinity)
            FeltBodyText(personCardLine(entry.name))
            HStack {
                Spacer(minLength: 0)
                FeltPillButton(label: doneLabel, emphasized: true, action: onDone)
            }
            FeltFineText(personCardNote(entry.name))
        }
    }
}

/// A small caption, a square stitched paper tile and a button under it, all one width.
private struct TileColumn<Tile: View, Action: View>: View {
    let caption: String
    let size: CGFloat
    @ViewBuilder let tile: Tile
    @ViewBuilder let button: Action

    var body: some View {
        VStack(spacing: captionGap) {
            Text(caption)
                .roomFont(RoomType.tileCaption)
                .foregroundStyle(Palette.feltInkMuted)
                .lineLimit(1)
            ZStack {
                Palette.paperRaised
                tile
            }
            .frame(width: size, height: size)
            .clipShape(RoundedRectangle(cornerRadius: tileCorner))
            .overlay {
                RoundedRectangle(cornerRadius: tileCorner - tileStitchInset)
                    .inset(by: tileStitchInset)
                    .stroke(Palette.warmGold, style: tileStitch)
            }
            button
        }
        .frame(width: size)
    }
}

/// What Ano's picture tile shows for the person's portrait status.
private struct PortraitTileContent: View {
    let entry: PersonEntry
    let size: CGFloat

    var body: some View {
        switch entry.status {
        case .drawing:
            TileWords(drawingText(entry.name), spinner: true)
        case .failed:
            TileWords(portraitFailedText, spinner: false)
        case .drawn, .missing:
            if let portrait = entry.portrait {
                JpegImage(jpeg: portrait, maxPixel: Int(size * 3), contentMode: .fit)
                    .padding(portraitMargin)
                    .accessibilityElement()
                    .accessibilityLabel("\(entry.name)'s picture")
            }
        }
    }
}

private struct TileWords: View {
    let text: String
    let spinner: Bool

    init(_ text: String, spinner: Bool) {
        self.text = text
        self.spinner = spinner
    }

    var body: some View {
        VStack(spacing: 12) {
            if spinner {
                FeltSpinner(size: 40)
            }
            Text(text)
                .roomFont(RoomType.smallPill)
                .foregroundStyle(Palette.feltInk)
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
        }
        .padding(14)
        .accessibilityElement(children: .combine)
    }
}

/// "Forget <Name>?" (Android's `ConfirmForgetDialog`): Cancel, and the main Forget.
struct ForgetCard: View {
    let onCancel: TapAction
    let onForget: TapAction

    var body: some View {
        HStack(spacing: 8) {
            Spacer(minLength: 0)
            FeltPillButton(label: cancelLabel, action: onCancel)
            FeltPillButton(label: forgetLabel, emphasized: true, action: onForget)
        }
    }
}
