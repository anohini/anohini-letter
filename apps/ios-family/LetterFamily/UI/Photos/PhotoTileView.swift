import FamilyCore
import SwiftUI

/// A square's thumbnail is decoded at most this many points on its long edge (a third of
/// the phone's width, with room for a 4:3 photo to fill its square).
private let thumbnailPoints: CGFloat = 160

/// One photo on the photos screen: the photo square in a thin Deep Indigo felt frame, the
/// gold "On the frame" tag on the newest; while choosing, a check circle (gold with an indigo
/// check when chosen, with a gold outline and the photo slightly dimmed). A tap opens it large
/// (or chooses it while choosing); a long-press starts choosing with it chosen.
struct PhotoTileView: View {
    let householdId: String
    let tile: PhotoTile
    let isChoosing: Bool
    let chosen: Bool
    let spoken: String
    let onTap: () -> Void
    let onLongPress: () -> Void

    @Environment(\.displayScale) private var displayScale
    @State private var pressing = false

    var body: some View {
        PhotoThumbnail(householdId: householdId, photo: tile.photo, maxPixel: Int(thumbnailPoints * displayScale))
            .clipShape(RoundedRectangle(cornerRadius: 4, style: .continuous))
            .opacity(chosen ? 0.75 : 1)
            .padding(4)
            .felted(.indigo, radius: 8)
            .overlay(alignment: .bottomLeading) {
                if tile.onFrame {
                    OnFrameTag().padding(8)
                }
            }
            .overlay(alignment: .topTrailing) {
                if isChoosing {
                    CheckCircle(chosen: chosen).padding(8)
                }
            }
            .overlay {
                if chosen {
                    // The mockup's 3 pt gold outline, 1 pt inside the frame's edge.
                    RoundedRectangle(cornerRadius: 10, style: .continuous)
                        .strokeBorder(Palette.warmGold, lineWidth: 3)
                        .padding(-2)
                }
            }
            .scaleEffect(pressing ? 0.97 : 1)
            .animation(.easeOut(duration: 0.12), value: pressing)
            .animation(.easeInOut(duration: 0.15), value: chosen)
            .contentShape(Rectangle())
            .onTapGesture(perform: onTap)
            .onLongPressGesture(minimumDuration: 0.4, perform: onLongPress) { pressing = $0 }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(spoken)
            .accessibilityAddTraits(.isButton)
            .accessibilityAction(.default, onTap)
            .accessibilityActions {
                if !isChoosing {
                    Button(chooseLabel, action: onLongPress)
                }
            }
    }
}

/// "On the frame": a small tag of gold felt.
private struct OnFrameTag: View {
    var body: some View {
        Text(onFrameTagLabel)
            .letterFont(FeltType.frameTag)
            .foregroundStyle(Palette.ink)
            .lineLimit(1)
            .padding(.horizontal, 7)
            .padding(.vertical, 3)
            .felted(.gold, radius: 8)
    }
}

/// While choosing: an empty ring on the photo, or gold with an indigo check when chosen.
private struct CheckCircle: View {
    let chosen: Bool

    var body: some View {
        ZStack {
            if chosen {
                Circle().fill(Palette.warmGold)
                Image(systemName: "checkmark")
                    .font(.system(size: 12, weight: .heavy))
                    .foregroundStyle(Palette.deepIndigo)
            } else {
                Circle().fill(Palette.deepIndigo.opacity(0.25))
                Circle().strokeBorder(Palette.paperRaised, lineWidth: 2)
            }
        }
        .frame(width: 24, height: 24)
    }
}
