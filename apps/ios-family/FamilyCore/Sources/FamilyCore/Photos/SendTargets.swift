/// Which homes a send goes to. From a home's TODAY: that home, fixed. From the overview (two
/// or more homes): home chips the family picks from; none is picked at first, so a photo
/// never goes to a home nobody chose. Immutable.
public struct SendTargets: Equatable, Sendable {
    /// The homes offered, in the family's order.
    public let homes: [Home]
    public let chosen: Set<String>
    /// Chips are shown (the overview's send); otherwise the one home is fixed.
    public let showsChips: Bool

    public init(homes: [Home], chosen: Set<String>, showsChips: Bool) {
        self.homes = homes
        self.chosen = chosen
        self.showsChips = showsChips
    }

    /// Sending from one home's TODAY.
    public static func single(_ home: Home) -> SendTargets {
        SendTargets(homes: [home], chosen: [home.householdId], showsChips: false)
    }

    /// Sending from the overview: every home offered, none chosen yet.
    public static func choosing(from homes: HomeList) -> SendTargets {
        SendTargets(homes: homes.homes, chosen: [], showsChips: true)
    }

    /// A chip tapped: chosen or no longer chosen. A fixed target never changes.
    public func toggling(_ householdId: String) -> SendTargets {
        guard showsChips, homes.contains(where: { $0.householdId == householdId }) else { return self }
        let next = chosen.contains(householdId) ? chosen.subtracting([householdId]) : chosen.union([householdId])
        return SendTargets(homes: homes, chosen: next, showsChips: showsChips)
    }

    /// The homes still on the phone (one removed meanwhile is dropped).
    public func within(_ list: HomeList) -> SendTargets {
        let kept = homes.filter { list.contains($0.householdId) }
        return SendTargets(homes: kept, chosen: chosen.intersection(kept.map(\.householdId)), showsChips: showsChips)
    }

    /// Only those of `householdIds` stay chosen (after a send that missed them, to try again).
    public func keepingChosen(_ householdIds: [String]) -> SendTargets {
        SendTargets(homes: homes, chosen: chosen.intersection(householdIds), showsChips: showsChips)
    }

    /// The chosen household IDs in the family's order.
    public var chosenIds: [String] {
        homes.map(\.householdId).filter(chosen.contains)
    }

    public var canSend: Bool { !chosen.isEmpty }

    /// The one home whose recently sent photos the screen shows: only when exactly one is chosen.
    public var photosHomeId: String? {
        chosenIds.count == 1 ? chosenIds.first : nil
    }
}
