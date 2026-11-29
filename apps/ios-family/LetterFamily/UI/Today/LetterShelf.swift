import FamilyCore
import SwiftUI

/// A swipe this far (pt) turns to the next letter.
private let swipeThreshold: CGFloat = 60

/// Ano's letters, newest first (Android `LetterShelf`): swipe right (or the left chevron)
/// for earlier days; the newest lies at the right. A new letter arriving while TODAY is open
/// shows at once when the newest is showing. `onLongPress` is only set for the debug sample
/// letter. `picture` is F2's hook: Ano's picture of the day above the text.
struct LetterShelf: View {
    let letters: [DailyLetter]
    let onLongPress: (() -> Void)?
    let picture: (DailyLetter) -> AnyView?

    @State private var page = 0
    @State private var drag: CGFloat = 0
    /// Which way the last turn went, for the slide.
    @State private var towardsEarlier = true

    var body: some View {
        let shown = min(page, max(letters.count - 1, 0))
        VStack(spacing: 4) {
            if letters.indices.contains(shown) {
                LetterPaper(letter: letters[shown], picture: picture(letters[shown]), onLongPress: onLongPress)
                    .id(letters[shown].id)
                    .transition(.asymmetric(
                        insertion: .move(edge: towardsEarlier ? .leading : .trailing).combined(with: .opacity),
                        removal: .move(edge: towardsEarlier ? .trailing : .leading).combined(with: .opacity)
                    ))
                    .offset(x: drag)
                    .simultaneousGesture(swipe(shown))
                    .accessibilityAction(named: earlierLetterLabel) { turn(from: shown, earlier: true) }
                    .accessibilityAction(named: laterLetterLabel) { turn(from: shown, earlier: false) }
            }
            if letters.count > 1 {
                let nav = letterNav(page: shown, count: letters.count)
                HStack {
                    chevron(nav.hasEarlier, "chevron.left", earlierLetterLabel) { turn(from: shown, earlier: true) }
                    Spacer()
                    chevron(nav.hasLater, "chevron.right", laterLetterLabel) { turn(from: shown, earlier: false) }
                }
            }
        }
    }

    private func swipe(_ shown: Int) -> some Gesture {
        DragGesture(minimumDistance: 24)
            .onChanged { value in
                guard abs(value.translation.width) > abs(value.translation.height) else { return }
                let nav = letterNav(page: shown, count: letters.count)
                let open = value.translation.width > 0 ? nav.hasEarlier : nav.hasLater
                // Past either end it only gives a little.
                drag = open ? value.translation.width : value.translation.width / 4
            }
            .onEnded { value in
                let horizontal = abs(value.translation.width) > abs(value.translation.height)
                withAnimation(.easeOut(duration: 0.2)) { drag = 0 }
                guard horizontal, abs(value.translation.width) > swipeThreshold else { return }
                // Swipe right: an earlier day comes in from the left.
                turn(from: shown, earlier: value.translation.width > 0)
            }
    }

    private func turn(from shown: Int, earlier: Bool) {
        let next = letterPage(after: shown, earlier: earlier, count: letters.count)
        guard next != shown else { return }
        towardsEarlier = earlier
        withAnimation(.easeInOut(duration: 0.28)) { page = next }
    }

    @ViewBuilder
    private func chevron(_ shown: Bool, _ icon: String, _ label: String, action: @escaping () -> Void) -> some View {
        if shown {
            LetterIconButton(systemImage: icon, label: label, action: action)
        } else {
            Color.clear.frame(width: letterTouchTarget, height: letterTouchTarget)
        }
    }
}

/// One letter on felt letter paper (Android `LetterPaper`): the lighter felt, 22 pt corners,
/// stitched in the letter's route thread; its date in the corner, Ano's picture of the day
/// if there is one (F2), the text in the felt face with a generous line height, the
/// embroidered route patch and Ano's signature. VoiceOver reads it as one piece (the
/// picture keeps its own button).
struct LetterPaper: View {
    let letter: DailyLetter
    let picture: AnyView?
    let onLongPress: (() -> Void)?

    var body: some View {
        FeltPatch(felt: .ivoryLight, shape: FeltShape(cornerRadius: 22), elevation: 5, stitched: true, stitchColor: Palette.thread(letter.source)) {
            VStack(alignment: .leading, spacing: 14) {
                Text(letterDayLabel(letter.day))
                    .letterFont(LetterType.labelMedium)
                    .foregroundStyle(Palette.inkQuiet)
                    .frame(maxWidth: .infinity, alignment: .trailing)
                if let picture { picture }
                VStack(alignment: .leading, spacing: 14) {
                    Text(letter.text)
                        .letterFont(LetterType.letter)
                        .foregroundStyle(Palette.ink)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .fixedSize(horizontal: false, vertical: true)
                    HStack {
                        RoutePatch(source: letter.source)
                        Spacer()
                        Text(letterSignature)
                            .letterFont(LetterType.titleSmall)
                            .foregroundStyle(Palette.ink)
                    }
                }
                .accessibilityElement(children: .combine)
                .accessibilityLabel("\(letterDayLabel(letter.day)). \(letter.text) \(letterSignature). \(letter.source.spokenRoute)")
            }
            .padding(.horizontal, 26)
            .padding(.top, 20)
            .padding(.bottom, 22)
        }
        .longPress(onLongPress)
    }
}

/// One soft line where the letter will be. `onLongPress` (debug builds only) shows the sample letter.
struct FirstLetterPlaceholder: View {
    let onLongPress: (() -> Void)?

    var body: some View {
        Text(firstLetterText)
            .letterFont(LetterType.bodyLarge)
            .foregroundStyle(Palette.inkQuiet)
            .multilineTextAlignment(.center)
            .frame(maxWidth: .infinity)
            .padding(.vertical, 28)
            .longPress(onLongPress)
    }
}

extension View {
    /// A long-press without changing what VoiceOver says (the debug sample toggle only);
    /// nothing at all without an action, so scrolling is never held up.
    @ViewBuilder
    func longPress(_ action: (() -> Void)?) -> some View {
        if let action {
            contentShape(Rectangle()).onLongPressGesture(minimumDuration: 0.6, perform: action)
        } else {
            self
        }
    }
}
