import FamilyCore
import SwiftUI

/// Between the felt pieces: room for each piece's soft shadow.
let pieceSpacing: CGFloat = 14
/// Extra room above the frame and the fold: the layout, not headings, separates the blocks.
let blockGap: CGFloat = 14
let screenPaddingHorizontal: CGFloat = 20
let screenPaddingVertical: CGFloat = 24

/// The Warm Ivory ground behind everything, day and night (the family app has no night
/// theme); the felt pieces sit on it. Content stays clear of the bars and the keyboard.
struct PaperBackground<Content: View>: View {
    @ViewBuilder let content: Content

    var body: some View {
        ZStack(alignment: .topLeading) {
            Palette.warmIvory.ignoresSafeArea()
            content
        }
    }
}

/// The stacked logo (symbol above the indigo wordmark) from the logo kit, never retyped,
/// recoloured or stretched; at least 112 pt wide, with its clear space around it.
struct StackedLogo: View {
    var width: CGFloat = 160

    /// Half a square's side (96 of 195 units) around the logo.
    var clearSpace: CGFloat { width * 48 / 195 }

    var body: some View {
        Image("AnohiniStacked")
            .resizable()
            .interpolation(.high)
            .aspectRatio(195.01 / 134.03, contentMode: .fit)
            .frame(width: max(width, 112))
            .accessibilityLabel("Anohini")
    }
}

/// The app's name in the felt face (the logo itself is always the picture).
struct AppTitle: View {
    var body: some View {
        Text("Anohini Letter")
            .letterFont(LetterType.headlineLarge)
            .foregroundStyle(Palette.ink)
            .accessibilityAddTraits(.isHeader)
    }
}

/// Signing in and checking the stored homes: the logo, like the cover of a box.
struct StartingScreen: View {
    var body: some View {
        PaperBackground {
            VStack(spacing: 20) {
                StackedLogo()
                    .padding(.bottom, StackedLogo().clearSpace)
                AppTitle()
                ProgressView().tint(Palette.warmGold)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .padding(24)
        }
    }
}

struct StartupFailedScreen: View {
    let message: String
    let onRetry: () -> Void

    var body: some View {
        PaperBackground {
            VStack(spacing: 20) {
                AppTitle()
                Text(message)
                    .letterFont(LetterType.bodyLarge)
                    .foregroundStyle(Palette.ink)
                    .multilineTextAlignment(.center)
                LetterPillButton(label: "Try again", emphasized: true, action: onRetry)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .padding(24)
        }
    }
}

/// A calm one-line notice on felt (the note listener broke).
struct CalmNotice: View {
    let message: String

    var body: some View {
        LetterFeltCard {
            Text(message).letterFont(LetterType.bodyMedium).foregroundStyle(Palette.ink)
        }
    }
}
