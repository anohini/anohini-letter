import KioskCore
import SwiftUI

/// A felt patch as a button: pressed, it sinks in (smaller shadow, slightly smaller);
/// disabled, it fades. `stitched`: with the gold running stitch.
struct FeltButtonStyle: ButtonStyle {
    let felt: Felt
    let shape: FeltShape
    let elevation: CGFloat
    var stitched = false

    func makeBody(configuration: Configuration) -> some View {
        FeltButtonBody(felt: felt, shape: shape, elevation: elevation, stitched: stitched, isPressed: configuration.isPressed) {
            configuration.label
        }
    }
}

private struct FeltButtonBody<Label: View>: View {
    let felt: Felt
    let shape: FeltShape
    let elevation: CGFloat
    let stitched: Bool
    let isPressed: Bool
    @ViewBuilder let label: Label

    @Environment(\.isEnabled) private var isEnabled

    var body: some View {
        FeltPatch(felt: felt, shape: shape, elevation: elevation, stitched: stitched, pressed: isPressed) { label }
            .opacity(isEnabled ? 1 : 0.5)
            .animation(.easeOut(duration: 0.1), value: isPressed)
    }
}

/// One pill size: its visual minimum height (the corner radius is half of it), padding and type.
private struct FeltPillSize {
    let minHeight: CGFloat
    let paddingHorizontal: CGFloat
    let paddingVertical: CGFloat
    let style: RoomTextStyle

    static let regular = FeltPillSize(
        minHeight: feltPillMinHeight,
        paddingHorizontal: feltPillPaddingHorizontal,
        paddingVertical: feltPillPaddingVertical,
        style: RoomType.menuSetting
    )
    static let small = FeltPillSize(
        minHeight: feltPillSmallMinHeight,
        paddingHorizontal: feltPillSmallPaddingHorizontal,
        paddingVertical: feltPillSmallPaddingVertical,
        style: RoomType.smallPill
    )
}

private let feltPillElevation: CGFloat = 2

/// The small pill's touch target still reaches 48 pt: its hit area grows by this at each side.
private let smallPillTouchSlop = (feltPillMinHeight - feltPillSmallMinHeight) / 2

/// A felt pill button (Android's `FeltPillButton`). `emphasized` is the Deep Indigo felt
/// with ivory words; otherwise the lighter ivory felt with Deep Indigo words. `small` is the
/// 32 pt pill with label-sized words (the pairing card's Done). `fillsWidth` stretches it to
/// the width it is offered (pills of one width, stacked or under a picture).
struct FeltPillButton: View {
    let label: String
    var emphasized = false
    var small = false
    var fillsWidth = false
    let action: TapAction

    var body: some View {
        let size = small ? FeltPillSize.small : .regular
        Button(action: action) {
            Text(label)
                .roomFont(size.style)
                .foregroundStyle(emphasized ? Palette.warmIvory : Palette.feltInk)
                .multilineTextAlignment(.center)
                .padding(.horizontal, size.paddingHorizontal)
                .padding(.vertical, size.paddingVertical)
                .frame(maxWidth: fillsWidth ? .infinity : nil, minHeight: size.minHeight)
        }
        .buttonStyle(FeltButtonStyle(
            felt: emphasized ? .indigo : .ivoryLight,
            shape: FeltShape(cornerRadius: size.minHeight / 2),
            elevation: feltPillElevation
        ))
        .contentShape(.interaction, Rectangle().inset(by: small ? -smallPillTouchSlop : 0))
    }
}

/// A sewn bead: gold for work done here (the sun), silver for the cloud (the moon).
struct Bead: View {
    let gold: Bool

    var body: some View {
        Group {
            if let image = AndroidAsset.image(gold ? "felt_bead_gold" : "felt_bead_silver") {
                Image(uiImage: image).resizable().interpolation(.medium)
            } else {
                Circle().fill(gold ? Palette.warmGold : Palette.softSilver).padding(4)
            }
        }
        .frame(width: 24, height: 24)
        .accessibilityHidden(true)
    }
}
