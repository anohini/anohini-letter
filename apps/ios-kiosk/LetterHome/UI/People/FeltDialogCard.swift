import KioskCore
import SwiftUI

/// The felt dialogs' sizes (Android's shared `FeltDialog`).
let feltDialogCorner: CGFloat = 24
let feltDialogElevation: CGFloat = 12
let feltDialogMaxWidth: CGFloat = 480
let feltDialogPadding: CGFloat = 24
let feltDialogGap: CGFloat = 16
/// A dialog keeps this much of the screen at each side.
let feltDialogMargin: CGFloat = 16

/// The width of a felt dialog on a screen `screenWidth` wide, and the width of its content.
func feltDialogWidth(screenWidth: CGFloat) -> CGFloat {
    max(min(screenWidth - 2 * feltDialogMargin, feltDialogMaxWidth), 0)
}

func feltDialogContentWidth(screenWidth: CGFloat) -> CGFloat {
    max(feltDialogWidth(screenWidth: screenWidth) - 2 * feltDialogPadding, 0)
}

/// A dialog cut from the room's stitched ivory felt (Android's `FeltDialog`): an optional
/// `title` (a heading for VoiceOver) and the `content`, `width` wide, scrolling inside the felt
/// beyond `maxHeight` (the keyboard shrinks it). It is always the same scroll view, so a
/// keyboard coming up never rebuilds the content (the typed name and its focus stay); a drag
/// puts the keyboard away. The felt takes every tap on it, so only the scrim closes it.
struct FeltDialogCard<Content: View>: View {
    var title: String?
    let width: CGFloat
    let maxHeight: CGFloat
    @ViewBuilder let content: Content

    @State private var contentHeight: CGFloat = 0

    var body: some View {
        FeltPatch(felt: .ivory, shape: FeltShape(cornerRadius: feltDialogCorner), elevation: feltDialogElevation, stitched: true) {
            ScrollView(.vertical) {
                VStack(alignment: .leading, spacing: feltDialogGap) {
                    if let title {
                        Text(title)
                            .roomFont(RoomType.title)
                            .foregroundStyle(Palette.feltInk)
                            .fixedSize(horizontal: false, vertical: true)
                            .accessibilityAddTraits(.isHeader)
                    }
                    content
                }
                .padding(feltDialogPadding)
                .frame(width: width, alignment: .leading)
                .onGeometryChange(for: CGFloat.self, of: \.size.height) { contentHeight = $0 }
            }
            .scrollBounceBehavior(.basedOnSize)
            .scrollDismissesKeyboard(.interactively)
            .frame(width: width, height: min(contentHeight, maxHeight))
        }
        .contentShape(Rectangle())
    }
}

/// Body text in a felt dialog.
struct FeltBodyText: View {
    let text: String
    var bold = false

    init(_ text: String, bold: Bool = false) {
        self.text = text
        self.bold = bold
    }

    var body: some View {
        Text(text)
            .roomFont(bold ? RoomType.menuSetting : RoomType.body)
            .foregroundStyle(Palette.feltInk)
            .fixedSize(horizontal: false, vertical: true)
    }
}

/// A felt dialog's small print, muted.
struct FeltFineText: View {
    let text: String

    init(_ text: String) {
        self.text = text
    }

    var body: some View {
        Text(text)
            .roomFont(RoomType.fine)
            .foregroundStyle(Palette.feltInkMuted)
            .fixedSize(horizontal: false, vertical: true)
    }
}

/// Puts the keyboard away (the Name field ends editing).
@MainActor
func dismissKeyboard() {
    UIApplication.shared.sendAction(#selector(UIResponder.resignFirstResponder), to: nil, from: nil, for: nil)
}
