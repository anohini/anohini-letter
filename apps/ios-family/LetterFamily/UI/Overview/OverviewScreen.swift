import FamilyCore
import SwiftUI

/// With two or more homes the app opens here (owner, 2026-11-29: several homes together, not
/// a switcher): one scroll, no headings, a small "Send" pill at the top (the sending screen
/// with home chips), one felt letter card per home in the family's order (a notice as a red
/// strip on top of its card), and "Add a home" at the end. A tap on a card opens that home's
/// TODAY over this screen.
struct OverviewScreen: View {
    let model: FamilyModel

    @State private var sending = false

    var body: some View {
        let now = currentTimeMillis()
        let zone = TimeZone.current
        let cards = model.cards(nowMillis: now, timeZone: zone)
        ZStack {
            PaperBackground {
                ScrollView {
                    LazyVStack(spacing: pieceSpacing) {
                        HStack {
                            Spacer()
                            LetterIconPill(systemImage: "paperplane.fill", label: sendLabel, emphasized: true) { sending = true }
                        }
                        ForEach(cards) { card in
                            HomeCardView(card: card, nowMillis: now, thumbnail: thumbnail(for: card)) {
                                model.openHome(card.home.householdId)
                            }
                        }
                        LetterIconPill(systemImage: "plus", label: addHomeLabel, action: model.beginAddingHome)
                            .padding(.top, blockGap)
                    }
                    .padding(.horizontal, screenPaddingHorizontal)
                    .padding(.vertical, screenPaddingVertical)
                }
            }
            .accessibilityHidden(sending)
            if sending {
                SendScreen(model: model, initialTargets: .choosing(from: model.homes), onBack: { sending = false })
                    .transition(.move(edge: .trailing))
            }
        }
        .animation(.easeInOut(duration: 0.25), value: sending)
    }

    /// F2's picture of the card's latest letter, if any.
    private func thumbnail(for card: HomeCard) -> AnyView? {
        guard let letter = card.latestLetter, let context = model.context(for: card.home) else { return nil }
        return model.hooks.pictures.letterThumbnail(for: letter, in: context)
    }
}
