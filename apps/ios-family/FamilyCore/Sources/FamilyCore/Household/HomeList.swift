/*
 * The homes this phone pairs with (owner, 2026-11-29: "both my husband's parents and my
 * wife's parents"): one home terminal each, joined with its pairing code by the phone's one
 * anonymous uid, and a label the family sets on the phone ("Mom"). The label never leaves
 * the phone. Immutable: every change is a new list.
 */

/// A label takes at most this many characters (as the sender's name with a photo).
public let homeLabelMaxChars = 20

/// The label of a home paired without one; a second such home is "Home 2", and so on.
public let defaultHomeLabel = "Home"

/// One paired home terminal.
public struct Home: Codable, Hashable, Sendable, Identifiable {
    public let householdId: String
    /// One line, 1 to `homeLabelMaxChars` characters.
    public let label: String

    public init(householdId: String, label: String) {
        self.householdId = householdId
        self.label = label
    }

    public var id: String { householdId }
}

/// What the label field keeps of what was typed: one line, at most `homeLabelMaxChars`.
public func homeLabelInput(_ raw: String) -> String {
    limitOneLine(raw, max: homeLabelMaxChars)
}

/// The homes in the order the family added them.
public struct HomeList: Equatable, Sendable {
    public let homes: [Home]

    public init(_ homes: [Home] = []) {
        self.homes = homes
    }

    public var isEmpty: Bool { homes.isEmpty }
    public var count: Int { homes.count }

    public func home(_ householdId: String) -> Home? {
        homes.first { $0.householdId == householdId }
    }

    public func contains(_ householdId: String) -> Bool {
        home(householdId) != nil
    }

    /// Adds a newly paired home at the end. A blank label becomes the next default label.
    /// Pairing a home that is already here keeps its place; a typed label renames it.
    public func adding(householdId: String, label raw: String) -> HomeList {
        if contains(householdId) { return renaming(householdId, to: raw) }
        let label = trimmedOrNil(homeLabelInput(raw)) ?? nextDefaultLabel()
        return HomeList(homes + [Home(householdId: householdId, label: label)])
    }

    /// A blank label leaves the home's label as it was.
    public func renaming(_ householdId: String, to raw: String) -> HomeList {
        guard let label = trimmedOrNil(homeLabelInput(raw)) else { return self }
        return HomeList(homes.map { $0.householdId == householdId ? Home(householdId: householdId, label: label) : $0 })
    }

    public func removing(_ householdId: String) -> HomeList {
        HomeList(homes.filter { $0.householdId != householdId })
    }

    /// Only the homes in `keep` (after startup found which ones still have this phone as a
    /// member), in their order.
    public func keeping(_ keep: Set<String>) -> HomeList {
        HomeList(homes.filter { keep.contains($0.householdId) })
    }

    /// "Home", else "Home 2", "Home 3", ... the first not yet taken.
    public func nextDefaultLabel() -> String {
        let taken = Set(homes.map(\.label))
        if !taken.contains(defaultHomeLabel) { return defaultHomeLabel }
        var number = 2
        while taken.contains("\(defaultHomeLabel) \(number)") { number += 1 }
        return "\(defaultHomeLabel) \(number)"
    }
}
