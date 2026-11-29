import FamilyCore
import SwiftUI

let sendLabel = "Send"
let allNotesLabel = "All notes"
let callLabel = "Call"

/// A notice from a home (MVP: late wake-up; Android `NoticePatch`): a felt patch in the
/// Notice red (reserved for notices) over the ivory felt, stitched in ivory thread, with the
/// kiosk's one line, the home's label when there are several homes, and a "Call" pill.
/// VoiceOver hears whose home and when it was noticed too.
struct NoticePatch: View {
    let notice: HomeNotice
    let nowMillis: Int64

    var body: some View {
        FeltPatch(felt: .ivory, shape: FeltShape(cornerRadius: 18), elevation: 3, stitched: true, stitchColor: Palette.warmIvory) {
            HStack(spacing: 12) {
                VStack(alignment: .leading, spacing: 2) {
                    if let label = notice.label {
                        Text(label)
                            .letterFont(LetterType.titleSmall)
                            .foregroundStyle(Palette.warmIvory)
                    }
                    Text(notice.notice.message)
                        .letterFont(LetterType.bodyMedium)
                        .foregroundStyle(Palette.warmIvory)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(noticeSpoken(notice, nowMillis: nowMillis, timeZone: .current))
                LetterIconPill(systemImage: "phone.fill", label: callLabel) { ContactCaller.shared.call() }
            }
            .padding(.leading, 20)
            .padding(.trailing, 12)
            .padding(.vertical, 14)
            .frame(maxWidth: .infinity)
            .background(Palette.noticeFelt)
        }
    }
}

/// One note from home as a small felt chip (Android `MomentChip`): the time, the note, and
/// a tiny dot in the route's thread (the chip's stitch is in that thread too). VoiceOver
/// reads it as one piece.
struct MomentChip: View {
    let entry: CaptionEntry

    var body: some View {
        FeltPatch(felt: .ivory, shape: FeltShape(cornerRadius: 18), elevation: 2, stitched: true, stitchColor: Palette.thread(entry.source)) {
            HStack(alignment: .top, spacing: 12) {
                HStack(alignment: .firstTextBaseline, spacing: 12) {
                    Text(timeLabel(entry.capturedAtMillis, timeZone: .current))
                        .letterFont(LetterType.labelMedium)
                        .foregroundStyle(Palette.inkQuiet)
                    Text(entry.text)
                        .letterFont(LetterType.bodyMedium)
                        .foregroundStyle(Palette.ink)
                        .frame(maxWidth: .infinity, alignment: .leading)
                }
                RouteDot(source: entry.source).padding(.top, 6)
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 14)
        }
        .accessibilityElement(children: .combine)
    }
}

/// The frame (Android `HomeFrameRow`): the last photo the family sent, in a small Deep
/// Indigo felt frame, its few words in quotes, and the main "Send" pill. A tap on the photo
/// shows it large; the pill (and the frame while it is still empty) opens the sending screen.
struct HomeFrameRow: View {
    let latest: SentPhoto?
    let onOpenSend: () -> Void
    let onOpenPhoto: (SentPhoto) -> Void

    @Environment(\.displayScale) private var displayScale

    var body: some View {
        HStack(spacing: 18) {
            Button {
                if let latest { onOpenPhoto(latest) } else { onOpenSend() }
            } label: {
                framedPhoto
            }
            .buttonStyle(FeltButtonStyle(felt: .indigo, shape: FeltShape(cornerRadius: 14), elevation: 4))
            .accessibilityLabel(latest == nil ? "Home frame, no photo yet" : "Home frame, the last photo you sent, tap to see it large")
            VStack(alignment: .leading, spacing: 12) {
                if let note = latest?.note {
                    Text("\u{201C}\(note)\u{201D}")
                        .letterFont(LetterType.bodyMedium)
                        .foregroundStyle(Palette.inkQuiet)
                        .lineLimit(3)
                }
                LetterIconPill(systemImage: "paperplane.fill", label: sendLabel, emphasized: true, action: onOpenSend)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
    }

    private var framedPhoto: some View {
        ZStack {
            if let latest {
                DecodedImage(id: latest.id, data: latest.jpeg, maxPixel: Int(112 * displayScale)) { Palette.softSilver }
            } else {
                Palette.paperRaised
            }
        }
        .frame(width: 112, height: 112)
        .clipShape(RoundedRectangle(cornerRadius: 6))
        .padding(8)
    }
}

/// The one fold at the foot of TODAY (Android `NotesFoldToggle`): "All notes" opens the
/// rest of today's notes, the digest, the character and the home's own settings below it.
struct NotesFoldToggle: View {
    let open: Bool
    let onToggle: () -> Void

    var body: some View {
        LetterIconPill(systemImage: open ? "chevron.up" : "chevron.down", label: allNotesLabel, action: onToggle)
            .accessibilityValue(open ? "Expanded" : "Collapsed")
            .frame(maxWidth: .infinity)
    }
}
