import FamilyCore
import SwiftUI

let earlierLetterLabel = "Earlier letter"
let laterLetterLabel = "Later letter"

/// A swipe this far (pt) turns to the next letter.
private let swipeThreshold: CGFloat = 60

/// Ano's letters on a detail, newest first: the page shown on paper, then a pager under it
/// ("< Nov 27" to the left for an earlier day, dots with the newest at the right, "Nov 28 >"
/// back). A swipe right on the letter turns to an earlier day. `picture` gives Ano's picture
/// of a letter's day; `onLongPress` (debug builds only) shows the sample letter.
struct LetterPager: View {
    let pages: [LetterPage]
    let homeLabel: String
    let picture: (DailyLetter) -> LetterPicture?
    let onLongPress: (() -> Void)?

    @State private var page = 0
    @State private var drag: CGFloat = 0
    /// Which way the last turn went, for the slide.
    @State private var towardsEarlier = true

    var body: some View {
        let shown = min(page, max(pages.count - 1, 0))
        VStack(spacing: 14) {
            if pages.indices.contains(shown) {
                sheet(pages[shown])
                    .id(pages[shown].id)
                    .transition(.asymmetric(
                        insertion: .move(edge: towardsEarlier ? .leading : .trailing).combined(with: .opacity),
                        removal: .move(edge: towardsEarlier ? .trailing : .leading).combined(with: .opacity)
                    ))
                    .offset(x: drag)
                    .simultaneousGesture(swipe(shown))
                    .accessibilityAction(named: earlierLetterLabel) { turn(from: shown, earlier: true) }
                    .accessibilityAction(named: laterLetterLabel) { turn(from: shown, earlier: false) }
            }
            if pages.count > 1 {
                pager(shown)
            }
        }
    }

    @ViewBuilder
    private func sheet(_ page: LetterPage) -> some View {
        switch page {
        case let .letter(letter):
            LetterSheet(letter: letter, picture: picture(letter))
                .longPress(onLongPress)
        case .waiting:
            WaitingSheet(text: waitingText(homeLabel))
                .longPress(onLongPress)
        }
    }

    private func pager(_ shown: Int) -> some View {
        let nav = letterNav(page: shown, count: pages.count)
        let dots = pageDots(page: shown, count: pages.count)
        return HStack {
            Group {
                if nav.hasEarlier {
                    PagerButton(label: pageLabel(pages[shown + 1]), earlier: true) { turn(from: shown, earlier: true) }
                } else {
                    Color.clear.frame(height: letterTouchSize)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            HStack(spacing: 6) {
                ForEach(0..<dots.count, id: \.self) { index in
                    Circle()
                        .fill(index == dots.current ? Palette.deepIndigo : Palette.softSilver)
                        .frame(width: 6, height: 6)
                }
            }
            .accessibilityHidden(true)
            Group {
                if nav.hasLater {
                    PagerButton(label: pageLabel(pages[shown - 1]), earlier: false) { turn(from: shown, earlier: false) }
                } else {
                    Color.clear.frame(height: letterTouchSize)
                }
            }
            .frame(maxWidth: .infinity, alignment: .trailing)
        }
        .padding(.top, -4)
    }

    private func swipe(_ shown: Int) -> some Gesture {
        DragGesture(minimumDistance: 24)
            .onChanged { value in
                guard abs(value.translation.width) > abs(value.translation.height) else { return }
                let nav = letterNav(page: shown, count: pages.count)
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
        let next = letterPage(after: shown, earlier: earlier, count: pages.count)
        guard next != shown else { return }
        towardsEarlier = earlier
        withAnimation(.easeInOut(duration: 0.28)) { page = next }
    }
}

/// "< Nov 27" (or "Nov 28 >"): the day it turns to, quiet and small.
private struct PagerButton: View {
    let label: String
    let earlier: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 4) {
                if earlier { chevron("chevron.left") }
                Text(label).letterFont(FeltType.smallButton)
                if !earlier { chevron("chevron.right") }
            }
            .foregroundStyle(Palette.inkQuiet)
            .padding(.horizontal, 8)
            .frame(minHeight: letterTouchSize)
            .contentShape(Rectangle())
        }
        .buttonStyle(PressStyle())
        .accessibilityLabel("Letter of \(label)")
    }

    private func chevron(_ name: String) -> some View {
        Image(systemName: name).font(.system(size: 14, weight: .semibold))
    }
}

/// One letter on paper: the postmark with its day, Ano's picture of the day (a tap opens it
/// large), the text, and "Ano" with the letter's route patch. VoiceOver reads the words as
/// one piece (the picture keeps its own button).
struct LetterSheet: View {
    let letter: DailyLetter
    let picture: LetterPicture?

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            if let picture {
                LetterFigure(picture: picture)
            }
            VStack(alignment: .leading, spacing: 12) {
                Text(letter.text)
                    .letterFont(FeltType.letter)
                    .foregroundStyle(Palette.ink)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .fixedSize(horizontal: false, vertical: true)
                    // Room for the postmark when there is no picture under it.
                    .padding(.top, picture == nil ? 30 : 0)
                HStack(spacing: 10) {
                    Spacer()
                    Text(letterSignature)
                        .letterFont(FeltType.signature)
                        .foregroundStyle(Palette.ink)
                    RouteBadge(source: letter.source, height: 22)
                }
            }
            .accessibilityElement(children: .combine)
            .accessibilityLabel("\(letterDayLabel(letter.day)). \(letter.text) \(letterSignature). \(letter.source.spokenRoute)")
        }
        .padding(EdgeInsets(top: 16, leading: 16, bottom: 14, trailing: 16))
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Palette.paperRaised)
        .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
        .shade(.letter)
        .overlay(alignment: .topTrailing) {
            PostmarkView(mark: postmark(letter.day))
                .offset(x: -12, y: -14)
        }
        .padding(.top, 8)
    }
}

/// Before today's letter, on a detail: the paper with the envelope and when it comes.
struct WaitingSheet: View {
    let text: String

    var body: some View {
        VStack(spacing: 12) {
            EnvelopeMark()
            Text(text)
                .letterFont(FeltType.waiting)
                .foregroundStyle(Palette.inkQuiet)
                .multilineTextAlignment(.center)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 44)
        .background(Palette.paperRaised)
        .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
        .shade(.letter)
        .padding(.top, 8)
        .accessibilityElement(children: .combine)
    }
}

/// The postmark: a dashed silver ring, tilted, with the letter's month over its day.
private struct PostmarkView: View {
    let mark: Postmark

    var body: some View {
        VStack(spacing: 0) {
            Text(mark.month).letterFont(FeltType.postMonth)
            Text(mark.day).letterFont(FeltType.postDay)
        }
        .foregroundStyle(Palette.inkQuiet)
        .frame(width: 58, height: 58)
        .background(Circle().fill(Palette.paperRaised.opacity(0.92)))
        .overlay {
            Circle()
                .inset(by: 1)
                .stroke(Palette.thread(.inCloud), style: StrokeStyle(lineWidth: 2, dash: [4, 2]))
        }
        .rotationEffect(.degrees(-10))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Postmark \(mark.month.capitalized) \(mark.day)")
    }
}

extension View {
    /// A long-press without changing what VoiceOver says (the debug sample only); nothing at
    /// all without an action, so scrolling is never held up.
    @ViewBuilder
    func longPress(_ action: (() -> Void)?) -> some View {
        if let action {
            contentShape(Rectangle()).onLongPressGesture(minimumDuration: 0.6, perform: action)
        } else {
            self
        }
    }
}
