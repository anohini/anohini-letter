import Testing
@testable import FamilyCore

private let now: Int64 = 1_000_000
private let liveCode = PairingCodeRecord(householdId: "h1", expiresAtMillis: now + 60_000)

private func flow(_ repository: FakePairingRepository, auth: FakeAuth = FakeAuth(), timeout: Double = 5) -> PairingFlow {
    PairingFlow(auth: auth, repository: repository, clock: { now }, timeoutSeconds: timeout)
}

@Suite("Pairing flow")
struct PairingFlowTests {
    @Test("joins the code's household as a family member")
    func pairs() async {
        let repository = FakePairingRepository()
        repository.codes = ["123456": liveCode]
        #expect(await flow(repository).pair(rawCode: "123 456") == .paired(householdId: "h1"))
        #expect(repository.joins.get() == ["h1/uid-1/123456"])
    }

    @Test("a malformed, unknown or expired code is rejected before any write")
    func rejects() async {
        let repository = FakePairingRepository()
        repository.codes = ["111111": PairingCodeRecord(householdId: "h1", expiresAtMillis: now)]
        #expect(await flow(repository).pair(rawCode: "12345") == .failed(.invalidCode))
        #expect(await flow(repository).pair(rawCode: "999999") == .failed(.invalidCode))
        #expect(await flow(repository).pair(rawCode: "111111") == .failed(.invalidCode))
        #expect(repository.joins.get().isEmpty)
    }

    @Test("already a member counts as paired; denied otherwise is an invalid code")
    func joinDenied() async {
        let repository = FakePairingRepository()
        repository.codes = ["123456": liveCode]
        repository.joinFailure = RemoteFailure(.denied)
        repository.memberships = ["h1": .member]
        #expect(await flow(repository).pair(rawCode: "123456") == .paired(householdId: "h1"))
        repository.memberships = [:]
        #expect(await flow(repository).pair(rawCode: "123456") == .failed(.invalidCode))
    }

    @Test("network and other failures are told apart")
    func failures() async {
        let repository = FakePairingRepository()
        repository.findFailure = RemoteFailure(.network)
        #expect(await flow(repository).pair(rawCode: "123456") == .failed(.network))
        repository.findFailure = RemoteFailure(.other)
        #expect(await flow(repository).pair(rawCode: "123456") == .failed(.unknown))
        #expect(await flow(FakePairingRepository(), auth: FakeAuth(failure: RemoteFailure(.network))).pair(rawCode: "123456") == .failed(.network))
    }

    @Test("a join that hangs offline gives up as a network failure")
    func timesOut() async {
        let repository = FakePairingRepository()
        repository.codes = ["123456": liveCode]
        repository.joinHangs = true
        #expect(await flow(repository, timeout: 0.05).pair(rawCode: "123456") == .failed(.network))
    }
}

@Suite("Startup flow")
struct StartupFlowTests {
    private let mom = Home(householdId: "h1", label: "Mom")
    private let dad = Home(householdId: "h2", label: "Dad")

    @Test("no stored homes: pairing")
    func noHomes() async throws {
        let result = try await StartupFlow(auth: FakeAuth(), repository: FakePairingRepository(), store: MemoryHomeStore()).resolve()
        #expect(result == StartupResult(uid: "uid-1", homes: HomeList()))
    }

    @Test("keeps the homes that still have this phone, in order")
    func keepsMembers() async throws {
        let repository = FakePairingRepository()
        repository.memberships = ["h1": .member, "h2": .member]
        let store = MemoryHomeStore("uid-1", HomeList([mom, dad]))
        let result = try await StartupFlow(auth: FakeAuth(), repository: repository, store: store).resolve()
        #expect(result.homes.homes == [mom, dad])
    }

    @Test("forgets a home that no longer has this phone and saves the rest")
    func forgetsGone() async throws {
        let repository = FakePairingRepository()
        repository.memberships = ["h2": .member]
        let store = MemoryHomeStore("uid-1", HomeList([mom, dad]))
        let result = try await StartupFlow(auth: FakeAuth(), repository: repository, store: store).resolve()
        #expect(result.homes.homes == [dad])
        #expect(store.load(uid: "uid-1").homes == [dad])
    }

