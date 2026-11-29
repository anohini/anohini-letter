import KioskCore
import SwiftUI

/// While open: a clear layer that closes the menu on a tap anywhere outside the panel (and
/// keeps that tap from captioning in debug builds), and the panel itself, hanging from under
/// the menu button at the trailing edge and growing from the button's corner.
struct RoomMenuLayer: View {
    let isOpen: Bool
    let content: RoomMenuContent
    let poses: RoomMenuPoses
    let debugStatus: String?
    let screen: CGSize
    let safeTop: CGFloat
    let onDismiss: TapAction

    var body: some View {
        ZStack(alignment: .topTrailing) {
            if isOpen {
                Color.clear
                    .contentShape(Rectangle())
                    .onTapGesture { onDismiss() }
                    .accessibilityHidden(true)
                RoomMenuPanel(
                    content: content,
                    poses: content.showPoses ? poses.poses : [],
                    progress: poses.progress,
                    onPose: poses.onPose,
                    debugStatus: content.showDebugStatus ? debugStatus : nil,
                    maxHeight: menuPanelMaxHeight(screenHeight: screen.height, safeTop: safeTop)
                )
                .frame(width: menuPanelWidth(screenWidth: screen.width))
                .padding(.top, menuPanelTop(safeTop: safeTop))
                .transition(.scale(scale: menuPanelStartScale, anchor: .topTrailing).combined(with: .opacity))
            }
        }
        .frame(width: screen.width, height: screen.height, alignment: .topTrailing)
        .animation(.easeInOut(duration: Double(menuPanelMillis) / 1_000), value: isOpen)
    }
}
