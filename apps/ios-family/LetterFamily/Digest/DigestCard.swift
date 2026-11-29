import FamilyCore
import SwiftUI

let digestWritingText = "Writing..."
let digestTryAgainLabel = "Try again"

/// The weekly digest at the foot of a home's detail, on paper: its week ("Nov 23 - 29")
/// beside a small calendar, the text, and the silver "ON CLOUD" patch (it is written in the
/// cloud from the week's caption text). Before there is one: the offer to write it, with
/// the same patch. Android: `DigestCard.kt`.
struct DigestCard: View {
    let source: any DigestSource

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            switch source.card {
            case .loading:
                ProgressView().tint(Palette.thread(.inCloud))
                    .frame(maxWidth: .infinity)
            case let .ready(digest):
                WeekLine(text: digestWeekLabel(weekStartMillis: digest.weekStartMillis, timeZone: .current))
                Text(digest.summaryText)
                    .letterFont(FeltType.digest)
                    .foregroundStyle(Palette.ink)
                    .fixedSize(horizontal: false, vertical: true)
                CloudLine()
            case let .canWrite(message):
                if let message { BodyLine(text: message) }
                HStack {
                    LetterPillButton(label: writeDigestLabel, action: source.write)
                    Spacer(minLength: 10)
                    RouteBadge(source: .inCloud, height: 20)
                }
            case .writing:
                HStack(spacing: 10) {
                    ProgressView().tint(Palette.thread(.inCloud))
                    Text(digestWritingText).letterFont(FeltType.quiet).foregroundStyle(Palette.inkQuiet)
                    Spacer(minLength: 10)
                    RouteBadge(source: .inCloud, height: 20)
                }
            case let .loadFailed(message):
                BodyLine(text: message)
                LetterPillButton(label: digestTryAgainLabel, action: source.retry)
            }
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Palette.paperRaised)
        .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
        .shade(Shade(y: 2, blur: 5, alpha: 0.2))
    }
}

/// The digest's week beside a small calendar.
private struct WeekLine: View {
    let text: String

    var body: some View {
        HStack(spacing: 8) {
            Image(systemName: "calendar")
                .font(.system(size: 13, weight: .semibold))
            Text(text).letterFont(FeltType.label)
        }
        .foregroundStyle(Palette.inkQuiet)
        .accessibilityElement(children: .combine)
    }
}

/// The silver patch at the digest's end.
private struct CloudLine: View {
    var body: some View {
        HStack {
            Spacer()
            RouteBadge(source: .inCloud, height: 20)
        }
    }
}

private struct BodyLine: View {
    let text: String

    var body: some View {
        Text(text).letterFont(FeltType.moment).foregroundStyle(Palette.ink)
    }
}
