import KioskCore
import SwiftUI

private let panelCorner: CGFloat = 32
private let panelElevation: CGFloat = 12
private let panelPaddingStart: CGFloat = 24
private let panelPaddingEnd: CGFloat = 16
private let panelPaddingVertical: CGFloat = 24
private let pillGap: CGFloat = 8
private let pillElevation: CGFloat = 2
private let posePillMinHeight: CGFloat = 56
private let pillPaddingHorizontal: CGFloat = 24
private let pillPaddingVertical: CGFloat = 8

/// The room menu (Android's `RoomMenuPanel`): a felt panel hanging from under the menu
/// button, flush with the screen edge. One page of `RoomMenuContent`: a Back pill at the
/// top on the second page, Ano's `poses` (the pose she is in is the Deep Indigo pill with a
/// gold bead; a requested pose she has not reached yet carries a gold bead; one-shot poses
/// say they play once), then, under a stitched divider, the settings as smaller pills and,
/// on the debug page, the read-only debug line. Only as tall as its content, up to
/// `maxHeight`; it scrolls beyond that.
struct RoomMenuPanel: View {
    let content: RoomMenuContent
    let poses: [MenuPose]
    let progress: MenuPoseProgress
    let onPose: TapChoice<MenuPose>
    let debugStatus: String?
    let maxHeight: CGFloat

    var body: some View {
        FeltPatch(felt: .ivory, shape: FeltShape(cornerRadius: panelCorner, openEnd: true), elevation: panelElevation, stitched: true) {
            ScrollIfNeeded(maxHeight: maxHeight) {
                VStack(alignment: .leading, spacing: pillGap) {
                    if let back = content.back {
                        SettingPill(entry: back)
                    }
                    ForEach(poses) { pose in
                        PosePill(pose: pose, mark: progress.mark(for: pose)) { onPose(pose) }
                    }
                    if content.back != nil || !poses.isEmpty {
                        StitchedDivider().padding(.vertical, 8)
                    }
                    ForEach(content.entries, id: \.label) { entry in
                        SettingPill(entry: entry)
                    }
                    if let debugStatus {
                        Text(debugStatus)
                            .roomFont(RoomType.menuSmall)
                            .foregroundStyle(Palette.feltInkMuted)
                            .fixedSize(horizontal: false, vertical: true)
                            .textSelection(.enabled)
                            .padding(.horizontal, pillPaddingHorizontal)
                            .padding(.vertical, 8)
                    }
                }
                .padding(.leading, panelPaddingStart)
                .padding(.trailing, panelPaddingEnd)
                .padding(.vertical, panelPaddingVertical)
            }
        }
    }
}

private struct PosePill: View {
    let pose: MenuPose
    let mark: PoseMark
    let action: TapAction

    var body: some View {
        let current = mark == .current
        MenuPill(felt: current ? .indigo : .ivoryLight, minHeight: posePillMinHeight, action: action) {
            VStack(alignment: .leading, spacing: 0) {
                Text(pose.label)
                    .roomFont(RoomType.menuItem)
                    .foregroundStyle(current ? Palette.warmIvory : Palette.feltInk)
                if !pose.holdable {
                    Text("Plays once")
                        .roomFont(RoomType.menuSmall)
                        .foregroundStyle(current ? Palette.softSilver : Palette.feltInkMuted)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            // Decorative: the pill's value says what the bead means.
            if mark != .none {
                Bead(gold: true)
            }
        }
        .accessibilityAddTraits(current ? .isSelected : [])
        .accessibilityValue(poseStateDescription(mark) ?? "")
    }
}

private struct SettingPill: View {
    let entry: MenuEntry

    var body: some View {
        MenuPill(felt: .ivoryLight, minHeight: feltPillMinHeight, action: entry.onClick) {
            Text(entry.label)
                .roomFont(RoomType.menuSetting)
                .foregroundStyle(Palette.feltInk)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
    }
}

private struct MenuPill<Label: View>: View {
    let felt: Felt
    let minHeight: CGFloat
    let action: TapAction
    @ViewBuilder let label: Label

    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) { label }
                .padding(.horizontal, pillPaddingHorizontal)
                .padding(.vertical, pillPaddingVertical)
                .frame(maxWidth: .infinity, minHeight: minHeight, alignment: .leading)
        }
        .buttonStyle(FeltButtonStyle(felt: felt, shape: FeltShape(cornerRadius: minHeight / 2), elevation: pillElevation))
    }
}
