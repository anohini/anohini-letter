import Testing
@testable import KioskCore

@MainActor
@Suite("HouseholdSession: Show pairing code")
struct ExtraPairingSessionTests {

    /// A started session whose household already has one family member.
    private func pairedHarness() async -> SessionHarness {
        let harness = SessionHarness(repository: FakeRepository(familyCount: 1))
        harness.start()
        _ = await eventually { harness.state.familyMemberCount == 1 }
        return harness
    }

    @Test("a paired household shows a fresh code on request")
    func showsCodeOnRequest() async {
        let harness = await pairedHarness()

        harness.session.requestExtraPairing()

        #expect(await eventually { harness.state.visiblePairingCode != nil })
        #expect(harness.state.isExtraPairing)
        #expect(harness.repository.createdCodes.count == 1)
        await harness.stop()
    }

    @Test("Done hides and deletes the code")
    func doneHidesCode() async {
        let harness = await pairedHarness()
        harness.session.requestExtraPairing()
        #expect(await eventually { harness.state.visiblePairingCode != nil })

        harness.session.dismissExtraPairing()

        #expect(await eventually { harness.state.pairingCode == nil })
        #expect(await eventually { harness.repository.deletedCodes == ["000001"] })
        #expect(!harness.state.isExtraPairing)
        await harness.stop()
    }

    @Test("the code hides after ten minutes")
    func hidesAfterTimeout() async {
        let harness = await pairedHarness()
        harness.session.requestExtraPairing()
        #expect(await eventually { harness.state.visiblePairingCode != nil })

        harness.time.advance(by: extraPairingTimeoutMillis)

        #expect(await eventually { harness.state.pairingCode == nil && !harness.state.isExtraPairing })
        #expect(await eventually {
            Set(harness.repository.deletedCodes) == Set(harness.repository.createdCodes.map(\.code))
        })
        await harness.stop()
    }

    @Test("a new family member hides the code")
    func newMemberHidesCode() async {
        let harness = await pairedHarness()
        harness.session.requestExtraPairing()
        #expect(await eventually { harness.state.visiblePairingCode != nil })

        harness.repository.setFamilyCount(2)

        #expect(await eventually { harness.state.pairingCode == nil && !harness.state.isExtraPairing })
        #expect(await eventually { harness.repository.deletedCodes == ["000001"] })
        #expect(harness.state.familyMemberCount == 2)
        await harness.stop()
    }

    @Test("codes keep rotating while the extra pairing is open")
    func codesRotate() async {
        let harness = await pairedHarness()
        harness.session.requestExtraPairing()
        #expect(await eventually { harness.state.visiblePairingCode != nil })

        harness.time.advance(by: pairingCodeTTLMillis - pairingCodeRefreshMarginMillis)

        #expect(await eventually { harness.repository.createdCodes.count == 2 })
        #expect(harness.state.visiblePairingCode?.code == "000002")
        #expect(await eventually { harness.repository.deletedCodes == ["000001"] })
        #expect(harness.state.isExtraPairing)
        await harness.stop()
    }

    @Test("a request before the household is ready is ignored")
    func requestBeforeReadyIgnored() async {
        let harness = SessionHarness(repository: FakeRepository(familyCount: 1))

        harness.session.requestExtraPairing()
        #expect(harness.session.extraPairing == nil)

        harness.start()
        #expect(await eventually { harness.state.familyMemberCount == 1 })
        await settle()
        #expect(harness.repository.createdCodes.isEmpty)
        #expect(harness.state.visiblePairingCode == nil)
        await harness.stop()
    }

    @Test("without a family member Done keeps the automatic code")
    func doneKeepsAutomaticCode() async {
        let harness = SessionHarness()
        harness.start()
        #expect(await eventually { harness.state.visiblePairingCode != nil })

        harness.session.requestExtraPairing()
        #expect(await eventually { harness.state.isExtraPairing })
        harness.session.dismissExtraPairing()

        #expect(await eventually { !harness.state.isExtraPairing && harness.repository.createdCodes.count == 3 })
        #expect(harness.state.visiblePairingCode?.code == "000003")
        await harness.stop()
    }
}
