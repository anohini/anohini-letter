/// What the kiosk knows about its household and pairing. Immutable: every change is a copy.
public struct HouseholdState: Equatable, Sendable {
    public let householdId: String?
    public let pairingCode: PairingCode?
    /// Members with role "family".
    public let familyMemberCount: Int
    /// "Show pairing code" is open: the code shows even though a family member joined.
    public let isExtraPairing: Bool
    public let lastError: String?

    public init(
        householdId: String? = nil,
        pairingCode: PairingCode? = nil,
        familyMemberCount: Int = 0,
        isExtraPairing: Bool = false,
        lastError: String? = nil
    ) {
        self.householdId = householdId
        self.pairingCode = pairingCode
        self.familyMemberCount = familyMemberCount
        self.isExtraPairing = isExtraPairing
        self.lastError = lastError
    }

    public var hasFamilyMember: Bool {
        familyMemberCount > 0
    }

    /// The code to show: while nobody from the family has joined, or on request.
    public var visiblePairingCode: PairingCode? {
        !hasFamilyMember || isExtraPairing ? pairingCode : nil
    }

    public func withHousehold(_ id: String) -> HouseholdState {
        HouseholdState(
            householdId: id,
            pairingCode: pairingCode,
            familyMemberCount: familyMemberCount,
            isExtraPairing: isExtraPairing,
            lastError: nil
        )
    }

    public func withPairingCode(_ code: PairingCode) -> HouseholdState {
        HouseholdState(
            householdId: householdId,
            pairingCode: code,
            familyMemberCount: familyMemberCount,
            isExtraPairing: isExtraPairing,
            lastError: nil
        )
    }

    public func withPairingCodeHidden() -> HouseholdState {
        HouseholdState(
            householdId: householdId,
            pairingCode: nil,
            familyMemberCount: familyMemberCount,
            isExtraPairing: isExtraPairing,
            lastError: lastError
        )
    }

    public func withFamilyCount(_ count: Int) -> HouseholdState {
        HouseholdState(
            householdId: householdId,
            pairingCode: pairingCode,
            familyMemberCount: count,
            isExtraPairing: isExtraPairing,
            lastError: lastError
        )
    }

    public func withExtraPairing(_ open: Bool) -> HouseholdState {
        HouseholdState(
            householdId: householdId,
            pairingCode: pairingCode,
            familyMemberCount: familyMemberCount,
            isExtraPairing: open,
            lastError: lastError
        )
    }

    public func withError(_ message: String) -> HouseholdState {
        HouseholdState(
            householdId: householdId,
            pairingCode: pairingCode,
            familyMemberCount: familyMemberCount,
            isExtraPairing: isExtraPairing,
            lastError: message
        )
    }
}
