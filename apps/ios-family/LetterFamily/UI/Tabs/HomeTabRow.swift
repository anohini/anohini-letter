import FamilyCore
import SwiftUI

let allTabLabel = "All"
let homeSettingsActionLabel = "Home settings"

private let tabShape = FeltShape(cornerRadius: 16)
private let tabHeight: CGFloat = 40
private let tabLongPressSeconds = 0.5

/// The felt tabs at the top of the homes (owner, 2026-11-29: "I want home tabs to switch"),
/// one line that scrolls sideways when there are many: "All" with two or more homes, one tab
/// per home by its name, then "+" (add a home). The shown tab is a raised felt patch with
/// the gold stitch; the others are flat felt. A tap switches (there is no swipe between
/// homes: the letter card already swipes between days). A home's own sheet (Rename, the
/// picture character, Remove) opens from a long-press on its tab, from the felt dots pinned
/// at the end of the row (for the shown home; none on "All"), or the VoiceOver action.
struct HomeTabRow: View {
    let tabs: [HomeTab]
    let shown: HomeTab?
    let homes: HomeList
    let onSelect: (HomeTab) -> Void
    let onSettings: (Home) -> Void

    var body: some View {
        let settingsHome = settingsHomeId(shown: shown).flatMap(homes.home)
        HStack(spacing: 4) {
            ScrollViewReader { proxy in
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(tabs, id: \.self) { tab in
                            tabView(tab).id(tab)
                        }
                    }
                    .padding(.leading, screenPaddingHorizontal)
                    .padding(.trailing, settingsHome == nil ? screenPaddingHorizontal : 8)
                    .padding(.vertical, 6)
                }
                .onChange(of: shown) { _, tab in
                    guard let tab else { return }
                    withAnimation(.easeInOut(duration: 0.2)) { proxy.scrollTo(tab, anchor: .center) }
                }
            }
            if let home = settingsHome {
                LetterIconButton(systemImage: "ellipsis", label: homeSettingsLabel(home.label)) { onSettings(home) }
                    .padding(.trailing, screenPaddingHorizontal - 4)
                    .transition(.opacity)
            }
        }
        .animation(.easeInOut(duration: 0.15), value: settingsHomeId(shown: shown))
    }

    @ViewBuilder
    private func tabView(_ tab: HomeTab) -> some View {
        let selected = tab == shown
        switch tab {
        case .all:
            FeltTab(selected: selected, onTap: { onSelect(.all) }) { TabWords(text: allTabLabel, selected: selected) }
                .tabAccessibility(label: "Home tab, \(allTabLabel)", selected: selected, onTap: { onSelect(.all) })
        case let .home(householdId):
            if let home = homes.home(householdId) {
                FeltTab(selected: selected, onTap: { onSelect(tab) }, onLongPress: { onSettings(home) }) {
                    TabWords(text: home.label, selected: selected)
                }
                .tabAccessibility(label: "Home tab, \(home.label)", selected: selected, onTap: { onSelect(tab) })
                .accessibilityAction(named: homeSettingsActionLabel) { onSettings(home) }
            }
        case .add:
            FeltTab(selected: false, onTap: { onSelect(.add) }) {
                Image(systemName: "plus")
                    .font(.system(size: 17, weight: .semibold))
                    .foregroundStyle(Palette.ink)
            }
            .tabAccessibility(label: addHomeLabel, selected: false, onTap: { onSelect(.add) })
        }
    }
}

/// One tab: raised ivory felt with the gold stitch when shown, flat light felt otherwise;
/// at least the 48 pt touch target.
private struct FeltTab<Label: View>: View {
    let selected: Bool
    let onTap: () -> Void
    var onLongPress: (() -> Void)?
    @ViewBuilder let label: Label

    var body: some View {
        FeltPatch(felt: selected ? .ivory : .ivoryLight, shape: tabShape, elevation: selected ? 3 : 0, stitched: selected) {
            label
                .lineLimit(1)
                .padding(.horizontal, 18)
                .frame(minWidth: tabHeight, minHeight: tabHeight)
        }
        .frame(minHeight: letterTouchTarget)
        .contentShape(Rectangle())
        .onTapGesture(perform: onTap)
        .onLongPressGesture(minimumDuration: tabLongPressSeconds) { onLongPress?() }
        .animation(.easeOut(duration: 0.15), value: selected)
    }
}

private struct TabWords: View {
    let text: String
    let selected: Bool

    var body: some View {
        Text(text)
            .letterFont(LetterType.labelLarge)
            .foregroundStyle(selected ? Palette.ink : Palette.inkQuiet)
    }
}

extension View {
    /// One VoiceOver button per tab: "Home tab, Mom, selected".
    fileprivate func tabAccessibility(label: String, selected: Bool, onTap: @escaping () -> Void) -> some View {
        accessibilityElement(children: .ignore)
            .accessibilityLabel(label)
            .accessibilityValue(selected ? "selected" : "")
            .accessibilityAddTraits(.isButton)
            .accessibilityAction(.default, onTap)
    }
}
