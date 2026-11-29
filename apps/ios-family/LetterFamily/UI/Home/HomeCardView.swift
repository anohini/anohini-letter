import FamilyCore
import SwiftUI

private let cardRadius: CGFloat = 24
private let cardStitchWidth: CGFloat = 2
private let cardStitchInset: CGFloat = 6

/// One home on Home, cut from the ivory felt: today's letter as Ano's picture (16:10, its
/// small ON CLOUD patch), as its first lines on paper, or the envelope while she is not up;
/// then a bar with the home's name patch, the sun tag with her wake-up time and the
/// letter's route patch. The card is stitched gold (written on the home terminal) or silver
/// (in the cloud). A notice lies on top as a red strip with "Call". VoiceOver reads the card
/// as one button.
struct HomeCardView: View {
    let card: HomeCard
    let illustration: Illustration?
    let nowMillis: Int64
    let onOpen: () -> Void
    let onCall: () -> Void

    var body: some View {
        VStack(spacing: 0) {
            if let notice = card.notice {
                NoticeStrip(homeLabel: card.home.label, notice: notice, nowMillis: nowMillis, onCall: onCall)
            }
            Button(action: onOpen) {
                content
                    .overlay { stitch }
                    .contentShape(Rectangle())
            }
            .buttonStyle(PressStyle())
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(homeCardSpoken(card))
            .accessibilityHint("Opens \(possessive(card.home.label)) day")
            .accessibilityAddTraits(.isButton)
        }
        .felted(.ivory, radius: cardRadius, shade: .card)
    }

    private var content: some View {
        VStack(alignment: .leading, spacing: 0) {
            CardBody(card: card, illustration: illustration)
            HStack(spacing: 10) {
                NamePatch(label: card.home.label, thread: card.stitch, size: .card)
                if let upAt = card.upAtLabel {
                    SunTag(time: upAt)
                }
                Spacer(minLength: 0)
                if let letter = card.letter {
                    RouteBadge(source: letter.source, height: 21)
                }
            }
            .padding(EdgeInsets(top: 10, leading: 4, bottom: 2, trailing: 4))
        }
        .padding(EdgeInsets(top: 12, leading: 12, bottom: 10, trailing: 12))
    }

    /// The card's stitch, under the notice strip when there is one.
    private var stitch: some View {
        let top: CGFloat = card.notice == nil ? cardRadius : 4
        return UnevenRoundedRectangle(
            topLeadingRadius: top, bottomLeadingRadius: cardRadius, bottomTrailingRadius: cardRadius, topTrailingRadius: top,
            style: .continuous
        )
        .inset(by: cardStitchInset + cardStitchWidth / 2)
        .stroke(
            card.stitch == .onDevice ? Palette.warmGold.opacity(0.85) : Palette.softSilver.opacity(0.95),
            style: StrokeStyle(lineWidth: cardStitchWidth, lineCap: .butt, dash: [cardStitchWidth * 2, cardStitchWidth])
        )
        .allowsHitTesting(false)
    }
}

/// What fills the card above its bar.
private struct CardBody: View {
    let card: HomeCard
    let illustration: Illustration?

    var body: some View {
        switch card.body {
        case .picture:
            if let illustration {
                CardPicture(illustration: illustration)
            } else if let letter = card.letter {
                CardWords(text: letter.text)
            }
        case let .words(letter):
            CardWords(text: letter.text)
        case .waiting:
            WaitingPaper(text: waitingText(card.home.label))
        case .loading:
            WaitingPaper(text: nil)
        }
    }
}

/// The letter's first lines on paper, cut off with an ellipsis.
private struct CardWords: View {
    let text: String

    var body: some View {
        Text(text)
            .letterFont(FeltType.cardWords)
            .foregroundStyle(Palette.ink)
            .lineLimit(4)
            .truncationMode(.tail)
            .frame(maxWidth: .infinity, minHeight: 118, alignment: .topLeading)
            .padding(.horizontal, 18)
            .padding(.vertical, 16)
            .background(Palette.paperRaised)
            .clipShape(RoundedRectangle(cornerRadius: 13, style: .continuous))
            .shade(.paper)
    }
}

/// Before today's letter: an envelope on faint paper with a dashed edge, and when the
/// letter comes (nothing while the letters are read).
struct WaitingPaper: View {
    let text: String?

    var body: some View {
        Color.clear
            .aspectRatio(16.0 / 10.0, contentMode: .fit)
            .overlay {
                if let text {
                    VStack(spacing: 12) {
                        EnvelopeMark()
                        Text(text)
                            .letterFont(FeltType.waiting)
                            .foregroundStyle(Palette.inkQuiet)
                            .multilineTextAlignment(.center)
                    }
                    .padding(12)
                }
            }
            .background(Palette.paperRaised.opacity(0.6))
            .overlay {
                RoundedRectangle(cornerRadius: 13, style: .continuous)
                    .inset(by: 1)
                    .stroke(Palette.inkMuted.opacity(0.3), style: StrokeStyle(lineWidth: 2, dash: [4, 2]))
            }
            .clipShape(RoundedRectangle(cornerRadius: 13, style: .continuous))
    }
}

/// The envelope with its gold seal.
struct EnvelopeMark: View {
    var body: some View {
        SketchView(sketch: envelopeSketch)
            .frame(width: 80, height: 58)
            .accessibilityHidden(true)
    }
}

private let envelopeSketch = Sketch(width: 86, height: 62, svg: """
    <rect x="3" y="8" width="80" height="51" rx="4" fill="#FAF7F5" stroke="#3E3C52" stroke-width="1.8">
    <path d="M5 11 L43 38 L81 11" fill="none" stroke="#3E3C52" stroke-width="1.8">
    <circle cx="68" cy="14" r="9" fill="#D2A64C" stroke="#3E3C52" stroke-width="1.5">
    """)
