import FamilyCore
import SwiftUI

/*
 * The small felt pieces every screen shares: a home's name patch (Deep Indigo felt, stitched
 * in its letter's thread), the sun tag (gold felt), the embroidered route patch at a given
 * height, round icon buttons, the gold buttons, the notice strip and paper fields.
 */

let letterTouchSize: CGFloat = 44

/// How large a name patch is.
enum NamePatchSize {
    case card
    case detail
    case sheet

    var style: LetterTextStyle {
        switch self {
        case .card: FeltType.nameCard
        case .detail: FeltType.nameDetail
        case .sheet: FeltType.nameSheet
        }
    }

    var padding: EdgeInsets {
        switch self {
        case .card: EdgeInsets(top: 7, leading: 15, bottom: 7, trailing: 15)
        case .detail: EdgeInsets(top: 8, leading: 18, bottom: 8, trailing: 18)
        case .sheet: EdgeInsets(top: 10, leading: 20, bottom: 10, trailing: 20)
        }
    }

    var radius: CGFloat {
        switch self {
        case .card: 13
        case .detail: 14
        case .sheet: 16
        }
    }
}

/// A home's name on Deep Indigo felt with ivory words, stitched in `thread` (the letter's
/// route: gold on the home terminal, silver in the cloud).
struct NamePatch: View {
    let label: String
    var thread: CaptionSource = .onDevice
    var size: NamePatchSize = .card

    var body: some View {
        Text(label)
            .letterFont(size.style)
            .foregroundStyle(Palette.warmIvory)
            .lineLimit(1)
            .padding(size.padding)
            .felted(.indigo, radius: size.radius, stitch: .route(thread), shade: .patch)
    }
}

/// This morning: gold felt with the sun and the time she was up ("6:40"); VoiceOver hears
/// "Up at 6:40 this morning".
struct SunTag: View {
    let time: String
    var large = false

    var body: some View {
        HStack(spacing: 5) {
            Image(systemName: "sun.max")
                .font(.system(size: 13, weight: .semibold))
                .foregroundStyle(Palette.ink)
            Text(time)
                .letterFont(FeltType.tag)
                .foregroundStyle(Palette.ink)
        }
        .padding(.horizontal, large ? 12 : 11)
        .padding(.vertical, large ? 7 : 6)
        .felted(.gold, radius: 12, shade: .tag)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(morningDescription(time))
    }
}

/// The embroidered route patch `height` tall (the art is 640 x 220).
struct RouteBadge: View {
    let source: CaptionSource
    let height: CGFloat

    var body: some View {
        RoutePatch(source: source, width: height * CGFloat(patchSourceWidth / patchSourceHeight))
    }
}

/// A round 44 pt button with only an icon, no felt (back, "...", close); `label` is what
/// VoiceOver says.
struct PlainIconButton: View {
    let systemImage: String
    let label: String
    var color = Palette.ink
    var size: CGFloat = 20
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(systemName: systemImage)
                .font(.system(size: size, weight: .semibold))
                .foregroundStyle(color)
                .frame(width: letterTouchSize, height: letterTouchSize)
                .contentShape(Circle())
        }
        .buttonStyle(PressStyle())
        .accessibilityLabel(label)
    }
}

/// The inside of a gold button: an optional icon and the words, full width.
struct GoldButtonLabel: View {
    let label: String
    var systemImage: String?
    var busy = false

    var body: some View {
        HStack(spacing: 10) {
            if busy {
                ProgressView().tint(Palette.ink)
            } else if let systemImage {
                Image(systemName: systemImage)
                    .font(.system(size: 17, weight: .semibold))
                    .accessibilityHidden(true)
            }
            Text(label)
                .letterFont(FeltType.button)
                .multilineTextAlignment(.center)
        }
        .foregroundStyle(Palette.ink)
        .padding(16)
        .frame(maxWidth: .infinity, minHeight: 56)
        .felted(.gold, radius: 28, stitch: .quiet(inset: 4.5), shade: .footButton)
    }
}

/// The gold button at a screen's foot (Send, Pair, Choose a photo).
struct GoldButton: View {
    let label: String
    var systemImage: String?
    var busy = false
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            GoldButtonLabel(label: label, systemImage: systemImage, busy: busy)
        }
        .buttonStyle(PressStyle())
    }
}

/// "Call Mom" on paper-light felt, full width, with a quiet stitch.
struct CallPill: View {
    let label: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 10) {
                Image(systemName: "phone")
                    .font(.system(size: 16, weight: .semibold))
                    .accessibilityHidden(true)
                Text(label).letterFont(FeltType.pill)
            }
            .foregroundStyle(Palette.ink)
            .padding(14)
            .frame(maxWidth: .infinity, minHeight: 52)
            .felted(.ivoryLight, radius: 26, stitch: .quiet(inset: 3.5), shade: .patch)
        }
        .buttonStyle(PressStyle())
    }
}

/// A notice on red felt (the Notice red is for notices only): the kiosk's line and when,
/// and a paper "Call Mom" pill. VoiceOver hears whose home first.
struct NoticeStrip: View {
    let homeLabel: String
    let notice: AnomalyNotice
    let nowMillis: Int64
    let onCall: () -> Void

    var body: some View {
        HStack(spacing: 12) {
            Text(noticeLine(notice, nowMillis: nowMillis, timeZone: .current))
                .letterFont(FeltType.notice)
                .foregroundStyle(Palette.paperRaised)
                .frame(maxWidth: .infinity, alignment: .leading)
                .accessibilityLabel(noticeSpoken(home: homeLabel, notice: notice, nowMillis: nowMillis, timeZone: .current))
            Button(action: onCall) {
                HStack(spacing: 6) {
                    Image(systemName: "phone")
                        .font(.system(size: 14, weight: .semibold))
                        .accessibilityHidden(true)
                    Text(callLabel(homeLabel)).letterFont(FeltType.tag).lineLimit(1)
                }
                .foregroundStyle(Palette.notice)
                .padding(.horizontal, 16)
                .padding(.vertical, 11)
                .background(Capsule().fill(Palette.paperRaised))
            }
            .buttonStyle(PressStyle())
            .fixedSize()
        }
        .padding(EdgeInsets(top: 12, leading: 18, bottom: 12, trailing: 14))
        .frame(maxWidth: .infinity)
        .background { FeltFill(felt: .notice) }
        .accessibilityElement(children: .contain)
    }
}

/// A field on paper with a faint indigo edge (the mockups' inputs).
struct PaperFieldBackground: ViewModifier {
    var radius: CGFloat = 12
    var focused = false

    func body(content: Content) -> some View {
        content
            .background { RoundedRectangle(cornerRadius: radius, style: .continuous).fill(Palette.paperRaised) }
            .overlay {
                RoundedRectangle(cornerRadius: radius, style: .continuous)
                    .strokeBorder(Palette.deepIndigo.opacity(focused ? 0.55 : 0.18), lineWidth: 1.5)
            }
    }
}

extension View {
    func paperField(radius: CGFloat = 12, focused: Bool = false) -> some View {
        modifier(PaperFieldBackground(radius: radius, focused: focused))
    }
}
