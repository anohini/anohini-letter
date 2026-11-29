/// Which homes a send goes to: a felt tile per home on the Send screen, tapped to choose or
/// let go. With one home it is chosen already; with two or more none is at first, so a
/// photo never goes to a home nobody chose. Immutable.
public struct SendTargets: Equatable, Sendable {
    /// The homes offered, in the family's order.
    public let homes: [Home]
    public let chosen: Set<String>

    public init(homes: [Home], chosen: Set<String>) {
        self.homes = homes
        self.chosen = chosen
    }

    /// The Send screen opens with every home offered: the only one chosen, else none.
    public static func start(_ list: HomeList) -> SendTargets {
        SendTargets(homes: list.homes, chosen: list.count == 1 ? Set(list.homes.map(\.householdId)) : [])
    }

    /// The Send screen opened from a home's photos: that home chosen (if it is still on the
    /// phone), else as `start(_:)`.
    public static func start(_ list: HomeList, choosing householdId: String?) -> SendTargets {
        guard let householdId, list.contains(householdId) else { return start(list) }
        return SendTargets(homes: list.homes, chosen: [householdId])
    }

    /// A tile tapped: chosen or no longer chosen.
    public func toggling(_ householdId: String) -> SendTargets {
        guard homes.contains(where: { $0.householdId == householdId }) else { return self }
        let next = chosen.contains(householdId) ? chosen.subtracting([householdId]) : chosen.union([householdId])
        return SendTargets(homes: homes, chosen: next)
    }

    /// The homes still on the phone (one removed meanwhile is dropped).
    public func within(_ list: HomeList) -> SendTargets {
        let kept = homes.filter { list.contains($0.householdId) }
        return SendTargets(homes: kept, chosen: chosen.intersection(kept.map(\.householdId)))
    }

    /// Only those of `householdIds` stay chosen (after a send that missed them, to try again).
    public func keepingChosen(_ householdIds: [String]) -> SendTargets {
        SendTargets(homes: homes, chosen: chosen.intersection(householdIds))
    }

    /// The chosen homes in the family's order.
    public var chosenHomes: [Home] {
        homes.filter { chosen.contains($0.householdId) }
    }

    /// The chosen household IDs in the family's order.
    public var chosenIds: [String] {
        chosenHomes.map(\.householdId)
    }

    public var canSend: Bool { !chosen.isEmpty }
}

/// The gold button: "Send to Mom", "Send to Mom and Dad", "Send to 3 homes"; "Send" while
/// no home is chosen.
public func sendButtonLabel(_ targets: SendTargets) -> String {
    let chosen = targets.chosenHomes.map(\.label)
    switch chosen.count {
    case 0: return "Send"
    case 1: return "Send to \(chosen[0])"
    case 2: return "Send to \(chosen[0]) and \(chosen[1])"
    default: return "Send to \(chosen.count) homes"
    }
}

/// The line above the button: whose frame the photo goes up on; nil while no home is chosen.
public func frameLine(_ targets: SendTargets) -> String? {
    let chosen = targets.chosenHomes
    switch chosen.count {
    case 0: return nil
    case 1: return "It goes up on \(possessive(chosen[0].label)) frame today."
    default: return "It goes up on their frames today."
    }
}
