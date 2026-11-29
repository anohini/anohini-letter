import KioskCore
import SwiftUI

/// The close button's round felt: read from across the room, well over the 44 pt touch target.
let feltCloseButtonSize: CGFloat = 60
private let closeButtonElevation: CGFloat = 6

/// Each of the two cords of its cross, and their angle.
private let closeCordLength: CGFloat = 28
private let closeCordAngle = Angle.degrees(45)

/// A round close button (Android's `FeltCloseButton`), `feltCloseButtonSize` across: raised
/// ivory felt with a gold stitch and a soft Deep Indigo shadow, with a Deep Indigo cross sewn
/// on it from the menu button's cords (`drawFeltCord`). Pressed, it sinks in; at night it
/// dims with the room (`FeltPatch`). VoiceOver: `description`, a button.
struct FeltCloseButton: View {
    let description: String
    let action: TapAction

    var body: some View {
        Button(action: action) {
            CloseCross()
                .frame(width: feltCloseButtonSize, height: feltCloseButtonSize)
                .contentShape(Circle())
        }
        .buttonStyle(FeltButtonStyle(
            felt: .ivoryLight,
            shape: FeltShape(cornerRadius: feltCloseButtonSize / 2),
            elevation: closeButtonElevation,
            stitched: true
        ))
        .accessibilityLabel(description)
    }
}

/// Two cords crossed at 45 degrees about the centre.
private struct CloseCross: View {
    var body: some View {
        Canvas { context, size in
            let center = CGPoint(x: size.width / 2, y: size.height / 2)
            for angle in [closeCordAngle, -closeCordAngle] {
                var turned = context
                turned.translateBy(x: center.x, y: center.y)
                turned.rotate(by: angle)
                turned.translateBy(x: -center.x, y: -center.y)
                drawFeltCord(in: &turned, centerX: center.x, y: center.y, length: closeCordLength)
            }
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}
