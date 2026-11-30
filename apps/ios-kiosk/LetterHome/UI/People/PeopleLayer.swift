import KioskCore
import SwiftUI

/// The scrim over the room while a People dialog is open: the room's ink, softly.
private let scrimAlpha = 0.45

/// The People dialogs over the room screen (Android's `FaceDialogHost`): a soft Deep Indigo
/// scrim and the open dialog's felt card, centred in what the keyboard leaves. A tap on the
/// scrim closes the dialog to where `PeopleDialog.afterClose` goes. "Add a person" turns to
/// the new person's card once they are stored; a card of someone no longer in the home
/// (forgotten on a family phone) goes back to the panel.
struct PeopleLayer: View {
    @Binding var dialog: PeopleDialog?
    let menu: PeopleMenu

    var body: some View {
        GeometryReader { geometry in
            ZStack {
                if let dialog {
                    Palette.deepIndigo.opacity(scrimAlpha)
                        .ignoresSafeArea()
                        .contentShape(Rectangle())
                        .onTapGesture(perform: close)
                        .accessibilityHidden(true)
                        .transition(.opacity)
                    card(dialog, size: geometry.size)
                        .accessibilityAction(.escape, close)
                        .transition(.opacity.combined(with: .scale(scale: 0.97)))
                        .id(dialogIdentity(dialog))
                }
            }
            .frame(width: geometry.size.width, height: geometry.size.height)
        }
        .animation(.easeInOut(duration: 0.2), value: dialog)
        .onChange(of: menu.adding.added) { _, added in
            if let added { dialog = dialog?.added(added) }
        }
        .onChange(of: menu.personIds) { _, personIds in
            dialog = dialog?.following(personIds: personIds)
        }
    }

    @ViewBuilder
    private func card(_ dialog: PeopleDialog, size: CGSize) -> some View {
        let width = feltDialogWidth(screenWidth: size.width)
        let contentWidth = feltDialogContentWidth(screenWidth: size.width)
        let maxHeight = max(size.height - 2 * feltDialogMargin, 0)
        switch dialog {
        case .people:
            FeltDialogCard(width: width, maxHeight: maxHeight) {
                PeoplePanel(entries: menu.entries, onOpen: openPerson, onAdd: openAddPerson)
            }
        case .addPerson:
            FeltDialogCard(title: addPersonLabel, width: width, maxHeight: maxHeight) {
                AddPersonCard(adding: menu.adding, previewSession: menu.previewSession, onTakePhoto: menu.onTakePhoto, onCancel: close)
            }
        case .person(let personId):
            if let entry = menu.entry(personId) {
                let drawAgain = menu.onDrawAgain
                FeltDialogCard(title: entry.name, width: width, maxHeight: maxHeight) {
                    PersonCard(
                        entry: entry,
                        contentWidth: contentWidth,
                        onForget: show(.confirmForget(personId)),
                        onDrawAgain: { drawAgain(personId) },
                        onDone: close
                    )
                }
            }
        case .confirmForget(let personId):
            if let entry = menu.entry(personId) {
                FeltDialogCard(title: forgetQuestion(entry.name), width: width, maxHeight: maxHeight) {
                    ForgetCard(onCancel: close, onForget: forget(personId))
                }
            }
        }
    }

    /// The card fades when the dialog changes kind or person, not when its content updates.
    private func dialogIdentity(_ dialog: PeopleDialog) -> String {
        switch dialog {
        case .people: "people"
        case .addPerson: "add"
        case .person(let personId): "person-\(personId)"
        case .confirmForget(let personId): "forget-\(personId)"
        }
    }

    private func show(_ next: PeopleDialog) -> TapAction {
        let shown = $dialog
        return { shown.wrappedValue = next }
    }

    private var openPerson: TapChoice<String> {
        let shown = $dialog
        return { shown.wrappedValue = .person($0) }
    }

    private var openAddPerson: TapAction {
        let shown = $dialog
        let opened = menu.onAddOpened
        return {
            opened()
            shown.wrappedValue = .addPerson
        }
    }

    /// "Forget": the person goes, and the dialog with them, back to the panel.
    private func forget(_ personId: String) -> TapAction {
        let shown = $dialog
        let forget = menu.onForget
        return {
            forget(personId)
            shown.wrappedValue = shown.wrappedValue?.forgotten(personId)
        }
    }

    private var close: TapAction {
        let shown = $dialog
        return {
            dismissKeyboard()
            shown.wrappedValue = shown.wrappedValue?.afterClose
        }
    }
}
