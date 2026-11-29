import Foundation

/// A home's settings sheet, open for one home; `focusPhone` puts the cursor in the number
/// field ("Call" without a number).
struct SettingsRequest: Identifiable, Equatable {
    let householdId: String
    var focusPhone = false

    var id: String { householdId }
}

/// What shows over Home (the root, every home's card): a home's detail, its photos (over the
/// detail), its settings sheet, Send (with a home chosen from its photos), pairing ("+", or
/// the first run) and the character screen (after pairing, or from the settings).
/// Immutable: every change is a new value.
struct Screens: Equatable {
    private(set) var detail: String?
    private(set) var photos: String?
    private(set) var settings: SettingsRequest?
    private(set) var isSending = false
    /// Send opened from a home's photos: that home is chosen already.
    private(set) var sendChoosing: String?
    private(set) var isAddingHome = false
    private(set) var character: String?

    func openingDetail(_ householdId: String?) -> Screens {
        var next = self
        next.detail = householdId
        return next
    }

    func openingPhotos(_ householdId: String?) -> Screens {
        var next = self
        next.photos = householdId
        return next
    }

    func openingSettings(_ request: SettingsRequest?) -> Screens {
        var next = self
        next.settings = request
        return next
    }

    func sending(_ open: Bool, choosing householdId: String? = nil) -> Screens {
        var next = self
        next.isSending = open
        next.sendChoosing = open ? householdId : nil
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
        if photos == householdId { next.photos = nil }
        if sendChoosing == householdId { next.sendChoosing = nil }
        if settings?.householdId == householdId { next.settings = nil }
        if character == householdId { next.character = nil }
        return next
    }
}
