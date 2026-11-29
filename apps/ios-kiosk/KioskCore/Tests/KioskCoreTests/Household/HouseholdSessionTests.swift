import Testing
@testable import KioskCore

@MainActor
@Suite("HouseholdSession")
struct HouseholdSessionTests {

    @Test("first start creates and stores a household, then shows a code")
    func firstStart() async {
        let harness = SessionHarness()
        harness.start()

        #expect(await eventually { harness.state.visiblePairingCode != nil })
        #expect(harness.repository.createdHouseholds == ["kiosk-uid"])
        #expect(harness.store.saved == [StoredHousehold(kioskUid: "kiosk-uid", householdId: "household-1")])
        #expect(harness.state.householdId == "household-1")
        #expect(harness.state.visiblePairingCode == harness.repository.createdCodes.first)
        #expect(harness.repository.createdCodes.count == 1)
        #expect(harness.state.lastError == nil)
        await harness.stop()
    }

    @Test("a stored household for the same uid is reused")
    func reusesStoredHousehold() async {
        let harness = SessionHarness(store: FakeStore(stored: StoredHousehold(kioskUid: "kiosk-uid", householdId: "household-9")))
        harness.start()

        #expect(await eventually { harness.state.visiblePairingCode != nil })
        #expect(harness.repository.createdHouseholds.isEmpty)
        #expect(harness.state.householdId == "household-9")
        await harness.stop()
    }

    @Test("a stored household for another uid is replaced")
    func replacesForeignHousehold() async {
        let harness = SessionHarness(store: FakeStore(stored: StoredHousehold(kioskUid: "old-uid", householdId: "household-9")))
        harness.start()

        #expect(await eventually { harness.state.householdId != nil })
        #expect(harness.repository.createdHouseholds == ["kiosk-uid"])
        #expect(harness.state.householdId == "household-1")
        #expect(harness.store.saved.last == StoredHousehold(kioskUid: "kiosk-uid", householdId: "household-1"))
        await harness.stop()
    }

    @Test("the code is regenerated before it expires and the old one is deleted")
    func refreshesCode() async {
        let harness = SessionHarness()
        harness.start()
        #expect(await eventually { harness.state.pairingCode != nil })
        let first = harness.repository.createdCodes[0]
        #expect(harness.time.pendingDelays == [pairingCodeTTLMillis - pairingCodeRefreshMarginMillis])

        harness.time.advance(by: pairingCodeTTLMillis - pairingCodeRefreshMarginMillis)

        #expect(await eventually { harness.repository.createdCodes.count == 2 })
        #expect(harness.repository.deletedCodes == [first.code])
        #expect(harness.state.visiblePairingCode == harness.repository.createdCodes[1])
        await harness.stop()
    }

    @Test("a family member joining hides and deletes the code")
    func familyJoinHidesCode() async {
        let harness = SessionHarness()
        harness.start()
        #expect(await eventually { harness.state.pairingCode != nil })
        let code = harness.repository.createdCodes[0]

        harness.repository.setFamilyCount(1)

        #expect(await eventually { harness.state.pairingCode == nil })
        #expect(await eventually { harness.repository.deletedCodes == [code.code] })
        #expect(harness.state.familyMemberCount == 1)
        #expect(harness.state.visiblePairingCode == nil)
        await harness.stop()
    }

    @Test("an already paired household never shows a code")
    func pairedHouseholdShowsNoCode() async {
        let harness = SessionHarness(repository: FakeRepository(familyCount: 1))
        harness.start()

        #expect(await eventually { harness.state.familyMemberCount == 1 })
        await settle()
        #expect(harness.repository.createdCodes.isEmpty)
        #expect(harness.state.pairingCode == nil)
        await harness.stop()
    }

    @Test("a sign-in failure is reported and retried with backoff")
    func retriesWithBackoff() async {
        let harness = SessionHarness(auth: FakeAuth(failuresLeft: 3))
        harness.start()

        #expect(await eventually { harness.time.pendingDelays == [5_000] })
        #expect(harness.state.lastError == "TestFailure: sign-in failed")
        #expect(harness.failures.messages == ["Household sync failed: sign-in failed"])

        harness.time.advance(by: 5_000)
        #expect(await eventually { harness.time.pendingDelays == [30_000] })
        harness.time.advance(by: 30_000)
        #expect(await eventually { harness.time.pendingDelays == [120_000] })
        harness.time.advance(by: 120_000)

        #expect(await eventually { harness.state.visiblePairingCode != nil })
        #expect(harness.auth.calls == 4)
        #expect(harness.state.lastError == nil)
        await harness.stop()
    }

    @Test("colliding codes are skipped")
    func skipsCollisions() async {
        let harness = SessionHarness(repository: FakeRepository(takenCodes: ["000001", "000002"]))
        harness.start()

        #expect(await eventually { harness.state.visiblePairingCode != nil })
        #expect(harness.state.visiblePairingCode?.code == "000003")
        await harness.stop()
    }

    @Test("no free code is reported as an error and retried")
    func reportsExhaustedCodes() async {
        let taken: Set<String> = ["000001", "000002", "000003", "000004", "000005"]
        let harness = SessionHarness(repository: FakeRepository(takenCodes: taken))
        harness.start()

        #expect(await eventually { harness.state.lastError != nil })
        #expect(harness.state.lastError == "PairingCodeUnavailableError: No free pairing code after 5 attempts.")
        #expect(harness.state.householdId == "household-1")

        harness.time.advance(by: 5_000)
        #expect(await eventually { harness.state.visiblePairingCode?.code == "000006" })
        #expect(harness.state.lastError == nil)
        await harness.stop()
    }

    @Test("a listener failure deletes the code and resubscribes after the backoff")
    func listenerFailureRetries() async {
        let harness = SessionHarness()
        harness.start()
        #expect(await eventually { harness.state.pairingCode != nil })

        harness.repository.failListeners(with: TestFailure(message: "listener failed"))

        #expect(await eventually { harness.state.lastError == "TestFailure: listener failed" })
        #expect(await eventually { harness.repository.deletedCodes == ["000001"] })
        harness.time.advance(by: 5_000)
        #expect(await eventually { harness.repository.subscriptions == 2 })
        #expect(await eventually { harness.state.visiblePairingCode?.code == "000002" })
        await harness.stop()
    }

    @Test("stopping the session deletes the live code")
    func stopDeletesCode() async {
        let harness = SessionHarness()
        harness.start()
        #expect(await eventually { harness.state.pairingCode != nil })

        await harness.stop()

        #expect(harness.repository.deletedCodes == ["000001"])
        #expect(harness.time.pendingDelays.isEmpty)
    }

    @Test("household ids: the current one at once, then each change, never a repeat")
    func householdIds() async {
        let harness = SessionHarness(store: FakeStore(stored: StoredHousehold(kioskUid: "kiosk-uid", householdId: "household-9")))
        var early = harness.session.householdIds().makeAsyncIterator()
        harness.start()
        #expect(await early.next() == "household-9")
        var late = harness.session.householdIds().makeAsyncIterator()
        #expect(await late.next() == "household-9")
        await harness.stop()
    }
}
