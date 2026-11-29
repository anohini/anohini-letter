import FamilyCore
import SwiftUI

/// The first lines of the latest letter on a card.
private let previewLines = 3

/// One home on the overview: a notice as a red felt strip on top (its line and "Call"), then
/// the home's felt letter card: the home's name tag, the sun tag with today's wake-up time
/// (once today's letter arrived) and a small red dot when there is a notice; the first lines
/// of the latest letter fading out (or "No letter yet"), F2's picture of it on the right in
/// a small felt frame; and the latest moment of today at the bottom. A tap on the card opens
/// the home's TODAY; VoiceOver reads the card as one button.
struct HomeCardView: View {
    let card: HomeCard
    let nowMillis: Int64
    let thumbnail: AnyView?
    let onOpen: () -> Void

    var body: some View {
        VStack(spacing: 8) {
            if let notice = card.notice {
                // The card right under it names the home.
                NoticePatch(notice: HomeNotice(householdId: card.home.householdId, label: nil, notice: notice), nowMillis: nowMillis)
            }
            Button(action: onOpen) { cardBody }
                .buttonStyle(FeltButtonStyle(
                    felt: .ivoryLight, shape: FeltShape(cornerRadius: 22), elevation: 5,
                    stitched: true, stitchColor: card.latestLetter.map { Palette.thread($0.source) } ?? Palette.warmGold
                ))
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(homeCardSpoken(card, timeZone: .current))
                .accessibilityHint("Opens this home's today")
                .accessibilityAddTraits(.isButton)
        }
    }

    private var cardBody: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 10) {
                HomeNamePatch(label: card.home.label)
                if let upAt = card.upAtLabel { MorningTag(upAtLabel: upAt, compact: true) }
                Spacer(minLength: 0)
                if card.hasNotice {
                    Circle().fill(Palette.notice).frame(width: 10, height: 10)
                }
            }
            HStack(alignment: .top, spacing: 14) {
                preview
                    .frame(maxWidth: .infinity, alignment: .leading)
                if let thumbnail {
                    FeltPatch(felt: .ivory, shape: FeltShape(cornerRadius: 12), elevation: 2) {
                        thumbnail
                            .frame(width: 72, height: 72)
                            .clipShape(RoundedRectangle(cornerRadius: 6))
                            .padding(6)
                    }
                }
            }
            if let moment = card.latestMoment {
                HStack(alignment: .firstTextBaseline, spacing: 10) {
                    Text(timeLabel(moment.capturedAtMillis, timeZone: .current))
                        .letterFont(LetterType.labelMedium)
                        .foregroundStyle(Palette.inkQuiet)
                    Text(moment.text)
                        .letterFont(LetterType.bodyMedium)
                        .foregroundStyle(Palette.ink)
                        .lineLimit(1)
                        .frame(maxWidth: .infinity, alignment: .leading)
                    RouteDot(source: moment.source)
                }
            }
        }
        .padding(.horizontal, 22)
        .padding(.top, 18)
        .padding(.bottom, 20)
        .frame(maxWidth: .infinity, alignment: .leading)
        .multilineTextAlignment(.leading)
    }

    @ViewBuilder
    private var preview: some View {
        switch card.preview {
        case .loading:
            Color.clear.frame(height: 1)
        case .none:
            QuietText(text: noLetterYetText, style: LetterType.bodyLarge)
        case let .letter(letter):
            LetterPreviewText(text: letter.text)
        }
    }
}

/// The first `previewLines` lines of a letter; a longer letter fades out at the bottom.
private struct LetterPreviewText: View {
    let text: String

    @Environment(\.letterFontScale) private var scale

    var body: some View {
        let style = LetterType.bodyLarge
        let maxHeight = CGFloat(style.lineHeight * Double(previewLines)) * scale + 2
        ViewThatFits(in: .vertical) {
            words.fixedSize(horizontal: false, vertical: true)
            words
                .lineLimit(previewLines)
                .mask {
                    LinearGradient(stops: [.init(color: .black, location: 0.5), .init(color: .clear, location: 1)], startPoint: .top, endPoint: .bottom)
                }
        }
        .frame(maxHeight: maxHeight, alignment: .top)
    }

    private var words: some View {
        Text(text)
            .letterFont(LetterType.bodyLarge)
            .foregroundStyle(Palette.ink)
    }
}
