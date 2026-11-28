import Foundation
import Testing
@testable import KioskCore

@Suite("HouseholdState")
struct HouseholdStateTests {
    private let code = PairingCode(code: "123456", expiresAtMillis: 1_000)!

    @Test("initial state has nothing to show")
    func initial() {
        let state = HouseholdState()
        #expect(state.householdId == nil)
        #expect(state.visiblePairingCode == nil)
        #expect(!state.hasFamilyMember)
        #expect(state.lastError == nil)
    }

    @Test("household resolution clears a previous error")
    func householdClearsError() {
        let state = HouseholdState().withError("boom").withHousehold("h1")
        #expect(state.householdId == "h1")
        #expect(state.lastError == nil)
    }

    @Test("a pairing code is visible while no family member has joined")
    func codeVisibleUnpaired() {
        let state = HouseholdState().withError("boom").withPairingCode(code)
        #expect(state.visiblePairingCode == code)
        #expect(state.lastError == nil)
    }

    @Test("a paired household hides the code unless extra pairing is open")
    func pairedHidesCode() {
        let paired = HouseholdState().withPairingCode(code).withFamilyCount(1)
        #expect(paired.hasFamilyMember)
        #expect(paired.visiblePairingCode == nil)
        #expect(paired.withExtraPairing(true).visiblePairingCode == code)
    }

    @Test("hiding the code clears it")
    func hidingClears() {
        #expect(HouseholdState().withPairingCode(code).withPairingCodeHidden().pairingCode == nil)
    }

    @Test("family leaving allows pairing again")
    func familyLeaving() {
        let state = HouseholdState().withPairingCode(code).withFamilyCount(1).withFamilyCount(0)
        #expect(state.visiblePairingCode == code)
    }

    @Test("errors keep the household and code")
    func errorsKeepState() {
        let state = HouseholdState().withHousehold("h1").withPairingCode(code).withError("offline")
        #expect(state.householdId == "h1")
        #expect(state.pairingCode == code)
        #expect(state.lastError == "offline")
    }

    @Test("reducers return copies")
    func copies() {
        let original = HouseholdState()
        _ = original.withHousehold("h1").withFamilyCount(3).withExtraPairing(true)
        #expect(original == HouseholdState())
    }
}

@MainActor
@Suite("UserDefaultsHouseholdIdStore")
struct UserDefaultsHouseholdIdStoreTests {

    private func withDefaults(_ body: (UserDefaults) -> Void) {
        let suite = "KioskCoreTests-\(UUID().uuidString)"
        guard let defaults = UserDefaults(suiteName: suite) else {
            Issue.record("Could not create UserDefaults suite")
            return
        }
        body(defaults)
        defaults.removePersistentDomain(forName: suite)
    }

    @Test("nothing is stored at first")
    func emptyAtFirst() {
        withDefaults { defaults in
            #expect(UserDefaultsHouseholdIdStore(defaults: defaults).load() == nil)
        }
    }

    @Test("a saved household is loaded by a new store")
    func roundTrip() {
        withDefaults { defaults in
            let household = StoredHousehold(kioskUid: "uid-1", householdId: "h1")
            UserDefaultsHouseholdIdStore(defaults: defaults).save(household)
            #expect(UserDefaultsHouseholdIdStore(defaults: defaults).load() == household)
        }
    }

    @Test("half a record is treated as nothing")
    func partialRecord() {
        withDefaults { defaults in
            defaults.set("uid-1", forKey: UserDefaultsHouseholdIdStore.kioskUidKey)
            #expect(UserDefaultsHouseholdIdStore(defaults: defaults).load() == nil)
        }
    }
}
