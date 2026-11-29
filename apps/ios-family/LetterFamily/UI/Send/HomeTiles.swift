import FamilyCore
import SwiftUI

/// The homes on Send as Deep Indigo felt tiles in two columns: the picture character in a
/// circle (or the name's first letter), the name, and a gold check with a gold stitch when
/// chosen; a chosen-not tile is lighter felt. A tap toggles. VoiceOver: a toggle per home.
struct HomeTiles: View {
    let model: FamilyModel
    let targets: SendTargets
    let onToggle: (String) -> Void

    var body: some View {
        LazyVGrid(columns: [GridItem(.flexible(), spacing: 12), GridItem(.flexible(), spacing: 12)], spacing: 12) {
            ForEach(targets.homes) { home in
                HomeTile(
                    home: home,
                    character: model.pictures(for: home)?.state.character,
                    chosen: targets.chosen.contains(home.householdId)
                ) { onToggle(home.householdId) }
            }
        }
        .accessibilityElement(children: .contain)
        .accessibilityLabel("Send to")
    }
}

private struct HomeTile: View {
    let home: Home
    let character: CharacterImage?
    let chosen: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 10) {
                avatar
                Text(home.label)
                    .letterFont(FeltType.tile)
                    .foregroundStyle(chosen ? Palette.warmIvory : Palette.ink)
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
                Spacer(minLength: 0)
                if chosen {
                    Image(systemName: "checkmark")
                        .font(.system(size: 16, weight: .heavy))
                        .foregroundStyle(Palette.warmGold)
                }
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 10)
            .frame(minHeight: 64)
            .felted(
                chosen ? .indigo : .ivoryLight, radius: 18,
                stitch: chosen ? Stitch(color: Palette.warmGold.opacity(0.95), width: 2, inset: 4) : Stitch.quiet(inset: 4),
                shade: chosen ? .tile : .patch
            )
        }
        .buttonStyle(PressStyle())
        .accessibilityLabel(home.label)
        .accessibilityAddTraits(chosen ? [.isSelected, .isToggle] : .isToggle)
    }

    @ViewBuilder
    private var avatar: some View {
        if let character {
            CharacterAvatar(jpeg: character.jpeg, size: 40)
        } else {
            Text(String(home.label.prefix(1)))
                .letterFont(FeltType.tile)
                .foregroundStyle(Palette.ink)
                .frame(width: 40, height: 40)
                .background(Circle().fill(Palette.paperRaised))
                .accessibilityHidden(true)
        }
    }
}
