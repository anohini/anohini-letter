import KioskCore
import SwiftUI

private let cordLength: CGFloat = 22
private let cordWidth: CGFloat = 4.5
private let cordGap: CGFloat = 9
private let cordTwistStep: CGFloat = 2.4
private let cordTwistWidth: CGFloat = 0.8
private let cordTwistAlpha = 0.22
private let buttonCorner: CGFloat = 16

/// The kiosk's menu button (Android's `FeltMenuButton`), `feltMenuButtonSize` square: an
/// ivory felt button with a gold stitch and three short Deep Indigo cords sewn on it. At
/// night it dims with the room (the veil on its felt body only).
struct FeltMenuButton: View {
    let action: TapAction

    @Environment(\.brand) private var brand

    var body: some View {
        Button(action: action) {
            ZStack {
                if let image = AndroidAsset.image("felt_button") {
                    Image(uiImage: image).resizable().interpolation(.medium)
                } else {
                    RoundedRectangle(cornerRadius: buttonCorner).fill(Palette.warmIvory).padding(5)
                }
                MenuCords()
                if brand.isNight {
                    RoundedRectangle(cornerRadius: buttonCorner)
                        .fill(Palette.nightVeil)
                        .frame(width: feltMenuButtonSize * feltMenuButtonBodyShare, height: feltMenuButtonSize * feltMenuButtonBodyShare)
                }
            }
            .frame(width: feltMenuButtonSize, height: feltMenuButtonSize)
            .contentShape(RoundedRectangle(cornerRadius: buttonCorner))
        }
        .buttonStyle(FeltPressStyle())
        .accessibilityLabel("Ano's motions")
        .accessibilityHint("Opens Ano's motions and settings")
    }
}

/// A plain button that sinks a touch while pressed.
private struct FeltPressStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.96 : 1)
            .animation(.easeOut(duration: 0.1), value: configuration.isPressed)
    }
}

/// Three thick rounded cords with faint diagonal twists, like couched thread.
private struct MenuCords: View {
    var body: some View {
        Canvas { context, size in
            let center = CGPoint(x: size.width / 2, y: size.height / 2)
            for row in [-1.0, 0, 1] {
                drawFeltCord(in: &context, centerX: center.x, y: center.y + row * cordGap, length: cordLength)
            }
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

/// A thick rounded Deep Indigo cord `length` long across `centerX` at `y`, with faint
/// diagonal twists, like a couched thread (the menu button's, Android's `drawCord`).
func drawFeltCord(in context: inout GraphicsContext, centerX: CGFloat, y: CGFloat, length: CGFloat) {
    let half = length / 2
    var cord = Path()
    cord.move(to: CGPoint(x: centerX - half, y: y))
    cord.addLine(to: CGPoint(x: centerX + half, y: y))
    context.stroke(cord, with: .color(Palette.deepIndigo), style: StrokeStyle(lineWidth: cordWidth, lineCap: .round))
    let twists = Int(2 * half / cordTwistStep)
    var twist = Path()
    for index in 0...twists {
        let x = centerX - half + CGFloat(index) * cordTwistStep
        twist.move(to: CGPoint(x: x - cordWidth / 4, y: y + cordWidth / 2.6))
        twist.addLine(to: CGPoint(x: x + cordWidth / 4, y: y - cordWidth / 2.6))
    }
    context.stroke(twist, with: .color(Palette.warmIvory.opacity(cordTwistAlpha)), style: StrokeStyle(lineWidth: cordTwistWidth, lineCap: .round))
}
