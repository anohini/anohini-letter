import FamilyCore
import SwiftUI

let todayLabel = "Today"

/// Today so far: a small clock and "Today", the newest moments with their time and a gold
/// or silver dot (written on the home terminal or in the cloud), and "N more notes" that
/// opens the rest of today's notes.
struct TodayMoments: View {
    let notes: TodayNotes
    let errorMessage: String?

    @State private var expanded = false

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 8) {
                Image(systemName: "clock")
                    .font(.system(size: 13, weight: .semibold))
                Text(todayLabel).letterFont(FeltType.label)
            }
            .foregroundStyle(Palette.inkQuiet)
            .accessibilityAddTraits(.isHeader)
            if let errorMessage {
                Text(errorMessage).letterFont(FeltType.moment).foregroundStyle(Palette.ink)
            }
            VStack(alignment: .leading, spacing: 9) {
                ForEach(notes.moments + (expanded ? notes.rest : [])) { MomentRow(entry: $0) }
            }
            if !expanded, let more = moreNotesLabel(notes.rest.count) {
                Button {
                    withAnimation(.easeInOut(duration: 0.2)) { expanded = true }
                } label: {
                    Text(more)
                        .letterFont(FeltType.smallButton)
                        .foregroundStyle(Palette.inkQuiet)
                        .padding(.leading, 50)
                        .frame(minHeight: letterTouchSize)
                        .contentShape(Rectangle())
                }
                .buttonStyle(PressStyle())
                .padding(.top, -6)
            }
        }
        .padding(.horizontal, 6)
        .padding(.vertical, 4)
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

/// One moment: its time, the route's dot and the note. VoiceOver reads it as one piece.
private struct MomentRow: View {
    let entry: CaptionEntry

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 10) {
            Text(clockLabel(entry.capturedAtMillis, timeZone: .current))
                .letterFont(FeltType.moment)
                .foregroundStyle(Palette.inkQuiet)
                .frame(minWidth: 40, alignment: .leading)
            Circle()
                .fill(Palette.thread(entry.source))
                .frame(width: 9, height: 9)
                .alignmentGuide(.firstTextBaseline) { $0[.bottom] }
            Text(entry.text)
                .letterFont(FeltType.moment)
                .foregroundStyle(Palette.ink)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(clockLabel(entry.capturedAtMillis, timeZone: .current)), \(entry.text). \(entry.source.spokenRoute)")
    }
}

/// On the frame now: the last photo the family sent in a small Deep Indigo felt frame (a tap
/// shows it large), its words in quotes and who sent it.
struct FrameNow: View {
    let photo: SentPhoto
    let homeLabel: String
    let onOpen: () -> Void

    @Environment(\.displayScale) private var displayScale

    var body: some View {
        HStack(spacing: 14) {
            Button(action: onOpen) {
                DecodedImage(id: photo.id, data: photo.jpeg, maxPixel: Int(104 * displayScale)) { Palette.softSilver }
                    .frame(width: 104, height: 78)
                    .clipShape(RoundedRectangle(cornerRadius: 2))
                    .padding(6)
                    .felted(.indigo, radius: 8, shade: .patch)
            }
            .buttonStyle(PressStyle())
            .accessibilityLabel("The photo on \(possessive(homeLabel)) frame, tap to see it large")
            VStack(alignment: .leading, spacing: 4) {
                if let note = photo.note {
                    Text("\u{201C}\(note)\u{201D}")
                        .letterFont(FeltType.frameWords)
                        .foregroundStyle(Palette.ink)
                        .fixedSize(horizontal: false, vertical: true)
                }
                Text(frameNowLine(from: photo.from, label: homeLabel))
                    .letterFont(FeltType.quiet)
                    .foregroundStyle(Palette.inkQuiet)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .accessibilityElement(children: .combine)
        }
        .padding(12)
        .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(Palette.paperRaised.opacity(0.7)))
    }
}
