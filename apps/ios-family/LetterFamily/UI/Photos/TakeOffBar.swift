import FamilyCore
import SwiftUI

/// The felt bar at the foot of the photos screen while choosing: a calm line after a try
/// that missed some, the red felt "Take 3 photos off Mom's frame" (off with none chosen; a
/// spinner and "Taking 3 photos off..." while it works) and "They are deleted for everyone
/// in the family." under it.
struct TakeOffBar: View {
    let homeLabel: String
    let choosing: PhotoChoosing
    let onTakeOff: () -> Void

    var body: some View {
        VStack(spacing: 8) {
            if let message = choosing.message {
                Text(message)
                    .letterFont(FeltType.quiet)
                    .foregroundStyle(Palette.ink)
                    .multilineTextAlignment(.center)
            }
            Button(action: onTakeOff) {
                RedButtonLabel(
                    label: choosing.isRemoving
                        ? takingOffLabel(count: choosing.removingIds.count)
                        : takeOffLabel(count: choosing.count, homeLabel: homeLabel),
                    busy: choosing.isRemoving
                )
            }
            .buttonStyle(PressStyle())
            .disabled(!choosing.canTakeOff && !choosing.isRemoving)
            .allowsHitTesting(!choosing.isRemoving)
            Text(takeOffNote)
                .letterFont(FeltType.tiny)
                .foregroundStyle(Palette.inkQuiet)
                .multilineTextAlignment(.center)
        }
        .padding(.horizontal, 20)
        .padding(.top, 14)
        .padding(.bottom, 6)
        .frame(maxWidth: .infinity)
        .background {
            FeltFill(felt: .ivory)
                .shade(Shade(y: -3, blur: 10, alpha: 0.20))
                .ignoresSafeArea(edges: .bottom)
        }
    }
}

/// The inside of the red felt button: the bin (or a spinner) and the words, full width.
private struct RedButtonLabel: View {
    let label: String
    let busy: Bool

    var body: some View {
        HStack(spacing: 10) {
            if busy {
                ProgressView().tint(Palette.paperRaised)
            } else {
                Image(systemName: "trash")
                    .font(.system(size: 17, weight: .semibold))
                    .accessibilityHidden(true)
            }
            Text(label)
                .letterFont(FeltType.button)
                .multilineTextAlignment(.center)
        }
        .foregroundStyle(Palette.paperRaised)
        .padding(16)
        .frame(maxWidth: .infinity, minHeight: 56)
        .felted(.notice, radius: 28, stitch: Stitch(color: Palette.paperRaised.opacity(0.5), width: 1.5, inset: 4.5), shade: .footButton)
    }
}
