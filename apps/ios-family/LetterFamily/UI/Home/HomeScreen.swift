import FamilyCore
import SwiftUI

let addHomeLabel = "Add a home"
let sendLabel = "Send"
let sendHint = "Send a photo and words"

/// Home (owner, 2026-11-29: every home at a glance): today's date and "+" (add a home), then
/// one compact felt card per home (a home with a notice first), two to a screen; the gold
/// "Send" button floats at the bottom right. A tap on a card opens that home's detail.
struct HomeScreen: View {
    let model: FamilyModel

    var body: some View {
        // "Today" follows the latest update of anything on the screen.
        let now = currentTimeMillis()
        let zone = TimeZone.current
        let cards = model.cards(nowMillis: now, timeZone: zone)
        ZStack(alignment: .bottomTrailing) {
            Palette.warmIvory.ignoresSafeArea()
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    HomeHeader(date: headerDateLabel(LocalDay(millis: now, timeZone: zone)), onAdd: model.beginAddingHome)
                    ForEach(cards) { card in
                        HomeCardView(
                            card: card,
                            illustration: illustration(for: card),
                            nowMillis: now,
                            onOpen: { model.openDetail(card.home.householdId) },
                            onCall: { model.call(card.home.householdId) }
                        )
                    }
                }
                .padding(.horizontal, 16)
                .padding(.top, 8)
                // Room for the Send button over the last card.
                .padding(.bottom, 104)
            }
            SendButton(action: model.openSend)
                .padding(.trailing, 18)
                .padding(.bottom, 30)
                .ignoresSafeArea(edges: .bottom)
            if let toast = model.toast {
                // Beside the Send button, clear of the cards' bars.
                ToastLine(text: toast)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.leading, 16)
                    .padding(.trailing, 150)
                    .padding(.bottom, 34)
                    .ignoresSafeArea(edges: .bottom)
                    .transition(.opacity)
            }
        }
        .animation(.easeInOut(duration: 0.25), value: model.toast)
    }

    /// Ano's picture of the card's letter, when the card shows one.
    private func illustration(for card: HomeCard) -> Illustration? {
        guard case let .picture(letter) = card.body else { return nil }
        return model.pictures(for: card.home)?.state.illustrations[letter.day]
    }
}

/// Today's date on the left, "+" (add a home) on the right in a dashed circle.
private struct HomeHeader: View {
    let date: String
    let onAdd: () -> Void

    var body: some View {
        HStack {
            Text(date)
                .letterFont(FeltType.date)
                .foregroundStyle(Palette.ink)
                .accessibilityAddTraits(.isHeader)
            Spacer()
            Button(action: onAdd) {
                Image(systemName: "plus")
                    .font(.system(size: 17, weight: .semibold))
                    .foregroundStyle(Palette.inkMuted)
                    .frame(width: letterTouchSize, height: letterTouchSize)
                    .overlay {
                        Circle()
                            .inset(by: 3.25)
                            .stroke(Palette.inkMuted.opacity(0.5), style: StrokeStyle(lineWidth: 1.5, dash: [3, 1.5]))
                    }
                    .contentShape(Circle())
            }
            .buttonStyle(PressStyle())
            .accessibilityLabel(addHomeLabel)
        }
        .padding(.leading, 8)
        .padding(.trailing, 4)
    }
}

/// The extended gold felt button: the envelope and "Send".
private struct SendButton: View {
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 10) {
                Image(systemName: "envelope")
                    .font(.system(size: 20, weight: .medium))
                Text(sendLabel).letterFont(FeltType.button)
            }
            .foregroundStyle(Palette.ink)
            .padding(.horizontal, 22)
            .padding(.vertical, 16)
            .felted(.gold, radius: 30, stitch: .quiet(inset: 4.5), shade: .button)
        }
        .buttonStyle(PressStyle())
        .accessibilityLabel(sendHint)
    }
}

/// A short line after a send ("Sent to Mom."), on light felt, for a few seconds.
private struct ToastLine: View {
    let text: String

    var body: some View {
        Text(text)
            .letterFont(FeltType.tag)
            .foregroundStyle(Palette.ink)
            .multilineTextAlignment(.center)
            .padding(.horizontal, 18)
            .padding(.vertical, 12)
            .felted(.ivoryLight, radius: 22, stitch: .route(.onDevice, inset: 3.5), shade: .patch)
            .accessibilityAddTraits(.updatesFrequently)
    }
}
