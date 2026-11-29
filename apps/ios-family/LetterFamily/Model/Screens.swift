import Foundation

/// A home's settings sheet, open for one home; `focusPhone` puts the cursor in the number
/// field ("Call" without a number).
struct SettingsRequest: Identifiable, Equatable {
    let householdId: String
    var focusPhone = false

    var id: String { householdId }
}

/// What shows over Home (the root, every home's card): a home's detail, its settings sheet,
/// Send, pairing ("+", or the first run) and the character screen (after pairing, or from
/// the settings). Immutable: every change is a new value.
struct Screens: Equatable {
    private(set) var detail: String?
    private(set) var settings: SettingsRequest?
    private(set) var isSending = false
    private(set) var isAddingHome = false
    private(set) var character: String?

    func openingDetail(_ householdId: String?) -> Screens {
        var next = self
        next.detail = householdId
        return next
    }

    func openingSettings(_ request: SettingsRequest?) -> Screens {
        var next = self
        next.settings = request
        return next
    }

    func sending(_ open: Bool) -> Screens {
        var next = self
        next.isSending = open
        return next
    }

    func addingHome(_ open: Bool) -> Screens {
        var next = self
        next.isAddingHome = open
        return next
    }

    func openingCharacter(_ householdId: String?) -> Screens {
        var next = self
        next.character = householdId
        return next
    }

    /// A removed home's screens close.
    func forgetting(_ householdId: String) -> Screens {
        var next = self
        if detail == householdId { next.detail = nil }
        if settings?.householdId == householdId { next.settings = nil }
        if character == householdId { next.character = nil }
        return next
    }
}