    @Test("a home that cannot be checked now is kept")
    func keepsUnreachable() async throws {
        let repository = FakePairingRepository()
        repository.membershipFailures = ["h1": RemoteFailure(.network), "h2": RemoteFailure(.other)]
        let store = MemoryHomeStore("uid-1", HomeList([mom, dad]))
        let result = try await StartupFlow(auth: FakeAuth(), repository: repository, store: store).resolve()
        #expect(result.homes.homes == [mom, dad])
    }

    @Test("a failed sign-in is thrown")
    func signInFails() async {
        let startup = StartupFlow(auth: FakeAuth(failure: RemoteFailure(.network)), repository: FakePairingRepository(), store: MemoryHomeStore())
        await #expect(throws: RemoteFailure(.network)) { try await startup.resolve() }
    }
}

@Suite("Pairing form")
struct PairingFormTests {
    @Test("can submit only a full code while not working")
    func canSubmit() {
        #expect(!PairingForm().canSubmit)
        #expect(PairingForm().withCode("123 456").canSubmit)
        #expect(!PairingForm().withCode("123456").submitting().canSubmit)
    }

    @Test("typing clears the last message; a failure says why")
    func messages() {
        let failed = PairingForm().withCode("123456").withLabel("Mom").submitting().failed(.invalidCode)
        #expect(failed.message == "That code didn't work. Check it on the home terminal.")
        #expect(!failed.isWorking)
        #expect(failed.labelInput == "Mom")
        #expect(failed.withCode("12345").message == nil)
        #expect(PairingForm().withLabel("Grandma\nand Grandpa Tanaka").labelInput == "Grandma and Grandpa ")
    }

    @Test("the phone number typed with the name: kept through submitting and a failure")
    func phone() {
        let form = PairingForm().withCode("123456").withLabel("Mom").withPhone("tel: 0268-00-0000")
        #expect(form.phoneInput == " 0268-00-0000")
        #expect(form.phoneToKeep == "0268-00-0000")
        let failed = form.submitting().failed(.network)
        #expect(failed.phoneInput == form.phoneInput)
        #expect(failed.withCode("1").phoneInput == form.phoneInput)
        #expect(failed.withLabel("Dad").phoneInput == form.phoneInput)
        #expect(PairingForm().withPhone("   ").phoneToKeep == nil)
        #expect(PairingForm().withPhone("---").phoneToKeep == nil)
        #expect(PairingForm().withPhone(String(repeating: "1", count: 40)).phoneInput.count == phoneNumberMaxChars)
    }

    @Test("paired: the number typed with the name is kept for the new home; blank keeps none")
    func phoneKeptAtPairing() {
        let storage = MemoryStorage()
        let store = KeyValuePhoneNumberStore(storage: storage)
        keepPairedNumber(PairingForm().withPhone("0268-00-0000"), householdId: "h1", store: store)
        #expect(store.load(householdId: "h1") == "0268-00-0000")
        keepPairedNumber(PairingForm().withPhone(""), householdId: "h2", store: store)
        #expect(store.load(householdId: "h2") == nil)
        #expect(storage.values.get().keys.sorted() == ["phone.h1"])
        // Pairing a home again without a number keeps the one it had.
        keepPairedNumber(PairingForm(), householdId: "h1", store: store)
        #expect(store.load(householdId: "h1") == "0268-00-0000")
    }

    @Test("the number field's words on the pairing screen")
    func phoneWords() {
        #expect(pairingPhoneLabel("Mom") == "Mom's phone number")
        #expect(pairingPhoneLabel("  ") == "Phone number")
        #expect(pairingPhonePlaceholder == "Phone number for Call")
    }

    @Test("failure copy is calm and short")
    func copy() {
        #expect(pairingMessage(.network) == "Check your connection and try again.")
        #expect(timelineErrorMessage(.denied) == "This phone can't open the notes now.")
        #expect(timelineErrorMessage(.network) == "Can't reach home right now.")
        #expect(startupErrorMessage(.network) == "Couldn't connect. Check your connection.")
        #expect(startupErrorMessage(.other) == "Something went wrong. Try again.")
    }

    @Test("Firestore status codes map to kinds")
    func codes() {
        #expect(remoteErrorKind(firestoreCode: 7) == .denied)
        #expect(remoteErrorKind(firestoreCode: 16) == .denied)
        #expect(remoteErrorKind(firestoreCode: 5) == .notFound)
        #expect(remoteErrorKind(firestoreCode: 14) == .network)
        #expect(remoteErrorKind(firestoreCode: 4) == .network)
        #expect(remoteErrorKind(firestoreCode: 13) == .other)
    }
}
