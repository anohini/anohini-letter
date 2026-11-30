import FamilyCore
import SwiftUI

/// What the people sheet over a home's settings shows: Add a person, or one person's card.
enum PeopleSheetPage: Equatable {
    case adding
    case person(String)
}

/// The people sheet, opened from a home's settings: its identity stays while the page turns
/// from Add a person to the new person's card, so the sheet does not drop and rise again.
struct PeopleSheetRequest: Identifiable, Equatable {
    let id = UUID()
    let page: PeopleSheetPage
}

/// A felt sheet over a home's settings (boards F1 and F2): Add a person, then the person's
/// card while their portrait is drawn; or the card of a person tapped in the settings.
struct PeopleSheet: View {
    let home: Home
    let pictures: any PictureSource
    let onClose: () -> Void

    @State private var page: PeopleSheetPage

    init(home: Home, pictures: any PictureSource, request: PeopleSheetRequest, onClose: @escaping () -> Void) {
        self.home = home
        self.pictures = pictures
        self.onClose = onClose
        _page = State(initialValue: request.page)
    }

    var body: some View {
        Group {
            switch page {
            case .adding:
                AddPersonScreen(home: home, pictures: pictures) { personId in
                    withAnimation(.easeInOut(duration: 0.2)) { page = .person(personId) }
                }
                .transition(.opacity)
            case let .person(personId):
                PersonCardScreen(home: home, pictures: pictures, personId: personId, onDone: onClose)
                    .transition(.opacity)
            }
        }
        .accessibilityElement(children: .contain)
        .presentationDetents([.large])
        .presentationDragIndicator(.visible)
        .presentationCornerRadius(28)
        .presentationBackground { FeltFill(felt: .ivory) }
    }
}
