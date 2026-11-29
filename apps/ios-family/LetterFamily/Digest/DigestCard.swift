import FamilyCore
import SwiftUI

let digestWritingText = "Writing..."
let digestTryAgainLabel = "Try again"

private let digestGap: CGFloat = 12

/// The weekly digest, in the "All notes" fold: written in the cloud from caption text, so it
/// always carries the silver "On cloud" patch and is stitched in silver thread. Once written,
/// its week stands in the corner like a letter's date; no heading. Android: `DigestCard.kt`.
struct DigestCard: View {
    let model: DigestModel

    var body: some View {
        let card = model.card
        let stitch: Color = if case .ready = card { Palette.thread(.inCloud) } else { Palette.warmGold }
        LetterFeltCard(stitchColor: stitch, spacing: digestGap) {
            switch card {
            case .loading:
                ProgressRing()
            case .ready(let digest):
                WrittenDigest(digest: digest)
            case .canWrite(let message):
                if let message { BodyLine(text: message) }
                ActionWithCloudPatch {
                    LetterPillButton(label: writeDigestLabel, action: model.write)
                }
            case .writing:
                ActionWithCloudPatch {
                    HStack(spacing: digestGap) {
                        ProgressRing()
                        QuietText(text: digestWritingText)
                    }
                }
            case .loadFailed(let message):
                BodyLine(text: message)
                LetterPillButton(label: digestTryAgainLabel, action: model.retry)
            }
        }
    }
}

private struct WrittenDigest: View {
    let digest: WeeklyDigest

    var body: some View {
        HStack(alignment: .center) {
            RoutePatch(source: .inCloud)
            Spacer(minLength: digestGap)
            Text(digestWeekLabel(weekStartMillis: digest.weekStartMillis, timeZone: .current))
                .letterFont(LetterType.labelMedium)
                .foregroundStyle(Palette.inkQuiet)
        }
        Text(digest.summaryText)
            .letterFont(LetterType.bodyLarge)
            .foregroundStyle(Palette.ink)
            .fixedSize(horizontal: false, vertical: true)
    }
}

/// The action (or its progress) with the silver patch beside it: this is written in the cloud.
private struct ActionWithCloudPatch<Content: View>: View {
    @ViewBuilder let content: Content

    var body: some View {
        HStack(alignment: .center) {
            content
            Spacer(minLength: digestGap)
            RoutePatch(source: .inCloud)
        }
    }
}

private struct ProgressRing: View {
    var body: some View {
        ProgressView().tint(Palette.thread(.inCloud))
    }
}

private struct BodyLine: View {
    let text: String

    var body: some View {
        Text(text).letterFont(LetterType.bodyMedium).foregroundStyle(Palette.ink)
    }
}
